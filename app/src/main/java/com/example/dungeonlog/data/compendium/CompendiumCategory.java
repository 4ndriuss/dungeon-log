package com.example.dungeonlog.data.compendium;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Categories supported by the DungeonLog 5e SRD Compendium (Codex).
 */
public enum CompendiumCategory {
    BOOKMARKS("bookmarks", null, "Saved"),
    RULES("rules", "rules", "Rules"),
    CONDITIONS("conditions", "conditions", "Conditions"),
    MONSTERS("monsters", "monsters", "Monsters"),
    EQUIPMENT("equipment", "equipment", "Equipment"),
    MAGIC_ITEMS("magic-items", "magic-items", "Magic Items"),
    SPELLS("spells", "spells", "Spells"),
    CLASSES("classes", "classes", "Classes"),
    RACES("races", "races", "Species"),
    SKILLS("skills", "skills", "Skills");

    @NonNull
    public final String id;

    @Nullable
    public final String apiEndpoint;

    @NonNull
    public final String defaultLabel;

    CompendiumCategory(@NonNull String id, @Nullable String apiEndpoint, @NonNull String defaultLabel) {
        this.id = id;
        this.apiEndpoint = apiEndpoint;
        this.defaultLabel = defaultLabel;
    }

    @NonNull
    public static CompendiumCategory fromId(@Nullable String id) {
        if (id == null) {
            return RULES;
        }
        for (CompendiumCategory category : values()) {
            if (category.id.equalsIgnoreCase(id.trim())) {
                return category;
            }
        }
        return RULES;
    }
}
