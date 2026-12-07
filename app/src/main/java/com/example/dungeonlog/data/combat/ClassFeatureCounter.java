package com.example.dungeonlog.data.combat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable limited-use D&D 5e class feature counter (e.g., Channel Divinity, Action Surge, Rage)
 * with Short Rest / Long Rest / Manual recharge cadence.
 */
public final class ClassFeatureCounter {

    public static final int MIN_MAX_USES = 1;
    public static final int MAX_MAX_USES = 99;

    public enum ResetType {
        SHORT_REST,
        LONG_REST,
        MANUAL
    }

    @NonNull public final String id;
    @NonNull public final String name;
    public final int maxUses;
    public final int remainingUses;
    @NonNull public final ResetType resetType;

    public ClassFeatureCounter(
            @NonNull String id,
            @NonNull String name,
            int maxUses,
            int remainingUses,
            @NonNull ResetType resetType
    ) {
        String cleanId = id.trim();
        this.id = cleanId.isEmpty() ? UUID.randomUUID().toString() : cleanId;
        String cleanName = name.trim();
        this.name = cleanName.isEmpty() ? "Feature" : cleanName;
        this.maxUses = Math.max(MIN_MAX_USES, Math.min(MAX_MAX_USES, maxUses));
        this.remainingUses = Math.max(0, Math.min(this.maxUses, remainingUses));
        this.resetType = resetType;
    }

    @NonNull
    public static ClassFeatureCounter create(
            @NonNull String name,
            int maxUses,
            @NonNull ResetType resetType
    ) {
        int safeMax = Math.max(MIN_MAX_USES, Math.min(MAX_MAX_USES, maxUses));
        return new ClassFeatureCounter(UUID.randomUUID().toString(), name, safeMax, safeMax, resetType);
    }

    @NonNull
    public ClassFeatureCounter useOne() {
        return new ClassFeatureCounter(id, name, maxUses, remainingUses - 1, resetType);
    }

    @NonNull
    public ClassFeatureCounter recoverOne() {
        return new ClassFeatureCounter(id, name, maxUses, remainingUses + 1, resetType);
    }

    @NonNull
    public ClassFeatureCounter resetToMax() {
        return new ClassFeatureCounter(id, name, maxUses, maxUses, resetType);
    }

    public boolean rechargesOnShortRest() {
        return resetType == ResetType.SHORT_REST;
    }

    /**
     * Per D&D 5e rules, a Long Rest recharges both Long Rest and Short Rest features.
     */
    public boolean rechargesOnLongRest() {
        return resetType == ResetType.SHORT_REST || resetType == ResetType.LONG_REST;
    }

    public boolean needsRecharge() {
        return remainingUses < maxUses;
    }

    @NonNull
    public static List<ClassFeatureCounter> suggestedDefaultsForClass(@Nullable String characterClass, int level) {
        if (characterClass == null || characterClass.trim().isEmpty()) {
            return Collections.emptyList();
        }
        int safeLevel = Math.max(1, Math.min(20, level));
        String lower = characterClass.trim().toLowerCase(Locale.US);
        List<ClassFeatureCounter> defaults = new ArrayList<>();

        if (lower.contains("cleric")) {
            if (safeLevel >= 2) {
                int uses = safeLevel >= 18 ? 3 : (safeLevel >= 6 ? 2 : 1);
                defaults.add(new ClassFeatureCounter("feat_channel_divinity", "Channel Divinity", uses, uses, ResetType.SHORT_REST));
            }
        } else if (lower.contains("fighter")) {
            defaults.add(new ClassFeatureCounter("feat_second_wind", "Second Wind", 1, 1, ResetType.SHORT_REST));
            if (safeLevel >= 2) {
                int surge = safeLevel >= 17 ? 2 : 1;
                defaults.add(new ClassFeatureCounter("feat_action_surge", "Action Surge", surge, surge, ResetType.SHORT_REST));
            }
        } else if (lower.contains("barbarian")) {
            int rages = safeLevel >= 17 ? 6 : (safeLevel >= 12 ? 5 : (safeLevel >= 6 ? 4 : (safeLevel >= 3 ? 3 : 2)));
            defaults.add(new ClassFeatureCounter("feat_rage", "Rage", rages, rages, ResetType.LONG_REST));
        } else if (lower.contains("bard")) {
            ResetType reset = safeLevel >= 5 ? ResetType.SHORT_REST : ResetType.LONG_REST;
            defaults.add(new ClassFeatureCounter("feat_bardic_inspiration", "Bardic Inspiration", 3, 3, reset));
        } else if (lower.contains("monk")) {
            if (safeLevel >= 2) {
                defaults.add(new ClassFeatureCounter("feat_ki", "Ki Points", safeLevel, safeLevel, ResetType.SHORT_REST));
            }
        } else if (lower.contains("paladin")) {
            int layOnHands = Math.min(MAX_MAX_USES, safeLevel * 5);
            defaults.add(new ClassFeatureCounter("feat_lay_on_hands", "Lay on Hands", layOnHands, layOnHands, ResetType.LONG_REST));
            if (safeLevel >= 3) {
                defaults.add(new ClassFeatureCounter("feat_paladin_cd", "Channel Divinity", 1, 1, ResetType.SHORT_REST));
            }
        } else if (lower.contains("druid")) {
            if (safeLevel >= 2) {
                defaults.add(new ClassFeatureCounter("feat_wild_shape", "Wild Shape", 2, 2, ResetType.SHORT_REST));
            }
        } else if (lower.contains("sorcerer")) {
            if (safeLevel >= 2) {
                defaults.add(new ClassFeatureCounter("feat_sorcery_points", "Sorcery Points", safeLevel, safeLevel, ResetType.LONG_REST));
            }
        } else if (lower.contains("warlock")) {
            int pactSlots = safeLevel >= 17 ? 4 : (safeLevel >= 11 ? 3 : (safeLevel >= 2 ? 2 : 1));
            defaults.add(new ClassFeatureCounter("feat_pact_magic", "Pact Magic Slots", pactSlots, pactSlots, ResetType.SHORT_REST));
        } else if (lower.contains("wizard")) {
            defaults.add(new ClassFeatureCounter("feat_arcane_recovery", "Arcane Recovery", 1, 1, ResetType.LONG_REST));
        }
        return Collections.unmodifiableList(defaults);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ClassFeatureCounter)) return false;
        ClassFeatureCounter that = (ClassFeatureCounter) o;
        return maxUses == that.maxUses
                && remainingUses == that.remainingUses
                && id.equals(that.id)
                && name.equals(that.name)
                && resetType == that.resetType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, maxUses, remainingUses, resetType);
    }
}
