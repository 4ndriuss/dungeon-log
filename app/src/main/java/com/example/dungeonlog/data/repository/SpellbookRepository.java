package com.example.dungeonlog.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.dao.CharacterDao;
import com.example.dungeonlog.data.dao.SpellDao;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import java.util.List;

public class SpellbookRepository {

    private final SpellDao spellDao;
    private final CharacterDao characterDao;

    public SpellbookRepository(@NonNull Application application) {
        DungeonLogDatabase db = DungeonLogDatabase.getInstance(application);
        this.spellDao = db.spellDao();
        this.characterDao = db.characterDao();
    }

    public LiveData<List<SpellEntity>> getSpellsForCharacter(int characterId) {
        return spellDao.getSpellsForCharacter(characterId);
    }

    public LiveData<List<SpellEntity>> getPreparedSpellsForCharacter(int characterId) {
        return spellDao.getPreparedSpellsForCharacter(characterId);
    }

    public LiveData<List<SpellEntity>> searchSpells(int characterId, @NonNull String query) {
        return spellDao.searchSpells(characterId, query);
    }

    public LiveData<CharacterEntity> getCharacter(int characterId) {
        return characterDao.getCharacterById(characterId);
    }

    public void insert(@NonNull SpellEntity spell) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> spellDao.insert(spell));
    }

    public void update(@NonNull SpellEntity spell) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> spellDao.update(spell));
    }

    public void delete(@NonNull SpellEntity spell) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> spellDao.delete(spell));
    }

    public void setPrepared(int spellId, boolean prepared) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> spellDao.setPrepared(spellId, prepared));
    }

    public void updateSpellSlots(int characterId, @NonNull String spellSlotsMax, @NonNull String spellSlotsUsed) {
        long now = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() ->
                characterDao.updateSpellSlots(characterId, spellSlotsMax, spellSlotsUsed, now)
        );
    }
}
