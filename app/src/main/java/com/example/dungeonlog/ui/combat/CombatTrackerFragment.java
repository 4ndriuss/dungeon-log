package com.example.dungeonlog.ui.combat;

import android.os.Bundle;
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
import androidx.navigation.Navigation;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.databinding.DialogHpAmountBinding;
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

import java.util.Set;

public class CombatTrackerFragment extends Fragment {

    private FragmentCombatTrackerBinding binding;
    private CombatViewModel viewModel;
    private int characterId = -1;
    private CharacterEntity currentCharacter;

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

        if (getArguments() != null) {
            characterId = getArguments().getInt(NavArgs.ARG_CHARACTER_ID, -1);
        }
        if (characterId <= 0) {
            characterId = new PreferencesManager(requireContext()).getActiveCharacterId();
        }
        if (characterId <= 0) {
            Navigation.findNavController(view).popBackStack();
            return;
        }

        viewModel.getCharacterById(characterId).observe(getViewLifecycleOwner(), character -> {
            if (character == null) {
                return;
            }
            currentCharacter = character;
            bindCombatState(character);
        });

        binding.btnHpMinus5.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.applyDamage(currentCharacter, 5);
        });
        binding.btnHpMinus1.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.applyDamage(currentCharacter, 1);
        });
        binding.btnHpPlus1.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.applyHealing(currentCharacter, 1);
        });
        binding.btnHpPlus5.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.applyHealing(currentCharacter, 5);
        });

        binding.btnCustomDamage.setOnClickListener(v -> showAmountDialog("Apply Damage", "Damage amount", amount -> {
            if (currentCharacter != null) viewModel.applyDamage(currentCharacter, amount);
        }));
        binding.btnCustomHeal.setOnClickListener(v -> showAmountDialog("Apply Healing", "Healing amount", amount -> {
            if (currentCharacter != null) viewModel.applyHealing(currentCharacter, amount);
        }));
        binding.btnSetTempHp.setOnClickListener(v -> showAmountDialog("Set Temporary HP", "Temp HP (0 to clear)", amount -> {
            if (currentCharacter != null) viewModel.setTempHp(currentCharacter, amount);
        }));

        binding.btnSpendHitDie.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.adjustHitDiceUsed(currentCharacter, 1);
        });
        binding.btnRecoverHitDie.setOnClickListener(v -> {
            if (currentCharacter != null) viewModel.adjustHitDiceUsed(currentCharacter, -1);
        });

        binding.btnLongRest.setOnClickListener(v -> {
            if (currentCharacter == null) return;
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Take a Long Rest?")
                    .setMessage("Restores HP to maximum, clears Temp HP, resets all used spell slots, and recovers half of your Hit Dice.")
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton("Rest", (dialog, which) -> {
                        viewModel.takeLongRest(currentCharacter);
                        if (binding != null) {
                            Snackbar.make(binding.getRoot(), "Long rest completed", Snackbar.LENGTH_SHORT).show();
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

    private void bindCombatState(@NonNull CharacterEntity c) {
        binding.tvCombatName.setText(c.name);
        binding.tvCombatAc.setText("AC " + c.armorClass);
        binding.tvCombatInit.setText("Init " + DndMath.formatModifier(c.initiative));

        int maxHp = Math.max(1, c.maxHp);
        int curHp = Math.max(0, c.currentHp);
        binding.tvCombatHpBig.setText(curHp + " / " + maxHp);
        binding.progressCombatHp.setMax(maxHp);
        binding.progressCombatHp.setProgress(Math.min(curHp, maxHp));

        int indicatorColor = curHp <= maxHp / 4 ? R.color.hp_crimson
                : (curHp <= maxHp / 2 ? R.color.accent_gold : R.color.heal_emerald);
        binding.progressCombatHp.setIndicatorColor(ContextCompat.getColor(requireContext(), indicatorColor));

        binding.tvCombatTempPill.setText("Temp HP: +" + Math.max(0, c.tempHp));

        int totalDice = Math.max(1, c.hitDiceTotal);
        int remainingDice = Math.max(0, totalDice - c.hitDiceUsed);
        binding.tvHitDiceCount.setText(remainingDice + " / " + totalDice);
        binding.btnSpendHitDie.setEnabled(remainingDice > 0);
        binding.btnRecoverHitDie.setEnabled(c.hitDiceUsed > 0);

        bindSpellSlots(c);
        bindConditions(c);
    }

    private void bindSpellSlots(@NonNull CharacterEntity c) {
        binding.containerCombatSpellSlots.removeAllViews();
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);

        boolean hasAnySlots = false;
        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            if (maxSlots[i] <= 0) continue;
            hasAnySlots = true;
            final int levelIdx = i;
            int remaining = Math.max(0, maxSlots[i] - usedSlots[i]);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(6), dp(4), dp(6));

            TextView tvLevel = new TextView(requireContext());
            tvLevel.setText("Level " + (i + 1));
            tvLevel.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            tvLevel.setTextSize(15f);
            tvLevel.setTypeface(tvLevel.getTypeface(), android.graphics.Typeface.BOLD);
            tvLevel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvCount = new TextView(requireContext());
            tvCount.setText(remaining + " / " + maxSlots[i]);
            tvCount.setFontFeatureSettings("tnum");
            tvCount.setTextColor(ContextCompat.getColor(requireContext(), R.color.spell_violet));
            tvCount.setTextSize(16f);
            tvCount.setTypeface(tvCount.getTypeface(), android.graphics.Typeface.BOLD);
            tvCount.setPadding(0, 0, dp(12), 0);

            MaterialButton btnUse = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnUse.setText("-1");
            btnUse.setMinimumWidth(dp(48));
            btnUse.setMinimumHeight(dp(48));
            btnUse.setEnabled(remaining > 0);
            btnUse.setOnClickListener(v -> viewModel.adjustSpellSlotUsed(c, levelIdx, 1));

            MaterialButton btnRestore = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnRestore.setText("+1");
            btnRestore.setMinimumWidth(dp(48));
            btnRestore.setMinimumHeight(dp(48));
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
            empty.setText("No spell slots configured. Tap Configure to set slots for Levels 1–9.");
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

    private void showAmountDialog(@NonNull String title, @NonNull String hint, @NonNull AmountCallback callback) {
        DialogHpAmountBinding dialogBinding = DialogHpAmountBinding.inflate(getLayoutInflater());
        dialogBinding.tilAmount.setHint(hint);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (dialog, which) -> {
                    String raw = dialogBinding.etAmount.getText() == null ? "" : dialogBinding.etAmount.getText().toString();
                    Integer value = ValidationUtils.parseIntOrNull(raw);
                    if (value != null && value >= 0) {
                        callback.onAmount(value);
                    }
                })
                .show();
    }

    private void showConfigureSlotsDialog(@NonNull CharacterEntity c) {
        int[] currentMax = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(12), dp(24), dp(4));

        TextInputEditText[] inputs = new TextInputEditText[DndMath.SPELL_SLOT_LEVELS];
        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            TextInputLayout til = new TextInputLayout(requireContext());
            til.setHint("Level " + (i + 1) + " Max Slots (0–9)");
            TextInputEditText et = new TextInputEditText(til.getContext());
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            et.setText(String.valueOf(currentMax[i]));
            til.addView(et);
            inputs[i] = et;
            container.addView(til);
        }

        androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(requireContext());
        scroll.addView(container);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Configure Spell Slots")
                .setView(scroll)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (dialog, which) -> {
                    int[] updated = new int[DndMath.SPELL_SLOT_LEVELS];
                    for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
                        String txt = inputs[i].getText() == null ? "0" : inputs[i].getText().toString();
                        updated[i] = ValidationUtils.clamp(ValidationUtils.parseIntOrDefault(txt, 0), 0, 9);
                    }
                    viewModel.updateSpellSlotsMax(c, updated);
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
