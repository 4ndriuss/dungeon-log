package com.example.dungeonlog.ui.character;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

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
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.CharacterViewModel;
import com.google.android.material.textfield.TextInputLayout;

public class CharacterFormFragment extends Fragment {

    private FragmentCharacterFormBinding binding;
    private CharacterViewModel viewModel;
    private int characterId = -1;
    private CharacterEntity existingCharacter;
    private boolean populated = false;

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

        if (getArguments() != null) {
            characterId = getArguments().getInt(NavArgs.ARG_CHARACTER_ID, -1);
        }

        attachModifierPreview(binding.etStr, binding.tvModStr);
        attachModifierPreview(binding.etDex, binding.tvModDex);
        attachModifierPreview(binding.etCon, binding.tvModCon);
        attachModifierPreview(binding.etInt, binding.tvModInt);
        attachModifierPreview(binding.etWis, binding.tvModWis);
        attachModifierPreview(binding.etCha, binding.tvModCha);

        binding.etLevel.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (characterId <= 0) {
                    Integer lvl = ValidationUtils.parseIntOrNull(s.toString());
                    if (lvl != null && ValidationUtils.isInRange(lvl, 1, 20)) {
                        binding.etProficiency.setText(String.valueOf(DndMath.proficiencyBonusForLevel(lvl)));
                    }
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
                Integer score = ValidationUtils.parseIntOrNull(s.toString());
                if (score != null && ValidationUtils.isInRange(score, 1, 30)) {
                    modView.setText(DndMath.formatModifier(DndMath.abilityModifier(score)));
                } else {
                    modView.setText("--");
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
    }

    private void saveCharacter() {
        clearErrors();

        String name = ValidationUtils.safeTrim(getText(binding.etName));
        if (name.isEmpty()) {
            binding.tilName.setError(getString(R.string.error_required));
            binding.etName.requestFocus();
            return;
        }

        Integer level = validateInt(binding.tilLevel, binding.etLevel, 1, 20);
        Integer maxHp = validateInt(binding.tilMaxHp, binding.etMaxHp, 1, 999);
        Integer currentHp = validateInt(binding.tilCurrentHp, binding.etCurrentHp, 0, 999);
        Integer ac = validateInt(binding.tilAc, binding.etAc, 1, 50);
        Integer init = validateInt(binding.tilInitiative, binding.etInitiative, -20, 30);
        Integer speed = validateInt(binding.tilSpeed, binding.etSpeed, 0, 300);
        Integer prof = validateInt(binding.tilProficiency, binding.etProficiency, 1, 12);

        Integer str = validateInt(binding.tilStr, binding.etStr, 1, 30);
        Integer dex = validateInt(binding.tilDex, binding.etDex, 1, 30);
        Integer con = validateInt(binding.tilCon, binding.etCon, 1, 30);
        Integer intel = validateInt(binding.tilInt, binding.etInt, 1, 30);
        Integer wis = validateInt(binding.tilWis, binding.etWis, 1, 30);
        Integer cha = validateInt(binding.tilCha, binding.etCha, 1, 30);

        if (level == null || maxHp == null || currentHp == null || ac == null
                || init == null || speed == null || prof == null
                || str == null || dex == null || con == null
                || intel == null || wis == null || cha == null) {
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
            viewModel.update(entity);
            prefs.setActiveCharacterId(entity.id);
            Navigation.findNavController(requireView()).popBackStack();
        } else {
            binding.btnSaveCharacter.setEnabled(false);
            viewModel.insert(entity, insertedId -> {
                if (isAdded()) {
                    prefs.setActiveCharacterId((int) insertedId);
                    Navigation.findNavController(requireView()).popBackStack();
                }
            });
        }
    }

    @Nullable
    private Integer validateInt(@NonNull TextInputLayout til, @NonNull EditText et, int min, int max) {
        Integer value = ValidationUtils.parseIntOrNull(getText(et));
        if (value == null) {
            til.setError(getString(R.string.error_invalid_number));
            return null;
        }
        if (!ValidationUtils.isInRange(value, min, max)) {
            til.setError(min + "–" + max);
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
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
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
