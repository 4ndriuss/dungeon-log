package com.example.dungeonlog.data.compendium;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Response;
import retrofit2.Retrofit;

/**
 * Offline-first repository for the 5e SRD Compendium backed by
 * {@code https://www.dnd5eapi.co/api/2014/}, local JSON disk cache, and SharedPreferences
 * bookmarks. All {@link Callback} results are delivered on the Android main thread.
 */
public class CompendiumRepository {

    public static final String BASE_URL = "https://www.dnd5eapi.co/";

    private static volatile CompendiumApiService sharedApiService;

    private final CompendiumApiService apiService;
    private final CompendiumCacheStore cacheStore;
    private final ExecutorService executor;
    private final Handler mainHandler;

    public interface Callback<T> {
        void onSuccess(@NonNull T result);
        void onError(@NonNull String message);
    }

    public CompendiumRepository(@NonNull Context context) {
        this(
                getOrCreateApiService(),
                new CompendiumCacheStore(context.getApplicationContext()),
                Executors.newFixedThreadPool(2),
                new Handler(Looper.getMainLooper())
        );
    }

    CompendiumRepository(
            @NonNull CompendiumApiService apiService,
            @NonNull CompendiumCacheStore cacheStore,
            @NonNull ExecutorService executor,
            @NonNull Handler mainHandler
    ) {
        this.apiService = apiService;
        this.cacheStore = cacheStore;
        this.executor = executor;
        this.mainHandler = mainHandler;
    }

    public void loadCategory(
            @NonNull CompendiumCategory category,
            boolean forceRefresh,
            @NonNull Callback<List<CompendiumSummary>> callback
    ) {
        if (category == CompendiumCategory.BOOKMARKS) {
            postSuccess(callback, cacheStore.getBookmarks());
            return;
        }
        String endpoint = category.apiEndpoint;
        if (endpoint == null || endpoint.trim().isEmpty()) {
            postError(callback, "Unsupported compendium category.");
            return;
        }

        executeTask(() -> {
            String cachedJson = cacheStore.readCategoryJson(category);
            boolean hasValidCache = CompendiumJsonParser.isValidJsonObject(cachedJson);
            if (!forceRefresh && hasValidCache) {
                List<CompendiumSummary> parsed = parseCategoryWithFlags(category, cachedJson);
                postSuccess(callback, parsed);
                return;
            }

            try {
                Response<ResponseBody> response = apiService.getCategoryList(endpoint).execute();
                String rawJson = extractBodyString(response);
                if (response.isSuccessful() && CompendiumJsonParser.isValidJsonObject(rawJson)) {
                    cacheStore.writeCategoryJson(category, rawJson);
                    List<CompendiumSummary> parsed = parseCategoryWithFlags(category, rawJson);
                    postSuccess(callback, parsed);
                    return;
                }
                if (hasValidCache) {
                    postSuccess(callback, parseCategoryWithFlags(category, cachedJson));
                    return;
                }
                postError(callback, buildHttpErrorMessage(category.defaultLabel, response.code()));
            } catch (IOException e) {
                if (hasValidCache) {
                    postSuccess(callback, parseCategoryWithFlags(category, cachedJson));
                    return;
                }
                postError(
                        callback,
                        "Unable to load " + category.defaultLabel
                                + " offline. Connect to the internet and try again."
                );
            }
        });
    }

