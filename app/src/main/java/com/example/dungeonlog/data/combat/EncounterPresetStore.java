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
 * SharedPreferences-backed persistence for reusable DM {@link EncounterPreset} rosters.
 */
public class EncounterPresetStore {

    public static final String PREFS_NAME = "dungeon_log_encounter_presets_prefs";
    private static final String KEY_PRESETS = "encounter_presets_v1";
    private static final String KEY_INITIALIZED = "encounter_presets_init_v1";
    private static final String FORMAT_VERSION = "v1";
    private static final String CHARSET_UTF8 = "UTF-8";

    private final SharedPreferences prefs;

    public EncounterPresetStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public List<EncounterPreset> load() {
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            List<EncounterPreset> defaults = EncounterPreset.defaultPresets();
            save(defaults);
            return defaults;
        }
        return deserialize(prefs.getString(KEY_PRESETS, ""));
    }

    public void save(@NonNull List<EncounterPreset> presets) {
        prefs.edit()
                .putBoolean(KEY_INITIALIZED, true)
                .putString(KEY_PRESETS, serialize(presets))
                .apply();
    }

    @NonNull
    public List<EncounterPreset> add(@NonNull EncounterPreset preset) {
        List<EncounterPreset> next = new ArrayList<>(load());
        next.add(0, preset);
        save(next);
        return Collections.unmodifiableList(next);
    }

    @NonNull
    public List<EncounterPreset> remove(@NonNull String presetId) {
        List<EncounterPreset> next = new ArrayList<>();
        for (EncounterPreset p : load()) {
            if (!p.id.equals(presetId)) {
                next.add(p);
            }
        }
        save(next);
        return Collections.unmodifiableList(next);
    }

    @NonNull
    public static String serialize(@NonNull List<EncounterPreset> presets) {
        StringBuilder sb = new StringBuilder();
        sb.append(FORMAT_VERSION);
        for (EncounterPreset p : presets) {
            sb.append('\n')
                    .append("P|")
                    .append(encodeToken(p.id))
                    .append('|')
                    .append(encodeToken(p.name));
            for (EncounterPreset.Member m : p.members) {
                sb.append('\n')
                        .append("M|")
                        .append(encodeToken(m.name))
                        .append('|')
                        .append(m.initiativeBonus)
                        .append('|')
                        .append(m.maxHp)
                        .append('|')
                        .append(m.armorClass)
                        .append('|')
                        .append(m.isAlly ? '1' : '0');
            }
        }
        return sb.toString();
    }

    @NonNull
    public static List<EncounterPreset> deserialize(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] lines = raw.split("\n", -1);
        if (lines.length == 0 || !FORMAT_VERSION.equals(lines[0].trim())) {
            return Collections.emptyList();
        }
        List<EncounterPreset> presets = new ArrayList<>();
        String currentId = null;
        String currentName = null;
        List<EncounterPreset.Member> currentMembers = null;

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            if ("P".equals(parts[0]) && parts.length == 3) {
                if (currentId != null && currentMembers != null && !currentMembers.isEmpty()) {
                    presets.add(new EncounterPreset(currentId, currentName, currentMembers));
                }
                try {
                    currentId = decodeToken(parts[1]);
                    currentName = decodeToken(parts[2]);
                    currentMembers = new ArrayList<>();
                } catch (IllegalArgumentException ignored) {
                    currentId = null;
                    currentName = null;
                    currentMembers = null;
                }
            } else if ("M".equals(parts[0]) && parts.length == 6 && currentMembers != null) {
                try {
                    String mName = decodeToken(parts[1]);
                    int initBonus = Integer.parseInt(parts[2]);
                    int maxHp = Integer.parseInt(parts[3]);
                    int ac = Integer.parseInt(parts[4]);
                    boolean isAlly = "1".equals(parts[5]) || Boolean.parseBoolean(parts[5]);
                    currentMembers.add(new EncounterPreset.Member(mName, initBonus, maxHp, ac, isAlly));
                } catch (IllegalArgumentException ignored) {
                    // Skip malformed member line safely
                }
            }
        }
        if (currentId != null && currentMembers != null && !currentMembers.isEmpty()) {
            presets.add(new EncounterPreset(currentId, currentName, currentMembers));
        }
        return Collections.unmodifiableList(presets);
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
