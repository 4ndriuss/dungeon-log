package com.example.dungeonlog.data.combat;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SharedPreferences-backed persistence for per-character {@link ClassFeatureCounter} items,
 * plus pure-Java recharge helpers for Short Rest and Long Rest.
 */
public class ClassFeatureStore {

    public static final String PREFS_NAME = "dungeon_log_class_features_prefs";
    private static final String KEY_PREFIX = "class_features_char_";
    private static final String KEY_INIT_PREFIX = "class_features_init_char_";
    private static final String FORMAT_VERSION = "v1";
    private static final String CHARSET_UTF8 = "UTF-8";

    public static final class RechargeResult {
        @NonNull public final List<ClassFeatureCounter> updated;
        public final int rechargedCount;

        public RechargeResult(@NonNull List<ClassFeatureCounter> updated, int rechargedCount) {
            this.updated = Collections.unmodifiableList(new ArrayList<>(updated));
            this.rechargedCount = rechargedCount;
        }
    }

    private final SharedPreferences prefs;

    public ClassFeatureStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isInitialized(int characterId) {
        return characterId > 0 && prefs.getBoolean(KEY_INIT_PREFIX + characterId, false);
    }

    @NonNull
    public List<ClassFeatureCounter> load(int characterId) {
        if (characterId <= 0) {
            return Collections.emptyList();
        }
        return deserialize(prefs.getString(KEY_PREFIX + characterId, ""));
    }

    @NonNull
    public List<ClassFeatureCounter> loadOrSeedDefaults(
            int characterId,
            @Nullable String characterClass,
            int level
    ) {
        if (characterId <= 0) {
            return Collections.emptyList();
        }
        if (!isInitialized(characterId)) {
            List<ClassFeatureCounter> defaults =
                    ClassFeatureCounter.suggestedDefaultsForClass(characterClass, level);
            save(characterId, defaults);
            return defaults;
        }
        return load(characterId);
    }

    public void save(int characterId, @NonNull List<ClassFeatureCounter> counters) {
        if (characterId <= 0) {
            return;
        }
        prefs.edit()
                .putBoolean(KEY_INIT_PREFIX + characterId, true)
                .putString(KEY_PREFIX + characterId, serialize(counters))
                .apply();
    }

    @NonNull
    public static RechargeResult rechargeForShortRest(@NonNull List<ClassFeatureCounter> current) {
        List<ClassFeatureCounter> next = new ArrayList<>(current.size());
        int recharged = 0;
        for (ClassFeatureCounter counter : current) {
            if (counter.rechargesOnShortRest() && counter.needsRecharge()) {
                next.add(counter.resetToMax());
                recharged++;
            } else {
                next.add(counter);
            }
        }
        return new RechargeResult(next, recharged);
    }

    @NonNull
    public static RechargeResult rechargeForLongRest(@NonNull List<ClassFeatureCounter> current) {
        List<ClassFeatureCounter> next = new ArrayList<>(current.size());
        int recharged = 0;
        for (ClassFeatureCounter counter : current) {
            if (counter.rechargesOnLongRest() && counter.needsRecharge()) {
                next.add(counter.resetToMax());
                recharged++;
            } else {
                next.add(counter);
            }
        }
        return new RechargeResult(next, recharged);
    }

    @NonNull
    public static String serialize(@NonNull List<ClassFeatureCounter> counters) {
        StringBuilder sb = new StringBuilder();
        sb.append(FORMAT_VERSION);
        for (ClassFeatureCounter c : counters) {
            sb.append('\n')
                    .append(encodeToken(c.id))
                    .append('|')
                    .append(encodeToken(c.name))
                    .append('|')
                    .append(c.maxUses)
                    .append('|')
                    .append(c.remainingUses)
                    .append('|')
                    .append(c.resetType.name());
        }
        return sb.toString();
    }

    @NonNull
    public static List<ClassFeatureCounter> deserialize(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] lines = raw.split("\n", -1);
        if (lines.length == 0 || !FORMAT_VERSION.equals(lines[0].trim())) {
            return Collections.emptyList();
        }
        List<ClassFeatureCounter> result = new ArrayList<>(Math.max(0, lines.length - 1));
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            if (parts.length != 5) {
                continue;
            }
            try {
                String id = decodeToken(parts[0]);
                String name = decodeToken(parts[1]);
                int maxUses = Integer.parseInt(parts[2]);
                int remaining = Integer.parseInt(parts[3]);
                ClassFeatureCounter.ResetType reset = parseResetType(parts[4]);
                result.add(new ClassFeatureCounter(id, name, maxUses, remaining, reset));
            } catch (IllegalArgumentException ignored) {
                // Skip malformed entry safely
            }
        }
        return Collections.unmodifiableList(result);
    }

    @NonNull
    private static ClassFeatureCounter.ResetType parseResetType(@Nullable String raw) {
        if (raw == null) {
            return ClassFeatureCounter.ResetType.LONG_REST;
        }
        try {
            return ClassFeatureCounter.ResetType.valueOf(raw.trim());
        } catch (IllegalArgumentException ignored) {
            return ClassFeatureCounter.ResetType.LONG_REST;
        }
    }

    @NonNull
    private static String encodeToken(@NonNull String value) {
        try {
            return URLEncoder.encode(value, CHARSET_UTF8);
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError("UTF-8 is always supported", e);
        }
    }

    @NonNull
    private static String decodeToken(@NonNull String encoded) {
        try {
            return URLDecoder.decode(encoded, CHARSET_UTF8);
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError("UTF-8 is always supported", e);
        }
    }
}
