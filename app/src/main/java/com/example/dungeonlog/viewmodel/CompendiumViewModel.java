package com.example.dungeonlog.viewmodel;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.dungeonlog.data.compendium.CompendiumCategory;
import com.example.dungeonlog.data.compendium.CompendiumRepository;
import com.example.dungeonlog.data.compendium.CompendiumSummary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

public class CompendiumViewModel extends AndroidViewModel {

    public static final class UiState {
        public final boolean loading;
        @Nullable
        public final String error;
        @NonNull
        public final CompendiumCategory selectedCategory;
        @NonNull
        public final String searchQuery;
        @NonNull
        public final List<CompendiumSummary> items;
        public final int totalCount;

        public UiState(
                boolean loading,
                @Nullable String error,
                @NonNull CompendiumCategory selectedCategory,
                @NonNull String searchQuery,
                @NonNull List<CompendiumSummary> items,
                int totalCount
        ) {
            this.loading = loading;
            this.error = error;
            this.selectedCategory = selectedCategory;
            this.searchQuery = searchQuery;
            this.items = Collections.unmodifiableList(new ArrayList<>(items));
            this.totalCount = totalCount;
        }
    }

    private final CompendiumRepository repository;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>();
    private final AtomicInteger loadGeneration = new AtomicInteger(0);

    @NonNull
    private CompendiumCategory selectedCategory = CompendiumCategory.RULES;
    @NonNull
    private String searchQuery = "";
    @NonNull
    private List<CompendiumSummary> currentSourceItems = new ArrayList<>();
    private boolean loading = false;
    @Nullable
    private String error = null;
    private volatile boolean cleared = false;

    public CompendiumViewModel(@NonNull Application application) {
        super(application);
        this.repository = new CompendiumRepository(application);
        loadSelectedCategory(false);
    }

    @NonNull
    public LiveData<UiState> getUiState() {
        return uiState;
    }

    public void selectCategory(@NonNull CompendiumCategory category) {
        if (category == selectedCategory) {
            if (category == CompendiumCategory.BOOKMARKS) {
                refreshBookmarksIfSelected();
            }
            return;
        }
        selectedCategory = category;
        currentSourceItems = new ArrayList<>();
        error = null;
        loadSelectedCategory(false);
    }

    public void refreshCurrentCategory() {
        loadSelectedCategory(true);
    }

    public void setSearchQuery(@Nullable String query) {
        String normalized = query == null ? "" : query;
        if (normalized.equals(this.searchQuery)) {
            return;
        }
        this.searchQuery = normalized;
        emitState();
    }

    public void toggleBookmark(@NonNull CompendiumSummary summary) {
        boolean nowBookmarked = repository.toggleBookmark(summary);
        if (selectedCategory == CompendiumCategory.BOOKMARKS) {
            currentSourceItems = new ArrayList<>(repository.getBookmarks());
        } else {
            String targetKey = summary.storageKey();
            List<CompendiumSummary> updated = new ArrayList<>(currentSourceItems.size());
            for (CompendiumSummary item : currentSourceItems) {
                if (item.storageKey().equals(targetKey)) {
                    updated.add(item.withFlags(item.cachedOffline, nowBookmarked));
                } else {
                    updated.add(item);
                }
            }
            currentSourceItems = updated;
        }
        emitState();
    }

    public void refreshBookmarksIfSelected() {
        if (selectedCategory != CompendiumCategory.BOOKMARKS) {
            return;
        }
        loadGeneration.incrementAndGet();
        currentSourceItems = new ArrayList<>(repository.getBookmarks());
        loading = false;
        error = null;
        emitState();
    }

