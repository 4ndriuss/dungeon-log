package com.example.dungeonlog.ui.dice;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.dice.DicePreset;
import com.example.dungeonlog.databinding.DialogDicePresetBinding;
import com.example.dungeonlog.databinding.FragmentDiceRollerBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.DiceViewModel;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

public class DiceRollerFragment extends Fragment {

    private FragmentDiceRollerBinding binding;
    private DiceViewModel viewModel;
    private DiceRollAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentDiceRollerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(DiceViewModel.class);
        adapter = new DiceRollAdapter();
        binding.rvRecentRolls.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRecentRolls.setAdapter(adapter);

        binding.dieChipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int sides = sidesForChipId(checkedIds.get(0));
            if (sides > 0) {
                viewModel.setSides(sides);
                updateControls();
            }
        });

        binding.chipGroupRollMode.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_mode_advantage) {
                viewModel.setRollMode(DndMath.RollMode.ADVANTAGE);
            } else if (checkedId == R.id.chip_mode_disadvantage) {
                viewModel.setRollMode(DndMath.RollMode.DISADVANTAGE);
            } else {
                viewModel.setRollMode(DndMath.RollMode.NORMAL);
            }
            updateFormula();
        });

        binding.btnCountMinus.setOnClickListener(v -> {
            viewModel.changeCount(-1);
            updateControls();
        });
        binding.btnCountPlus.setOnClickListener(v -> {
            viewModel.changeCount(1);
            updateControls();
        });
        binding.btnModifierMinus.setOnClickListener(v -> {
            viewModel.changeModifier(-1);
            updateControls();
        });
        binding.btnModifierPlus.setOnClickListener(v -> {
            viewModel.changeModifier(1);
            updateControls();
        });
        binding.btnModifierReset.setOnClickListener(v -> {
            viewModel.setModifier(0);
            updateControls();
        });
        binding.btnRoll.setOnClickListener(v -> viewModel.roll());
        binding.btnSavePreset.setOnClickListener(v -> showSavePresetDialog());
        binding.btnClearHistory.setOnClickListener(v -> confirmClearHistory());

        viewModel.getLatestResult().observe(getViewLifecycleOwner(), result -> {
            if (result == null) {
                return;
            }
            binding.tvLatestFormula.setText(result.expression);
            binding.tvLatestTotal.setText(String.valueOf(result.total));
            binding.tvLatestBreakdown.setText(result.breakdown);
            if (result.isNatural20) {
                binding.tvNaturalStatus.setText(R.string.dice_natural_twenty);
                binding.tvNaturalStatus.setVisibility(View.VISIBLE);
                binding.tvNaturalStatus.setBackgroundResource(R.color.heal_emerald);
            } else if (result.isNatural1) {
                binding.tvNaturalStatus.setText(R.string.dice_natural_one);
                binding.tvNaturalStatus.setVisibility(View.VISIBLE);
                binding.tvNaturalStatus.setBackgroundResource(R.color.hp_crimson);
            } else {
                binding.tvNaturalStatus.setVisibility(View.GONE);
            }
            animateResult();
        });
        viewModel.getPresets().observe(getViewLifecycleOwner(), this::bindPresets);
        viewModel.getRecentRolls().observe(getViewLifecycleOwner(), rolls -> {
            adapter.submitList(rolls);
            boolean empty = rolls == null || rolls.isEmpty();
            binding.tvEmptyHistory.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvRecentRolls.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.btnClearHistory.setEnabled(!empty);
        });

        selectDieChip(viewModel.getSides());
        updateControls();
    }

    private void bindPresets(@Nullable List<DicePreset> presets) {
        if (binding == null) {
            return;
        }
        binding.chipGroupPresets.removeAllViews();
        boolean empty = presets == null || presets.isEmpty();
        binding.tvEmptyPresets.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.chipGroupPresets.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            return;
        }
        for (DicePreset preset : presets) {
            Chip chip = new Chip(requireContext());
            chip.setText(getString(R.string.dice_preset_chip_label, preset.name, preset.formatExpression()));
            chip.setChipBackgroundColorResource(R.color.surface_card);
            chip.setChipStrokeColorResource(R.color.accent_gold);
            chip.setChipStrokeWidth(2f);
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            chip.setCloseIconVisible(true);
            chip.setCloseIconTintResource(R.color.text_secondary);
            chip.setCloseIconContentDescription(getString(R.string.dice_preset_cd_delete, preset.name));
            chip.setOnClickListener(v -> {
                viewModel.rollPreset(preset);
                selectDieChip(preset.sides);
                updateControls();
                binding.tvLatestFormula.setText(
                        getString(R.string.dice_preset_chip_label, preset.name, preset.formatExpression())
                );
            });
            chip.setOnCloseIconClickListener(v -> confirmDeletePreset(preset));
            binding.chipGroupPresets.addView(chip);
        }
    }

    private void showSavePresetDialog() {
        DialogDicePresetBinding dialogBinding = DialogDicePresetBinding.inflate(getLayoutInflater());
        dialogBinding.tvPresetFormulaPreview.setText(
                getString(R.string.dice_preset_formula_preview, viewModel.getFormattedFormula())
        );

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dice_preset_dialog_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                dialogBinding.tilPresetName.setError(null);
                String name = ValidationUtils.safeTrim(
                        dialogBinding.etPresetName.getText() == null
                                ? "" : dialogBinding.etPresetName.getText().toString()
                );
                if (name.isEmpty()) {
                    dialogBinding.tilPresetName.setError(getString(R.string.error_required));
                    dialogBinding.etPresetName.requestFocus();
                    return;
                }
                viewModel.saveCurrentAsPreset(name);
                dialog.dismiss();
                if (binding != null) {
                    Snackbar.make(
                            binding.getRoot(),
                            getString(R.string.dice_preset_saved, name),
                            Snackbar.LENGTH_SHORT
                    ).show();
                }
            });
        });

        dialog.show();
    }

    private void confirmDeletePreset(@NonNull DicePreset preset) {
        Context context = requireContext();
        if (!new PreferencesManager(context).isConfirmDeleteEnabled()) {
            viewModel.deletePreset(preset.id);
            return;
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.dice_preset_delete_title)
                .setMessage(getString(R.string.dice_preset_delete_message, preset.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (d, which) -> viewModel.deletePreset(preset.id))
                .show();
    }

    private int sidesForChipId(int chipId) {
        if (chipId == R.id.die_chip_d4) return 4;
        if (chipId == R.id.die_chip_d6) return 6;
        if (chipId == R.id.die_chip_d8) return 8;
        if (chipId == R.id.die_chip_d10) return 10;
        if (chipId == R.id.die_chip_d12) return 12;
        if (chipId == R.id.die_chip_d20) return 20;
        if (chipId == R.id.die_chip_d100) return 100;
        return -1;
    }

    private void selectDieChip(int sides) {
        switch (sides) {
            case 4:
                binding.dieChipD4.setChecked(true);
                break;
            case 6:
                binding.dieChipD6.setChecked(true);
                break;
            case 8:
                binding.dieChipD8.setChecked(true);
                break;
            case 10:
                binding.dieChipD10.setChecked(true);
                break;
            case 12:
                binding.dieChipD12.setChecked(true);
                break;
            case 100:
                binding.dieChipD100.setChecked(true);
                break;
            default:
                binding.dieChipD20.setChecked(true);
                break;
        }
    }

    private void syncRollModeChip() {
        switch (viewModel.getRollMode()) {
            case ADVANTAGE:
                binding.chipModeAdvantage.setChecked(true);
                break;
            case DISADVANTAGE:
                binding.chipModeDisadvantage.setChecked(true);
                break;
            case NORMAL:
            default:
                binding.chipModeNormal.setChecked(true);
                break;
        }
    }

    private void updateControls() {
        binding.tvDiceCount.setText(String.valueOf(viewModel.getCount()));
        binding.tvModifier.setText(DndMath.formatModifier(viewModel.getModifier()));
        binding.btnCountMinus.setEnabled(viewModel.getCount() > 1);
        binding.btnCountPlus.setEnabled(viewModel.getCount() < 20);
        binding.btnModifierMinus.setEnabled(viewModel.getModifier() > -20);
        binding.btnModifierPlus.setEnabled(viewModel.getModifier() < 20);
        binding.btnModifierReset.setVisibility(viewModel.getModifier() == 0 ? View.GONE : View.VISIBLE);
        binding.layoutRollMode.setVisibility(viewModel.isD20RollModeAvailable() ? View.VISIBLE : View.GONE);
        syncRollModeChip();
        updateFormula();
    }

    private void updateFormula() {
        binding.tvLatestFormula.setText(viewModel.getFormattedFormula());
    }

    private void animateResult() {
        binding.tvLatestTotal.setScaleX(0.92f);
        binding.tvLatestTotal.setScaleY(0.92f);
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(binding.tvLatestTotal, View.SCALE_X, 0.92f, 1.08f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(binding.tvLatestTotal, View.SCALE_Y, 0.92f, 1.08f, 1f);
        scaleX.setDuration(220);
        scaleY.setDuration(220);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(scaleX, scaleY);
        set.start();
    }

    private void confirmClearHistory() {
        Context context = requireContext();
        if (!new PreferencesManager(context).isConfirmDeleteEnabled()) {
            viewModel.clearHistory();
            return;
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.dice_clear_history)
                .setMessage(R.string.dice_clear_confirm)
                .setNegativeButton(R.string.dice_cancel, null)
                .setPositiveButton(R.string.dice_clear_history,
                        (dialog, which) -> viewModel.clearHistory())
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
