package com.example.dungeonlog.ui.spellbook;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.remote.SrdSpellDto;
import com.example.dungeonlog.databinding.ItemSrdSpellBinding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SrdSpellAdapter extends ListAdapter<SrdSpellDto, SrdSpellAdapter.ViewHolder> {
    public interface AddListener {
        void onAdd(@NonNull SrdSpellDto spell);
    }

    private final AddListener listener;
    private final Set<String> expandedSlugs = new HashSet<>();

    public SrdSpellAdapter(@NonNull AddListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemSrdSpellBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        ));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SrdSpellDto spell = getItem(position);
        String key = spell.slug == null ? String.valueOf(position) : spell.slug;
        holder.bind(spell, listener, expandedSlugs.contains(key), () -> {
            if (expandedSlugs.contains(key)) expandedSlugs.remove(key);
            else expandedSlugs.add(key);
            int adapterPosition = holder.getBindingAdapterPosition();
            if (adapterPosition != RecyclerView.NO_POSITION) notifyItemChanged(adapterPosition);
        });
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemSrdSpellBinding binding;

        ViewHolder(@NonNull ItemSrdSpellBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull SrdSpellDto spell, @NonNull AddListener listener,
                  boolean expanded, @NonNull Runnable toggleExpand) {
            binding.tvSrdSpellName.setText(spell.name == null ? "" : spell.name);
            Integer level = spell.levelInt == null ? 0 : Math.max(0, Math.min(9, spell.levelInt));
            binding.tvSrdSpellBadge.setText(level == 0
                    ? binding.getRoot().getContext().getString(R.string.srd_lookup_level_badge_cantrip)
                    : binding.getRoot().getContext().getString(R.string.srd_lookup_level_badge_lv, level));
            if (spell.school != null && !spell.school.trim().isEmpty()) {
                binding.tvSrdSpellBadge.append(" · " + spell.school.trim());
            }

            StringBuilder meta = new StringBuilder();
            append(meta, spell.castingTime);
            append(meta, spell.range);
            append(meta, spell.duration);
            append(meta, spell.components);
            append(meta, spell.material);
            binding.tvSrdSpellMeta.setText(meta.toString());

            List<String> descriptionParts = spell.desc == null ? new ArrayList<>() : spell.desc;
            StringBuilder description = new StringBuilder();
            for (String part : descriptionParts) {
                if (part == null) continue;
                if (description.length() > 0) description.append("\n\n");
                description.append(part.trim());
            }
            if (spell.higherLevel != null && !spell.higherLevel.isEmpty()) {
                if (description.length() > 0) description.append("\n\n");
                description.append("At Higher Levels:\n");
                for (String part : spell.higherLevel) {
                    if (part != null) description.append(part.trim()).append("\n");
                }
            }
            String text = description.toString();
            if (text.isEmpty()) {
                binding.tvSrdSpellDescription.setVisibility(View.GONE);
            } else {
                binding.tvSrdSpellDescription.setVisibility(View.VISIBLE);
                binding.tvSrdSpellDescription.setText(text);
                binding.tvSrdSpellDescription.setMaxLines(expanded ? Integer.MAX_VALUE : 2);
                binding.tvSrdSpellDescription.setOnClickListener(v -> toggleExpand.run());
            }
            binding.btnSrdAdd.setOnClickListener(v -> listener.onAdd(spell));
        }

        private void append(@NonNull StringBuilder builder, String value) {
            if (value == null || value.trim().isEmpty()) return;
            if (builder.length() > 0) builder.append(" · ");
            builder.append(value.trim());
        }
    }

    private static final DiffUtil.ItemCallback<SrdSpellDto> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<SrdSpellDto>() {
                @Override
                public boolean areItemsTheSame(@NonNull SrdSpellDto oldItem, @NonNull SrdSpellDto newItem) {
                    if (oldItem.slug != null && newItem.slug != null) {
                        return oldItem.slug.equals(newItem.slug);
                    }
                    return oldItem.name != null && oldItem.name.equals(newItem.name);
                }

                @Override
                public boolean areContentsTheSame(@NonNull SrdSpellDto oldItem, @NonNull SrdSpellDto newItem) {
                    return java.util.Objects.equals(oldItem.name, newItem.name)
                            && java.util.Objects.equals(oldItem.desc, newItem.desc)
                            && java.util.Objects.equals(oldItem.levelInt, newItem.levelInt)
                            && java.util.Objects.equals(oldItem.school, newItem.school)
                            && java.util.Objects.equals(oldItem.components, newItem.components)
                            && java.util.Objects.equals(oldItem.material, newItem.material)
                            && java.util.Objects.equals(oldItem.duration, newItem.duration)
                            && java.util.Objects.equals(oldItem.range, newItem.range)
                            && java.util.Objects.equals(oldItem.castingTime, newItem.castingTime);
                }
            };
}
