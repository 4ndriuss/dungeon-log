package com.example.dungeonlog.ui.journal;

import android.content.Context;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.databinding.ItemJournalEntryBinding;
import com.example.dungeonlog.utils.DndMath;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class JournalAdapter extends ListAdapter<JournalEntryEntity, JournalAdapter.JournalViewHolder> {

    public interface JournalClickListener {
        void onEntryClick(@NonNull JournalEntryEntity entry);
        void onEntryDelete(@NonNull JournalEntryEntity entry);
    }

    private final JournalClickListener listener;
    private Map<Integer, String> characterNames = new HashMap<>();

    public JournalAdapter(@NonNull JournalClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void setCharacterNames(@NonNull Map<Integer, String> names) {
        Map<Integer, String> previousNames = this.characterNames;
        Map<Integer, String> updatedNames = new HashMap<>(names);
        if (previousNames.equals(updatedNames)) {
            return;
        }
        this.characterNames = updatedNames;
        List<JournalEntryEntity> items = getCurrentList();
        for (int i = 0; i < items.size(); i++) {
            Integer charId = items.get(i).characterId;
            if (charId != null && !Objects.equals(previousNames.get(charId), updatedNames.get(charId))) {
                notifyItemChanged(i);
            }
        }
    }

    @NonNull
    @Override
    public JournalViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemJournalEntryBinding binding = ItemJournalEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new JournalViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull JournalViewHolder holder, int position) {
        holder.bind(getItem(position), characterNames, listener);
    }

    static class JournalViewHolder extends RecyclerView.ViewHolder {
        private final ItemJournalEntryBinding binding;

        JournalViewHolder(@NonNull ItemJournalEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(
                @NonNull JournalEntryEntity entry,
                @NonNull Map<Integer, String> characterNames,
                @NonNull JournalClickListener listener
        ) {
            Context context = binding.getRoot().getContext();
            binding.tvEntryCategory.setText(categoryBadgeRes(entry.category));
            binding.tvEntryTitle.setText(entry.title);
            binding.tvEntryContent.setText(
                    entry.content.isEmpty() ? context.getString(R.string.journal_empty_notes) : entry.content
            );
            binding.tvEntryDate.setText(DateFormat.format("MMM d, yyyy", new Date(entry.updatedAt)));

            if (entry.characterId != null && characterNames.containsKey(entry.characterId)) {
                binding.tvEntryCharacter.setVisibility(View.VISIBLE);
                binding.tvEntryCharacter.setText(characterNames.get(entry.characterId));
            } else {
                binding.tvEntryCharacter.setVisibility(View.GONE);
            }

            Set<String> tags = DndMath.parseCsvSet(entry.tags);
            if (tags.isEmpty()) {
                binding.tvEntryTags.setVisibility(View.GONE);
            } else {
                StringBuilder sb = new StringBuilder();
                for (String tag : tags) {
                    if (sb.length() > 0) sb.append("  ");
                    sb.append('#').append(tag);
                }
                binding.tvEntryTags.setVisibility(View.VISIBLE);
                binding.tvEntryTags.setText(sb.toString());
            }

            binding.getRoot().setOnClickListener(v -> listener.onEntryClick(entry));
            binding.btnDeleteEntry.setOnClickListener(v -> listener.onEntryDelete(entry));
        }

        @StringRes
        private int categoryBadgeRes(@NonNull String raw) {
            if (JournalEntryEntity.CATEGORY_NPC.equalsIgnoreCase(raw)) return R.string.journal_badge_npc;
            if (JournalEntryEntity.CATEGORY_LOCATION.equalsIgnoreCase(raw)) return R.string.journal_badge_location;
            if (JournalEntryEntity.CATEGORY_NOTE.equalsIgnoreCase(raw)) return R.string.journal_badge_note;
            return R.string.journal_badge_session;
        }
    }

    private static final DiffUtil.ItemCallback<JournalEntryEntity> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<JournalEntryEntity>() {
                @Override
                public boolean areItemsTheSame(@NonNull JournalEntryEntity oldItem, @NonNull JournalEntryEntity newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull JournalEntryEntity oldItem, @NonNull JournalEntryEntity newItem) {
                    boolean charSame = Objects.equals(oldItem.characterId, newItem.characterId);
                    return charSame
                            && oldItem.title.equals(newItem.title)
                            && oldItem.content.equals(newItem.content)
                            && oldItem.category.equals(newItem.category)
                            && oldItem.tags.equals(newItem.tags)
                            && oldItem.updatedAt == newItem.updatedAt;
                }
            };
}
