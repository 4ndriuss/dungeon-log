package com.example.dungeonlog.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

public class PreferencesManager {

    private static final String PREFS_NAME = "dungeon_log_prefs";
    private static final String KEY_ACTIVE_CHARACTER_ID = "active_character_id";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_CONFIRM_DELETE = "confirm_delete";

    public static final int THEME_DARK = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_SYSTEM = 2;

    private final SharedPreferences prefs;

    public PreferencesManager(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getActiveCharacterId() {
        return prefs.getInt(KEY_ACTIVE_CHARACTER_ID, -1);
    }

    public void setActiveCharacterId(int characterId) {
        prefs.edit().putInt(KEY_ACTIVE_CHARACTER_ID, characterId).apply();
    }

    public int getThemeMode() {
        return prefs.getInt(KEY_THEME_MODE, THEME_DARK);
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
        applyThemeMode(mode);
    }

    public void applySavedThemeMode() {
        applyThemeMode(getThemeMode());
    }

    public static void applyThemeMode(int mode) {
        switch (mode) {
            case THEME_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case THEME_SYSTEM:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
            case THEME_DARK:
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
        }
    }

    public boolean isConfirmDeleteEnabled() {
        return prefs.getBoolean(KEY_CONFIRM_DELETE, true);
    }

    public void setConfirmDeleteEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_CONFIRM_DELETE, enabled).apply();
    }
}
