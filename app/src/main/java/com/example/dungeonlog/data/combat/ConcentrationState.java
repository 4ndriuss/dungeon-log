package com.example.dungeonlog.data.combat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.Objects;

/**
 * Immutable D&D 5e Concentration tracker state and rules helpers.
 */
public final class ConcentrationState {

    @NonNull
    public final String activeSpellName;

    private ConcentrationState(@NonNull String activeSpellName) {
        this.activeSpellName = activeSpellName.trim();
    }

    @NonNull
    public static ConcentrationState empty() {
        return new ConcentrationState("");
    }

    @NonNull
    public static ConcentrationState of(@Nullable String spellName) {
        if (spellName == null || spellName.trim().isEmpty()) {
            return empty();
        }
        return new ConcentrationState(spellName.trim());
    }

    public boolean isActive() {
        return !activeSpellName.isEmpty();
    }

    /**
     * D&D 5e Concentration check DC: max(10, floor(damage / 2)).
     * Returns 0 when damageTaken <= 0 (no check required).
     */
    public static int concentrationCheckDc(int damageTaken) {
        if (damageTaken <= 0) {
            return 0;
        }
        return Math.max(10, damageTaken / 2);
    }

    /**
     * Returns true if a spell's duration text indicates Concentration (e.g.,
     * "Concentration, up to 1 minute" or "Conc., up to 10 min").
     */
    public static boolean requiresConcentration(@Nullable String duration) {
        if (duration == null || duration.trim().isEmpty()) {
            return false;
        }
        String normalized = duration.trim().toLowerCase(Locale.US);
        return normalized.contains("concentration") || normalized.startsWith("conc");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ConcentrationState)) return false;
        ConcentrationState that = (ConcentrationState) o;
        return activeSpellName.equals(that.activeSpellName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(activeSpellName);
    }
}
