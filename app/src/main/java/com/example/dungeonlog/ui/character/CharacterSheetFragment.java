package com.example.dungeonlog.ui.character;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.character.LevelUpCalculator;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.databinding.DialogAttackFormBinding;
import com.example.dungeonlog.databinding.DialogLevelUpBinding;
import com.example.dungeonlog.databinding.FragmentCharacterSheetBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PortraitManager;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.CharacterViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;
import java.util.Set;

public class CharacterSheetFragment extends Fragment {

    private FragmentCharacterSheetBinding binding;
    private CharacterViewModel viewModel;
    private PreferencesManager preferencesManager;
    private int characterId = -1;
    private CharacterEntity currentCharacter;
    private DndMath.RollMode rollMode = DndMath.RollMode.NORMAL;
    @Nullable
    private Snackbar activeSnackbar;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCharacterSheetBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CharacterViewModel.class);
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
        preferencesManager.setActiveCharacterId(characterId);

        NavController navController = Navigation.findNavController(view);

        viewModel.getCharacterById(characterId).observe(getViewLifecycleOwner(), character -> {
            if (character == null) {
                return;
            }
            currentCharacter = character;
            viewModel.ensureAttacksLoaded(character);
            bindCharacter(character);
        });

        viewModel.getAttacks().observe(getViewLifecycleOwner(), this::bindAttacks);

        binding.btnSheetEdit.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_characterForm));
        binding.btnSheetLevelUp.setOnClickListener(v -> {
            if (currentCharacter != null && LevelUpCalculator.canLevelUp(currentCharacter.level)) {
                showLevelUpDialog(currentCharacter);
            }
        });
        binding.btnSheetCombat.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_combatTracker));
        binding.btnSheetSpellbook.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_spellbook));
        binding.btnSheetInventory.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_inventory));
        binding.sectionAttacks.btnSheetAddAttack.setOnClickListener(v -> showAddAttackDialog());

        setupTapToRollControls();

        binding.sectionFooter.btnSheetDelete.setOnClickListener(v -> {
            if (currentCharacter != null) {
                confirmDelete(currentCharacter, navController);
            }
        });
    }

    private void setupTapToRollControls() {
        if (rollMode == DndMath.RollMode.ADVANTAGE) {
            binding.chipSheetRollAdv.setChecked(true);
        } else if (rollMode == DndMath.RollMode.DISADVANTAGE) {
            binding.chipSheetRollDis.setChecked(true);
        } else {
            binding.chipSheetRollNormal.setChecked(true);
        }

        binding.chipGroupSheetRollMode.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_sheet_roll_adv) {
                rollMode = DndMath.RollMode.ADVANTAGE;
            } else if (checkedId == R.id.chip_sheet_roll_dis) {
                rollMode = DndMath.RollMode.DISADVANTAGE;
            } else {
                rollMode = DndMath.RollMode.NORMAL;
            }
        });

        binding.layoutVitalInit.setOnClickListener(v -> {
            if (currentCharacter != null) {
                performSheetRoll(
                        getString(R.string.character_roll_label_initiative),
                        currentCharacter.initiative
                );
            }
        });

        binding.cardAbilityStr.setOnClickListener(v -> rollAbilityCheck("STR"));
        binding.cardAbilityDex.setOnClickListener(v -> rollAbilityCheck("DEX"));
        binding.cardAbilityCon.setOnClickListener(v -> rollAbilityCheck("CON"));
        binding.cardAbilityInt.setOnClickListener(v -> rollAbilityCheck("INT"));
        binding.cardAbilityWis.setOnClickListener(v -> rollAbilityCheck("WIS"));
        binding.cardAbilityCha.setOnClickListener(v -> rollAbilityCheck("CHA"));
    }

    private void rollAbilityCheck(@NonNull String abilityKey) {
        if (currentCharacter == null) {
            return;
        }
        int modifier = DndMath.abilityModifier(getAbilityScore(currentCharacter, abilityKey));
        performSheetRoll(
                getString(R.string.character_roll_label_ability_check, abilityKey),
                modifier
        );
    }

    private void performSheetRoll(@NonNull String label, int modifier) {
        if (binding == null) {
            return;
        }
        DndMath.DiceResult result = viewModel.rollCheck(label, modifier, rollMode);
        String message;
        if (result.isNatural20) {
            message = getString(
                    R.string.character_roll_snackbar_nat20,
                    label,
                    result.total,
                    result.breakdown
            );
        } else if (result.isNatural1) {
            message = getString(
                    R.string.character_roll_snackbar_nat1,
                    label,
                    result.total,
                    result.breakdown
            );
        } else {
            message = getString(
                    R.string.character_roll_snackbar,
                    label,
                    result.total,
                    result.breakdown
            );
        }
        showSnackbar(message);
    }

    private void showSnackbar(@NonNull String message) {
        if (binding == null) {
            return;
        }
        if (activeSnackbar != null && activeSnackbar.isShownOrQueued()) {
            activeSnackbar.dismiss();
        }
        activeSnackbar = Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG);
        activeSnackbar.show();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (currentCharacter != null && binding != null) {
            PortraitManager.bindPortrait(
                    requireContext(),
                    currentCharacter.id,
                    currentCharacter.name,
                    binding.ivSheetPortrait,
                    binding.tvSheetPortraitInitials
            );
        }
    }

    private void navigateWithCharacterId(@NonNull NavController navController, int actionId) {
        Bundle args = new Bundle();
        args.putInt(NavArgs.ARG_CHARACTER_ID, characterId);
        navController.navigate(actionId, args);
    }

    private void bindCharacter(@NonNull CharacterEntity c) {
        PortraitManager.bindPortrait(
                requireContext(),
                c.id,
                c.name,
                binding.ivSheetPortrait,
                binding.tvSheetPortraitInitials
        );
        binding.tvSheetName.setText(c.name);

        StringBuilder meta = new StringBuilder(getString(R.string.format_level_full, c.level));
        if (!c.species.isEmpty()) {
            meta.append(" · ").append(c.species);
        }
        if (!c.characterClass.isEmpty()) {
            meta.append(" ").append(c.characterClass);
        }
        if (!c.background.isEmpty()) {
            meta.append(" · ").append(c.background);
        }
        binding.tvSheetMeta.setText(meta.toString());

        binding.tvVitalHp.setText(getString(R.string.format_fraction_compact, c.currentHp, c.maxHp));
        binding.tvVitalAc.setText(String.valueOf(c.armorClass));
        binding.tvVitalInit.setText(DndMath.formatModifier(c.initiative));
        binding.tvVitalSpeed.setText(getString(R.string.character_speed_ft, c.speed));
        binding.tvVitalProf.setText(DndMath.formatModifier(c.proficiencyBonus));
        binding.btnSheetLevelUp.setVisibility(
                LevelUpCalculator.canLevelUp(c.level) ? View.VISIBLE : View.GONE
        );

        bindAbility(c.strength, binding.tvSheetStrMod, binding.tvSheetStrScore);
        bindAbility(c.dexterity, binding.tvSheetDexMod, binding.tvSheetDexScore);
        bindAbility(c.constitution, binding.tvSheetConMod, binding.tvSheetConScore);
        bindAbility(c.intelligence, binding.tvSheetIntMod, binding.tvSheetIntScore);
        bindAbility(c.wisdom, binding.tvSheetWisMod, binding.tvSheetWisScore);
        bindAbility(c.charisma, binding.tvSheetChaMod, binding.tvSheetChaScore);

        bindSpellcastingStats(c);
        bindSavingThrows(c);
        bindSkills(c);

        binding.sectionFooter.tvSheetCurrency.setText(
                getString(R.string.format_currency_summary, c.pp, c.gp, c.ep, c.sp, c.cp)
        );
    }

    private void bindSpellcastingStats(@NonNull CharacterEntity c) {
        CharacterAttack.SpellcastingStats stats = CharacterAttack.computeSpellcastingStats(c);
        if (stats == null) {
            binding.sectionAttacks.layoutSpellcastingStrip.setVisibility(View.GONE);
            return;
        }
        binding.sectionAttacks.layoutSpellcastingStrip.setVisibility(View.VISIBLE);
        binding.sectionAttacks.tvSpellSaveDc.setText(
                getString(R.string.character_spell_save_dc, stats.spellSaveDc, stats.abilityKey)
        );
        binding.sectionAttacks.btnSpellAttackRoll.setText(
                getString(R.string.character_spell_attack_btn, DndMath.formatModifier(stats.spellAttackBonus))
        );
        binding.sectionAttacks.btnSpellAttackRoll.setOnClickListener(v -> performSheetRoll(
                getString(R.string.character_roll_label_spell_attack),
                stats.spellAttackBonus
        ));
    }

    private void bindAttacks(@Nullable List<CharacterAttack> attacks) {
        if (binding == null) {
            return;
        }
        LinearLayout container = binding.sectionAttacks.containerSheetAttacks;
        container.removeAllViews();

        if (attacks == null || attacks.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.character_attacks_empty);
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            empty.setTextSize(13f);
            empty.setPadding(dp(8), dp(8), dp(8), dp(8));
            container.addView(empty);
            return;
        }

        int touchMin = dp(48);
        for (int i = 0; i < attacks.size(); i++) {
            final CharacterAttack attack = attacks.get(i);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(6), dp(4), dp(6));

            LinearLayout infoCol = new LinearLayout(requireContext());
            infoCol.setOrientation(LinearLayout.VERTICAL);
            infoCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvName = new TextView(requireContext());
            tvName.setText(attack.name);
            tvName.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            tvName.setTextSize(15f);
            tvName.setTypeface(tvName.getTypeface(), Typeface.BOLD);
            infoCol.addView(tvName);

            if (!attack.damageType.isEmpty()) {
                TextView tvType = new TextView(requireContext());
                tvType.setText(attack.damageType);
                tvType.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
                tvType.setTextSize(12f);
                infoCol.addView(tvType);
            }

            MaterialButton btnHit = new MaterialButton(
                    requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            );
            btnHit.setText(getString(R.string.character_attack_hit_button, DndMath.formatModifier(attack.attackBonus)));
            btnHit.setContentDescription(getString(R.string.character_attack_cd_hit, attack.name));
            btnHit.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_gold));
            btnHit.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.accent_gold)));
            btnHit.setTextSize(12f);
            btnHit.setFontFeatureSettings("tnum");
            btnHit.setMinHeight(touchMin);
            btnHit.setMinimumHeight(touchMin);
            btnHit.setPadding(dp(10), 0, dp(10), 0);
            btnHit.setOnClickListener(v -> performWeaponAttackRoll(attack));

            MaterialButton btnDmg = new MaterialButton(
                    requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            );
            btnDmg.setText(attack.formatDamageExpression());
            btnDmg.setContentDescription(getString(R.string.character_attack_cd_damage, attack.name));
            btnDmg.setTextColor(ContextCompat.getColor(requireContext(), R.color.hp_crimson));
            btnDmg.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.hp_crimson)));
            btnDmg.setTextSize(12f);
            btnDmg.setFontFeatureSettings("tnum");
            btnDmg.setMinHeight(touchMin);
            btnDmg.setMinimumHeight(touchMin);
            btnDmg.setPadding(dp(10), 0, dp(10), 0);
            LinearLayout.LayoutParams dmgLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            dmgLp.setMarginStart(dp(6));
            btnDmg.setLayoutParams(dmgLp);
            btnDmg.setOnClickListener(v -> performWeaponDamageRoll(attack, false));
            btnDmg.setOnLongClickListener(v -> {
                performWeaponDamageRoll(attack, true);
                return true;
            });

            ImageButton btnDelete = new ImageButton(requireContext());
            btnDelete.setImageResource(R.drawable.ic_delete);
            btnDelete.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.text_secondary)));
            btnDelete.setBackground(null);
            btnDelete.setContentDescription(getString(R.string.character_attack_cd_delete, attack.name));
            btnDelete.setLayoutParams(new LinearLayout.LayoutParams(touchMin, touchMin));
            btnDelete.setOnClickListener(v -> confirmDeleteAttack(attack));

            row.addView(infoCol);
            row.addView(btnHit);
            row.addView(btnDmg);
            row.addView(btnDelete);
            container.addView(row);

            if (i < attacks.size() - 1) {
                View divider = new View(requireContext());
                divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.stroke_subtle));
                container.addView(divider);
            }
        }
    }

    private void performWeaponAttackRoll(@NonNull CharacterAttack attack) {
        if (binding == null) {
            return;
        }
        DndMath.DiceResult result = viewModel.rollWeaponAttack(attack, rollMode);
        String message;
        if (result.isNatural20) {
            message = getString(R.string.character_roll_snackbar_nat20, attack.name, result.total, result.breakdown);
        } else if (result.isNatural1) {
            message = getString(R.string.character_roll_snackbar_nat1, attack.name, result.total, result.breakdown);
        } else {
            message = getString(R.string.character_roll_snackbar, attack.name, result.total, result.breakdown);
        }
        if (activeSnackbar != null && activeSnackbar.isShownOrQueued()) {
            activeSnackbar.dismiss();
        }
        boolean isCrit = result.isNatural20;
        activeSnackbar = Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG)
                .setAction(
                        isCrit ? R.string.character_attack_action_crit_dmg : R.string.character_attack_action_roll_dmg,
                        v -> performWeaponDamageRoll(attack, isCrit)
                );
        activeSnackbar.show();
    }

    private void performWeaponDamageRoll(@NonNull CharacterAttack attack, boolean isCritical) {
        if (binding == null) {
            return;
        }
        DndMath.DiceResult result = viewModel.rollWeaponDamage(attack, isCritical);
        String message;
        if (isCritical) {
            message = attack.damageType.isEmpty()
                    ? getString(R.string.character_attack_crit_snackbar, attack.name, result.total, result.breakdown)
                    : getString(R.string.character_attack_crit_snackbar_typed, attack.name, result.total, attack.damageType, result.breakdown);
        } else {
            message = attack.damageType.isEmpty()
                    ? getString(R.string.character_attack_dmg_snackbar, attack.name, result.total, result.breakdown)
                    : getString(R.string.character_attack_dmg_snackbar_typed, attack.name, result.total, attack.damageType, result.breakdown);
        }
        showSnackbar(message);
    }

    private void showAddAttackDialog() {
        DialogAttackFormBinding dialogBinding = DialogAttackFormBinding.inflate(getLayoutInflater());
        if (currentCharacter != null) {
            int defaultBonus = Math.max(
                    DndMath.abilityModifier(currentCharacter.strength),
                    DndMath.abilityModifier(currentCharacter.dexterity)
            );
            dialogBinding.etAttackBonus.setText(String.valueOf(defaultBonus + currentCharacter.proficiencyBonus));
            dialogBinding.etDamageBonus.setText(String.valueOf(defaultBonus));
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.character_attack_dialog_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                dialogBinding.tilAttackName.setError(null);
                dialogBinding.tilAttackBonus.setError(null);
                dialogBinding.tilDamageCount.setError(null);
                dialogBinding.tilDamageBonus.setError(null);

                String name = ValidationUtils.safeTrim(getText(dialogBinding.etAttackName));
                if (name.isEmpty()) {
                    dialogBinding.tilAttackName.setError(getString(R.string.error_required));
                    dialogBinding.etAttackName.requestFocus();
                    return;
                }

                Integer hitBonus = parseBoundedAttackInt(
                        dialogBinding.etAttackBonus,
                        CharacterAttack.MIN_BONUS,
                        CharacterAttack.MAX_BONUS,
                        0
                );
                if (hitBonus == null) {
                    dialogBinding.tilAttackBonus.setError(
                            getString(R.string.error_range_int, CharacterAttack.MIN_BONUS, CharacterAttack.MAX_BONUS)
                    );
                    dialogBinding.etAttackBonus.requestFocus();
                    return;
                }

                Integer diceCount = parseBoundedAttackInt(
                        dialogBinding.etDamageCount,
                        CharacterAttack.MIN_DICE,
                        CharacterAttack.MAX_DICE,
                        1
                );
                if (diceCount == null) {
                    dialogBinding.tilDamageCount.setError(
                            getString(R.string.error_range_int, CharacterAttack.MIN_DICE, CharacterAttack.MAX_DICE)
                    );
                    dialogBinding.etDamageCount.requestFocus();
                    return;
                }

                Integer dmgBonus = parseBoundedAttackInt(
                        dialogBinding.etDamageBonus,
                        CharacterAttack.MIN_BONUS,
                        CharacterAttack.MAX_BONUS,
                        0
                );
                if (dmgBonus == null) {
                    dialogBinding.tilDamageBonus.setError(
                            getString(R.string.error_range_int, CharacterAttack.MIN_BONUS, CharacterAttack.MAX_BONUS)
                    );
                    dialogBinding.etDamageBonus.requestFocus();
                    return;
                }

                int checkedDieId = dialogBinding.chipGroupAttackDie.getCheckedChipId();
                int dieSides;
                if (checkedDieId == R.id.chip_atk_d4) {
                    dieSides = 4;
                } else if (checkedDieId == R.id.chip_atk_d6) {
                    dieSides = 6;
                } else if (checkedDieId == R.id.chip_atk_d10) {
                    dieSides = 10;
                } else if (checkedDieId == R.id.chip_atk_d12) {
                    dieSides = 12;
                } else {
                    dieSides = 8;
                }

                String dmgType = ValidationUtils.safeTrim(getText(dialogBinding.etDamageType));
                viewModel.addAttack(CharacterAttack.create(name, hitBonus, diceCount, dieSides, dmgBonus, dmgType));
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void confirmDeleteAttack(@NonNull CharacterAttack attack) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.deleteAttack(attack.id);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.character_attack_delete_title)
                .setMessage(getString(R.string.character_attack_delete_message, attack.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (d, which) -> viewModel.deleteAttack(attack.id))
                .show();
    }

    @Nullable
    private static Integer parseBoundedAttackInt(@NonNull EditText et, int min, int max, int defaultValue) {
        String raw = ValidationUtils.safeTrim(getText(et));
        if (raw.isEmpty()) {
            return defaultValue;
        }
        Integer parsed = ValidationUtils.parseIntOrNull(raw);
        if (parsed == null || !ValidationUtils.isInRange(parsed, min, max)) {
            return null;
        }
        return parsed;
    }

    @NonNull
    private static String getText(@NonNull EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    private void bindAbility(int score, @NonNull TextView modView, @NonNull TextView scoreView) {
        modView.setText(DndMath.formatModifier(DndMath.abilityModifier(score)));
        scoreView.setText(String.valueOf(score));
    }

    private void bindSavingThrows(@NonNull CharacterEntity c) {
        binding.chipGroupSaves.removeAllViews();
        Set<String> profSaves = DndMath.parseCsvSet(c.proficientSaves);

        for (String key : DndMath.ABILITY_KEYS) {
            boolean proficient = profSaves.contains(key);
            int total = DndMath.abilityModifier(getAbilityScore(c, key)) + (proficient ? c.proficiencyBonus : 0);

            Chip chip = new Chip(requireContext());
            chip.setCheckable(false);
            chip.setEnsureMinTouchTargetSize(true);
            chip.setText(getString(R.string.character_save_chip, key, DndMath.formatModifier(total)));
            chip.setChipBackgroundColorResource(proficient ? R.color.accent_gold_container : R.color.surface_card);
            chip.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    proficient ? R.color.accent_gold_on_container : R.color.text_primary
            ));
            chip.setChipStrokeColorResource(proficient ? R.color.accent_gold : R.color.stroke_subtle);
            chip.setChipStrokeWidth(2f);
            chip.setOnClickListener(v -> performSheetRoll(
                    getString(R.string.character_roll_label_save, key),
                    total
            ));
            chip.setOnLongClickListener(v -> {
                Set<String> updated = DndMath.parseCsvSet(c.proficientSaves);
                if (updated.contains(key)) {
                    updated.remove(key);
                } else {
                    updated.add(key);
                }
                c.proficientSaves = DndMath.toCsvString(updated);
                viewModel.update(c);
                return true;
            });
            binding.chipGroupSaves.addView(chip);
        }
    }

    private void bindSkills(@NonNull CharacterEntity c) {
        binding.containerSkills.removeAllViews();
        Set<String> profSkills = DndMath.parseCsvSet(c.proficientSkills);
        int padStart = dp(4);
        int padEnd = dp(16);
        int touchMin = dp(48);

        TypedValue ripple = new TypedValue();
        requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);

        for (int i = 0; i < DndMath.SKILLS.length; i++) {
            String skillName = DndMath.SKILLS[i][0];
            String abilityKey = DndMath.SKILLS[i][1];
            boolean proficient = profSkills.contains(skillName);
            int total = DndMath.abilityModifier(getAbilityScore(c, abilityKey))
                    + (proficient ? c.proficiencyBonus : 0);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(padStart, 0, padEnd, 0);
            row.setMinimumHeight(touchMin);
            row.setBackgroundResource(ripple.resourceId);
            row.setClickable(true);
            row.setFocusable(true);

            TextView badge = new TextView(requireContext());
            badge.setText(proficient ? R.string.character_proficient_badge : R.string.character_unproficient_badge);
            badge.setTextSize(11f);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(touchMin);
            badge.setMinimumWidth(touchMin);
            badge.setMinHeight(touchMin);
            badge.setMinimumHeight(touchMin);
            badge.setClickable(true);
            badge.setFocusable(true);
            badge.setBackgroundResource(ripple.resourceId);
            badge.setContentDescription(getString(
                    proficient ? R.string.character_cd_skill_prof_on : R.string.character_cd_skill_prof_off,
                    skillName
            ));
            badge.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    proficient ? R.color.accent_gold : R.color.text_secondary
            ));
            badge.setTypeface(badge.getTypeface(), android.graphics.Typeface.BOLD);
            badge.setOnClickListener(v -> {
                Set<String> updated = DndMath.parseCsvSet(c.proficientSkills);
                if (updated.contains(skillName)) {
                    updated.remove(skillName);
                } else {
                    updated.add(skillName);
                }
                c.proficientSkills = DndMath.toCsvString(updated);
                viewModel.update(c);
            });

            TextView label = new TextView(requireContext());
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            labelLp.setMarginStart(dp(4));
            label.setLayoutParams(labelLp);
            label.setText(getString(R.string.character_skill_label, skillName, abilityKey));
            label.setTextSize(14f);
            label.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));

            TextView value = new TextView(requireContext());
            value.setText(DndMath.formatModifier(total));
            value.setTextSize(15f);
            value.setFontFeatureSettings("tnum");
            value.setTypeface(value.getTypeface(), android.graphics.Typeface.BOLD);
            value.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    proficient ? R.color.accent_gold : R.color.text_primary
            ));

            row.addView(badge);
            row.addView(label);
            row.addView(value);

            row.setOnClickListener(v -> performSheetRoll(skillName, total));

            binding.containerSkills.addView(row);

            if (i < DndMath.SKILLS.length - 1) {
                View divider = new View(requireContext());
                divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.stroke_subtle));
                binding.containerSkills.addView(divider);
            }
        }
    }

    private void showLevelUpDialog(@NonNull CharacterEntity c) {
        DialogLevelUpBinding dialogBinding = DialogLevelUpBinding.inflate(getLayoutInflater());

        int currentLevel = Math.max(1, Math.min(LevelUpCalculator.MAX_LEVEL, c.level));
        int nextLevel = Math.min(LevelUpCalculator.MAX_LEVEL, currentLevel + 1);
        final int[] hitDieSides = {DndMath.hitDieSidesForClass(c.characterClass)};
        final boolean[] useRolledHp = {false};
        final boolean[] hasRolledHp = {false};
        final int[] rolledHpValue = {LevelUpCalculator.fixedAverageHpRoll(hitDieSides[0])};
        final String[] asi1 = {null};
        final String[] asi2 = {null};

        dialogBinding.tvLevelUpBanner.setText(
                getString(R.string.character_level_up_banner, currentLevel, nextLevel)
        );
        dialogBinding.tvLevelUpAsiBadge.setVisibility(
                LevelUpCalculator.isAsiLevel(nextLevel) ? View.VISIBLE : View.GONE
        );

        if (hitDieSides[0] == 6) {
            dialogBinding.chipLuD6.setChecked(true);
        } else if (hitDieSides[0] == 10) {
            dialogBinding.chipLuD10.setChecked(true);
        } else if (hitDieSides[0] == 12) {
            dialogBinding.chipLuD12.setChecked(true);
        } else {
            dialogBinding.chipLuD8.setChecked(true);
        }

        Runnable refreshUi = () -> {
            dialogBinding.btnLuRollHp.setText(
                    getString(R.string.character_level_up_roll_button, hitDieSides[0])
            );
            dialogBinding.layoutLuRollRow.setVisibility(useRolledHp[0] ? View.VISIBLE : View.GONE);
            if (useRolledHp[0]) {
                dialogBinding.tvLuRollResult.setText(
                        getString(R.string.character_level_up_roll_result, rolledHpValue[0], hitDieSides[0])
                );
            }

            int effectiveRoll = useRolledHp[0]
                    ? rolledHpValue[0]
                    : LevelUpCalculator.fixedAverageHpRoll(hitDieSides[0]);
            LevelUpCalculator.LevelUpPlan plan = LevelUpCalculator.buildPlan(
                    c,
                    hitDieSides[0],
                    effectiveRoll,
                    asi1[0],
                    asi2[0]
            );

            StringBuilder summary = new StringBuilder();
            if (plan.retroactiveConHp > 0) {
                summary.append(getString(
                        R.string.character_level_up_summary_hp_retro,
                        plan.oldMaxHp,
                        plan.newMaxHp,
                        plan.totalHpGain,
                        plan.retroactiveConHp
                ));
            } else {
                summary.append(getString(
                        R.string.character_level_up_summary_hp,
                        plan.oldMaxHp,
                        plan.newMaxHp,
                        plan.totalHpGain
                ));
            }
            summary.append('\n').append(getString(
                    R.string.character_level_up_summary_prof,
                    DndMath.formatModifier(plan.oldProficiencyBonus),
                    DndMath.formatModifier(plan.newProficiencyBonus)
            ));
            summary.append('\n').append(getString(
                    R.string.character_level_up_summary_hit_dice,
                    plan.oldHitDiceTotal,
                    plan.newHitDiceTotal,
                    plan.hitDieSides
            ));

            String changedAbilities = formatChangedAbilities(c, plan);
            if (!changedAbilities.isEmpty()) {
                summary.append('\n').append(getString(
                        R.string.character_level_up_summary_abilities,
                        changedAbilities
                ));
            }
            if (plan.newInitiative != c.initiative) {
                summary.append('\n').append(getString(
                        R.string.character_level_up_summary_initiative,
                        DndMath.formatModifier(c.initiative),
                        DndMath.formatModifier(plan.newInitiative)
                ));
            }
            dialogBinding.tvLevelUpSummary.setText(summary.toString());
        };

        dialogBinding.chipGroupLevelUpDie.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_lu_d6) {
                hitDieSides[0] = 6;
            } else if (checkedId == R.id.chip_lu_d10) {
                hitDieSides[0] = 10;
            } else if (checkedId == R.id.chip_lu_d12) {
                hitDieSides[0] = 12;
            } else {
                hitDieSides[0] = 8;
            }
            if (useRolledHp[0]) {
                rolledHpValue[0] = viewModel.rollHitDie(hitDieSides[0]);
                hasRolledHp[0] = true;
            } else {
                hasRolledHp[0] = false;
                rolledHpValue[0] = LevelUpCalculator.fixedAverageHpRoll(hitDieSides[0]);
            }
            refreshUi.run();
        });

        dialogBinding.chipGroupLevelUpHpMode.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            useRolledHp[0] = (checkedId == R.id.chip_lu_hp_roll);
            if (useRolledHp[0] && (!hasRolledHp[0] || rolledHpValue[0] > hitDieSides[0])) {
                rolledHpValue[0] = viewModel.rollHitDie(hitDieSides[0]);
                hasRolledHp[0] = true;
            }
            refreshUi.run();
        });

        dialogBinding.btnLuRollHp.setOnClickListener(v -> {
            rolledHpValue[0] = viewModel.rollHitDie(hitDieSides[0]);
            hasRolledHp[0] = true;
            refreshUi.run();
        });

        dialogBinding.chipGroupLevelUpAsi1.setOnCheckedStateChangeListener((group, checkedIds) -> {
            asi1[0] = checkedIds.isEmpty() ? null : abilityForAsiChipId(checkedIds.get(0));
            refreshUi.run();
        });

        dialogBinding.chipGroupLevelUpAsi2.setOnCheckedStateChangeListener((group, checkedIds) -> {
            asi2[0] = checkedIds.isEmpty() ? null : abilityForAsiChipId(checkedIds.get(0));
            refreshUi.run();
        });

        refreshUi.run();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.character_level_up_dialog_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.character_level_up_confirm, (dialog, which) -> {
                    int chosenRoll = useRolledHp[0]
                            ? rolledHpValue[0]
                            : LevelUpCalculator.fixedAverageHpRoll(hitDieSides[0]);
                    LevelUpCalculator.LevelUpPlan applied = viewModel.levelUp(
                            c,
                            hitDieSides[0],
                            chosenRoll,
                            asi1[0],
                            asi2[0]
                    );
                    showSnackbar(getString(
                            R.string.character_level_up_snackbar,
                            c.name,
                            applied.newLevel,
                            applied.totalHpGain
                    ));
                })
                .show();
    }

    @Nullable
    private String abilityForAsiChipId(int chipId) {
        if (chipId == R.id.chip_lu_asi1_str || chipId == R.id.chip_lu_asi2_str) return "STR";
        if (chipId == R.id.chip_lu_asi1_dex || chipId == R.id.chip_lu_asi2_dex) return "DEX";
        if (chipId == R.id.chip_lu_asi1_con || chipId == R.id.chip_lu_asi2_con) return "CON";
        if (chipId == R.id.chip_lu_asi1_int || chipId == R.id.chip_lu_asi2_int) return "INT";
        if (chipId == R.id.chip_lu_asi1_wis || chipId == R.id.chip_lu_asi2_wis) return "WIS";
        if (chipId == R.id.chip_lu_asi1_cha || chipId == R.id.chip_lu_asi2_cha) return "CHA";
        return null;
    }

    @NonNull
    private String formatChangedAbilities(
            @NonNull CharacterEntity current,
            @NonNull LevelUpCalculator.LevelUpPlan plan
    ) {
        int[] oldScores = {
                current.strength, current.dexterity, current.constitution,
                current.intelligence, current.wisdom, current.charisma
        };
        int[] newScores = {
                plan.newStrength, plan.newDexterity, plan.newConstitution,
                plan.newIntelligence, plan.newWisdom, plan.newCharisma
        };
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < DndMath.ABILITY_KEYS.length; i++) {
            if (newScores[i] != oldScores[i]) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(getString(
                        R.string.character_level_up_ability_change,
                        DndMath.ABILITY_KEYS[i],
                        oldScores[i],
                        newScores[i]
                ));
            }
        }
        return sb.toString();
    }

    private int getAbilityScore(@NonNull CharacterEntity c, @NonNull String key) {
        switch (key) {
            case "STR": return c.strength;
            case "DEX": return c.dexterity;
            case "CON": return c.constitution;
            case "INT": return c.intelligence;
            case "WIS": return c.wisdom;
            case "CHA": return c.charisma;
            default: return 10;
        }
    }

    private void confirmDelete(@NonNull CharacterEntity c, @NonNull NavController navController) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            PortraitManager.deletePortrait(requireContext(), c.id);
            viewModel.delete(c);
            navController.popBackStack();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.character_delete_title, c.name))
                .setMessage(R.string.character_delete_sheet_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    PortraitManager.deletePortrait(requireContext(), c.id);
                    viewModel.delete(c);
                    if (isAdded()) {
                        navController.popBackStack();
                    }
                })
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        activeSnackbar = null;
        binding = null;
    }
}
