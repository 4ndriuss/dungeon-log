package com.example.dungeonlog.ui.spellbook;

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
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.databinding.ItemSpellBinding;

import java.util.HashSet;
import java.util.Set;

public class SpellAdapter extends ListAdapter<SpellEntity, SpellAdapter.SpellViewHolder> {

    public interface SpellActionListener {
        void onTogglePrepared(@NonNull SpellEntity spell, boolean prepared);
        void onCastSpell(@NonNull SpellEntity spell);
        void onEditSpell(@NonNull SpellEntity spell);
        void onDeleteSpell(@NonNull SpellEntity spell);
    }

    private final SpellActionListener listener;
    private final Set<Integer> expandedIds = new HashSet<>();
    @NonNull
    private String activeConcentrationSpell = "";

    public SpellAdapter(@NonNull SpellActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void setActiveConcentrationSpell(@Nullable String spellName) {
        String normalized = spellName == null ? "" : spellName.trim();
        if (activeConcentrationSpell.equals(normalized)) {
            return;
        }
        activeConcentrationSpell = normalized;
        int count = getItemCount();
        if (count > 0) {
            notifyItemRangeChanged(0, count);
        }
    }

    @NonNull
    @Override
    public SpellViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSpellBinding binding = ItemSpellBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new SpellViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull SpellViewHolder holder, int position) {
        SpellEntity spell = getItem(position);
        boolean isExpanded = expandedIds.contains(spell.id);
        boolean isConcentrating = !activeConcentrationSpell.isEmpty()
                && activeConcentrationSpell.equalsIgnoreCase(spell.name.trim());
        holder.bind(spell, isExpanded, isConcentrating, listener, () -> {
            if (expandedIds.contains(spell.id)) {
                expandedIds.remove(spell.id);
            } else {
                expandedIds.add(spell.id);
            }
            int adapterPos = holder.getBindingAdapterPosition();
            if (adapterPos != RecyclerView.NO_POSITION) {
                notifyItemChanged(adapterPos);
            }
        });
    }

    static class SpellViewHolder extends RecyclerView.ViewHolder {
        private final ItemSpellBinding binding;

        SpellViewHolder(@NonNull ItemSpellBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(
                @NonNull SpellEntity spell,
                boolean expanded,
                boolean isConcentrating,
                @NonNull SpellActionListener listener,
                @NonNull Runnable onToggleExpand
        ) {
            Context context = binding.getRoot().getContext();
            binding.tvSpellLevel.setText(spell.level == 0
                    ? context.getString(R.string.spellbook_cantrip_badge)
                    : context.getString(R.string.format_level_short_caps, spell.level));

            boolean requiresConc = ConcentrationState.requiresConcentration(spell.duration);
            if (isConcentrating) {
                binding.tvSpellConcBadge.setVisibility(View.VISIBLE);
                binding.tvSpellConcBadge.setText(R.string.spellbook_concentrating_badge);
                binding.tvSpellConcBadge.setBackgroundColor(
                        ContextCompat.getColor(context, R.color.spell_violet_container)
                );
                binding.tvSpellConcBadge.setTextColor(
                        ContextCompat.getColor(context, R.color.spell_violet)
                );
            } else if (requiresConc) {
                binding.tvSpellConcBadge.setVisibility(View.VISIBLE);
                binding.tvSpellConcBadge.setText(R.string.spellbook_conc_badge);
                binding.tvSpellConcBadge.setBackgroundColor(
                        ContextCompat.getColor(context, R.color.accent_gold_container)
                );
                binding.tvSpellConcBadge.setTextColor(
                        ContextCompat.getColor(context, R.color.accent_gold_on_container)
                );
            } else {
                binding.tvSpellConcBadge.setVisibility(View.GONE);
            }

            binding.tvSpellSchool.setText(spell.school);
            binding.tvSpellName.setText(spell.name);

            String meta = buildMetaLine(spell);
            if (meta.isEmpty()) {
                binding.tvSpellMeta.setVisibility(View.GONE);
            } else {
                binding.tvSpellMeta.setVisibility(View.VISIBLE);
                binding.tvSpellMeta.setText(meta);
            }

            if (spell.description.isEmpty()) {
                binding.tvSpellDescription.setVisibility(View.GONE);
            } else {
                binding.tvSpellDescription.setVisibility(View.VISIBLE);
                binding.tvSpellDescription.setMaxLines(expanded ? Integer.MAX_VALUE : 2);
                binding.tvSpellDescription.setText(spell.description);
            }

            binding.cbSpellPrepared.setOnCheckedChangeListener(null);
            binding.cbSpellPrepared.setChecked(spell.prepared);
            binding.cbSpellPrepared.setOnCheckedChangeListener((buttonView, isChecked) ->
                    listener.onTogglePrepared(spell, isChecked)
            );

            binding.btnCastSpell.setContentDescription(
                    context.getString(R.string.spellbook_cd_cast_spell, spell.name)
            );
            binding.btnCastSpell.setOnClickListener(v -> listener.onCastSpell(spell));

            binding.getRoot().setOnClickListener(v -> onToggleExpand.run());
            binding.btnEditSpell.setOnClickListener(v -> listener.onEditSpell(spell));
            binding.btnDeleteSpell.setOnClickListener(v -> listener.onDeleteSpell(spell));
        }

        @NonNull
        private String buildMetaLine(@NonNull SpellEntity spell) {
            StringBuilder sb = new StringBuilder();
            appendSegment(sb, spell.castingTime);
            appendSegment(sb, spell.range);
            appendSegment(sb, spell.duration);
            appendSegment(sb, spell.components);
            return sb.toString();
        }

        private void appendSegment(@NonNull StringBuilder sb, @NonNull String part) {
            if (!part.trim().isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(part.trim());
            }
        }
    }

    private static final DiffUtil.ItemCallback<SpellEntity> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<SpellEntity>() {
                @Override
                public boolean areItemsTheSame(@NonNull SpellEntity oldItem, @NonNull SpellEntity newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull SpellEntity oldItem, @NonNull SpellEntity newItem) {
                    return oldItem.name.equals(newItem.name)
                            && oldItem.level == newItem.level
                            && oldItem.school.equals(newItem.school)
                            && oldItem.castingTime.equals(newItem.castingTime)
                            && oldItem.range.equals(newItem.range)
                            && oldItem.duration.equals(newItem.duration)
                            && oldItem.components.equals(newItem.components)
                            && oldItem.description.equals(newItem.description)
                            && oldItem.prepared == newItem.prepared;
                }
            };
}
