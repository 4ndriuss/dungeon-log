package com.example.dungeonlog.data.database;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.example.dungeonlog.data.dao.CharacterDao;
import com.example.dungeonlog.data.dao.DiceRollDao;
import com.example.dungeonlog.data.dao.ItemDao;
import com.example.dungeonlog.data.dao.JournalDao;
import com.example.dungeonlog.data.dao.SpellDao;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(
        entities = {
                CharacterEntity.class,
                ItemEntity.class,
                SpellEntity.class,
                JournalEntryEntity.class,
                DiceRollEntity.class
        },
        version = 1,
        exportSchema = false
)
public abstract class DungeonLogDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "dungeon_log.db";
    private static final int NUMBER_OF_THREADS = 4;

    public static final ExecutorService databaseWriteExecutor =
            Executors.newFixedThreadPool(NUMBER_OF_THREADS);

    private static volatile DungeonLogDatabase INSTANCE;

    public abstract CharacterDao characterDao();

    public abstract ItemDao itemDao();

    public abstract SpellDao spellDao();

    public abstract JournalDao journalDao();

    public abstract DiceRollDao diceRollDao();

    public static DungeonLogDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (DungeonLogDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    DungeonLogDatabase.class,
                                    DATABASE_NAME
                            )
                            .fallbackToDestructiveMigration(true)
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
