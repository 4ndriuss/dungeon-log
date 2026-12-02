package com.example.dungeonlog.ui.inventory;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.databinding.ItemInventoryBinding;
import com.example.dungeonlog.utils.DndMath;

public class ItemAdapter extends ListAdapter<ItemEntity, ItemAdapter.ItemViewHolder> {

    public static final int MAX_QUANTITY = 99999;

    public interface ItemActionListener {
        void onToggleEquipped(@NonNull ItemEntity item, boolean equipped);
        void onChangeQuantity(@NonNull ItemEntity item, int newQuantity);
        void onEditItem(@NonNull ItemEntity item);
        void onDeleteItem(@NonNull ItemEntity item);
    }

    private final ItemActionListener listener;

    public ItemAdapter(@NonNull ItemActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ItemViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemInventoryBinding binding = ItemInventoryBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ItemViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ItemViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class ItemViewHolder extends RecyclerView.ViewHolder {
        private final ItemInventoryBinding binding;

        ItemViewHolder(@NonNull ItemInventoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull ItemEntity item, @NonNull ItemActionListener listener) {
            Context context = binding.getRoot().getContext();
            binding.tvItemName.setText(item.name);

            double subtotal = Math.max(0.0, item.weight) * Math.max(0, item.quantity);
            String weightText = context.getString(
                    R.string.inventory_item_weight_detail,
                    DndMath.formatWeight(item.weight),
                    DndMath.formatWeight(subtotal)
            );
            binding.tvItemWeight.setText(weightText);

            if (item.description.isEmpty()) {
                binding.tvItemDescription.setVisibility(View.GONE);
            } else {
                binding.tvItemDescription.setVisibility(View.VISIBLE);
                binding.tvItemDescription.setText(item.description);
            }

            binding.switchItemEquipped.setOnCheckedChangeListener(null);
            binding.switchItemEquipped.setChecked(item.equipped);
            binding.switchItemEquipped.setOnCheckedChangeListener((buttonView, isChecked) ->
                    listener.onToggleEquipped(item, isChecked)
            );

            binding.tvItemQty.setText(String.valueOf(item.quantity));
            binding.btnQtyMinus.setEnabled(item.quantity > 0);
            binding.btnQtyMinus.setOnClickListener(v -> {
                if (item.quantity > 0) {
                    listener.onChangeQuantity(item, item.quantity - 1);
                }
            });
            binding.btnQtyPlus.setEnabled(item.quantity < MAX_QUANTITY);
            binding.btnQtyPlus.setOnClickListener(v -> {
                if (item.quantity < MAX_QUANTITY) {
                    listener.onChangeQuantity(item, item.quantity + 1);
                }
            });

            binding.btnEditItem.setOnClickListener(v -> listener.onEditItem(item));
            binding.btnDeleteItem.setOnClickListener(v -> listener.onDeleteItem(item));
        }
    }

    private static final DiffUtil.ItemCallback<ItemEntity> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<ItemEntity>() {
                @Override
                public boolean areItemsTheSame(@NonNull ItemEntity oldItem, @NonNull ItemEntity newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull ItemEntity oldItem, @NonNull ItemEntity newItem) {
                    return oldItem.name.equals(newItem.name)
                            && oldItem.quantity == newItem.quantity
                            && Double.compare(oldItem.weight, newItem.weight) == 0
                            && oldItem.equipped == newItem.equipped
                            && oldItem.description.equals(newItem.description);
                }
            };
}
