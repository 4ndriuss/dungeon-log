package com.example.dungeonlog.data.combat;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Local persistence for {@link InitiativeTrackerState} backed by its own SharedPreferences file
 * ({@code dungeon_log_initiative_prefs}) with delimiter-safe UTF-8 percent-encoded serialization.
 */
public class InitiativeStore {

    public static final String PREFS_NAME = "dungeon_log_initiative_prefs";
    private static final String KEY_PREFIX = "initiative_encounter_char_";
    private static final String FORMAT_VERSION = "v1";
    private static final String CHARSET_UTF8 = "UTF-8";

    private final SharedPreferences prefs;

    public InitiativeStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public InitiativeTrackerState load(int characterId) {
        String raw = prefs.getString(keyFor(characterId), null);
        return deserialize(raw);
    }

    public void save(int characterId, @NonNull InitiativeTrackerState state) {
        if (state.isEmpty()) {
            prefs.edit().remove(keyFor(characterId)).apply();
            return;
        }
        prefs.edit().putString(keyFor(characterId), serialize(state)).apply();
    }

    public void clear(int characterId) {
        prefs.edit().remove(keyFor(characterId)).apply();
    }

    @NonNull
    private static String keyFor(int characterId) {
        return KEY_PREFIX + characterId;
    }

    @NonNull
    public static String serialize(@NonNull InitiativeTrackerState state) {
        StringBuilder sb = new StringBuilder();
        sb.append(FORMAT_VERSION)
                .append('|')
                .append(state.round)
                .append('|')
                .append(state.activeIndex);

        for (InitiativeCombatant c : state.combatants) {
            sb.append('\n')
                    .append(encodeToken(c.id))
                    .append('|')
                    .append(encodeToken(c.name))
                    .append('|')
                    .append(c.initiativeScore)
                    .append('|')
                    .append(c.dexModifier)
                    .append('|')
                    .append(c.currentHp)
                    .append('|')
                    .append(c.maxHp)
                    .append('|')
                    .append(c.armorClass)
                    .append('|')
                    .append(c.isPlayer ? '1' : '0')
                    .append('|')
                    .append(c.characterId);
        }
        return sb.toString();
    }

    @NonNull
    public static InitiativeTrackerState deserialize(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return InitiativeTrackerState.empty();
        }
        String[] lines = raw.split("\n", -1);
        if (lines.length == 0) {
            return InitiativeTrackerState.empty();
        }

        String[] header = lines[0].trim().split("\\|", -1);
        if (header.length != 3 || !FORMAT_VERSION.equals(header[0])) {
            return InitiativeTrackerState.empty();
        }

        int round;
        int activeIndex;
        try {
            round = Integer.parseInt(header[1]);
            activeIndex = Integer.parseInt(header[2]);
        } catch (NumberFormatException e) {
            return InitiativeTrackerState.empty();
        }

        List<InitiativeCombatant> parsed = new ArrayList<>(Math.max(0, lines.length - 1));
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            if (parts.length != 9) {
                continue;
            }
            try {
                String id = decodeToken(parts[0]);
                String name = decodeToken(parts[1]);
                int initiativeScore = Integer.parseInt(parts[2]);
                int dexModifier = Integer.parseInt(parts[3]);
                int currentHp = Integer.parseInt(parts[4]);
                int maxHp = Integer.parseInt(parts[5]);
                int armorClass = Integer.parseInt(parts[6]);
                boolean isPlayer = "1".equals(parts[7]) || Boolean.parseBoolean(parts[7]);
                int characterId = Integer.parseInt(parts[8]);

                parsed.add(new InitiativeCombatant(
                        id,
                        name,
                        initiativeScore,
                        dexModifier,
                        currentHp,
                        maxHp,
                        armorClass,
                        isPlayer,
                        characterId
                ));
            } catch (IllegalArgumentException ignored) {
                // Skip malformed entry rather than crashing encounter recovery
            }
        }

        if (parsed.isEmpty()) {
            return InitiativeTrackerState.empty();
        }
        return new InitiativeTrackerState(round, activeIndex, parsed);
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
