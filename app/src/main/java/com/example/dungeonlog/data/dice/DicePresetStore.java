package com.example.dungeonlog.data.dice;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.utils.DndMath;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * SharedPreferences-backed persistence for saved {@link DicePreset} quick-rolls.
 */
public class DicePresetStore {

    public static final String PREFS_NAME = "dungeon_log_dice_presets_prefs";
    private static final String KEY_PRESETS = "saved_presets_v1";
    private static final String KEY_INITIALIZED = "presets_initialized_v1";
    private static final String FORMAT_VERSION = "v1";
    private static final String CHARSET_UTF8 = "UTF-8";

    private final SharedPreferences prefs;

    public DicePresetStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public List<DicePreset> load() {
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            List<DicePreset> defaults = defaultPresets();
            save(defaults);
            return defaults;
        }
        String raw = prefs.getString(KEY_PRESETS, "");
        return deserialize(raw);
    }

    public void save(@NonNull List<DicePreset> presets) {
        prefs.edit()
                .putBoolean(KEY_INITIALIZED, true)
                .putString(KEY_PRESETS, serialize(presets))
                .apply();
    }

    @NonNull
    public List<DicePreset> add(@NonNull DicePreset preset) {
        List<DicePreset> next = new ArrayList<>(load());
        next.add(preset);
        save(next);
        return Collections.unmodifiableList(next);
    }

    @NonNull
    public List<DicePreset> remove(@NonNull String presetId) {
        List<DicePreset> next = new ArrayList<>();
        for (DicePreset p : load()) {
            if (!p.id.equals(presetId)) {
                next.add(p);
            }
        }
        save(next);
        return Collections.unmodifiableList(next);
    }

    @NonNull
    public static List<DicePreset> defaultPresets() {
        return Collections.unmodifiableList(Arrays.asList(
                new DicePreset("preset_attack", "Attack Roll", 1, 20, 5, DndMath.RollMode.NORMAL),
                new DicePreset("preset_fireball", "Fireball", 8, 6, 0, DndMath.RollMode.NORMAL),
                new DicePreset("preset_healing_word", "Healing Word", 1, 4, 3, DndMath.RollMode.NORMAL)
        ));
    }

    @NonNull
    public static String serialize(@NonNull List<DicePreset> presets) {
        StringBuilder sb = new StringBuilder();
        sb.append(FORMAT_VERSION);
        for (DicePreset p : presets) {
            sb.append('\n')
                    .append(encodeToken(p.id))
                    .append('|')
                    .append(encodeToken(p.name))
                    .append('|')
                    .append(p.count)
                    .append('|')
                    .append(p.sides)
                    .append('|')
                    .append(p.modifier)
                    .append('|')
                    .append(p.rollMode.name());
        }
        return sb.toString();
    }

    @NonNull
    public static List<DicePreset> deserialize(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] lines = raw.split("\n", -1);
        if (lines.length == 0 || !FORMAT_VERSION.equals(lines[0].trim())) {
            return Collections.emptyList();
        }
        List<DicePreset> result = new ArrayList<>(Math.max(0, lines.length - 1));
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            if (parts.length != 6) {
                continue;
            }
            try {
                String id = decodeToken(parts[0]);
                String name = decodeToken(parts[1]);
                int count = Integer.parseInt(parts[2]);
                int sides = Integer.parseInt(parts[3]);
                int modifier = Integer.parseInt(parts[4]);
                DndMath.RollMode mode = parseRollMode(parts[5]);
                result.add(new DicePreset(id, name, count, sides, modifier, mode));
            } catch (IllegalArgumentException ignored) {
                // Skip corrupted lines safely
            }
        }
        return Collections.unmodifiableList(result);
    }

    @NonNull
    private static DndMath.RollMode parseRollMode(@Nullable String raw) {
        if (raw == null) {
            return DndMath.RollMode.NORMAL;
        }
        try {
            return DndMath.RollMode.valueOf(raw.trim());
        } catch (IllegalArgumentException ignored) {
            return DndMath.RollMode.NORMAL;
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
