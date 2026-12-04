package com.example.dungeonlog.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.example.dungeonlog.data.entity.SpellEntity;

import java.util.List;

@Dao
public interface SpellDao {

    @Query("SELECT * FROM spells WHERE characterId = :characterId ORDER BY level ASC, name COLLATE NOCASE ASC")
    LiveData<List<SpellEntity>> getSpellsForCharacter(int characterId);

    @Query("SELECT * FROM spells WHERE characterId = :characterId ORDER BY level ASC, name COLLATE NOCASE ASC")
    List<SpellEntity> getSpellsForCharacterSync(int characterId);

    @Query("SELECT * FROM spells WHERE characterId = :characterId AND prepared = 1 ORDER BY level ASC, name COLLATE NOCASE ASC")
    LiveData<List<SpellEntity>> getPreparedSpellsForCharacter(int characterId);

    @Query("SELECT * FROM spells WHERE characterId = :characterId AND (name LIKE '%' || :query || '%' OR school LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%') ORDER BY level ASC, name COLLATE NOCASE ASC")
    LiveData<List<SpellEntity>> searchSpells(int characterId, String query);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(SpellEntity spell);

    @Update
    void update(SpellEntity spell);

    @Delete
    void delete(SpellEntity spell);

    @Query("UPDATE spells SET prepared = :prepared WHERE id = :spellId")
    void setPrepared(int spellId, boolean prepared);
}
