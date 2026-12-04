package com.example.dungeonlog.ui.character;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.databinding.ItemCharacterBinding;
import com.example.dungeonlog.utils.PortraitManager;

import java.util.List;

public class CharacterAdapter extends ListAdapter<CharacterEntity, CharacterAdapter.CharacterViewHolder> {

    public interface CharacterClickListener {
        void onCharacterClick(@NonNull CharacterEntity character);
        void onCharacterEdit(@NonNull CharacterEntity character);
        void onCharacterDelete(@NonNull CharacterEntity character);
    }

    private final CharacterClickListener listener;
    private int activeCharacterId = -1;

    public CharacterAdapter(@NonNull CharacterClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void setActiveCharacterId(int activeCharacterId) {
        if (this.activeCharacterId == activeCharacterId) {
            return;
        }
        int previousId = this.activeCharacterId;
        this.activeCharacterId = activeCharacterId;
        List<CharacterEntity> items = getCurrentList();
        for (int i = 0; i < items.size(); i++) {
            int id = items.get(i).id;
            if (id == previousId || id == activeCharacterId) {
                notifyItemChanged(i);
            }
        }
    }

    @NonNull
    @Override
    public CharacterViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCharacterBinding binding = ItemCharacterBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new CharacterViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull CharacterViewHolder holder, int position) {
        holder.bind(getItem(position), activeCharacterId, listener);
    }

    static class CharacterViewHolder extends RecyclerView.ViewHolder {
        private final ItemCharacterBinding binding;

        CharacterViewHolder(@NonNull ItemCharacterBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull CharacterEntity c, int activeId, @NonNull CharacterClickListener listener) {
            Context context = binding.getRoot().getContext();
            PortraitManager.bindPortrait(
                    context,
                    c.id,
                    c.name,
                    binding.ivCharPortrait,
                    binding.tvCharPortraitInitials
            );
            binding.tvCharName.setText(c.name);
            binding.tvActiveBadge.setVisibility(c.id == activeId ? View.VISIBLE : View.GONE);

            StringBuilder subtitle = new StringBuilder(context.getString(R.string.format_level_short, c.level));
            if (!c.species.isEmpty()) {
                subtitle.append(" · ").append(c.species);
            }
            if (!c.characterClass.isEmpty()) {
                subtitle.append(" ").append(c.characterClass);
            }
            binding.tvCharSubtitle.setText(subtitle.toString());

            int maxHp = Math.max(1, c.maxHp);
            int curHp = Math.max(0, c.currentHp);
            String hpText = c.tempHp > 0
                    ? context.getString(R.string.character_hp_summary_with_temp, curHp, maxHp, c.tempHp)
                    : context.getString(R.string.character_hp_summary, curHp, maxHp);
            binding.tvCharHp.setText(hpText);
            binding.tvCharAc.setText(context.getString(R.string.format_ac_value, c.armorClass));

            binding.progressCharHp.setMax(maxHp);
            binding.progressCharHp.setProgress(Math.min(curHp, maxHp));

            binding.getRoot().setOnClickListener(v -> listener.onCharacterClick(c));
            binding.btnEditChar.setOnClickListener(v -> listener.onCharacterEdit(c));
            binding.btnDeleteChar.setOnClickListener(v -> listener.onCharacterDelete(c));
        }
    }

    private static final DiffUtil.ItemCallback<CharacterEntity> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<CharacterEntity>() {
                @Override
                public boolean areItemsTheSame(@NonNull CharacterEntity oldItem, @NonNull CharacterEntity newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull CharacterEntity oldItem, @NonNull CharacterEntity newItem) {
                    return oldItem.name.equals(newItem.name)
                            && oldItem.species.equals(newItem.species)
                            && oldItem.characterClass.equals(newItem.characterClass)
                            && oldItem.level == newItem.level
                            && oldItem.currentHp == newItem.currentHp
                            && oldItem.maxHp == newItem.maxHp
                            && oldItem.tempHp == newItem.tempHp
                            && oldItem.armorClass == newItem.armorClass
                            && oldItem.updatedAt == newItem.updatedAt;
                }
            };
}
