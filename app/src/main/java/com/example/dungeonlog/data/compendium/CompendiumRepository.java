package com.example.dungeonlog.data.compendium;

import android.content.Context;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Offline-first repository contract for the 5e SRD Compendium.
 * Full Retrofit + disk-cache + bookmarks implementation is provided by Track 1.
 */
public class CompendiumRepository {

    public interface Callback<T> {
        void onSuccess(@NonNull T result);
        void onError(@NonNull String message);
    }

    public CompendiumRepository(@NonNull Context context) {
        // Replaced by full implementation in Track 1
    }

    public void loadCategory(
            @NonNull CompendiumCategory category,
            boolean forceRefresh,
            @NonNull Callback<List<CompendiumSummary>> callback
    ) {
        callback.onSuccess(new ArrayList<>());
    }

    public void loadEntry(
            @NonNull CompendiumCategory category,
            @NonNull String index,
            boolean forceRefresh,
            @NonNull Callback<CompendiumEntry> callback
    ) {
        callback.onError("Compendium data layer pending merge");
    }

    public boolean isBookmarked(@NonNull CompendiumCategory category, @NonNull String index) {
        return false;
    }

    public boolean toggleBookmark(@NonNull CompendiumSummary summary) {
        return false;
    }

    @NonNull
    public List<CompendiumSummary> getBookmarks() {
        return new ArrayList<>();
    }

    public void shutdown() {
        // Replaced by full implementation in Track 1
    }
}
