package com.example.dungeonlog.ui.character;

import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.databinding.FragmentCharacterSheetBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PortraitManager;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.viewmodel.CharacterViewModel;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Set;

public class CharacterSheetFragment extends Fragment {

    private FragmentCharacterSheetBinding binding;
    private CharacterViewModel viewModel;
    private PreferencesManager preferencesManager;
    private int characterId = -1;
    private CharacterEntity currentCharacter;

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
            bindCharacter(character);
        });

        binding.btnSheetEdit.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_characterForm));
        binding.btnSheetCombat.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_combatTracker));
        binding.btnSheetSpellbook.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_spellbook));
        binding.btnSheetInventory.setOnClickListener(v -> navigateWithCharacterId(navController, R.id.action_characterSheet_to_inventory));

        binding.btnSheetDelete.setOnClickListener(v -> {
            if (currentCharacter != null) {
                confirmDelete(currentCharacter, navController);
            }
        });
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

        bindAbility(c.strength, binding.tvSheetStrMod, binding.tvSheetStrScore);
        bindAbility(c.dexterity, binding.tvSheetDexMod, binding.tvSheetDexScore);
        bindAbility(c.constitution, binding.tvSheetConMod, binding.tvSheetConScore);
        bindAbility(c.intelligence, binding.tvSheetIntMod, binding.tvSheetIntScore);
        bindAbility(c.wisdom, binding.tvSheetWisMod, binding.tvSheetWisScore);
        bindAbility(c.charisma, binding.tvSheetChaMod, binding.tvSheetChaScore);

        bindSavingThrows(c);
        bindSkills(c);

        binding.tvSheetCurrency.setText(
                getString(R.string.format_currency_summary, c.pp, c.gp, c.ep, c.sp, c.cp)
        );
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
            chip.setCheckable(true);
            chip.setChecked(proficient);
            chip.setText(getString(R.string.character_save_chip, key, DndMath.formatModifier(total)));
            chip.setChipBackgroundColorResource(proficient ? R.color.accent_gold_container : R.color.surface_card);
            chip.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    proficient ? R.color.accent_gold_on_container : R.color.text_primary
            ));
            chip.setChipStrokeColorResource(proficient ? R.color.accent_gold : R.color.stroke_subtle);
            chip.setChipStrokeWidth(2f);
            chip.setOnClickListener(v -> {
                Set<String> updated = DndMath.parseCsvSet(c.proficientSaves);
                if (updated.contains(key)) {
                    updated.remove(key);
                } else {
                    updated.add(key);
                }
                c.proficientSaves = DndMath.toCsvString(updated);
                viewModel.update(c);
            });
            binding.chipGroupSaves.addView(chip);
        }
    }

    private void bindSkills(@NonNull CharacterEntity c) {
        binding.containerSkills.removeAllViews();
        Set<String> profSkills = DndMath.parseCsvSet(c.proficientSkills);
        int padH = dp(16);
        int padV = dp(12);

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
            row.setPadding(padH, padV, padH, padV);
            row.setMinimumHeight(dp(48));
            row.setBackgroundResource(ripple.resourceId);

            TextView badge = new TextView(requireContext());
            badge.setText(proficient ? R.string.character_proficient_badge : R.string.character_unproficient_badge);
            badge.setTextSize(11f);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(dp(34));
            badge.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    proficient ? R.color.accent_gold : R.color.text_secondary
            ));
            badge.setTypeface(badge.getTypeface(), android.graphics.Typeface.BOLD);

            TextView label = new TextView(requireContext());
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            labelLp.setMarginStart(dp(8));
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

            row.setOnClickListener(v -> {
                Set<String> updated = DndMath.parseCsvSet(c.proficientSkills);
                if (updated.contains(skillName)) {
                    updated.remove(skillName);
                } else {
                    updated.add(skillName);
                }
                c.proficientSkills = DndMath.toCsvString(updated);
                viewModel.update(c);
            });

            binding.containerSkills.addView(row);

            if (i < DndMath.SKILLS.length - 1) {
                View divider = new View(requireContext());
                divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.stroke_subtle));
                binding.containerSkills.addView(divider);
            }
        }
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
        binding = null;
    }
}
