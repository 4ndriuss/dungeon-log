package com.example.dungeonlog.ui.combat;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.combat.ClassFeatureCounter;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.combat.EncounterPreset;
import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.combat.InitiativeTrackerState;
import com.example.dungeonlog.data.combat.ShortRestResult;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.databinding.DialogAddCombatantBinding;
import com.example.dungeonlog.databinding.DialogClassFeatureBinding;
import com.example.dungeonlog.databinding.DialogConcentrationSetBinding;
import com.example.dungeonlog.databinding.DialogEncounterPresetsBinding;
import com.example.dungeonlog.databinding.DialogHpAmountBinding;
import com.example.dungeonlog.databinding.DialogShortRestBinding;
import com.example.dungeonlog.databinding.FragmentCombatTrackerBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.CombatViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class CombatTrackerFragment extends Fragment {

    private static final int MAX_HP_AMOUNT = 9999;
    private static final int MIN_INITIATIVE_SCORE = -20;
    private static final int MAX_INITIATIVE_SCORE = 60;
    private static final int MIN_INITIATIVE_BONUS = -10;
    private static final int MAX_INITIATIVE_BONUS = 20;
    private static final int MIN_COMBATANT_MAX_HP = 1;
    private static final int MAX_COMBATANT_MAX_HP = 999;
    private static final int MIN_COMBATANT_AC = 1;
    private static final int MAX_COMBATANT_AC = 50;

    private FragmentCombatTrackerBinding binding;
    private CombatViewModel viewModel;
    private PreferencesManager preferencesManager;
    private InitiativeAdapter initiativeAdapter;
    private int characterId = -1;
    private CharacterEntity currentCharacter;
    private DeathSaveState currentDeathSaves = DeathSaveState.empty();
    private ConcentrationState currentConcentration = ConcentrationState.empty();
    private List<SpellEntity> characterSpells = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCombatTrackerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CombatViewModel.class);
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

        viewModel.initInitiative(characterId);
        setupInitiativeTracker();
        setupDeathSaves();
        setupConcentration();
        setupClassFeatures();

        viewModel.getCharacterById(characterId).observe(getViewLifecycleOwner(), character -> {
            if (character == null) {
                return;
            }
            currentCharacter = character;
            viewModel.ensureClassFeaturesLoaded(character);
            bindCombatState(character);
        });

        viewModel.getClassFeatures().observe(getViewLifecycleOwner(), this::bindClassFeatures);

        viewModel.getDeathSaveState().observe(getViewLifecycleOwner(), state -> {
            currentDeathSaves = state != null ? state : DeathSaveState.empty();
            bindDeathSaves();
        });

        viewModel.getConcentrationState().observe(getViewLifecycleOwner(), state -> {
            currentConcentration = state != null ? state : ConcentrationState.empty();
            bindConcentration();
        });

        viewModel.getCharacterSpells(characterId).observe(getViewLifecycleOwner(), spells -> {
            characterSpells = spells != null ? spells : Collections.emptyList();
        });

        viewModel.getInitiativeState().observe(getViewLifecycleOwner(), state -> {
            if (state != null) {
                bindInitiativeState(state);
            }
        });

        binding.btnHpMinus5.setOnClickListener(v -> {
            if (currentCharacter != null) {
                handleDamageOutcome(viewModel.applyDamage(currentCharacter, 5));
            }
        });
        binding.btnHpMinus1.setOnClickListener(v -> {
            if (currentCharacter != null) {
                handleDamageOutcome(viewModel.applyDamage(currentCharacter, 1));
            }
        });
        binding.btnHpPlus1.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.applyHealing(currentCharacter, 1);
        });
        binding.btnHpPlus5.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.applyHealing(currentCharacter, 5);
        });

        binding.btnCustomDamage.setOnClickListener(v -> {
            if (currentCharacter == null) return;
            showAmountDialog(
                    R.string.combat_dialog_damage_title,
                    R.string.combat_dialog_damage_hint,
                    1,
                    amount -> {
                        if (currentCharacter != null) {
                            handleDamageOutcome(viewModel.applyDamage(currentCharacter, amount));
                        }
                    }
            );
        });
        binding.btnCustomHeal.setOnClickListener(v -> {
            if (currentCharacter == null) return;
            showAmountDialog(
                    R.string.combat_dialog_heal_title,
                    R.string.combat_dialog_heal_hint,
                    1,
                    amount -> {
                        if (currentCharacter != null) viewModel.applyHealing(currentCharacter, amount);
                    }
            );
        });
        binding.btnSetTempHp.setOnClickListener(v -> {
            if (currentCharacter == null) return;
            showAmountDialog(
                    R.string.combat_dialog_temp_hp_title,
                    R.string.combat_dialog_temp_hp_hint,
                    0,
                    amount -> {
                        if (currentCharacter != null) viewModel.setTempHp(currentCharacter, amount);
                    }
            );
        });

        binding.btnSpendHitDie.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.adjustHitDiceUsed(currentCharacter, 1);
        });
        binding.btnRecoverHitDie.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.adjustHitDiceUsed(currentCharacter, -1);
        });

        binding.btnShortRest.setOnClickListener(v -> {
            if (currentCharacter != null) {
                showShortRestDialog(currentCharacter);
            }
        });

        binding.btnLongRest.setOnClickListener(v -> {
            if (currentCharacter == null) return;
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.combat_long_rest_title)
                    .setMessage(R.string.combat_long_rest_message)
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.combat_long_rest_confirm, (dialog, which) -> {
                        if (currentCharacter != null) {
                            int recharged = viewModel.takeLongRest(currentCharacter);
                            if (binding != null) {
                                String msg = getString(R.string.combat_long_rest_completed);
                                if (recharged > 0) {
                                    msg = msg + getString(R.string.combat_rest_recharged_suffix, recharged);
                                }
                                Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_SHORT).show();
                            }
                        }
                    })
                    .show();
        });

        binding.btnConfigureSlots.setOnClickListener(v -> {
            if (currentCharacter != null) {
                showConfigureSlotsDialog(currentCharacter);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshConcentration();
        }
    }

    private void setupConcentration() {
        binding.btnConcentrationSet.setOnClickListener(v -> showSetConcentrationDialog());
        binding.btnConcentrationRollSave.setOnClickListener(v -> {
            if (currentCharacter == null || !currentConcentration.isActive()) {
                return;
            }
            CombatViewModel.ConcentrationCheckResult result =
                    viewModel.rollConcentrationSave(currentCharacter, 10);
            showConcentrationCheckResult(result);
        });
        binding.btnConcentrationDrop.setOnClickListener(v -> {
            String spellName = currentConcentration.activeSpellName;
            viewModel.clearConcentration();
            if (binding != null && !spellName.isEmpty()) {
                Snackbar.make(
                        binding.getRoot(),
                        getString(R.string.combat_concentration_dropped, spellName),
                        Snackbar.LENGTH_SHORT
                ).show();
            }
        });
    }

    private void bindConcentration() {
        if (binding == null) {
            return;
        }
        boolean active = currentConcentration.isActive();
        binding.cardConcentration.setStrokeColor(ContextCompat.getColor(
                requireContext(),
                active ? R.color.spell_violet : R.color.stroke_subtle
        ));
        binding.tvConcentrationStatus.setVisibility(active ? View.VISIBLE : View.GONE);
        if (active) {
            binding.tvConcentrationSpell.setText(currentConcentration.activeSpellName);
            binding.tvConcentrationSpell.setTextColor(ContextCompat.getColor(requireContext(), R.color.spell_violet));
            binding.tvConcentrationSpell.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        } else {
            binding.tvConcentrationSpell.setText(R.string.combat_concentration_empty);
            binding.tvConcentrationSpell.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            binding.tvConcentrationSpell.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        }
        binding.btnConcentrationSet.setText(
                active ? R.string.combat_concentration_action_change : R.string.combat_concentration_action_set
        );
        binding.btnConcentrationRollSave.setVisibility(active ? View.VISIBLE : View.GONE);
        binding.btnConcentrationDrop.setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private void showSetConcentrationDialog() {
        DialogConcentrationSetBinding dialogBinding = DialogConcentrationSetBinding.inflate(getLayoutInflater());

        if (currentConcentration.isActive()) {
            dialogBinding.etConcSpellName.setText(currentConcentration.activeSpellName);
            dialogBinding.etConcSpellName.setSelection(currentConcentration.activeSpellName.length());
        }

        Set<String> seenNames = new LinkedHashSet<>();
        for (SpellEntity spell : characterSpells) {
            if (spell == null || !ConcentrationState.requiresConcentration(spell.duration)) {
                continue;
            }
            String trimmedName = ValidationUtils.safeTrim(spell.name);
            if (!trimmedName.isEmpty()) {
                seenNames.add(trimmedName);
            }
        }

        if (!seenNames.isEmpty()) {
            dialogBinding.tvConcSpellsLabel.setVisibility(View.VISIBLE);
            dialogBinding.chipGroupConcSpells.setVisibility(View.VISIBLE);
            for (String spellName : seenNames) {
                Chip chip = new Chip(requireContext());
                chip.setText(spellName);
                boolean isCurrent = currentConcentration.isActive()
                        && currentConcentration.activeSpellName.equalsIgnoreCase(spellName);
                chip.setChipBackgroundColorResource(
                        isCurrent ? R.color.spell_violet_container : R.color.surface_card
                );
                chip.setChipStrokeColorResource(
                        isCurrent ? R.color.spell_violet : R.color.stroke_subtle
                );
                chip.setChipStrokeWidth(2f);
                chip.setTextColor(ContextCompat.getColor(
                        requireContext(),
                        isCurrent ? R.color.spell_violet : R.color.text_primary
                ));
                chip.setOnClickListener(v -> {
                    dialogBinding.etConcSpellName.setText(spellName);
                    dialogBinding.etConcSpellName.setSelection(spellName.length());
                    dialogBinding.tilConcSpellName.setError(null);
                });
                dialogBinding.chipGroupConcSpells.addView(chip);
            }
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(currentConcentration.isActive()
                        ? R.string.combat_concentration_dialog_change_title
                        : R.string.combat_concentration_dialog_set_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button confirmBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            confirmBtn.setOnClickListener(v -> {
                dialogBinding.tilConcSpellName.setError(null);
                String name = ValidationUtils.safeTrim(getText(dialogBinding.etConcSpellName));
                if (name.isEmpty()) {
                    dialogBinding.tilConcSpellName.setError(getString(R.string.error_required));
                    dialogBinding.etConcSpellName.requestFocus();
                    return;
                }
                viewModel.startConcentration(name);
                if (binding != null) {
                    Snackbar.make(
                            binding.getRoot(),
                            getString(R.string.combat_concentration_started, name),
                            Snackbar.LENGTH_SHORT
                    ).show();
                }
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void handleDamageOutcome(@NonNull CombatViewModel.DamageOutcome outcome) {
        if (outcome.concentrationBrokenByZeroHp) {
            if (binding != null) {
                Snackbar.make(
                        binding.getRoot(),
                        getString(R.string.combat_concentration_broken_zero_hp, outcome.concentratingSpellName),
                        Snackbar.LENGTH_LONG
                ).show();
            }
            return;
        }
        if (outcome.needsConcentrationCheck) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.combat_concentration_check_title)
                    .setMessage(getString(
                            R.string.combat_concentration_check_message,
                            outcome.concentratingSpellName,
                            outcome.damageApplied,
                            outcome.concentrationCheckDc
                    ))
                    .setPositiveButton(R.string.combat_concentration_check_roll, (dialog, which) -> {
                        if (currentCharacter == null) {
                            return;
                        }
                        CombatViewModel.ConcentrationCheckResult result =
                                viewModel.rollConcentrationSave(currentCharacter, outcome.concentrationCheckDc);
                        showConcentrationCheckResult(result);
                    })
                    .setNeutralButton(R.string.combat_concentration_check_keep, null)
                    .setNegativeButton(R.string.combat_concentration_check_drop, (dialog, which) -> {
                        viewModel.clearConcentration();
                        if (binding != null) {
                            Snackbar.make(
                                    binding.getRoot(),
                                    getString(R.string.combat_concentration_dropped, outcome.concentratingSpellName),
                                    Snackbar.LENGTH_SHORT
                            ).show();
                        }
                    })
                    .show();
        }
    }

    private void showConcentrationCheckResult(@NonNull CombatViewModel.ConcentrationCheckResult result) {
        if (binding == null) {
            return;
        }
        int resId = result.succeeded
                ? R.string.combat_concentration_save_maintained
                : R.string.combat_concentration_save_lost;
        Snackbar.make(
                binding.getRoot(),
                getString(resId, result.roll.total, result.roll.breakdown, result.dc),
                Snackbar.LENGTH_LONG
        ).show();
    }

    private void setupInitiativeTracker() {
        initiativeAdapter = new InitiativeAdapter(new InitiativeAdapter.CombatantActionListener() {
            @Override
            public void onAdjustHp(@NonNull InitiativeCombatant combatant, int delta) {
                viewModel.adjustCombatantHp(combatant.id, delta);
            }

            @Override
            public void onRemoveCombatant(@NonNull InitiativeCombatant combatant) {
                confirmRemoveCombatant(combatant);
            }
        });

        binding.sectionInitiative.rvInitiative.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.sectionInitiative.rvInitiative.setAdapter(initiativeAdapter);

        binding.sectionInitiative.btnInitiativePresets.setOnClickListener(v -> showEncounterPresetsDialog());
        binding.sectionInitiative.btnInitiativeAdd.setOnClickListener(v -> showAddCombatantDialog());
        binding.sectionInitiative.btnInitiativeClear.setOnClickListener(v -> confirmClearInitiative());
        binding.sectionInitiative.btnInitiativeRollHero.setOnClickListener(v -> {
            if (currentCharacter == null) {
                return;
            }
            String fallbackName = getString(R.string.combat_initiative_hero_fallback);
            DndMath.DiceResult roll = viewModel.rollHeroInitiative(currentCharacter, fallbackName);
            String heroName = ValidationUtils.isNotBlank(currentCharacter.name)
                    ? currentCharacter.name.trim()
                    : fallbackName;
            Snackbar.make(
                    binding.getRoot(),
                    getString(R.string.combat_initiative_hero_rolled, heroName, roll.total, roll.breakdown),
                    Snackbar.LENGTH_SHORT
            ).show();
        });
        binding.sectionInitiative.btnInitiativePrev.setOnClickListener(v -> viewModel.previousInitiativeTurn());
        binding.sectionInitiative.btnInitiativeNext.setOnClickListener(v -> viewModel.nextInitiativeTurn());
    }

    private void bindInitiativeState(@NonNull InitiativeTrackerState state) {
        binding.sectionInitiative.tvInitiativeRound.setText(getString(R.string.combat_initiative_round_pill, state.round));
        boolean empty = state.isEmpty();
        binding.sectionInitiative.tvInitiativeEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.sectionInitiative.rvInitiative.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.sectionInitiative.btnInitiativeClear.setEnabled(!empty);
        binding.sectionInitiative.btnInitiativeNext.setEnabled(!empty);
        binding.sectionInitiative.btnInitiativePrev.setEnabled(!empty && (state.round > 1 || state.activeIndex > 0));
        initiativeAdapter.submitState(state);
    }

    private void setupClassFeatures() {
        binding.sectionClassFeatures.btnAddClassFeature.setOnClickListener(v -> showAddClassFeatureDialog());
    }

    private void bindClassFeatures(@Nullable List<ClassFeatureCounter> features) {
        if (binding == null) {
            return;
        }
        LinearLayout container = binding.sectionClassFeatures.containerClassFeatures;
        container.removeAllViews();

        if (features == null || features.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.combat_feature_empty);
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            empty.setTextSize(13f);
            empty.setPadding(dp(8), dp(8), dp(8), dp(8));
            container.addView(empty);
            return;
        }

        int touchMin = dp(48);
        for (int i = 0; i < features.size(); i++) {
            final ClassFeatureCounter feature = features.get(i);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(6), dp(4), dp(6));

            LinearLayout infoCol = new LinearLayout(requireContext());
            infoCol.setOrientation(LinearLayout.VERTICAL);
            infoCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvName = new TextView(requireContext());
            tvName.setText(feature.name);
            tvName.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            tvName.setTextSize(15f);
            tvName.setTypeface(tvName.getTypeface(), Typeface.BOLD);

            TextView tvReset = new TextView(requireContext());
            int resetLabelRes;
            int resetColorRes;
            switch (feature.resetType) {
                case SHORT_REST:
                    resetLabelRes = R.string.combat_feature_reset_short;
                    resetColorRes = R.color.accent_gold;
                    break;
                case LONG_REST:
                    resetLabelRes = R.string.combat_feature_reset_long;
                    resetColorRes = R.color.spell_violet;
                    break;
                case MANUAL:
                default:
                    resetLabelRes = R.string.combat_feature_reset_manual;
                    resetColorRes = R.color.text_secondary;
                    break;
            }
            tvReset.setText(resetLabelRes);
            tvReset.setTextColor(ContextCompat.getColor(requireContext(), resetColorRes));
            tvReset.setTextSize(11f);
            tvReset.setTypeface(tvReset.getTypeface(), Typeface.BOLD);

            infoCol.addView(tvName);
            infoCol.addView(tvReset);

            TextView tvCount = new TextView(requireContext());
            tvCount.setText(getString(R.string.format_fraction_spaced, feature.remainingUses, feature.maxUses));
            tvCount.setFontFeatureSettings("tnum");
            tvCount.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    feature.remainingUses > 0 ? R.color.accent_gold : R.color.text_secondary
            ));
            tvCount.setTextSize(15f);
            tvCount.setTypeface(tvCount.getTypeface(), Typeface.BOLD);
            tvCount.setPadding(dp(6), 0, dp(8), 0);

            MaterialButton btnUse = new MaterialButton(
                    requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            );
            btnUse.setText(R.string.symbol_minus);
            btnUse.setContentDescription(getString(R.string.combat_feature_cd_use, feature.name));
            btnUse.setInsetTop(0);
            btnUse.setInsetBottom(0);
            btnUse.setPadding(0, 0, 0, 0);
            btnUse.setLayoutParams(new LinearLayout.LayoutParams(touchMin, touchMin));
            btnUse.setEnabled(feature.remainingUses > 0);
            btnUse.setOnClickListener(v -> viewModel.useClassFeature(feature.id));

            MaterialButton btnRecover = new MaterialButton(
                    requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            );
            btnRecover.setText(R.string.symbol_plus);
            btnRecover.setContentDescription(getString(R.string.combat_feature_cd_recover, feature.name));
            btnRecover.setInsetTop(0);
            btnRecover.setInsetBottom(0);
            btnRecover.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams recoverLp = new LinearLayout.LayoutParams(touchMin, touchMin);
            recoverLp.setMarginStart(dp(4));
            btnRecover.setLayoutParams(recoverLp);
            btnRecover.setEnabled(feature.remainingUses < feature.maxUses);
            btnRecover.setOnClickListener(v -> viewModel.recoverClassFeature(feature.id));

            ImageButton btnDelete = new ImageButton(requireContext());
            btnDelete.setImageResource(R.drawable.ic_delete);
            btnDelete.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.text_secondary)));
            btnDelete.setBackground(null);
            btnDelete.setContentDescription(getString(R.string.combat_feature_cd_delete, feature.name));
            btnDelete.setLayoutParams(new LinearLayout.LayoutParams(touchMin, touchMin));
            btnDelete.setOnClickListener(v -> confirmDeleteClassFeature(feature));

            row.addView(infoCol);
            row.addView(tvCount);
            row.addView(btnUse);
            row.addView(btnRecover);
            row.addView(btnDelete);
            container.addView(row);

            if (i < features.size() - 1) {
                View divider = new View(requireContext());
                divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.stroke_subtle));
                container.addView(divider);
            }
        }
    }

    private void showAddClassFeatureDialog() {
        DialogClassFeatureBinding dialogBinding = DialogClassFeatureBinding.inflate(getLayoutInflater());

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_feature_dialog_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                dialogBinding.tilFeatureName.setError(null);
                dialogBinding.tilFeatureMax.setError(null);

                String name = ValidationUtils.safeTrim(getText(dialogBinding.etFeatureName));
                if (name.isEmpty()) {
                    dialogBinding.tilFeatureName.setError(getString(R.string.error_required));
                    dialogBinding.etFeatureName.requestFocus();
                    return;
                }

                Integer maxUses = validateRequiredBoundedInt(
                        dialogBinding.tilFeatureMax,
                        dialogBinding.etFeatureMax,
                        ClassFeatureCounter.MIN_MAX_USES,
                        ClassFeatureCounter.MAX_MAX_USES
                );
                if (maxUses == null) {
                    dialogBinding.etFeatureMax.requestFocus();
                    return;
                }

                int checkedId = dialogBinding.chipGroupFeatureReset.getCheckedChipId();
                ClassFeatureCounter.ResetType resetType;
                if (checkedId == R.id.chip_feature_reset_long) {
                    resetType = ClassFeatureCounter.ResetType.LONG_REST;
                } else if (checkedId == R.id.chip_feature_reset_manual) {
                    resetType = ClassFeatureCounter.ResetType.MANUAL;
                } else {
                    resetType = ClassFeatureCounter.ResetType.SHORT_REST;
                }

                viewModel.addClassFeature(name, maxUses, resetType);
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void confirmDeleteClassFeature(@NonNull ClassFeatureCounter feature) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.deleteClassFeature(feature.id);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_feature_delete_title)
                .setMessage(getString(R.string.combat_feature_delete_message, feature.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (d, which) -> viewModel.deleteClassFeature(feature.id))
                .show();
    }

    private void showEncounterPresetsDialog() {
        DialogEncounterPresetsBinding dialogBinding = DialogEncounterPresetsBinding.inflate(getLayoutInflater());

        int saveableCount = viewModel.countSaveableEncounterMembers();
        boolean canSave = saveableCount > 0;
        dialogBinding.btnSaveEncounterPreset.setEnabled(canSave);
        dialogBinding.etEncounterPresetName.setEnabled(canSave);
        dialogBinding.tvSavePresetHint.setText(canSave
                ? getString(R.string.combat_presets_save_ready, saveableCount)
                : getString(R.string.combat_presets_save_empty));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_presets_dialog_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .create();

        dialogBinding.btnSaveEncounterPreset.setOnClickListener(v -> {
            dialogBinding.tilEncounterPresetName.setError(null);
            String name = ValidationUtils.safeTrim(getText(dialogBinding.etEncounterPresetName));
            if (name.isEmpty()) {
                dialogBinding.tilEncounterPresetName.setError(getString(R.string.error_required));
                dialogBinding.etEncounterPresetName.requestFocus();
                return;
            }
            if (viewModel.saveCurrentEncounterAsPreset(name)) {
                dialogBinding.etEncounterPresetName.setText("");
                if (binding != null) {
                    Snackbar.make(
                            binding.getRoot(),
                            getString(R.string.combat_presets_saved_snackbar, name),
                            Snackbar.LENGTH_SHORT
                    ).show();
                }
            }
        });

        Observer<List<EncounterPreset>> presetsObserver = presets -> {
            LinearLayout list = dialogBinding.containerEncounterPresets;
            list.removeAllViews();
            boolean empty = presets == null || presets.isEmpty();
            dialogBinding.tvEncounterPresetsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (empty) {
                return;
            }

            int touchMin = dp(48);
            for (int i = 0; i < presets.size(); i++) {
                final EncounterPreset preset = presets.get(i);

                LinearLayout row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(8), 0, dp(8));

                LinearLayout textCol = new LinearLayout(requireContext());
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvTitle = new TextView(requireContext());
                tvTitle.setText(preset.name);
                tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
                tvTitle.setTextSize(15f);
                tvTitle.setTypeface(tvTitle.getTypeface(), Typeface.BOLD);

                TextView tvSummary = new TextView(requireContext());
                tvSummary.setText(preset.formatMemberSummary());
                tvSummary.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
                tvSummary.setTextSize(12f);

                textCol.addView(tvTitle);
                textCol.addView(tvSummary);

                MaterialButton btnLoad = new MaterialButton(
                        requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle
                );
                btnLoad.setText(R.string.combat_presets_action_load);
                btnLoad.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_gold));
                btnLoad.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.accent_gold)));
                btnLoad.setMinHeight(touchMin);
                btnLoad.setMinimumHeight(touchMin);
                btnLoad.setPadding(dp(10), 0, dp(10), 0);
                btnLoad.setOnClickListener(v -> {
                    int spawned = viewModel.loadEncounterPreset(preset);
                    dialog.dismiss();
                    if (binding != null && spawned > 0) {
                        Snackbar.make(
                                binding.getRoot(),
                                getString(R.string.combat_presets_loaded_snackbar, preset.name, spawned),
                                Snackbar.LENGTH_SHORT
                        ).show();
                    }
                });

                ImageButton btnDelete = new ImageButton(requireContext());
                btnDelete.setImageResource(R.drawable.ic_delete);
                btnDelete.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.danger_red)));
                btnDelete.setBackground(null);
                btnDelete.setContentDescription(getString(R.string.combat_presets_cd_delete, preset.name));
                btnDelete.setLayoutParams(new LinearLayout.LayoutParams(touchMin, touchMin));
                btnDelete.setOnClickListener(v -> confirmDeleteEncounterPreset(preset));

                row.addView(textCol);
                row.addView(btnLoad);
                row.addView(btnDelete);
                list.addView(row);

                if (i < presets.size() - 1) {
                    View divider = new View(requireContext());
                    divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                    divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.stroke_subtle));
                    list.addView(divider);
                }
            }
        };

        viewModel.getEncounterPresets().observe(getViewLifecycleOwner(), presetsObserver);
        dialog.setOnDismissListener(d -> viewModel.getEncounterPresets().removeObserver(presetsObserver));
        dialog.show();
    }

    private void confirmDeleteEncounterPreset(@NonNull EncounterPreset preset) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.deleteEncounterPreset(preset.id);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_presets_delete_title)
                .setMessage(getString(R.string.combat_presets_delete_message, preset.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (d, which) -> viewModel.deleteEncounterPreset(preset.id))
                .show();
    }

    private void confirmClearInitiative() {
        InitiativeTrackerState current = viewModel.getInitiativeState().getValue();
        if (current == null || current.isEmpty()) {
            return;
        }
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.clearInitiative();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_initiative_clear_title)
                .setMessage(R.string.combat_initiative_clear_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.combat_initiative_clear, (dialog, which) -> viewModel.clearInitiative())
                .show();
    }

    private void confirmRemoveCombatant(@NonNull InitiativeCombatant combatant) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.removeCombatant(combatant.id);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_initiative_remove_title)
                .setMessage(getString(R.string.combat_initiative_remove_message, combatant.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.removeCombatant(combatant.id))
                .show();
    }

    private void showAddCombatantDialog() {
        DialogAddCombatantBinding dialogBinding = DialogAddCombatantBinding.inflate(getLayoutInflater());

        dialogBinding.switchCombatantAlly.setOnCheckedChangeListener((buttonView, isChecked) ->
                dialogBinding.switchCombatantAlly.setText(
                        isChecked ? R.string.combat_dialog_faction_ally : R.string.combat_dialog_faction_enemy
                )
        );

        dialogBinding.btnDialogRollD20.setOnClickListener(v -> {
            dialogBinding.tilCombatantBonus.setError(null);
            dialogBinding.tilCombatantInitiative.setError(null);

            Integer bonus = validateOptionalBoundedInt(
                    dialogBinding.tilCombatantBonus,
                    dialogBinding.etCombatantBonus,
                    MIN_INITIATIVE_BONUS,
                    MAX_INITIATIVE_BONUS,
                    0
            );
            if (bonus == null) {
                dialogBinding.etCombatantBonus.requestFocus();
                return;
            }

            DndMath.DiceResult roll = viewModel.rollD20WithBonus(bonus);
            dialogBinding.etCombatantInitiative.setText(String.valueOf(roll.total));
            dialogBinding.tilCombatantInitiative.setHelperText(
                    getString(R.string.combat_dialog_rolled_helper, roll.total, roll.breakdown)
            );
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_dialog_add_combatant_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.combat_initiative_add, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button addBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            addBtn.setOnClickListener(v -> {
                dialogBinding.tilCombatantName.setError(null);
                dialogBinding.tilCombatantInitiative.setError(null);
                dialogBinding.tilCombatantBonus.setError(null);
                dialogBinding.tilCombatantMaxHp.setError(null);
                dialogBinding.tilCombatantAc.setError(null);

                EditText firstInvalid = null;

                String name = ValidationUtils.safeTrim(getText(dialogBinding.etCombatantName));
                if (name.isEmpty()) {
                    dialogBinding.tilCombatantName.setError(getString(R.string.error_required));
                    firstInvalid = dialogBinding.etCombatantName;
                }

                Integer initiative = validateRequiredBoundedInt(
                        dialogBinding.tilCombatantInitiative,
                        dialogBinding.etCombatantInitiative,
                        MIN_INITIATIVE_SCORE,
                        MAX_INITIATIVE_SCORE
                );
                if (initiative == null && firstInvalid == null) {
                    firstInvalid = dialogBinding.etCombatantInitiative;
                }

                Integer bonus = validateOptionalBoundedInt(
                        dialogBinding.tilCombatantBonus,
                        dialogBinding.etCombatantBonus,
                        MIN_INITIATIVE_BONUS,
                        MAX_INITIATIVE_BONUS,
                        0
                );
                if (bonus == null && firstInvalid == null) {
                    firstInvalid = dialogBinding.etCombatantBonus;
                }

                Integer maxHp = validateRequiredBoundedInt(
                        dialogBinding.tilCombatantMaxHp,
                        dialogBinding.etCombatantMaxHp,
                        MIN_COMBATANT_MAX_HP,
                        MAX_COMBATANT_MAX_HP
                );
                if (maxHp == null && firstInvalid == null) {
                    firstInvalid = dialogBinding.etCombatantMaxHp;
                }

                Integer ac = validateRequiredBoundedInt(
                        dialogBinding.tilCombatantAc,
                        dialogBinding.etCombatantAc,
                        MIN_COMBATANT_AC,
                        MAX_COMBATANT_AC
                );
                if (ac == null && firstInvalid == null) {
                    firstInvalid = dialogBinding.etCombatantAc;
                }

                if (firstInvalid != null || initiative == null || bonus == null || maxHp == null || ac == null) {
                    if (firstInvalid != null) {
                        firstInvalid.requestFocus();
                    }
                    return;
                }

                boolean isAlly = dialogBinding.switchCombatantAlly.isChecked();
                InitiativeCombatant combatant = InitiativeCombatant.createNpc(
                        name,
                        initiative,
                        bonus,
                        maxHp,
                        ac,
                        isAlly
                );
                viewModel.addCombatant(combatant);
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    @Nullable
    private Integer validateRequiredBoundedInt(
            @NonNull TextInputLayout til,
            @NonNull EditText editText,
            int min,
            int max
    ) {
        String raw = ValidationUtils.safeTrim(getText(editText));
        if (raw.isEmpty()) {
            til.setError(getString(R.string.error_required));
            return null;
        }
        Integer value = ValidationUtils.parseIntOrNull(raw);
        if (value == null) {
            til.setError(raw.matches("-?\\d+")
                    ? getString(R.string.error_range_int_verbose, min, max)
                    : getString(R.string.error_invalid_number));
            return null;
        }
        if (!ValidationUtils.isInRange(value, min, max)) {
            til.setError(getString(R.string.error_range_int_verbose, min, max));
            return null;
        }
        return value;
    }

    @Nullable
    private Integer validateOptionalBoundedInt(
            @NonNull TextInputLayout til,
            @NonNull EditText editText,
            int min,
            int max,
            int defaultValue
    ) {
        String raw = ValidationUtils.safeTrim(getText(editText));
        if (raw.isEmpty()) {
            return defaultValue;
        }
        Integer value = ValidationUtils.parseIntOrNull(raw);
        if (value == null) {
            til.setError(raw.matches("-?\\d+")
                    ? getString(R.string.error_range_int_verbose, min, max)
                    : getString(R.string.error_invalid_number));
            return null;
        }
        if (!ValidationUtils.isInRange(value, min, max)) {
            til.setError(getString(R.string.error_range_int_verbose, min, max));
            return null;
        }
        return value;
    }

    @NonNull
    private static String getText(@NonNull EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    private void bindCombatState(@NonNull CharacterEntity c) {
        binding.tvCombatName.setText(c.name);
        binding.tvCombatAc.setText(getString(R.string.format_ac_value, c.armorClass));
        binding.tvCombatInit.setText(getString(R.string.combat_init_value, DndMath.formatModifier(c.initiative)));

        int maxHp = Math.max(1, c.maxHp);
        int curHp = Math.max(0, c.currentHp);
        binding.tvCombatHpBig.setText(getString(R.string.format_fraction_spaced, curHp, maxHp));
        binding.progressCombatHp.setMax(maxHp);
        binding.progressCombatHp.setProgress(Math.min(curHp, maxHp));

        int indicatorColor = curHp <= maxHp / 4 ? R.color.hp_crimson
                : (curHp <= maxHp / 2 ? R.color.accent_gold : R.color.heal_emerald);
        binding.progressCombatHp.setIndicatorColor(ContextCompat.getColor(requireContext(), indicatorColor));

        binding.tvCombatTempPill.setText(getString(R.string.combat_temp_hp_pill, Math.max(0, c.tempHp)));

        int totalDice = Math.max(1, c.hitDiceTotal);
        int remainingDice = Math.max(0, totalDice - c.hitDiceUsed);
        binding.tvHitDiceCount.setText(getString(R.string.format_fraction_spaced, remainingDice, totalDice));
        binding.btnSpendHitDie.setEnabled(remainingDice > 0);
        binding.btnRecoverHitDie.setEnabled(c.hitDiceUsed > 0);

        bindDeathSaves();
        bindSpellSlots(c);
        bindConditions(c);
    }

    private void setupDeathSaves() {
        binding.btnDeathSuccess1.setOnClickListener(v -> viewModel.toggleDeathSaveSuccess(1));
        binding.btnDeathSuccess2.setOnClickListener(v -> viewModel.toggleDeathSaveSuccess(2));
        binding.btnDeathSuccess3.setOnClickListener(v -> viewModel.toggleDeathSaveSuccess(3));
        binding.btnDeathFailure1.setOnClickListener(v -> viewModel.toggleDeathSaveFailure(1));
        binding.btnDeathFailure2.setOnClickListener(v -> viewModel.toggleDeathSaveFailure(2));
        binding.btnDeathFailure3.setOnClickListener(v -> viewModel.toggleDeathSaveFailure(3));
        binding.btnDeathSaveReset.setOnClickListener(v -> viewModel.resetDeathSaves());
        binding.btnRollDeathSave.setOnClickListener(v -> {
            if (currentCharacter == null) {
                return;
            }
            DeathSaveState.RollResult result = viewModel.rollDeathSave(currentCharacter);
            String message;
            switch (result.outcome) {
                case NATURAL_20_REGAIN_HP:
                    message = getString(R.string.combat_death_save_nat20);
                    break;
                case NATURAL_1_DOUBLE_FAILURE:
                    message = getString(R.string.combat_death_save_nat1, result.nextState.failures);
                    break;
                case STABILIZED:
                    message = getString(R.string.combat_death_save_stabilized, result.d20Roll);
                    break;
                case SUCCESS:
                    message = getString(R.string.combat_death_save_success, result.d20Roll, result.nextState.successes);
                    break;
                case DEAD:
                    message = getString(R.string.combat_death_save_dead, result.d20Roll);
                    break;
                case FAILURE:
                default:
                    message = getString(R.string.combat_death_save_failure, result.d20Roll, result.nextState.failures);
                    break;
            }
            if (binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
            }
        });
    }

    private void bindDeathSaves() {
        if (binding == null) {
            return;
        }
        boolean showCard = (currentCharacter != null && currentCharacter.currentHp <= 0)
                || currentDeathSaves.hasAnyMarks();
        binding.cardDeathSaves.setVisibility(showCard ? View.VISIBLE : View.GONE);
        if (!showCard) {
            return;
        }

        styleDeathSavePip(binding.btnDeathSuccess1, currentDeathSaves.successes >= 1,
                R.color.heal_emerald_container, R.color.heal_emerald);
        styleDeathSavePip(binding.btnDeathSuccess2, currentDeathSaves.successes >= 2,
                R.color.heal_emerald_container, R.color.heal_emerald);
        styleDeathSavePip(binding.btnDeathSuccess3, currentDeathSaves.successes >= 3,
                R.color.heal_emerald_container, R.color.heal_emerald);

        styleDeathSavePip(binding.btnDeathFailure1, currentDeathSaves.failures >= 1,
                R.color.hp_crimson_container, R.color.hp_crimson);
        styleDeathSavePip(binding.btnDeathFailure2, currentDeathSaves.failures >= 2,
                R.color.hp_crimson_container, R.color.hp_crimson);
        styleDeathSavePip(binding.btnDeathFailure3, currentDeathSaves.failures >= 3,
                R.color.hp_crimson_container, R.color.hp_crimson);

        if (currentDeathSaves.isDead()) {
            binding.tvDeathSaveStatus.setVisibility(View.VISIBLE);
            binding.tvDeathSaveStatus.setText(R.string.combat_death_saves_status_dead);
            binding.tvDeathSaveStatus.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.hp_crimson_container));
            binding.tvDeathSaveStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.hp_crimson));
            binding.cardDeathSaves.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.hp_crimson));
        } else if (currentDeathSaves.isStabilized()) {
            binding.tvDeathSaveStatus.setVisibility(View.VISIBLE);
            binding.tvDeathSaveStatus.setText(R.string.combat_death_saves_status_stabilized);
            binding.tvDeathSaveStatus.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.heal_emerald_container));
            binding.tvDeathSaveStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.heal_emerald));
            binding.cardDeathSaves.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.heal_emerald));
        } else {
            binding.tvDeathSaveStatus.setVisibility(View.GONE);
            binding.cardDeathSaves.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.hp_crimson));
        }

        binding.btnDeathSaveReset.setEnabled(currentDeathSaves.hasAnyMarks());
        binding.btnRollDeathSave.setEnabled(!currentDeathSaves.isStabilized() && !currentDeathSaves.isDead());
    }

    private void styleDeathSavePip(
            @NonNull MaterialButton button,
            boolean filled,
            @ColorRes int filledBgColorRes,
            @ColorRes int filledAccentColorRes
    ) {
        int bgColor = ContextCompat.getColor(requireContext(), filled ? filledBgColorRes : R.color.surface_card);
        int strokeColor = ContextCompat.getColor(requireContext(), filled ? filledAccentColorRes : R.color.stroke_subtle);
        int textColor = ContextCompat.getColor(requireContext(), filled ? filledAccentColorRes : R.color.text_secondary);
        button.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        button.setStrokeColor(ColorStateList.valueOf(strokeColor));
        button.setTextColor(textColor);
        button.setSelected(filled);
    }

    private void showShortRestDialog(@NonNull CharacterEntity c) {
        DialogShortRestBinding dialogBinding = DialogShortRestBinding.inflate(getLayoutInflater());

        int maxHp = Math.max(1, c.maxHp);
        int curHp = Math.max(0, c.currentHp);
        int totalDice = Math.max(1, c.hitDiceTotal);
        int remaining = Math.max(0, totalDice - c.hitDiceUsed);
        int conMod = DndMath.abilityModifier(c.constitution);

        final int[] selectedSides = {DndMath.hitDieSidesForClass(c.characterClass)};
        final int[] diceToSpend = {remaining > 0 ? 1 : 0};

        dialogBinding.tvShortRestSummary.setText(getString(
                R.string.combat_short_rest_summary,
                curHp,
                maxHp,
                remaining,
                totalDice,
                DndMath.formatModifier(conMod)
        ));

        if (selectedSides[0] == 6) {
            dialogBinding.chipHitDieD6.setChecked(true);
        } else if (selectedSides[0] == 10) {
            dialogBinding.chipHitDieD10.setChecked(true);
        } else if (selectedSides[0] == 12) {
            dialogBinding.chipHitDieD12.setChecked(true);
        } else {
            dialogBinding.chipHitDieD8.setChecked(true);
        }

        final Button[] positiveButtonHolder = new Button[1];
        Runnable updatePreview = () -> {
            int count = diceToSpend[0];
            dialogBinding.tvShortRestDiceCount.setText(String.valueOf(count));
            dialogBinding.btnShortRestMinus.setEnabled(count > 0);
            dialogBinding.btnShortRestPlus.setEnabled(count < remaining);
            if (count > 0) {
                String expr = DndMath.formatDiceExpression(count, selectedSides[0], conMod * count);
                dialogBinding.tvShortRestFormula.setText(getString(R.string.combat_short_rest_formula_roll, expr));
            } else {
                dialogBinding.tvShortRestFormula.setText(R.string.combat_short_rest_formula_none);
            }
            if (positiveButtonHolder[0] != null) {
                positiveButtonHolder[0].setText(
                        count > 0 ? R.string.combat_short_rest_confirm : R.string.combat_short_rest_confirm_no_dice
                );
            }
        };

        dialogBinding.chipGroupShortRestDie.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_hit_die_d6) {
                selectedSides[0] = 6;
            } else if (checkedId == R.id.chip_hit_die_d10) {
                selectedSides[0] = 10;
            } else if (checkedId == R.id.chip_hit_die_d12) {
                selectedSides[0] = 12;
            } else {
                selectedSides[0] = 8;
            }
            updatePreview.run();
        });

        dialogBinding.btnShortRestMinus.setOnClickListener(v -> {
            if (diceToSpend[0] > 0) {
                diceToSpend[0]--;
                updatePreview.run();
            }
        });
        dialogBinding.btnShortRestPlus.setOnClickListener(v -> {
            if (diceToSpend[0] < remaining) {
                diceToSpend[0]++;
                updatePreview.run();
            }
        });

        updatePreview.run();

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.combat_short_rest_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.combat_short_rest_confirm, (d, which) -> {
                    CharacterEntity target = currentCharacter != null ? currentCharacter : c;
                    CombatViewModel.ShortRestOutcome outcome =
                            viewModel.takeShortRest(target, diceToSpend[0], selectedSides[0]);
                    ShortRestResult res = outcome.restResult;
                    if (binding != null) {
                        String message = res.diceSpent > 0
                                ? getString(
                                        R.string.combat_short_rest_healed,
                                        res.breakdown,
                                        res.totalHealed,
                                        res.newCurrentHp,
                                        Math.max(1, target.maxHp)
                                )
                                : getString(R.string.combat_short_rest_completed_none);
                        if (outcome.rechargedFeaturesCount > 0) {
                            message = message + getString(
                                    R.string.combat_rest_recharged_suffix,
                                    outcome.rechargedFeaturesCount
                            );
                        }
                        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                    }
                })
                .create();

        dialog.setOnShowListener(d -> {
            positiveButtonHolder[0] = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            updatePreview.run();
        });

        dialog.show();
    }

    private void bindSpellSlots(@NonNull CharacterEntity c) {
        binding.containerCombatSpellSlots.removeAllViews();
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);

        boolean hasAnySlots = false;
        int touchMin = dp(48);
        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            if (maxSlots[i] <= 0) continue;
            hasAnySlots = true;
            final int levelIdx = i;
            int spellLevel = i + 1;
            int remaining = Math.max(0, maxSlots[i] - usedSlots[i]);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(6), dp(4), dp(6));

            TextView tvLevel = new TextView(requireContext());
            tvLevel.setText(getString(R.string.format_level_full, spellLevel));
            tvLevel.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            tvLevel.setTextSize(15f);
            tvLevel.setTypeface(tvLevel.getTypeface(), android.graphics.Typeface.BOLD);
            tvLevel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvCount = new TextView(requireContext());
            tvCount.setText(getString(R.string.format_fraction_spaced, remaining, maxSlots[i]));
            tvCount.setFontFeatureSettings("tnum");
            tvCount.setTextColor(ContextCompat.getColor(requireContext(), R.color.spell_violet));
            tvCount.setTextSize(16f);
            tvCount.setTypeface(tvCount.getTypeface(), android.graphics.Typeface.BOLD);
            tvCount.setPadding(0, 0, dp(12), 0);

            MaterialButton btnUse = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnUse.setText(R.string.combat_hp_minus_1);
            btnUse.setContentDescription(getString(R.string.spell_slot_cd_use, spellLevel));
            btnUse.setMinWidth(touchMin);
            btnUse.setMinimumWidth(touchMin);
            btnUse.setMinHeight(touchMin);
            btnUse.setMinimumHeight(touchMin);
            btnUse.setEnabled(remaining > 0);
            btnUse.setOnClickListener(v -> viewModel.adjustSpellSlotUsed(c, levelIdx, 1));

            MaterialButton btnRestore = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnRestore.setText(R.string.combat_hp_plus_1);
            btnRestore.setContentDescription(getString(R.string.spell_slot_cd_restore, spellLevel));
            btnRestore.setMinWidth(touchMin);
            btnRestore.setMinimumWidth(touchMin);
            btnRestore.setMinHeight(touchMin);
            btnRestore.setMinimumHeight(touchMin);
            btnRestore.setEnabled(usedSlots[i] > 0);
            LinearLayout.LayoutParams restoreLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            restoreLp.setMarginStart(dp(6));
            btnRestore.setLayoutParams(restoreLp);
            btnRestore.setOnClickListener(v -> viewModel.adjustSpellSlotUsed(c, levelIdx, -1));

            row.addView(tvLevel);
            row.addView(tvCount);
            row.addView(btnUse);
            row.addView(btnRestore);
            binding.containerCombatSpellSlots.addView(row);
        }

        if (!hasAnySlots) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.combat_no_spell_slots);
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            empty.setPadding(dp(8), dp(8), dp(8), dp(8));
            binding.containerCombatSpellSlots.addView(empty);
        }
    }

    private void bindConditions(@NonNull CharacterEntity c) {
        binding.chipGroupConditions.removeAllViews();
        Set<String> active = DndMath.parseCsvSet(c.conditions);

        for (String condition : DndMath.STANDARD_CONDITIONS) {
            boolean isOn = active.contains(condition);
            Chip chip = new Chip(requireContext());
            chip.setCheckable(true);
            chip.setChecked(isOn);
            chip.setText(condition);
            chip.setChipBackgroundColorResource(isOn ? R.color.hp_crimson_container : R.color.surface_card);
            chip.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    isOn ? R.color.hp_crimson : R.color.text_primary
            ));
            chip.setChipStrokeColorResource(isOn ? R.color.hp_crimson : R.color.stroke_subtle);
            chip.setChipStrokeWidth(2f);
            chip.setOnClickListener(v -> viewModel.toggleCondition(c, condition));
            binding.chipGroupConditions.addView(chip);
        }
    }

    private interface AmountCallback {
        void onAmount(int amount);
    }

    private void showAmountDialog(
            @StringRes int titleRes,
            @StringRes int hintRes,
            int minAmount,
            @NonNull AmountCallback callback
    ) {
        DialogHpAmountBinding dialogBinding = DialogHpAmountBinding.inflate(getLayoutInflater());
        dialogBinding.tilAmount.setHint(getString(hintRes));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(titleRes)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button confirmBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            confirmBtn.setOnClickListener(v -> {
                dialogBinding.tilAmount.setError(null);
                String raw = ValidationUtils.safeTrim(
                        dialogBinding.etAmount.getText() == null ? "" : dialogBinding.etAmount.getText().toString()
                );
                if (raw.isEmpty()) {
                    dialogBinding.tilAmount.setError(getString(R.string.error_required));
                    return;
                }
                Integer value = ValidationUtils.parseIntOrNull(raw);
                if (value == null) {
                    if (raw.matches("-?\\d+")) {
                        dialogBinding.tilAmount.setError(
                                getString(R.string.error_range_int_verbose, minAmount, MAX_HP_AMOUNT)
                        );
                    } else {
                        dialogBinding.tilAmount.setError(getString(R.string.error_invalid_number));
                    }
                    return;
                }
                if (!ValidationUtils.isInRange(value, minAmount, MAX_HP_AMOUNT)) {
                    dialogBinding.tilAmount.setError(
                            getString(R.string.error_range_int_verbose, minAmount, MAX_HP_AMOUNT)
                    );
                    return;
                }
                callback.onAmount(value);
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
                    String raw = ValidationUtils.safeTrim(
                            inputs[i].getText() == null ? "" : inputs[i].getText().toString()
                    );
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

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
