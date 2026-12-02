package com.example.dungeonlog.ui.dice;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.databinding.ItemDiceRollBinding;

public class DiceRollAdapter extends ListAdapter<DiceRollEntity, DiceRollAdapter.RollViewHolder> {

    public DiceRollAdapter() {
        super(DIFF);
    }

    private static final DiffUtil.ItemCallback<DiceRollEntity> DIFF =
            new DiffUtil.ItemCallback<DiceRollEntity>() {
                @Override
                public boolean areItemsTheSame(@NonNull DiceRollEntity oldItem, @NonNull DiceRollEntity newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull DiceRollEntity oldItem, @NonNull DiceRollEntity newItem) {
                    return oldItem.id == newItem.id
                            && oldItem.expression.equals(newItem.expression)
                            && oldItem.breakdown.equals(newItem.breakdown)
                            && oldItem.total == newItem.total
                            && oldItem.rolledAt == newItem.rolledAt;
                }
            };

    @NonNull
    @Override
    public RollViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RollViewHolder(ItemDiceRollBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RollViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    static final class RollViewHolder extends RecyclerView.ViewHolder {
        private final ItemDiceRollBinding binding;

        RollViewHolder(ItemDiceRollBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(DiceRollEntity roll) {
            binding.tvRollExpression.setText(roll.expression);
            binding.tvRollBreakdown.setText(roll.breakdown);
            binding.tvRollTotal.setText(String.valueOf(roll.total));
            CharSequence time = DateUtils.getRelativeTimeSpanString(
                    roll.rolledAt,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE
            );
            binding.tvRollTime.setText(time);
        }
    }
}