    public void syncVisibleItemsOnResume() {
        if (selectedCategory == CompendiumCategory.BOOKMARKS) {
            refreshBookmarksIfSelected();
            return;
        }
        if (loading || error != null || currentSourceItems.isEmpty()) {
            return;
        }

        boolean changed = false;
        List<CompendiumSummary> synced = new ArrayList<>(currentSourceItems.size());
        for (CompendiumSummary item : currentSourceItems) {
            boolean bookmarked = repository.isBookmarked(item.category, item.index);
            if (bookmarked != item.bookmarked) {
                synced.add(item.withFlags(item.cachedOffline, bookmarked));
                changed = true;
            } else {
                synced.add(item);
            }
        }
        if (changed) {
            currentSourceItems = synced;
            emitState();
        }

        final int gen = loadGeneration.incrementAndGet();
        final CompendiumCategory categorySnapshot = selectedCategory;
        repository.loadCategory(categorySnapshot, false, new CompendiumRepository.Callback<List<CompendiumSummary>>() {
            @Override
            public void onSuccess(@NonNull List<CompendiumSummary> result) {
                runOnMain(() -> {
                    if (cleared || gen != loadGeneration.get() || selectedCategory != categorySnapshot) {
                        return;
                    }
                    if (!result.isEmpty()) {
                        currentSourceItems = new ArrayList<>(result);
                        emitState();
                    }
                });
            }

            @Override
            public void onError(@NonNull String message) {
                // Keep already loaded items during silent resume reconciliation.
            }
        });
    }

    private void loadSelectedCategory(boolean forceRefresh) {
        final int gen = loadGeneration.incrementAndGet();
        final CompendiumCategory categorySnapshot = selectedCategory;

        if (categorySnapshot == CompendiumCategory.BOOKMARKS) {
            currentSourceItems = new ArrayList<>(repository.getBookmarks());
            loading = false;
            error = null;
            emitState();
            return;
        }

        loading = true;
        error = null;
        emitState();

        repository.loadCategory(categorySnapshot, forceRefresh, new CompendiumRepository.Callback<List<CompendiumSummary>>() {
            @Override
            public void onSuccess(@NonNull List<CompendiumSummary> result) {
                runOnMain(() -> {
                    if (cleared || gen != loadGeneration.get() || selectedCategory != categorySnapshot) {
                        return;
                    }
                    currentSourceItems = new ArrayList<>(result);
                    loading = false;
                    error = null;
                    emitState();
                });
            }

            @Override
            public void onError(@NonNull String message) {
                runOnMain(() -> {
                    if (cleared || gen != loadGeneration.get() || selectedCategory != categorySnapshot) {
                        return;
                    }
                    currentSourceItems = new ArrayList<>();
                    loading = false;
                    error = message;
                    emitState();
                });
            }
        });
    }

    private void emitState() {
        List<CompendiumSummary> filtered = filterSummaries(currentSourceItems, searchQuery);
        uiState.setValue(new UiState(
                loading,
                error,
                selectedCategory,
                searchQuery,
                filtered,
                currentSourceItems.size()
        ));
    }

    private void runOnMain(@NonNull Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            mainHandler.post(action);
        }
    }

    @NonNull
    public static List<CompendiumSummary> filterSummaries(
            @Nullable List<CompendiumSummary> source,
            @Nullable String query
    ) {
        List<CompendiumSummary> result = new ArrayList<>();
        if (source == null || source.isEmpty()) {
            return result;
        }
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.US);
        if (normalizedQuery.isEmpty()) {
            for (CompendiumSummary summary : source) {
                if (summary != null) {
                    result.add(summary);
                }
            }
            return result;
        }

        for (CompendiumSummary summary : source) {
            if (summary == null) {
                continue;
            }
            boolean matchName = summary.name.toLowerCase(Locale.US).contains(normalizedQuery);
            boolean matchSubtitle = summary.subtitle.toLowerCase(Locale.US).contains(normalizedQuery);
            boolean matchCategory = summary.category.defaultLabel.toLowerCase(Locale.US).contains(normalizedQuery);
            if (matchName || matchSubtitle || matchCategory) {
                result.add(summary);
            }
        }
        return result;
    }

    @Override
    protected void onCleared() {
        cleared = true;
        loadGeneration.incrementAndGet();
        mainHandler.removeCallbacksAndMessages(null);
        repository.shutdown();
    }
}
