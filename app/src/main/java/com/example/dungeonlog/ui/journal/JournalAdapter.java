package com.example.dungeonlog.ui.journal;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.databinding.ItemJournalEntryBinding;
import com.example.dungeonlog.utils.DndMath;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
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
        this.characterNames = names;
        notifyDataSetChanged();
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
            binding.tvEntryCategory.setText(formatCategory(entry.category));
            binding.tvEntryTitle.setText(entry.title);
            binding.tvEntryContent.setText(entry.content.isEmpty() ? "No notes recorded." : entry.content);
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

        @NonNull
        private String formatCategory(@NonNull String raw) {
            if (JournalEntryEntity.CATEGORY_NPC.equalsIgnoreCase(raw)) return "NPC";
            if (JournalEntryEntity.CATEGORY_LOCATION.equalsIgnoreCase(raw)) return "LOCATION";
            if (JournalEntryEntity.CATEGORY_NOTE.equalsIgnoreCase(raw)) return "NOTE";
            return "SESSION";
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
                    boolean charSame = (oldItem.characterId == null && newItem.characterId == null)
                            || (oldItem.characterId != null && oldItem.characterId.equals(newItem.characterId));
                    return charSame
                            && oldItem.title.equals(newItem.title)
                            && oldItem.content.equals(newItem.content)
                            && oldItem.category.equals(newItem.category)
                            && oldItem.tags.equals(newItem.tags)
                            && oldItem.updatedAt == newItem.updatedAt;
                }
            };
}
