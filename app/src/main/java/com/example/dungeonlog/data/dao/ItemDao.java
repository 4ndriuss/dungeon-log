package com.example.dungeonlog.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.example.dungeonlog.data.entity.ItemEntity;

import java.util.List;

@Dao
public interface ItemDao {

    @Query("SELECT * FROM items WHERE characterId = :characterId ORDER BY equipped DESC, name COLLATE NOCASE ASC")
    LiveData<List<ItemEntity>> getItemsForCharacter(int characterId);

    @Query("SELECT * FROM items WHERE characterId = :characterId ORDER BY equipped DESC, name COLLATE NOCASE ASC")
    List<ItemEntity> getItemsForCharacterSync(int characterId);

    @Query("SELECT COALESCE(SUM(weight * quantity), 0.0) FROM items WHERE characterId = :characterId")
    LiveData<Double> getTotalWeightForCharacter(int characterId);

    @Query("SELECT COUNT(*) FROM items WHERE characterId = :characterId")
    LiveData<Integer> getItemCountForCharacter(int characterId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(ItemEntity item);

    @Update
    void update(ItemEntity item);

    @Delete
    void delete(ItemEntity item);

    @Query("UPDATE items SET equipped = :equipped WHERE id = :itemId")
    void setEquipped(int itemId, boolean equipped);

    @Query("UPDATE items SET quantity = :quantity WHERE id = :itemId")
    void setQuantity(int itemId, int quantity);
}
