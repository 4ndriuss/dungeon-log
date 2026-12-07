package com.example.dungeonlog.data.character;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.entity.CharacterEntity;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SharedPreferences-backed persistence for per-character {@link CharacterAttack} actions.
 */
public class AttackStore {

    public static final String PREFS_NAME = "dungeon_log_attacks_prefs";
    private static final String KEY_PREFIX = "attacks_char_";
    private static final String KEY_INIT_PREFIX = "attacks_init_char_";
    private static final String FORMAT_VERSION = "v1";
    private static final String CHARSET_UTF8 = "UTF-8";

    private final SharedPreferences prefs;

    public AttackStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isInitialized(int characterId) {
        return characterId > 0 && prefs.getBoolean(KEY_INIT_PREFIX + characterId, false);
    }

    @NonNull
    public List<CharacterAttack> load(int characterId) {
        if (characterId <= 0) {
            return Collections.emptyList();
        }
        return deserialize(prefs.getString(KEY_PREFIX + characterId, ""));
    }

    @NonNull
    public List<CharacterAttack> loadOrSeedDefaults(@NonNull CharacterEntity character) {
        if (character.id <= 0) {
            return Collections.emptyList();
        }
        if (!isInitialized(character.id)) {
            List<CharacterAttack> defaults = CharacterAttack.suggestedDefaultsForCharacter(character);
            save(character.id, defaults);
            return defaults;
        }
        return load(character.id);
    }

    public void save(int characterId, @NonNull List<CharacterAttack> attacks) {
        if (characterId <= 0) {
            return;
        }
        prefs.edit()
                .putBoolean(KEY_INIT_PREFIX + characterId, true)
                .putString(KEY_PREFIX + characterId, serialize(attacks))
                .apply();
    }

    @NonNull
    public static String serialize(@NonNull List<CharacterAttack> attacks) {
        StringBuilder sb = new StringBuilder();
        sb.append(FORMAT_VERSION);
        for (CharacterAttack a : attacks) {
            sb.append('\n')
                    .append(encodeToken(a.id))
                    .append('|')
                    .append(encodeToken(a.name))
                    .append('|')
                    .append(a.attackBonus)
                    .append('|')
                    .append(a.damageCount)
                    .append('|')
                    .append(a.damageSides)
                    .append('|')
                    .append(a.damageBonus)
                    .append('|')
                    .append(encodeToken(a.damageType));
        }
        return sb.toString();
    }

    @NonNull
    public static List<CharacterAttack> deserialize(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] lines = raw.split("\n", -1);
        if (lines.length == 0 || !FORMAT_VERSION.equals(lines[0].trim())) {
            return Collections.emptyList();
        }
        List<CharacterAttack> result = new ArrayList<>(Math.max(0, lines.length - 1));
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            if (parts.length != 7) {
                continue;
            }
            try {
                String id = decodeToken(parts[0]);
                String name = decodeToken(parts[1]);
                int attackBonus = Integer.parseInt(parts[2]);
                int damageCount = Integer.parseInt(parts[3]);
                int damageSides = Integer.parseInt(parts[4]);
                int damageBonus = Integer.parseInt(parts[5]);
                String damageType = decodeToken(parts[6]);
                result.add(new CharacterAttack(id, name, attackBonus, damageCount, damageSides, damageBonus, damageType));
            } catch (IllegalArgumentException ignored) {
                // Skip malformed entry safely
            }
        }
        return Collections.unmodifiableList(result);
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
