package com.example.dungeonlog.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.dao.CharacterDao;
import com.example.dungeonlog.data.dao.ItemDao;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;

import java.util.List;

public class InventoryRepository {

    private final ItemDao itemDao;
    private final CharacterDao characterDao;

    public InventoryRepository(@NonNull Application application) {
        DungeonLogDatabase db = DungeonLogDatabase.getInstance(application);
        this.itemDao = db.itemDao();
        this.characterDao = db.characterDao();
    }

    public LiveData<List<ItemEntity>> getItemsForCharacter(int characterId) {
        return itemDao.getItemsForCharacter(characterId);
    }

    public LiveData<Double> getTotalWeightForCharacter(int characterId) {
        return itemDao.getTotalWeightForCharacter(characterId);
    }

    public LiveData<CharacterEntity> getCharacter(int characterId) {
        return characterDao.getCharacterById(characterId);
    }

    public void insert(@NonNull ItemEntity item) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> itemDao.insert(item));
    }

    public void update(@NonNull ItemEntity item) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> itemDao.update(item));
    }

    public void delete(@NonNull ItemEntity item) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> itemDao.delete(item));
    }

    public void setEquipped(int itemId, boolean equipped) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> itemDao.setEquipped(itemId, equipped));
    }

    public void setQuantity(int itemId, int quantity) {
        int clamped = Math.max(0, quantity);
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> itemDao.setQuantity(itemId, clamped));
    }

    public void updateCurrency(int characterId, int cp, int sp, int ep, int gp, int pp) {
        long now = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() ->
                characterDao.updateCurrency(
                        characterId,
                        Math.max(0, cp),
                        Math.max(0, sp),
                        Math.max(0, ep),
                        Math.max(0, gp),
                        Math.max(0, pp),
                        now
                )
        );
    }
}
