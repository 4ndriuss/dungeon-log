package com.example.dungeonlog.ui.character;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.databinding.FragmentCharacterFormBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PortraitManager;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.CharacterViewModel;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CharacterFormFragment extends Fragment {

    private static final String KEY_PENDING_PORTRAIT_PATH = "pending_portrait_path";
    private static final String KEY_PORTRAIT_REMOVED = "portrait_removed";

    private FragmentCharacterFormBinding binding;
    private CharacterViewModel viewModel;
    private int characterId = -1;
    private CharacterEntity existingCharacter;
    private boolean populated = false;
    private File pendingPortraitFile;
    private boolean portraitRemoved = false;
    private boolean portraitCommitted = false;

    private final ExecutorService portraitExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<String> pickPortraitLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || !isAdded() || binding == null) {
                    return;
                }
                binding.btnChoosePortrait.setEnabled(false);
                Context appContext = requireContext().getApplicationContext();
                portraitExecutor.execute(() -> {
                    File newPending = PortraitManager.savePendingPortraitFromUri(appContext, uri);
                    mainHandler.post(() -> {
                        if (!isAdded() || binding == null) {
                            PortraitManager.deletePendingPortrait(newPending);
                            return;
                        }
                        binding.btnChoosePortrait.setEnabled(true);
                        if (newPending == null) {
                            Snackbar.make(
                                    binding.getRoot(),
                                    R.string.character_portrait_load_error,
                                    Snackbar.LENGTH_SHORT
                            ).show();
                            return;
                        }
                        PortraitManager.deletePendingPortrait(pendingPortraitFile);
                        pendingPortraitFile = newPending;
                        portraitRemoved = false;
                        refreshPortraitPreview();
                    });
                });
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCharacterFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CharacterViewModel.class);

        if (savedInstanceState != null) {
            String pendingPath = savedInstanceState.getString(KEY_PENDING_PORTRAIT_PATH);
            if (pendingPath != null) {
                File restored = new File(pendingPath);
                if (restored.exists()) {
                    pendingPortraitFile = restored;
                }
            }
            portraitRemoved = savedInstanceState.getBoolean(KEY_PORTRAIT_REMOVED, false);
        }

        if (getArguments() != null) {
            characterId = getArguments().getInt(NavArgs.ARG_CHARACTER_ID, -1);
        }

        binding.etName.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (binding != null) {
                    binding.tvFormPortraitInitials.setText(
                            PortraitManager.getInitials(s == null ? null : s.toString())
                    );
                }
            }
        });

        binding.btnChoosePortrait.setOnClickListener(v -> pickPortraitLauncher.launch("image/*"));
        binding.btnRemovePortrait.setOnClickListener(v -> {
            PortraitManager.deletePendingPortrait(pendingPortraitFile);
            pendingPortraitFile = null;
            portraitRemoved = true;
            refreshPortraitPreview();
        });

        attachModifierPreview(binding.etStr, binding.tvModStr);
        attachModifierPreview(binding.etDex, binding.tvModDex);
        attachModifierPreview(binding.etCon, binding.tvModCon);
        attachModifierPreview(binding.etInt, binding.tvModInt);
        attachModifierPreview(binding.etWis, binding.tvModWis);
        attachModifierPreview(binding.etCha, binding.tvModCha);

        binding.etLevel.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (binding == null || s == null || characterId > 0) {
                    return;
                }
                Integer lvl = ValidationUtils.parseIntOrNull(s.toString());
                if (lvl != null && ValidationUtils.isInRange(lvl, 1, 20)) {
                    binding.etProficiency.setText(String.valueOf(DndMath.proficiencyBonusForLevel(lvl)));
                }
            }
        });

        if (characterId > 0) {
            setToolbarTitle(getString(R.string.title_character_edit));
            viewModel.getCharacterById(characterId).observe(getViewLifecycleOwner(), character -> {
                if (character != null && !populated) {
                    existingCharacter = character;
                    populated = true;
                    populateFields(character);
                }
            });
        } else {
            setToolbarTitle(getString(R.string.title_character_create));
        }

        refreshPortraitPreview();
        binding.btnSaveCharacter.setOnClickListener(v -> saveCharacter());
    }

    private void setToolbarTitle(@NonNull String title) {
        if (getActivity() instanceof AppCompatActivity) {
            ActionBar bar = ((AppCompatActivity) getActivity()).getSupportActionBar();
            if (bar != null) {
                bar.setTitle(title);
            }
        }
    }

    private void attachModifierPreview(@NonNull EditText editText, @NonNull TextView modView) {
        editText.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (binding == null || s == null) {
                    return;
                }
                Integer score = ValidationUtils.parseIntOrNull(s.toString());
                if (score != null && ValidationUtils.isInRange(score, 1, 30)) {
                    modView.setText(DndMath.formatModifier(DndMath.abilityModifier(score)));
                } else {
                    modView.setText(R.string.character_mod_placeholder);
                }
            }
        });
    }

    private void populateFields(@NonNull CharacterEntity c) {
        binding.etName.setText(c.name);
        binding.etSpecies.setText(c.species);
        binding.etClass.setText(c.characterClass);
        binding.etBackground.setText(c.background);
        binding.etLevel.setText(String.valueOf(c.level));
        binding.etMaxHp.setText(String.valueOf(c.maxHp));
        binding.etCurrentHp.setText(String.valueOf(c.currentHp));
        binding.etAc.setText(String.valueOf(c.armorClass));
        binding.etInitiative.setText(String.valueOf(c.initiative));
        binding.etSpeed.setText(String.valueOf(c.speed));
        binding.etProficiency.setText(String.valueOf(c.proficiencyBonus));
        binding.etStr.setText(String.valueOf(c.strength));
        binding.etDex.setText(String.valueOf(c.dexterity));
        binding.etCon.setText(String.valueOf(c.constitution));
        binding.etInt.setText(String.valueOf(c.intelligence));
        binding.etWis.setText(String.valueOf(c.wisdom));
        binding.etCha.setText(String.valueOf(c.charisma));
        refreshPortraitPreview();
    }

    private void refreshPortraitPreview() {
        if (binding == null) {
            return;
        }
        String name = getText(binding.etName);
        Bitmap preview = null;
        if (pendingPortraitFile != null) {
            preview = PortraitManager.loadFileBitmap(pendingPortraitFile);
        } else if (!portraitRemoved && characterId > 0) {
            preview = PortraitManager.loadPortraitBitmap(requireContext(), characterId);
        }
        PortraitManager.bindPortraitBitmap(
                preview,
                name,
                binding.ivFormPortrait,
                binding.tvFormPortraitInitials
        );
        binding.btnRemovePortrait.setVisibility(preview != null ? View.VISIBLE : View.GONE);
    }

    private void saveCharacter() {
        if (characterId > 0 && existingCharacter == null) {
            return;
        }
        clearErrors();

        EditText firstInvalid = null;

        String name = ValidationUtils.safeTrim(getText(binding.etName));
        if (name.isEmpty()) {
            binding.tilName.setError(getString(R.string.error_required));
            firstInvalid = binding.etName;
        }

        Integer level = validateInt(binding.tilLevel, binding.etLevel, 1, 20);
        if (level == null && firstInvalid == null) firstInvalid = binding.etLevel;

        Integer maxHp = validateInt(binding.tilMaxHp, binding.etMaxHp, 1, 999);
        if (maxHp == null && firstInvalid == null) firstInvalid = binding.etMaxHp;

        Integer currentHp = validateInt(binding.tilCurrentHp, binding.etCurrentHp, 0, 999);
        if (currentHp == null && firstInvalid == null) firstInvalid = binding.etCurrentHp;
        if (maxHp != null && currentHp != null && currentHp > maxHp) {
            binding.tilCurrentHp.setError(getString(R.string.character_error_current_hp_exceeds_max));
            currentHp = null;
            if (firstInvalid == null) firstInvalid = binding.etCurrentHp;
        }

        Integer ac = validateInt(binding.tilAc, binding.etAc, 1, 50);
        if (ac == null && firstInvalid == null) firstInvalid = binding.etAc;

        Integer init = validateInt(binding.tilInitiative, binding.etInitiative, -20, 30);
        if (init == null && firstInvalid == null) firstInvalid = binding.etInitiative;

        Integer speed = validateInt(binding.tilSpeed, binding.etSpeed, 0, 300);
        if (speed == null && firstInvalid == null) firstInvalid = binding.etSpeed;

        Integer prof = validateInt(binding.tilProficiency, binding.etProficiency, 1, 12);
        if (prof == null && firstInvalid == null) firstInvalid = binding.etProficiency;

        Integer str = validateInt(binding.tilStr, binding.etStr, 1, 30);
        if (str == null && firstInvalid == null) firstInvalid = binding.etStr;

        Integer dex = validateInt(binding.tilDex, binding.etDex, 1, 30);
        if (dex == null && firstInvalid == null) firstInvalid = binding.etDex;

        Integer con = validateInt(binding.tilCon, binding.etCon, 1, 30);
        if (con == null && firstInvalid == null) firstInvalid = binding.etCon;

        Integer intel = validateInt(binding.tilInt, binding.etInt, 1, 30);
        if (intel == null && firstInvalid == null) firstInvalid = binding.etInt;

        Integer wis = validateInt(binding.tilWis, binding.etWis, 1, 30);
        if (wis == null && firstInvalid == null) firstInvalid = binding.etWis;

        Integer cha = validateInt(binding.tilCha, binding.etCha, 1, 30);
        if (cha == null && firstInvalid == null) firstInvalid = binding.etCha;

        if (firstInvalid != null || level == null || maxHp == null || currentHp == null || ac == null
                || init == null || speed == null || prof == null
                || str == null || dex == null || con == null
                || intel == null || wis == null || cha == null) {
            if (firstInvalid != null) {
                firstInvalid.requestFocus();
            }
            return;
        }

        CharacterEntity entity = existingCharacter != null ? existingCharacter : new CharacterEntity();
        entity.name = name;
        entity.species = ValidationUtils.safeTrim(getText(binding.etSpecies));
        entity.characterClass = ValidationUtils.safeTrim(getText(binding.etClass));
        entity.background = ValidationUtils.safeTrim(getText(binding.etBackground));
        entity.level = level;
        entity.maxHp = maxHp;
        entity.currentHp = Math.min(currentHp, maxHp);
        entity.armorClass = ac;
        entity.initiative = init;
        entity.speed = speed;
        entity.proficiencyBonus = prof;
        entity.strength = str;
        entity.dexterity = dex;
        entity.constitution = con;
        entity.intelligence = intel;
        entity.wisdom = wis;
        entity.charisma = cha;
        entity.hitDiceTotal = Math.max(1, level);
        entity.hitDiceUsed = Math.min(entity.hitDiceUsed, entity.hitDiceTotal);

        PreferencesManager prefs = new PreferencesManager(requireContext());
        if (existingCharacter != null) {
            if (pendingPortraitFile != null) {
                PortraitManager.promotePendingPortrait(requireContext(), pendingPortraitFile, entity.id);
                pendingPortraitFile = null;
            } else if (portraitRemoved) {
                PortraitManager.deletePortrait(requireContext(), entity.id);
            }
            portraitCommitted = true;
            viewModel.update(entity);
            prefs.setActiveCharacterId(entity.id);
            Navigation.findNavController(requireView()).popBackStack();
        } else {
            binding.btnSaveCharacter.setEnabled(false);
            final File pendingToPromote = pendingPortraitFile;
            viewModel.insert(entity, insertedId -> {
                if (isAdded() && getView() != null) {
                    if (pendingToPromote != null) {
                        PortraitManager.promotePendingPortrait(
                                requireContext(),
                                pendingToPromote,
                                (int) insertedId
                        );
                        pendingPortraitFile = null;
                    }
                    portraitCommitted = true;
                    prefs.setActiveCharacterId((int) insertedId);
                    Navigation.findNavController(requireView()).popBackStack();
                } else {
                    PortraitManager.deletePendingPortrait(pendingToPromote);
                }
            });
        }
    }

    @Nullable
    private Integer validateInt(@NonNull TextInputLayout til, @NonNull EditText et, int min, int max) {
        String raw = ValidationUtils.safeTrim(getText(et));
        if (raw.isEmpty()) {
            til.setError(getString(R.string.error_required));
            return null;
        }
        Integer value = ValidationUtils.parseIntOrNull(raw);
        if (value == null) {
            til.setError(raw.matches("-?\\d+")
                    ? getString(R.string.error_range_int, min, max)
                    : getString(R.string.error_invalid_number));
            return null;
        }
        if (!ValidationUtils.isInRange(value, min, max)) {
            til.setError(getString(R.string.error_range_int, min, max));
            return null;
        }
        return value;
    }

    private void clearErrors() {
        TextInputLayout[] layouts = {
                binding.tilName, binding.tilLevel, binding.tilMaxHp, binding.tilCurrentHp,
                binding.tilAc, binding.tilInitiative, binding.tilSpeed, binding.tilProficiency,
                binding.tilStr, binding.tilDex, binding.tilCon, binding.tilInt, binding.tilWis, binding.tilCha
        };
        for (TextInputLayout layout : layouts) {
            layout.setError(null);
        }
    }

    @NonNull
    private String getText(@NonNull EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingPortraitFile != null) {
            outState.putString(KEY_PENDING_PORTRAIT_PATH, pendingPortraitFile.getAbsolutePath());
        }
        outState.putBoolean(KEY_PORTRAIT_REMOVED, portraitRemoved);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (!portraitCommitted && (getActivity() == null || !getActivity().isChangingConfigurations())) {
            PortraitManager.deletePendingPortrait(pendingPortraitFile);
        }
        portraitExecutor.shutdown();
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }
    }
}
