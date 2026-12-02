package com.example.dungeonlog.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "dice_rolls")
public class DiceRollEntity {

    @PrimaryKey(autoGenerate = true)
    public int id;

    @NonNull
    public String expression = "";

    @NonNull
    public String breakdown = "";

    public int modifier = 0;
    public int total = 0;
    public long rolledAt = System.currentTimeMillis();

    public DiceRollEntity() {
    }

    @Ignore
    public DiceRollEntity(
            @NonNull String expression,
            @NonNull String breakdown,
            int modifier,
            int total
    ) {
        this.expression = expression;
        this.breakdown = breakdown;
        this.modifier = modifier;
        this.total = total;
        this.rolledAt = System.currentTimeMillis();
    }
}
