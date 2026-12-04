package com.example.dungeonlog.ui.compendium;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.compendium.CompendiumCategory;
import com.example.dungeonlog.data.compendium.CompendiumSummary;
import com.example.dungeonlog.databinding.ItemCompendiumEntryBinding;

public class CompendiumAdapter extends ListAdapter<CompendiumSummary, CompendiumAdapter.ViewHolder> {

    public interface Listener {
        void onEntryClick(@NonNull CompendiumSummary entry);

        void onBookmarkToggle(@NonNull CompendiumSummary entry);
    }

    private final Listener listener;

    public CompendiumAdapter(@NonNull Listener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCompendiumEntryBinding binding = ItemCompendiumEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    @StringRes
    public static int categoryLabelRes(@NonNull CompendiumCategory category) {
        switch (category) {
            case BOOKMARKS:
                return R.string.compendium_cat_saved;
            case CONDITIONS:
                return R.string.compendium_cat_conditions;
            case MONSTERS:
                return R.string.compendium_cat_monsters;
            case EQUIPMENT:
                return R.string.compendium_cat_equipment;
            case MAGIC_ITEMS:
                return R.string.compendium_cat_magic_items;
            case SPELLS:
                return R.string.compendium_cat_spells;
            case CLASSES:
                return R.string.compendium_cat_classes;
            case RACES:
                return R.string.compendium_cat_species;
            case SKILLS:
                return R.string.compendium_cat_skills;
            case RULES:
            default:
                return R.string.compendium_cat_rules;
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemCompendiumEntryBinding binding;

        ViewHolder(@NonNull ItemCompendiumEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull CompendiumSummary entry, @NonNull Listener listener) {
            Context context = binding.getRoot().getContext();

            binding.tvCompendiumCategoryBadge.setText(categoryLabelRes(entry.category));
            binding.tvCompendiumOfflineBadge.setVisibility(
                    entry.cachedOffline ? View.VISIBLE : View.GONE
            );
            binding.tvCompendiumTitle.setText(entry.name);

            String subtitle = entry.subtitle.trim();
            if (subtitle.isEmpty()) {
                binding.tvCompendiumSubtitle.setVisibility(View.GONE);
            } else {
                binding.tvCompendiumSubtitle.setVisibility(View.VISIBLE);
                binding.tvCompendiumSubtitle.setText(subtitle);
            }

            binding.btnCompendiumBookmark.setImageResource(
                    entry.bookmarked ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_outline
            );
            int tintColor = ContextCompat.getColor(
                    context,
                    entry.bookmarked ? R.color.accent_gold : R.color.text_secondary
            );
            ImageViewCompat.setImageTintList(
                    binding.btnCompendiumBookmark,
                    ColorStateList.valueOf(tintColor)
            );
            binding.btnCompendiumBookmark.setContentDescription(context.getString(
                    entry.bookmarked
                            ? R.string.compendium_cd_bookmark_remove
                            : R.string.compendium_cd_bookmark_add,
                    entry.name
            ));

            binding.getRoot().setOnClickListener(v -> listener.onEntryClick(entry));
            binding.btnCompendiumBookmark.setOnClickListener(v -> listener.onBookmarkToggle(entry));
        }
    }

    private static final DiffUtil.ItemCallback<CompendiumSummary> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<CompendiumSummary>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull CompendiumSummary oldItem,
                        @NonNull CompendiumSummary newItem
                ) {
                    return oldItem.storageKey().equals(newItem.storageKey());
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull CompendiumSummary oldItem,
                        @NonNull CompendiumSummary newItem
                ) {
                    return oldItem.category.equals(newItem.category)
                            && oldItem.index.equals(newItem.index)
                            && oldItem.name.equals(newItem.name)
                            && oldItem.subtitle.equals(newItem.subtitle)
                            && oldItem.cachedOffline == newItem.cachedOffline
                            && oldItem.bookmarked == newItem.bookmarked;
                }
            };
}
