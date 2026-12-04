package com.example.dungeonlog.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.example.dungeonlog.data.entity.CharacterEntity;

import java.util.List;

@Dao
public interface CharacterDao {

    @Query("SELECT * FROM characters ORDER BY updatedAt DESC, id DESC")
    LiveData<List<CharacterEntity>> getAllCharacters();

    @Query("SELECT * FROM characters ORDER BY updatedAt DESC, id DESC")
    List<CharacterEntity> getAllCharactersSync();

    @Query("SELECT * FROM characters WHERE id = :id LIMIT 1")
    LiveData<CharacterEntity> getCharacterById(int id);

    @Query("SELECT * FROM characters WHERE id = :id LIMIT 1")
    CharacterEntity getCharacterByIdSync(int id);

    @Query("SELECT COUNT(*) FROM characters")
    LiveData<Integer> getCharacterCount();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(CharacterEntity character);

    @Update
    void update(CharacterEntity character);

    @Delete
    void delete(CharacterEntity character);

    @Query("UPDATE characters SET currentHp = :currentHp, tempHp = :tempHp, updatedAt = :updatedAt WHERE id = :id")
    void updateHp(int id, int currentHp, int tempHp, long updatedAt);

    @Query("UPDATE characters SET hitDiceUsed = :hitDiceUsed, updatedAt = :updatedAt WHERE id = :id")
    void updateHitDice(int id, int hitDiceUsed, long updatedAt);

    @Query("UPDATE characters SET conditions = :conditions, updatedAt = :updatedAt WHERE id = :id")
    void updateConditions(int id, String conditions, long updatedAt);

    @Query("UPDATE characters SET spellSlotsMax = :spellSlotsMax, spellSlotsUsed = :spellSlotsUsed, updatedAt = :updatedAt WHERE id = :id")
    void updateSpellSlots(int id, String spellSlotsMax, String spellSlotsUsed, long updatedAt);

    @Query("UPDATE characters SET cp = :cp, sp = :sp, ep = :ep, gp = :gp, pp = :pp, updatedAt = :updatedAt WHERE id = :id")
    void updateCurrency(int id, int cp, int sp, int ep, int gp, int pp, long updatedAt);
}
