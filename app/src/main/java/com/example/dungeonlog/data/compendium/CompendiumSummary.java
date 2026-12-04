package com.example.dungeonlog.data.compendium;

import androidx.annotation.NonNull;

/**
 * Lightweight list item displayed in the Compendium browse list and Bookmarks tab.
 */
public final class CompendiumSummary {

    @NonNull
    public final CompendiumCategory category;

    @NonNull
    public final String index;

    @NonNull
    public final String name;

    @NonNull
    public final String subtitle;

    public final boolean cachedOffline;

    public final boolean bookmarked;

    public CompendiumSummary(
            @NonNull CompendiumCategory category,
            @NonNull String index,
            @NonNull String name,
            @NonNull String subtitle,
            boolean cachedOffline,
            boolean bookmarked
    ) {
        this.category = category;
        this.index = index;
        this.name = name;
        this.subtitle = subtitle;
        this.cachedOffline = cachedOffline;
        this.bookmarked = bookmarked;
    }

    @NonNull
    public String storageKey() {
        return category.id + ":" + index;
    }

    @NonNull
    public CompendiumSummary withFlags(boolean newCachedOffline, boolean newBookmarked) {
        return new CompendiumSummary(category, index, name, subtitle, newCachedOffline, newBookmarked);
    }
}
