package com.example.dungeonlog.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.dungeonlog.data.entity.DiceRollEntity;

import java.util.List;

@Dao
public interface DiceRollDao {

    @Query("SELECT * FROM dice_rolls ORDER BY rolledAt DESC, id DESC LIMIT :limit")
    LiveData<List<DiceRollEntity>> getRecentRolls(int limit);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(DiceRollEntity roll);

    @Query("DELETE FROM dice_rolls")
    void clearAll();
}
