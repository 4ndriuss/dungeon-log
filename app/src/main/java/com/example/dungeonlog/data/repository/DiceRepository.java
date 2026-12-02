package com.example.dungeonlog.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.dao.DiceRollDao;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.DiceRollEntity;

import java.util.List;

public class DiceRepository {

    public static final int DEFAULT_HISTORY_LIMIT = 50;

    private final DiceRollDao diceRollDao;

    public DiceRepository(@NonNull Application application) {
        DungeonLogDatabase db = DungeonLogDatabase.getInstance(application);
        this.diceRollDao = db.diceRollDao();
    }

    public LiveData<List<DiceRollEntity>> getRecentRolls() {
        return diceRollDao.getRecentRolls(DEFAULT_HISTORY_LIMIT);
    }

    public LiveData<List<DiceRollEntity>> getRecentRolls(int limit) {
        return diceRollDao.getRecentRolls(Math.max(1, limit));
    }

    public void insert(@NonNull DiceRollEntity roll) {
        if (roll.rolledAt <= 0L) {
            roll.rolledAt = System.currentTimeMillis();
        }
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> diceRollDao.insert(roll));
    }

    public void clearAll() {
        DungeonLogDatabase.databaseWriteExecutor.execute(diceRollDao::clearAll);
    }
}
