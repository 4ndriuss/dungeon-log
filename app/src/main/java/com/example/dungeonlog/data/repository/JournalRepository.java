package com.example.dungeonlog.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.dao.JournalDao;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.JournalEntryEntity;

import java.util.List;

public class JournalRepository {

    private final JournalDao journalDao;

    public JournalRepository(@NonNull Application application) {
        DungeonLogDatabase db = DungeonLogDatabase.getInstance(application);
        this.journalDao = db.journalDao();
    }

    public LiveData<List<JournalEntryEntity>> getAllEntries() {
        return journalDao.getAllEntries();
    }

    public LiveData<JournalEntryEntity> getEntryById(int id) {
        return journalDao.getEntryById(id);
    }

    public LiveData<List<JournalEntryEntity>> getEntriesByCategory(@NonNull String category) {
        return journalDao.getEntriesByCategory(category);
    }

    public LiveData<List<JournalEntryEntity>> searchEntries(@NonNull String query) {
        return journalDao.searchEntries(query);
    }

    public LiveData<Integer> getEntryCount() {
        return journalDao.getEntryCount();
    }

    public void insert(@NonNull JournalEntryEntity entry) {
        long now = System.currentTimeMillis();
        if (entry.createdAt <= 0L) {
            entry.createdAt = now;
        }
        entry.updatedAt = now;
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> journalDao.insert(entry));
    }

    public void update(@NonNull JournalEntryEntity entry) {
        entry.updatedAt = System.currentTimeMillis();
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> journalDao.update(entry));
    }

    public void delete(@NonNull JournalEntryEntity entry) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> journalDao.delete(entry));
    }
}