    public void loadEntry(
            @NonNull CompendiumCategory category,
            @NonNull String index,
            boolean forceRefresh,
            @NonNull Callback<CompendiumEntry> callback
    ) {
        String endpoint = category.apiEndpoint;
        String normalizedIndex = index.trim();
        if (endpoint == null || endpoint.trim().isEmpty() || normalizedIndex.isEmpty()) {
            postError(callback, "Invalid compendium entry requested.");
            return;
        }

        executeTask(() -> {
            String cachedJson = cacheStore.readEntryJson(category, normalizedIndex);
            boolean hasValidCache = CompendiumJsonParser.isValidJsonObject(cachedJson);
            if (!forceRefresh && hasValidCache) {
                CompendiumEntry entry = CompendiumJsonParser.parseEntry(category, cachedJson, true);
                postSuccess(callback, entry);
                return;
            }

            try {
                Response<ResponseBody> response =
                        apiService.getEntryDetail(endpoint, normalizedIndex).execute();
                String rawJson = extractBodyString(response);
                if (response.isSuccessful() && CompendiumJsonParser.isValidJsonObject(rawJson)) {
                    cacheStore.writeEntryJson(category, normalizedIndex, rawJson);
                    CompendiumEntry entry =
                            CompendiumJsonParser.parseEntry(category, rawJson, false);
                    postSuccess(callback, entry);
                    return;
                }
                if (hasValidCache) {
                    CompendiumEntry entry =
                            CompendiumJsonParser.parseEntry(category, cachedJson, true);
                    postSuccess(callback, entry);
                    return;
                }
                postError(callback, buildHttpErrorMessage("entry", response.code()));
            } catch (IOException e) {
                if (hasValidCache) {
                    CompendiumEntry entry =
                            CompendiumJsonParser.parseEntry(category, cachedJson, true);
                    postSuccess(callback, entry);
                    return;
                }
                postError(
                        callback,
                        "Unable to load this entry offline. Connect to the internet and try again."
                );
            }
        });
    }

    public boolean isBookmarked(@NonNull CompendiumCategory category, @NonNull String index) {
        return cacheStore.isBookmarked(category, index);
    }

    public boolean toggleBookmark(@NonNull CompendiumSummary summary) {
        return cacheStore.toggleBookmark(summary);
    }

    @NonNull
    public List<CompendiumSummary> getBookmarks() {
        return cacheStore.getBookmarks();
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    @NonNull
    private List<CompendiumSummary> parseCategoryWithFlags(
            @NonNull CompendiumCategory category,
            @NonNull String rawJson
    ) {
        Set<String> cachedKeys = cacheStore.getCachedKeys(category);
        Set<String> bookmarkedKeys = cacheStore.getBookmarkedKeys();
        return CompendiumJsonParser.parseCategoryList(
                category,
                rawJson,
                cachedKeys,
                bookmarkedKeys
        );
    }

    private void executeTask(@NonNull Runnable task) {
        if (executor.isShutdown()) {
            return;
        }
        try {
            executor.execute(task);
        } catch (RejectedExecutionException ignored) {
            // Repository was shut down concurrently
        }
    }

    private <T> void postSuccess(@NonNull Callback<T> callback, @NonNull T result) {
        mainHandler.post(() -> callback.onSuccess(result));
    }

    private void postError(@NonNull Callback<?> callback, @NonNull String message) {
        mainHandler.post(() -> callback.onError(message));
    }

    @Nullable
    private static String extractBodyString(@NonNull Response<ResponseBody> response)
            throws IOException {
        try (ResponseBody body = response.body()) {
            return body == null ? null : body.string();
        }
    }

    @NonNull
    private static String buildHttpErrorMessage(@NonNull String target, int statusCode) {
        if (statusCode == 404) {
            return String.format(Locale.US, "Compendium %s was not found.", target);
        }
        return String.format(
                Locale.US,
                "Unable to load %s (HTTP %d). Please try again.",
                target,
                statusCode
        );
    }

    @NonNull
    private static CompendiumApiService getOrCreateApiService() {
        CompendiumApiService service = sharedApiService;
        if (service == null) {
            synchronized (CompendiumRepository.class) {
                service = sharedApiService;
                if (service == null) {
                    OkHttpClient client = new OkHttpClient.Builder()
                            .connectTimeout(8, TimeUnit.SECONDS)
                            .readTimeout(12, TimeUnit.SECONDS)
                            .build();
                    Retrofit retrofit = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
                            .client(client)
                            .build();
                    service = retrofit.create(CompendiumApiService.class);
                    sharedApiService = service;
                }
            }
        }
        return service;
    }
}
