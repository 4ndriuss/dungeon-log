package com.example.dungeonlog.ui.dice;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.dungeonlog.R;
import com.example.dungeonlog.databinding.FragmentDiceRollerBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.viewmodel.DiceViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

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
                updateFormula();
            }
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

    private void updateControls() {
        binding.tvDiceCount.setText(String.valueOf(viewModel.getCount()));
        binding.tvModifier.setText(DndMath.formatModifier(viewModel.getModifier()));
        binding.btnCountMinus.setEnabled(viewModel.getCount() > 1);
        binding.btnCountPlus.setEnabled(viewModel.getCount() < 20);
        binding.btnModifierMinus.setEnabled(viewModel.getModifier() > -20);
        binding.btnModifierPlus.setEnabled(viewModel.getModifier() < 20);
        binding.btnModifierReset.setVisibility(viewModel.getModifier() == 0 ? View.GONE : View.VISIBLE);
        updateFormula();
    }

    private void updateFormula() {
        binding.tvLatestFormula.setText(DndMath.formatDiceExpression(
                viewModel.getCount(), viewModel.getSides(), viewModel.getModifier()));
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
