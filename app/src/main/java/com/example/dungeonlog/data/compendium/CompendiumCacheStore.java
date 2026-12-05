package com.example.dungeonlog.data.compendium;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Local offline disk cache for raw 5e SRD JSON payloads and SharedPreferences store for
 * bookmarked Compendium entries.
 */
public class CompendiumCacheStore {

    public static final String CACHE_DIR_NAME = "compendium_cache";
    public static final String PREFS_NAME = "dungeon_log_compendium_prefs";
    private static final String KEY_BOOKMARKS = "compendium_bookmarks_v1";

    private static final String FIELD_CATEGORY = "category";
    private static final String FIELD_INDEX = "index";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_SUBTITLE = "subtitle";

    private final File cacheDir;
    private final SharedPreferences prefs;
    private final Object fileLock = new Object();
    private final Object bookmarkLock = new Object();

    @Nullable
    private List<BookmarkRecord> cachedBookmarks;
    @Nullable
    private String cachedBookmarksRaw;

    public CompendiumCacheStore(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        this.cacheDir = new File(appContext.getFilesDir(), CACHE_DIR_NAME);
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Nullable
    public String readCategoryJson(@NonNull CompendiumCategory category) {
        return readUtf8(categoryListFile(category));
    }

    public void writeCategoryJson(@NonNull CompendiumCategory category, @NonNull String rawJson) {
        writeUtf8Atomic(categoryListFile(category), rawJson);
    }

    public boolean hasEntryCached(@NonNull CompendiumCategory category, @NonNull String index) {
        synchronized (fileLock) {
            File file = entryFile(category, index);
            return file.exists() && file.isFile() && file.length() > 0;
        }
    }

    @Nullable
    public String readEntryJson(@NonNull CompendiumCategory category, @NonNull String index) {
        return readUtf8(entryFile(category, index));
    }

    public void writeEntryJson(
            @NonNull CompendiumCategory category,
            @NonNull String index,
            @NonNull String rawJson
    ) {
        writeUtf8Atomic(entryFile(category, index), rawJson);
    }

    /**
     * Returns storage keys ({@code category.id + ":" + index}) for all cached entries
     * belonging to the given category.
     */
    @NonNull
    public Set<String> getCachedKeys(@NonNull CompendiumCategory category) {
        synchronized (fileLock) {
            if (!cacheDir.exists() || !cacheDir.isDirectory()) {
                return Collections.emptySet();
            }
            String prefix = "entry_" + sanitizeSegment(category.id) + "_";
            String suffix = ".json";
            File[] files = cacheDir.listFiles();
            if (files == null || files.length == 0) {
                return Collections.emptySet();
            }
            Set<String> keys = new HashSet<>();
            for (File file : files) {
                if (!file.isFile() || file.length() <= 0) {
                    continue;
                }
                String fileName = file.getName();
                if (fileName.startsWith(prefix) && fileName.endsWith(suffix)
                        && fileName.length() > prefix.length() + suffix.length()) {
                    String indexPart = fileName.substring(
                            prefix.length(),
                            fileName.length() - suffix.length()
                    );
                    keys.add(category.id + ":" + indexPart);
                }
            }
            return keys;
        }
    }

    public boolean isBookmarked(@NonNull CompendiumCategory category, @NonNull String index) {
        String key = storageKey(category, index);
        synchronized (bookmarkLock) {
            for (BookmarkRecord record : ensureBookmarksLoadedLocked()) {
                if (key.equals(record.storageKey())) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Toggles the bookmark status of {@code summary} and returns the new bookmarked state.
     */
    public boolean toggleBookmark(@NonNull CompendiumSummary summary) {
        if (summary.category == CompendiumCategory.BOOKMARKS || summary.index.trim().isEmpty()) {
            return false;
        }
        String key = summary.storageKey();
        synchronized (bookmarkLock) {
            List<BookmarkRecord> records = ensureBookmarksLoadedLocked();
            for (int i = 0; i < records.size(); i++) {
                if (key.equals(records.get(i).storageKey())) {
                    records.remove(i);
                    persistBookmarksLocked(records);
                    return false;
                }
            }
            records.add(0, new BookmarkRecord(
                    summary.category,
                    summary.index.trim(),
                    summary.name.trim(),
                    summary.subtitle.trim()
            ));
            persistBookmarksLocked(records);
            return true;
        }
    }

    @NonNull
    public List<CompendiumSummary> getBookmarks() {
        List<BookmarkRecord> snapshot;
        synchronized (bookmarkLock) {
            snapshot = new ArrayList<>(ensureBookmarksLoadedLocked());
        }
        List<CompendiumSummary> result = new ArrayList<>(snapshot.size());
        for (BookmarkRecord record : snapshot) {
            boolean cached = hasEntryCached(record.category, record.index);
            result.add(new CompendiumSummary(
                    record.category,
                    record.index,
                    record.name,
                    record.subtitle,
                    cached,
                    true
            ));
        }
        return result;
    }

    @NonNull
    public Set<String> getBookmarkedKeys() {
        synchronized (bookmarkLock) {
            List<BookmarkRecord> records = ensureBookmarksLoadedLocked();
            if (records.isEmpty()) {
                return Collections.emptySet();
            }
            Set<String> keys = new HashSet<>(records.size());
            for (BookmarkRecord record : records) {
                keys.add(record.storageKey());
            }
            return keys;
        }
    }

    @NonNull
    private File categoryListFile(@NonNull CompendiumCategory category) {
        return new File(cacheDir, "list_" + sanitizeSegment(category.id) + ".json");
    }

    @NonNull
    private File entryFile(@NonNull CompendiumCategory category, @NonNull String index) {
        return new File(
                cacheDir,
                "entry_" + sanitizeSegment(category.id) + "_" + sanitizeSegment(index) + ".json"
        );
    }

    @Nullable
    private String readUtf8(@NonNull File file) {
        synchronized (fileLock) {
            if (!file.exists() || !file.isFile()) {
                return null;
            }
            try (FileInputStream fis = new FileInputStream(file);
                 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = fis.read(buffer)) != -1) {
                    baos.write(buffer, 0, read);
                }
                String content = baos.toString(StandardCharsets.UTF_8.name());
                return content.trim().isEmpty() ? null : content;
            } catch (IOException ignored) {
                return null;
            }
        }
    }

    private void writeUtf8Atomic(@NonNull File target, @NonNull String content) {
        synchronized (fileLock) {
            if (!cacheDir.exists() && !cacheDir.mkdirs()) {
                return;
            }
            File temp = new File(cacheDir, target.getName() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(temp);
                 OutputStreamWriter writer = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
                writer.write(content);
                writer.flush();
                fos.getFD().sync();
            } catch (IOException ignored) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
                return;
            }
            if (!temp.renameTo(target)) {
                if (target.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    target.delete();
                }
                if (!temp.renameTo(target)) {
                    //noinspection ResultOfMethodCallIgnored
                    temp.delete();
                }
            }
        }
    }

    @NonNull
    private List<BookmarkRecord> ensureBookmarksLoadedLocked() {
        String raw = prefs.getString(KEY_BOOKMARKS, null);
        if (cachedBookmarks != null && Objects.equals(raw, cachedBookmarksRaw)) {
            return cachedBookmarks;
        }
        List<BookmarkRecord> loaded = new ArrayList<>();
        if (raw != null && !raw.trim().isEmpty()) {
            try {
                JsonElement root = JsonParser.parseString(raw);
                if (root != null && root.isJsonArray()) {
                    JsonArray array = root.getAsJsonArray();
                    Set<String> seen = new HashSet<>();
                    for (JsonElement element : array) {
                        if (element == null || !element.isJsonObject()) {
                            continue;
                        }
                        JsonObject obj = element.getAsJsonObject();
                        String categoryId = readString(obj, FIELD_CATEGORY);
                        String index = readString(obj, FIELD_INDEX);
                        String name = readString(obj, FIELD_NAME);
                        String subtitle = readString(obj, FIELD_SUBTITLE);
                        if (categoryId.isEmpty() || index.isEmpty() || name.isEmpty()) {
                            continue;
                        }
                        CompendiumCategory category = CompendiumCategory.fromId(categoryId);
                        if (category == CompendiumCategory.BOOKMARKS) {
                            continue;
                        }
                        String key = storageKey(category, index);
                        if (seen.add(key)) {
                            loaded.add(new BookmarkRecord(
                                    category,
                                    index,
                                    name,
                                    subtitle.isEmpty() ? category.defaultLabel : subtitle
                            ));
                        }
                    }
                }
            } catch (RuntimeException ignored) {
                // Recover gracefully from corrupted preference data
            }
        }
        cachedBookmarks = loaded;
        cachedBookmarksRaw = raw;
        return cachedBookmarks;
    }

    private void persistBookmarksLocked(@NonNull List<BookmarkRecord> records) {
        JsonArray array = new JsonArray();
        for (BookmarkRecord record : records) {
            JsonObject obj = new JsonObject();
            obj.addProperty(FIELD_CATEGORY, record.category.id);
            obj.addProperty(FIELD_INDEX, record.index);
            obj.addProperty(FIELD_NAME, record.name);
            obj.addProperty(FIELD_SUBTITLE, record.subtitle);
            array.add(obj);
        }
        String serialized = array.toString();
        cachedBookmarksRaw = serialized;
        prefs.edit().putString(KEY_BOOKMARKS, serialized).apply();
    }

    @NonNull
    private static String readString(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
            return "";
        }
        try {
            return el.getAsString().trim();
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    @NonNull
    private static String storageKey(@NonNull CompendiumCategory category, @NonNull String index) {
        return category.id + ":" + index.trim();
    }

    @NonNull
    static String sanitizeSegment(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "unknown";
        }
        String cleaned = raw.trim().toLowerCase(Locale.US).replaceAll("[^a-z0-9._-]", "_");
        while (cleaned.contains("..")) {
            cleaned = cleaned.replace("..", "_");
        }
        return cleaned.isEmpty() ? "unknown" : cleaned;
    }

    private static final class BookmarkRecord {
        @NonNull final CompendiumCategory category;
        @NonNull final String index;
        @NonNull final String name;
        @NonNull final String subtitle;

        BookmarkRecord(
                @NonNull CompendiumCategory category,
                @NonNull String index,
                @NonNull String name,
                @NonNull String subtitle
        ) {
            this.category = category;
            this.index = index;
            this.name = name;
            this.subtitle = subtitle;
        }

        @NonNull
        String storageKey() {
            return category.id + ":" + index;
        }
    }
}
