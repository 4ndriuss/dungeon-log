package com.example.dungeonlog.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "journal_entries",
        foreignKeys = @ForeignKey(
                entity = CharacterEntity.class,
                parentColumns = "id",
                childColumns = "characterId",
                onDelete = ForeignKey.SET_NULL
        ),
        indices = {@Index("characterId")}
)
public class JournalEntryEntity {

    public static final String CATEGORY_SESSION = "SESSION";
    public static final String CATEGORY_NPC = "NPC";
    public static final String CATEGORY_LOCATION = "LOCATION";
    public static final String CATEGORY_NOTE = "NOTE";

    @PrimaryKey(autoGenerate = true)
    public int id;

    @Nullable
    public Integer characterId;

    @NonNull
    public String title = "";

    @NonNull
    public String content = "";

    @NonNull
    public String category = CATEGORY_SESSION;

    /** Comma-separated tags, e.g. "waterdeep,quest,boss". */
    @NonNull
    public String tags = "";

    public long createdAt = System.currentTimeMillis();
    public long updatedAt = System.currentTimeMillis();

    public JournalEntryEntity() {
    }

    @Ignore
    public JournalEntryEntity(
            @Nullable Integer characterId,
            @NonNull String title,
            @NonNull String content,
            @NonNull String category,
            @NonNull String tags
    ) {
        this.characterId = characterId;
        this.title = title;
        this.content = content;
        this.category = category;
        this.tags = tags;
        long now = System.currentTimeMillis();
        this.createdAt = now;
        this.updatedAt = now;
    }
}
