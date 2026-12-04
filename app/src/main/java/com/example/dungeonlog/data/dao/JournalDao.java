package com.example.dungeonlog.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.example.dungeonlog.data.entity.JournalEntryEntity;

import java.util.List;

@Dao
public interface JournalDao {

    @Query("SELECT * FROM journal_entries ORDER BY updatedAt DESC, id DESC")
    LiveData<List<JournalEntryEntity>> getAllEntries();

    @Query("SELECT * FROM journal_entries WHERE characterId = :characterId ORDER BY updatedAt DESC, id DESC")
    List<JournalEntryEntity> getEntriesForCharacterSync(int characterId);

    @Query("SELECT * FROM journal_entries WHERE id = :id LIMIT 1")
    LiveData<JournalEntryEntity> getEntryById(int id);

    @Query("SELECT * FROM journal_entries WHERE category = :category ORDER BY updatedAt DESC, id DESC")
    LiveData<List<JournalEntryEntity>> getEntriesByCategory(String category);

    @Query("SELECT * FROM journal_entries WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' OR tags LIKE '%' || :query || '%' ORDER BY updatedAt DESC, id DESC")
    LiveData<List<JournalEntryEntity>> searchEntries(String query);

    @Query("SELECT COUNT(*) FROM journal_entries")
    LiveData<Integer> getEntryCount();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(JournalEntryEntity entry);

    @Update
    void update(JournalEntryEntity entry);

    @Delete
    void delete(JournalEntryEntity entry);
}
