package com.example.dungeonlog.ui.spellbook;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.databinding.DialogSpellFormBinding;
import com.example.dungeonlog.databinding.DialogSrdSpellLookupBinding;
import com.example.dungeonlog.databinding.FragmentSpellbookBinding;
import com.example.dungeonlog.data.remote.SrdSpellDto;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.SpellbookViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

public class SpellbookFragment extends Fragment {

    private FragmentSpellbookBinding binding;
    private SpellbookViewModel viewModel;
    private PreferencesManager preferencesManager;
    private SpellAdapter adapter;

    private int characterId = -1;
    private CharacterEntity currentCharacter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSpellbookBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SpellbookViewModel.class);
        preferencesManager = new PreferencesManager(requireContext());

        if (getArguments() != null) {
            characterId = getArguments().getInt(NavArgs.ARG_CHARACTER_ID, -1);
        }
        if (characterId <= 0) {
            characterId = preferencesManager.getActiveCharacterId();
        }
        if (characterId <= 0) {
            Navigation.findNavController(view).popBackStack();
            return;
        }

        viewModel.init(characterId);

        adapter = new SpellAdapter(new SpellAdapter.SpellActionListener() {
            @Override
            public void onTogglePrepared(@NonNull SpellEntity spell, boolean prepared) {
                viewModel.setPrepared(spell.id, prepared);
            }

            @Override
            public void onCastSpell(@NonNull SpellEntity spell) {
                handleCastSpell(spell);
            }

            @Override
            public void onEditSpell(@NonNull SpellEntity spell) {
                showSpellDialog(spell);
            }

            @Override
            public void onDeleteSpell(@NonNull SpellEntity spell) {
                confirmDelete(spell);
            }
        });

        binding.recyclerSpells.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerSpells.setAdapter(adapter);

        viewModel.getFilteredSpells().observe(getViewLifecycleOwner(), spells -> {
            boolean empty = spells == null || spells.isEmpty();
            binding.layoutEmptySpells.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerSpells.setVisibility(empty ? View.GONE : View.VISIBLE);
            adapter.submitList(spells);
        });

        viewModel.getCharacter().observe(getViewLifecycleOwner(), character -> {
            currentCharacter = character;
            if (character != null) {
                bindSpellSlots(character);
            }
        });

        viewModel.getConcentrationState().observe(getViewLifecycleOwner(), state ->
                adapter.setActiveConcentrationSpell(state == null ? "" : state.activeSpellName)
        );

        binding.etSpellSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                viewModel.setSearchQuery(s == null ? "" : s.toString());
            }
        });

        binding.chipGroupSpellFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                viewModel.setFilterMode(SpellbookViewModel.FILTER_ALL);
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_spell_prepared) {
                viewModel.setFilterMode(SpellbookViewModel.FILTER_PREPARED);
            } else if (id == R.id.chip_spell_lvl_0) {
                viewModel.setFilterMode(0);
            } else if (id == R.id.chip_spell_lvl_1) {
                viewModel.setFilterMode(1);
            } else if (id == R.id.chip_spell_lvl_2) {
                viewModel.setFilterMode(2);
            } else if (id == R.id.chip_spell_lvl_3) {
                viewModel.setFilterMode(3);
            } else if (id == R.id.chip_spell_lvl_4) {
                viewModel.setFilterMode(4);
            } else if (id == R.id.chip_spell_lvl_5) {
                viewModel.setFilterMode(5);
            } else if (id == R.id.chip_spell_lvl_6) {
                viewModel.setFilterMode(6);
            } else if (id == R.id.chip_spell_lvl_7) {
                viewModel.setFilterMode(7);
            } else if (id == R.id.chip_spell_lvl_8) {
                viewModel.setFilterMode(8);
            } else if (id == R.id.chip_spell_lvl_9) {
                viewModel.setFilterMode(9);
            } else {
                viewModel.setFilterMode(SpellbookViewModel.FILTER_ALL);
            }
        });

        binding.btnSpellbookConfigureSlots.setOnClickListener(v -> {
            if (currentCharacter != null) {
                showConfigureSlotsDialog(currentCharacter);
            }
        });

        binding.btnSpellbookResetSlots.setOnClickListener(v -> {
            if (currentCharacter != null) {
                viewModel.resetUsedSpellSlots(currentCharacter);
            }
        });

        binding.fabAddSpell.setOnClickListener(v -> showSpellDialog(null));
        binding.btnBrowseSrd.setOnClickListener(v -> showSrdLookupDialog());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshConcentration();
        }
    }

    private void handleCastSpell(@NonNull SpellEntity spell) {
        if (currentCharacter == null) {
            return;
        }
        if (spell.level <= 0) {
            performCast(currentCharacter, spell, 0);
            return;
        }
        List<Integer> available = SpellbookViewModel.availableSlotLevelsForSpell(
                currentCharacter,
                spell.level
        );
        if (available.isEmpty()) {
            showCastSnackbar(getString(R.string.spellbook_cast_no_slots, spell.level));
            return;
        }
        if (available.size() == 1) {
            performCast(currentCharacter, spell, available.get(0));
            return;
        }

        int[] maxSlots = DndMath.parseIntArrayCsv(
                currentCharacter.spellSlotsMax,
                DndMath.SPELL_SLOT_LEVELS
        );
        int[] usedSlots = DndMath.parseIntArrayCsv(
                currentCharacter.spellSlotsUsed,
                DndMath.SPELL_SLOT_LEVELS
        );
        CharSequence[] options = new CharSequence[available.size()];
        for (int i = 0; i < available.size(); i++) {
            int slotLevel = available.get(i);
            int remaining = Math.max(0, maxSlots[slotLevel - 1] - usedSlots[slotLevel - 1]);
            if (slotLevel > spell.level) {
                options[i] = getString(
                        R.string.spellbook_cast_slot_option_upcast,
                        slotLevel,
                        remaining
                );
            } else {
                options[i] = getString(
                        R.string.spellbook_cast_slot_option,
                        slotLevel,
                        remaining
                );
            }
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.spellbook_cast_dialog_title, spell.name))
                .setItems(options, (dialog, which) -> {
                    if (currentCharacter != null && which >= 0 && which < available.size()) {
                        performCast(currentCharacter, spell, available.get(which));
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void performCast(
            @NonNull CharacterEntity character,
            @NonNull SpellEntity spell,
            int slotLevel
    ) {
        SpellbookViewModel.CastResult result = viewModel.castSpell(character, spell, slotLevel);
        if (binding == null) {
            return;
        }
        if (!result.success) {
            showCastSnackbar(getString(R.string.spellbook_cast_no_slots, Math.max(1, spell.level)));
            return;
        }

        String message;
        if (result.slotLevelUsed <= 0) {
            if (result.replacedConcentrationSpell != null) {
                message = getString(
                        R.string.spellbook_cast_cantrip_replaced_conc,
                        spell.name,
                        result.replacedConcentrationSpell
                );
            } else if (result.startedConcentration) {
                message = getString(R.string.spellbook_cast_cantrip_conc, spell.name);
            } else {
                message = getString(R.string.spellbook_cast_cantrip, spell.name);
            }
        } else {
            if (result.replacedConcentrationSpell != null) {
                message = getString(
                        R.string.spellbook_cast_slot_replaced_conc,
                        spell.name,
                        result.slotLevelUsed,
                        result.replacedConcentrationSpell
                );
            } else if (result.startedConcentration) {
                message = getString(
                        R.string.spellbook_cast_slot_conc,
                        spell.name,
                        result.slotLevelUsed
                );
            } else {
                message = getString(
                        R.string.spellbook_cast_slot,
                        spell.name,
                        result.slotLevelUsed
                );
            }
        }
        showCastSnackbar(message);
    }

    private void showCastSnackbar(@NonNull String message) {
        if (binding == null) {
            return;
        }
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
    }

    private void bindSpellSlots(@NonNull CharacterEntity c) {
        binding.containerSpellbookSlots.removeAllViews();
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);

        boolean hasAny = false;
        int touchSize = dp(48);
        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            if (maxSlots[i] <= 0) continue;
            hasAny = true;
            final int levelIdx = i;
            int spellLevel = i + 1;
            int remaining = Math.max(0, maxSlots[i] - usedSlots[i]);

            LinearLayout tile = new LinearLayout(requireContext());
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.surface_card_elevated));
            tile.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            tileLp.setMarginEnd(dp(8));
            tile.setLayoutParams(tileLp);

            TextView tvLv = new TextView(requireContext());
            tvLv.setText(getString(R.string.format_level_short_caps, spellLevel));
            tvLv.setTextSize(11f);
            tvLv.setTypeface(tvLv.getTypeface(), android.graphics.Typeface.BOLD);
            tvLv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));

            TextView tvCount = new TextView(requireContext());
            tvCount.setText(getString(R.string.format_fraction_compact, remaining, maxSlots[i]));
            tvCount.setFontFeatureSettings("tnum");
            tvCount.setTextSize(16f);
            tvCount.setTypeface(tvCount.getTypeface(), android.graphics.Typeface.BOLD);
            tvCount.setTextColor(ContextCompat.getColor(requireContext(), R.color.spell_violet));

            LinearLayout controls = new LinearLayout(requireContext());
            controls.setOrientation(LinearLayout.HORIZONTAL);
            controls.setGravity(Gravity.CENTER);

            MaterialButton btnUse = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnUse.setText(R.string.symbol_minus);
            btnUse.setContentDescription(getString(R.string.spell_slot_cd_use, spellLevel));
            btnUse.setInsetTop(0);
            btnUse.setInsetBottom(0);
            btnUse.setPadding(0, 0, 0, 0);
            btnUse.setLayoutParams(new LinearLayout.LayoutParams(touchSize, touchSize));
            btnUse.setEnabled(remaining > 0);
            btnUse.setOnClickListener(v -> viewModel.adjustSpellSlotUsed(c, levelIdx, 1));

            MaterialButton btnRestore = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnRestore.setText(R.string.symbol_plus);
            btnRestore.setContentDescription(getString(R.string.spell_slot_cd_restore, spellLevel));
            btnRestore.setInsetTop(0);
            btnRestore.setInsetBottom(0);
            btnRestore.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(touchSize, touchSize);
            plusLp.setMarginStart(dp(4));
            btnRestore.setLayoutParams(plusLp);
            btnRestore.setEnabled(usedSlots[i] > 0);
            btnRestore.setOnClickListener(v -> viewModel.adjustSpellSlotUsed(c, levelIdx, -1));

            controls.addView(btnUse);
            controls.addView(btnRestore);

            tile.addView(tvLv);
            tile.addView(tvCount);
            tile.addView(controls);
            binding.containerSpellbookSlots.addView(tile);
        }

        if (!hasAny) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.spellbook_slots_empty);
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            empty.setTextSize(13f);
            empty.setPadding(0, dp(4), 0, dp(4));
            binding.containerSpellbookSlots.addView(empty);
        }
    }

    private void showSpellDialog(@Nullable SpellEntity existing) {
        DialogSpellFormBinding dialogBinding = DialogSpellFormBinding.inflate(getLayoutInflater());
        if (existing != null) {
            dialogBinding.etSpellName.setText(existing.name);
            dialogBinding.etSpellLevel.setText(String.valueOf(existing.level));
            dialogBinding.etSpellSchool.setText(existing.school);
            dialogBinding.etSpellCastingTime.setText(existing.castingTime);
            dialogBinding.etSpellRange.setText(existing.range);
            dialogBinding.etSpellDuration.setText(existing.duration);
            dialogBinding.etSpellComponents.setText(existing.components);
            dialogBinding.cbFormSpellPrepared.setChecked(existing.prepared);
            dialogBinding.etSpellDescription.setText(existing.description);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.spellbook_add_spell : R.string.spellbook_edit_spell)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                dialogBinding.tilSpellName.setError(null);
                dialogBinding.tilSpellLevel.setError(null);

                String name = ValidationUtils.safeTrim(getText(dialogBinding.etSpellName));
                if (name.isEmpty()) {
                    dialogBinding.tilSpellName.setError(getString(R.string.error_required));
                    dialogBinding.etSpellName.requestFocus();
                    return;
                }

                String rawLevel = ValidationUtils.safeTrim(getText(dialogBinding.etSpellLevel));
                if (rawLevel.isEmpty()) {
                    dialogBinding.tilSpellLevel.setError(getString(R.string.error_required));
                    dialogBinding.etSpellLevel.requestFocus();
                    return;
                }
                Integer level = ValidationUtils.parseIntOrNull(rawLevel);
                if (level == null) {
                    dialogBinding.tilSpellLevel.setError(rawLevel.matches("-?\\d+")
                            ? getString(R.string.error_range_int, 0, 9)
                            : getString(R.string.error_invalid_number));
                    dialogBinding.etSpellLevel.requestFocus();
                    return;
                }
                if (!ValidationUtils.isInRange(level, 0, 9)) {
                    dialogBinding.tilSpellLevel.setError(getString(R.string.error_range_int, 0, 9));
                    dialogBinding.etSpellLevel.requestFocus();
                    return;
                }

                SpellEntity spell = new SpellEntity();
                if (existing != null) {
                    spell.id = existing.id;
                }
                spell.characterId = characterId;
                spell.name = name;
                spell.level = level;
                spell.school = ValidationUtils.safeTrim(getText(dialogBinding.etSpellSchool));
                spell.castingTime = ValidationUtils.safeTrim(getText(dialogBinding.etSpellCastingTime));
                spell.range = ValidationUtils.safeTrim(getText(dialogBinding.etSpellRange));
                spell.duration = ValidationUtils.safeTrim(getText(dialogBinding.etSpellDuration));
                spell.components = ValidationUtils.safeTrim(getText(dialogBinding.etSpellComponents));
                spell.description = ValidationUtils.safeTrim(getText(dialogBinding.etSpellDescription));
                spell.prepared = dialogBinding.cbFormSpellPrepared.isChecked();

                if (existing != null) {
                    viewModel.updateSpell(spell);
                } else {
                    viewModel.insertSpell(spell);
                }
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void showConfigureSlotsDialog(@NonNull CharacterEntity c) {
        int[] currentMax = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(12), dp(24), dp(4));

        TextInputLayout[] layouts = new TextInputLayout[DndMath.SPELL_SLOT_LEVELS];
        TextInputEditText[] inputs = new TextInputEditText[DndMath.SPELL_SLOT_LEVELS];
        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            TextInputLayout til = new TextInputLayout(requireContext());
            til.setHint(getString(R.string.format_level_max_slots_hint, i + 1));
            TextInputEditText et = new TextInputEditText(til.getContext());
            et.setInputType(InputType.TYPE_CLASS_NUMBER);
            et.setMaxLines(1);
            et.setText(String.valueOf(currentMax[i]));
            til.addView(et);
            layouts[i] = til;
            inputs[i] = et;
            container.addView(til);
        }

        NestedScrollView scroll = new NestedScrollView(requireContext());
        scroll.addView(container);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.spell_slots_configure_title)
                .setView(scroll)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                int[] updated = new int[DndMath.SPELL_SLOT_LEVELS];
                boolean valid = true;
                TextInputEditText firstInvalid = null;

                for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
                    layouts[i].setError(null);
                    String raw = ValidationUtils.safeTrim(getText(inputs[i]));
                    if (raw.isEmpty()) {
                        layouts[i].setError(getString(R.string.error_required));
                        valid = false;
                        if (firstInvalid == null) firstInvalid = inputs[i];
                        continue;
                    }
                    Integer val = ValidationUtils.parseIntOrNull(raw);
                    if (val == null) {
                        layouts[i].setError(raw.matches("-?\\d+")
                                ? getString(R.string.error_range_int, 0, 9)
                                : getString(R.string.error_invalid_number));
                        valid = false;
                        if (firstInvalid == null) firstInvalid = inputs[i];
                        continue;
                    }
                    if (!ValidationUtils.isInRange(val, 0, 9)) {
                        layouts[i].setError(getString(R.string.error_range_int, 0, 9));
                        valid = false;
                        if (firstInvalid == null) firstInvalid = inputs[i];
                        continue;
                    }
                    updated[i] = val;
                }

                if (!valid) {
                    if (firstInvalid != null) {
                        firstInvalid.requestFocus();
                    }
                    return;
                }
                viewModel.updateSpellSlotsMax(c, updated);
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void confirmDelete(@NonNull SpellEntity spell) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.deleteSpell(spell);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.spellbook_delete_title)
                .setMessage(getString(R.string.spellbook_delete_message, spell.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.deleteSpell(spell))
                .show();
    }

    private void showSrdLookupDialog() {
        DialogSrdSpellLookupBinding dialogBinding =
                DialogSrdSpellLookupBinding.inflate(getLayoutInflater());
        SrdSpellAdapter srdAdapter = new SrdSpellAdapter(dto -> {
            viewModel.importSrdSpell(dto);
            String name = dto.name == null ? "" : dto.name;
            Toast.makeText(requireContext(),
                    getString(R.string.srd_lookup_added, name),
                    Toast.LENGTH_SHORT).show();
        });
        dialogBinding.recyclerSrdSpells.setLayoutManager(
                new LinearLayoutManager(requireContext()));
        dialogBinding.recyclerSrdSpells.setAdapter(srdAdapter);

        final Integer[] levelFilter = {null};
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.srd_lookup_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.srd_lookup_close, null)
                .create();

        Runnable search = () -> {
            String query = dialogBinding.etSrdSearch.getText() == null
                    ? "" : dialogBinding.etSrdSearch.getText().toString();
            viewModel.searchSrdSpells(query, levelFilter[0]);
        };

        dialogBinding.chipGroupSrdLevel.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                levelFilter[0] = null;
            } else {
                int id = checkedIds.get(0);
                if (id == R.id.chip_srd_0) levelFilter[0] = 0;
                else if (id == R.id.chip_srd_1) levelFilter[0] = 1;
                else if (id == R.id.chip_srd_2) levelFilter[0] = 2;
                else if (id == R.id.chip_srd_3) levelFilter[0] = 3;
                else if (id == R.id.chip_srd_4) levelFilter[0] = 4;
                else if (id == R.id.chip_srd_5) levelFilter[0] = 5;
                else if (id == R.id.chip_srd_6) levelFilter[0] = 6;
                else if (id == R.id.chip_srd_7) levelFilter[0] = 7;
                else if (id == R.id.chip_srd_8) levelFilter[0] = 8;
                else if (id == R.id.chip_srd_9) levelFilter[0] = 9;
                else levelFilter[0] = null;
            }
            search.run();
        });
        dialogBinding.btnSrdSearch.setOnClickListener(v -> search.run());
        dialogBinding.etSrdSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search.run();
                return true;
            }
            return false;
        });
        dialogBinding.btnSrdRetry.setOnClickListener(v -> search.run());

        Observer<SpellbookViewModel.SrdUiState> stateObserver = state -> {
            if (state == null || state.loading) {
                dialogBinding.layoutSrdLoading.setVisibility(View.VISIBLE);
                dialogBinding.layoutSrdState.setVisibility(View.GONE);
                dialogBinding.recyclerSrdSpells.setVisibility(View.GONE);
                return;
            }
            dialogBinding.layoutSrdLoading.setVisibility(View.GONE);
            if (state.error != null) {
                dialogBinding.layoutSrdState.setVisibility(View.VISIBLE);
                dialogBinding.recyclerSrdSpells.setVisibility(View.GONE);
                dialogBinding.tvSrdState.setText(state.error);
                dialogBinding.btnSrdRetry.setVisibility(View.VISIBLE);
                return;
            }
            if (state.spells.isEmpty()) {
                dialogBinding.layoutSrdState.setVisibility(View.VISIBLE);
                dialogBinding.recyclerSrdSpells.setVisibility(View.GONE);
                dialogBinding.tvSrdState.setText(R.string.srd_lookup_empty);
                dialogBinding.btnSrdRetry.setVisibility(View.GONE);
            } else {
                dialogBinding.layoutSrdState.setVisibility(View.GONE);
                dialogBinding.recyclerSrdSpells.setVisibility(View.VISIBLE);
                srdAdapter.submitList(state.spells);
            }
        };

        viewModel.getSrdUiState().observe(getViewLifecycleOwner(), stateObserver);

        dialog.setOnDismissListener(d ->
                viewModel.getSrdUiState().removeObserver(stateObserver)
        );

        dialog.show();
        search.run();
    }

    @NonNull
    private String getText(@NonNull EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
