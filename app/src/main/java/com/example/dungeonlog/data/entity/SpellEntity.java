package com.example.dungeonlog.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "spells",
        foreignKeys = @ForeignKey(
                entity = CharacterEntity.class,
                parentColumns = "id",
                childColumns = "characterId",
                onDelete = ForeignKey.CASCADE
        ),
        indices = {@Index("characterId")}
)
public class SpellEntity {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public int characterId;

    @NonNull
    public String name = "";

    /** 0 = Cantrip, 1..9 = Spell Level. */
    public int level = 0;

    @NonNull
    public String school = "";

    @NonNull
    public String castingTime = "";

    @NonNull
    public String range = "";

    @NonNull
    public String duration = "";

    @NonNull
    public String components = "";

    @NonNull
    public String description = "";

    public boolean prepared = false;

    public SpellEntity() {
    }

    @Ignore
    public SpellEntity(
            int characterId,
            @NonNull String name,
            int level,
            @NonNull String school,
            @NonNull String castingTime,
            @NonNull String range,
            @NonNull String duration,
            @NonNull String components,
            @NonNull String description,
            boolean prepared
    ) {
        this.characterId = characterId;
        this.name = name;
        this.level = level;
        this.school = school;
        this.castingTime = castingTime;
        this.range = range;
        this.duration = duration;
        this.components = components;
        this.description = description;
        this.prepared = prepared;
    }
}
