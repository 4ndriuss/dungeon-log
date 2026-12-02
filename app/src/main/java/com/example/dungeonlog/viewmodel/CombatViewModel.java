package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.repository.CharacterRepository;
import com.example.dungeonlog.utils.DndMath;

import java.util.Set;

public class CombatViewModel extends AndroidViewModel {

    private final CharacterRepository repository;

    public CombatViewModel(@NonNull Application application) {
        super(application);
        this.repository = new CharacterRepository(application);
    }

    public LiveData<CharacterEntity> getCharacterById(int id) {
        return repository.getCharacterById(id);
    }

    public void applyDamage(@NonNull CharacterEntity c, int amount) {
        if (amount <= 0) {
            return;
        }
        int[] updated = DndMath.applyDamage(c.currentHp, c.tempHp, amount);
        repository.updateHp(c.id, updated[0], updated[1]);
    }

    public void applyHealing(@NonNull CharacterEntity c, int amount) {
        if (amount <= 0) {
            return;
        }
        int newHp = DndMath.applyHealing(c.currentHp, c.maxHp, amount);
        repository.updateHp(c.id, newHp, c.tempHp);
    }

    public void adjustTempHp(@NonNull CharacterEntity c, int delta) {
        int newTemp = Math.max(0, c.tempHp + delta);
        repository.updateHp(c.id, c.currentHp, newTemp);
    }

    public void setTempHp(@NonNull CharacterEntity c, int value) {
        repository.updateHp(c.id, c.currentHp, Math.max(0, value));
    }

    public void adjustHitDiceUsed(@NonNull CharacterEntity c, int delta) {
        int total = Math.max(1, c.hitDiceTotal);
        int newUsed = Math.max(0, Math.min(total, c.hitDiceUsed + delta));
        repository.updateHitDice(c.id, newUsed);
    }

    public void toggleCondition(@NonNull CharacterEntity c, @NonNull String condition) {
        Set<String> active = DndMath.parseCsvSet(c.conditions);
        if (active.contains(condition)) {
            active.remove(condition);
        } else {
            active.add(condition);
        }
        repository.updateConditions(c.id, DndMath.toCsvString(active));
    }

    public void adjustSpellSlotUsed(@NonNull CharacterEntity c, int levelIndex, int delta) {
        if (levelIndex < 0 || levelIndex >= DndMath.SPELL_SLOT_LEVELS) {
            return;
        }
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);
        int updated = Math.max(0, Math.min(maxSlots[levelIndex], usedSlots[levelIndex] + delta));
        usedSlots[levelIndex] = updated;
        repository.updateSpellSlots(c.id, DndMath.toIntArrayCsv(maxSlots), DndMath.toIntArrayCsv(usedSlots));
    }

    public void updateSpellSlotsMax(@NonNull CharacterEntity c, @NonNull int[] newMax) {
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);
        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            newMax[i] = Math.max(0, Math.min(9, newMax[i]));
            usedSlots[i] = Math.min(usedSlots[i], newMax[i]);
        }
        repository.updateSpellSlots(c.id, DndMath.toIntArrayCsv(newMax), DndMath.toIntArrayCsv(usedSlots));
    }

    public void takeLongRest(@NonNull CharacterEntity c) {
        c.currentHp = Math.max(1, c.maxHp);
        c.tempHp = 0;
        int totalDice = Math.max(1, c.hitDiceTotal);
        int recoverDice = Math.max(1, totalDice / 2);
        c.hitDiceUsed = Math.max(0, c.hitDiceUsed - recoverDice);
        c.spellSlotsUsed = "0,0,0,0,0,0,0,0,0";
        repository.update(c);
    }
}
