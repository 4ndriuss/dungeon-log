package com.example.dungeonlog.data.combat;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Local SharedPreferences persistence for per-character active Concentration spell.
 */
public class ConcentrationStore {

    public static final String PREFS_NAME = "dungeon_log_concentration_prefs";
    private static final String KEY_SPELL_PREFIX = "concentration_spell_char_";

    private final SharedPreferences prefs;

    public ConcentrationStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public ConcentrationState load(int characterId) {
        if (characterId <= 0) {
            return ConcentrationState.empty();
        }
        String spellName = prefs.getString(KEY_SPELL_PREFIX + characterId, "");
        return ConcentrationState.of(spellName);
    }

    public void save(int characterId, @NonNull ConcentrationState state) {
        if (characterId <= 0) {
            return;
        }
        if (!state.isActive()) {
            clear(characterId);
            return;
        }
        prefs.edit().putString(KEY_SPELL_PREFIX + characterId, state.activeSpellName).apply();
    }

    public void clear(int characterId) {
        if (characterId <= 0) {
            return;
        }
        prefs.edit().remove(KEY_SPELL_PREFIX + characterId).apply();
    }
}
