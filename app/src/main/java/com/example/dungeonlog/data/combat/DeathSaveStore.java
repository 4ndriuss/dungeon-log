package com.example.dungeonlog.data.combat;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Local SharedPreferences persistence for per-character Death Saving Throws.
 */
public class DeathSaveStore {

    public static final String PREFS_NAME = "dungeon_log_death_saves_prefs";
    private static final String KEY_SUCCESS_PREFIX = "death_save_success_";
    private static final String KEY_FAILURE_PREFIX = "death_save_failure_";

    private final SharedPreferences prefs;

    public DeathSaveStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public DeathSaveState load(int characterId) {
        if (characterId <= 0) {
            return DeathSaveState.empty();
        }
        int successes = prefs.getInt(KEY_SUCCESS_PREFIX + characterId, 0);
        int failures = prefs.getInt(KEY_FAILURE_PREFIX + characterId, 0);
        return new DeathSaveState(successes, failures);
    }

    public void save(int characterId, @NonNull DeathSaveState state) {
        if (characterId <= 0) {
            return;
        }
        prefs.edit()
                .putInt(KEY_SUCCESS_PREFIX + characterId, state.successes)
                .putInt(KEY_FAILURE_PREFIX + characterId, state.failures)
                .apply();
    }

    public void clear(int characterId) {
        if (characterId <= 0) {
            return;
        }
        prefs.edit()
                .remove(KEY_SUCCESS_PREFIX + characterId)
                .remove(KEY_FAILURE_PREFIX + characterId)
                .apply();
    }
}
