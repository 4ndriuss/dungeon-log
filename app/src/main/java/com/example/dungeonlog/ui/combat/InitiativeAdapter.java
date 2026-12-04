package com.example.dungeonlog.ui.combat;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.combat.InitiativeTrackerState;
import com.example.dungeonlog.databinding.ItemInitiativeCombatantBinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class InitiativeAdapter extends ListAdapter<InitiativeAdapter.RowItem, InitiativeAdapter.CombatantViewHolder> {

    public interface CombatantActionListener {
        void onAdjustHp(@NonNull InitiativeCombatant combatant, int delta);
        void onRemoveCombatant(@NonNull InitiativeCombatant combatant);
    }

    public static final class RowItem {
        @NonNull
        public final InitiativeCombatant combatant;
        public final boolean isActive;

        public RowItem(@NonNull InitiativeCombatant combatant, boolean isActive) {
            this.combatant = combatant;
            this.isActive = isActive;
        }

        @Override
        public boolean equals(@Nullable Object o) {
            if (this == o) return true;
            if (!(o instanceof RowItem)) return false;
            RowItem rowItem = (RowItem) o;
            return isActive == rowItem.isActive && combatant.equals(rowItem.combatant);
        }

        @Override
        public int hashCode() {
            return Objects.hash(combatant, isActive);
        }
    }

    private final CombatantActionListener listener;

    public InitiativeAdapter(@NonNull CombatantActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void submitState(@Nullable InitiativeTrackerState state) {
        submitList(toRowItems(state));
    }

    @NonNull
    public static List<RowItem> toRowItems(@Nullable InitiativeTrackerState state) {
        if (state == null || state.isEmpty()) {
            return Collections.emptyList();
        }
        List<RowItem> rows = new ArrayList<>(state.combatants.size());
        for (int i = 0; i < state.combatants.size(); i++) {
            rows.add(new RowItem(state.combatants.get(i), i == state.activeIndex));
        }
        return rows;
    }

    @NonNull
    @Override
    public CombatantViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemInitiativeCombatantBinding binding = ItemInitiativeCombatantBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new CombatantViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull CombatantViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class CombatantViewHolder extends RecyclerView.ViewHolder {
        private final ItemInitiativeCombatantBinding binding;

        CombatantViewHolder(@NonNull ItemInitiativeCombatantBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull RowItem row, @NonNull CombatantActionListener listener) {
            Context context = binding.getRoot().getContext();
            InitiativeCombatant c = row.combatant;

            binding.viewActiveIndicator.setVisibility(row.isActive ? View.VISIBLE : View.INVISIBLE);
            binding.tvActiveTurnBadge.setVisibility(row.isActive ? View.VISIBLE : View.GONE);
            binding.containerCombatantRow.setBackgroundColor(ContextCompat.getColor(
                    context,
                    row.isActive ? R.color.accent_gold_container : R.color.surface_card_elevated
            ));

            binding.tvCombatantInit.setText(String.valueOf(c.initiativeScore));
            binding.tvCombatantInit.setBackgroundColor(ContextCompat.getColor(
                    context,
                    row.isActive ? R.color.accent_gold : R.color.surface_card
            ));
            binding.tvCombatantInit.setTextColor(ContextCompat.getColor(
                    context,
                    row.isActive ? R.color.accent_gold_on : R.color.accent_gold
            ));

            binding.tvCombatantName.setText(c.name);

            binding.tvCombatantFaction.setText(
                    c.isPlayer ? R.string.combat_faction_ally : R.string.combat_faction_enemy
            );
            binding.tvCombatantFaction.setBackgroundColor(ContextCompat.getColor(
                    context,
                    c.isPlayer ? R.color.heal_emerald_container : R.color.hp_crimson_container
            ));
            binding.tvCombatantFaction.setTextColor(ContextCompat.getColor(
                    context,
                    c.isPlayer ? R.color.heal_emerald : R.color.hp_crimson
            ));

            binding.tvCombatantAc.setText(context.getString(R.string.format_ac_value, c.armorClass));
            binding.tvCombatantHp.setText(
                    context.getString(R.string.combat_initiative_hp_value, c.currentHp, c.maxHp)
            );
            binding.tvCombatantHp.setTextColor(ContextCompat.getColor(
                    context,
                    c.currentHp == 0 ? R.color.hp_crimson : R.color.text_primary
            ));

            binding.btnCombatantHpMinus.setContentDescription(
                    context.getString(R.string.combat_initiative_cd_hp_minus, c.name)
            );
            binding.btnCombatantHpMinus.setEnabled(c.currentHp > 0);
            binding.btnCombatantHpMinus.setOnClickListener(v -> listener.onAdjustHp(c, -1));

            binding.btnCombatantHpPlus.setContentDescription(
                    context.getString(R.string.combat_initiative_cd_hp_plus, c.name)
            );
            binding.btnCombatantHpPlus.setEnabled(c.currentHp < c.maxHp);
            binding.btnCombatantHpPlus.setOnClickListener(v -> listener.onAdjustHp(c, 1));

            binding.btnCombatantDelete.setContentDescription(
                    context.getString(R.string.combat_initiative_cd_remove, c.name)
            );
            binding.btnCombatantDelete.setOnClickListener(v -> listener.onRemoveCombatant(c));
        }
    }

    private static final DiffUtil.ItemCallback<RowItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<RowItem>() {
                @Override
                public boolean areItemsTheSame(@NonNull RowItem oldItem, @NonNull RowItem newItem) {
                    return oldItem.combatant.id.equals(newItem.combatant.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull RowItem oldItem, @NonNull RowItem newItem) {
                    return oldItem.equals(newItem);
                }
            };
}
