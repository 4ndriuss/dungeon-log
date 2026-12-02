package com.example.dungeonlog.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "characters")
public class CharacterEntity {

    @PrimaryKey(autoGenerate = true)
    public int id;

    @NonNull
    public String name = "";

    @NonNull
    public String species = "";

    @NonNull
    public String characterClass = "";

    @NonNull
    public String background = "";

    public int level = 1;
    public int currentHp = 10;
    public int maxHp = 10;
    public int tempHp = 0;
    public int armorClass = 10;
    public int initiative = 0;
    public int speed = 30;
    public int proficiencyBonus = 2;

    public int strength = 10;
    public int dexterity = 10;
    public int constitution = 10;
    public int intelligence = 10;
    public int wisdom = 10;
    public int charisma = 10;

    public int hitDiceTotal = 1;
    public int hitDiceUsed = 0;

    /** Comma-separated active conditions, e.g. "Poisoned,Prone". */
    @NonNull
    public String conditions = "";

    /** Comma-separated proficient saving throws, e.g. "STR,CON". */
    @NonNull
    public String proficientSaves = "";

    /** Comma-separated proficient skills, e.g. "Athletics,Perception". */
    @NonNull
    public String proficientSkills = "";

    /** 9 comma-separated integers (levels 1..9) for max spell slots. */
    @NonNull
    public String spellSlotsMax = "0,0,0,0,0,0,0,0,0";

    /** 9 comma-separated integers (levels 1..9) for used spell slots. */
    @NonNull
    public String spellSlotsUsed = "0,0,0,0,0,0,0,0,0";

    public int cp = 0;
    public int sp = 0;
    public int ep = 0;
    public int gp = 0;
    public int pp = 0;

    public long updatedAt = System.currentTimeMillis();

    public CharacterEntity() {
    }

    @Ignore
    public CharacterEntity(
            @NonNull String name,
            @NonNull String species,
            @NonNull String characterClass,
            @NonNull String background,
            int level,
            int currentHp,
            int maxHp,
            int armorClass
    ) {
        this.name = name;
        this.species = species;
        this.characterClass = characterClass;
        this.background = background;
        this.level = level;
        this.currentHp = currentHp;
        this.maxHp = maxHp;
        this.armorClass = armorClass;
        this.hitDiceTotal = Math.max(1, level);
        this.updatedAt = System.currentTimeMillis();
    }
}
