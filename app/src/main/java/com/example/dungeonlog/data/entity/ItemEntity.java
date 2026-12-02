package com.example.dungeonlog.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "items",
        foreignKeys = @ForeignKey(
                entity = CharacterEntity.class,
                parentColumns = "id",
                childColumns = "characterId",
                onDelete = ForeignKey.CASCADE
        ),
        indices = {@Index("characterId")}
)
public class ItemEntity {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public int characterId;

    @NonNull
    public String name = "";

    public int quantity = 1;
    public double weight = 0.0;
    public boolean equipped = false;

    @NonNull
    public String description = "";

    public ItemEntity() {
    }

    @Ignore
    public ItemEntity(
            int characterId,
            @NonNull String name,
            int quantity,
            double weight,
            boolean equipped,
            @NonNull String description
    ) {
        this.characterId = characterId;
        this.name = name;
        this.quantity = quantity;
        this.weight = weight;
        this.equipped = equipped;
        this.description = description;
    }
}
