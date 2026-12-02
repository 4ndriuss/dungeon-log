package com.example.dungeonlog.data.repository;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.dao.CharacterDao;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;

import java.util.List;

public class CharacterRepository {

    public interface InsertCallback {
        void onInserted(long id);
    }

    private final CharacterDao characterDao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public CharacterRepository(@NonNull Application application) {
        DungeonLogDatabase db = DungeonLogDatabase.getInstance(application);
        this.characterDao = db.characterDao();
    }

    public LiveData<List<CharacterEntity>> getAllCharacters() {
        return characterDao.getAllCharacters();
    }

    public LiveData<CharacterEntity> getCharacterById(int id) {
        return characterDao.getCharacterById(id);
    }

    public LiveData<Integer> getCharacterCount() {
        return characterDao.getCharacterCount();
    }

    public void insert(@NonNull CharacterEntity character, @Nullable InsertCallback callback) {
        character.updatedAt = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> {
            long id = characterDao.insert(character);
            if (callback != null) {
                mainHandler.post(() -> callback.onInserted(id));
            }
        });
    }

    public void update(@NonNull CharacterEntity character) {
        character.updatedAt = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> characterDao.update(character));
    }

    public void delete(@NonNull CharacterEntity character) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> characterDao.delete(character));
    }

    public void updateHp(int characterId, int currentHp, int tempHp) {
        long now = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() ->
                characterDao.updateHp(characterId, currentHp, tempHp, now)
        );
    }

    public void updateHitDice(int characterId, int hitDiceUsed) {
        long now = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() ->
                characterDao.updateHitDice(characterId, hitDiceUsed, now)
        );
    }

    public void updateConditions(int characterId, @NonNull String conditions) {
        long now = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() ->
                characterDao.updateConditions(characterId, conditions, now)
        );
    }

    public void updateSpellSlots(int characterId, @NonNull String spellSlotsMax, @NonNull String spellSlotsUsed) {
        long now = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() ->
                characterDao.updateSpellSlots(characterId, spellSlotsMax, spellSlotsUsed, now)
        );
    }

    public void updateCurrency(int characterId, int cp, int sp, int ep, int gp, int pp) {
        long now = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() ->
                characterDao.updateCurrency(characterId, cp, sp, ep, gp, pp, now)
        );
    }
}
