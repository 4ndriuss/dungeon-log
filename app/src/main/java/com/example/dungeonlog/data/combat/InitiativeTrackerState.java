package com.example.dungeonlog.data.combat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure-Java immutable state machine for encounter initiative order and round tracking.
 */
public final class InitiativeTrackerState {

    public static final Comparator<InitiativeCombatant> COMBATANT_COMPARATOR = (a, b) -> {
        int byScore = Integer.compare(b.initiativeScore, a.initiativeScore);
        if (byScore != 0) {
            return byScore;
        }
        int byDex = Integer.compare(b.dexModifier, a.dexModifier);
        if (byDex != 0) {
            return byDex;
        }
        int byPlayer = Boolean.compare(b.isPlayer, a.isPlayer);
        if (byPlayer != 0) {
            return byPlayer;
        }
        return String.CASE_INSENSITIVE_ORDER.compare(a.name, b.name);
    };

    private static final InitiativeTrackerState EMPTY =
            new InitiativeTrackerState(1, -1, Collections.emptyList(), true);

    public final int round;
    public final int activeIndex;
    @NonNull
    public final List<InitiativeCombatant> combatants;

    public InitiativeTrackerState(
            int round,
            int activeIndex,
            @Nullable List<InitiativeCombatant> combatants
    ) {
        List<InitiativeCombatant> sorted = sortCombatants(combatants);
        if (sorted.isEmpty()) {
            this.round = 1;
            this.activeIndex = -1;
            this.combatants = Collections.emptyList();
        } else {
            this.round = Math.max(1, round);
            // Preserve the combatant that was at activeIndex in the caller's list if valid
            String desiredActiveId = null;
            if (combatants != null && activeIndex >= 0 && activeIndex < combatants.size()) {
                InitiativeCombatant target = combatants.get(activeIndex);
                if (target != null) {
                    desiredActiveId = target.id;
                }
            }
            int resolvedIndex = findIndexById(sorted, desiredActiveId);
            if (resolvedIndex < 0) {
                resolvedIndex = Math.max(0, Math.min(sorted.size() - 1, activeIndex));
            }
            this.activeIndex = resolvedIndex;
            this.combatants = sorted;
        }
    }

    private InitiativeTrackerState(
            int round,
            int activeIndex,
            @NonNull List<InitiativeCombatant> preSortedCombatants,
            boolean alreadySorted
    ) {
        if (preSortedCombatants.isEmpty()) {
            this.round = 1;
            this.activeIndex = -1;
            this.combatants = Collections.emptyList();
        } else {
            this.round = Math.max(1, round);
            this.activeIndex = Math.max(0, Math.min(preSortedCombatants.size() - 1, activeIndex));
            this.combatants = preSortedCombatants;
        }
    }

    @NonNull
    public static InitiativeTrackerState empty() {
        return EMPTY;
    }

    @NonNull
    public static List<InitiativeCombatant> sortCombatants(@Nullable List<InitiativeCombatant> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        List<InitiativeCombatant> copy = new ArrayList<>(list.size());
        for (InitiativeCombatant item : list) {
            if (item != null) {
                copy.add(item);
            }
        }
        if (copy.isEmpty()) {
            return Collections.emptyList();
        }
        copy.sort(COMBATANT_COMPARATOR);
        return Collections.unmodifiableList(copy);
    }

    public boolean isEmpty() {
        return combatants.isEmpty();
    }

    @Nullable
    public InitiativeCombatant getActiveCombatant() {
        if (activeIndex < 0 || activeIndex >= combatants.size()) {
            return null;
        }
        return combatants.get(activeIndex);
    }

    @Nullable
    public String getActiveCombatantId() {
        InitiativeCombatant active = getActiveCombatant();
        return active == null ? null : active.id;
    }

    @NonNull
    public InitiativeTrackerState addCombatant(@NonNull InitiativeCombatant combatant) {
        if (combatants.isEmpty()) {
            return new InitiativeTrackerState(
                    1,
                    0,
                    Collections.singletonList(combatant),
                    true
            );
        }
        String activeId = getActiveCombatantId();
        List<InitiativeCombatant> updated = new ArrayList<>(combatants.size() + 1);
        boolean replaced = false;
        for (InitiativeCombatant existing : combatants) {
            if (existing.id.equals(combatant.id)) {
                updated.add(combatant);
                replaced = true;
            } else {
                updated.add(existing);
            }
        }
        if (!replaced) {
            updated.add(combatant);
        }
        List<InitiativeCombatant> sorted = sortCombatants(updated);
        int newActiveIndex = findIndexById(sorted, activeId);
        if (newActiveIndex < 0) {
            newActiveIndex = 0;
        }
        return new InitiativeTrackerState(round, newActiveIndex, sorted, true);
    }

    /**
     * Adds the active player character if not yet in the order, or updates their existing entry
     * (by characterId) with a freshly rolled initiative score while preserving the active turn.
     */
    @NonNull
    public InitiativeTrackerState upsertCharacterCombatant(
            int characterId,
            @NonNull String name,
            int initiativeScore,
            int dexModifier,
            int currentHp,
            int maxHp,
            int armorClass
    ) {
        if (characterId > 0) {
            for (InitiativeCombatant existing : combatants) {
                if (existing.characterId == characterId) {
                    InitiativeCombatant updatedHero = existing.withHeroRoll(
                            name,
                            initiativeScore,
                            dexModifier,
                            currentHp,
                            maxHp,
                            armorClass
                    );
                    return addCombatant(updatedHero);
                }
            }
        }
        InitiativeCombatant hero = InitiativeCombatant.createForCharacter(
                characterId,
                name,
                initiativeScore,
                dexModifier,
                currentHp,
                maxHp,
                armorClass
        );
        return addCombatant(hero);
    }

    @NonNull
    public InitiativeTrackerState removeCombatant(@Nullable String id) {
        if (id == null || combatants.isEmpty()) {
            return this;
        }
        int removedIdx = findIndexById(combatants, id);
        if (removedIdx < 0) {
            return this;
        }
        if (combatants.size() == 1) {
            return empty();
        }
        List<InitiativeCombatant> remaining = new ArrayList<>(combatants.size() - 1);
        for (int i = 0; i < combatants.size(); i++) {
            if (i != removedIdx) {
                remaining.add(combatants.get(i));
            }
        }
        int newActiveIndex;
        if (removedIdx < activeIndex) {
            newActiveIndex = activeIndex - 1;
        } else if (removedIdx > activeIndex) {
            newActiveIndex = activeIndex;
        } else {
            // The active combatant was removed; advance to the combatant now in this slot,
            // wrapping to 0 if the removed combatant was last in the order.
            newActiveIndex = activeIndex >= remaining.size() ? 0 : activeIndex;
        }
        return new InitiativeTrackerState(
                round,
                newActiveIndex,
                Collections.unmodifiableList(remaining),
                true
        );
    }

    @NonNull
    public InitiativeTrackerState nextTurn() {
        if (combatants.isEmpty()) {
            return this;
        }
        int nextIndex = activeIndex + 1;
        int nextRound = round;
        if (nextIndex >= combatants.size()) {
            nextIndex = 0;
            nextRound = round + 1;
        }
        return new InitiativeTrackerState(nextRound, nextIndex, combatants, true);
    }

    @NonNull
    public InitiativeTrackerState previousTurn() {
        if (combatants.isEmpty()) {
            return this;
        }
        if (activeIndex > 0) {
            return new InitiativeTrackerState(round, activeIndex - 1, combatants, true);
        }
        if (round > 1) {
            return new InitiativeTrackerState(round - 1, combatants.size() - 1, combatants, true);
        }
        return this;
    }

    @NonNull
    public InitiativeTrackerState adjustCombatantHp(@Nullable String id, int delta) {
        if (id == null || delta == 0 || combatants.isEmpty()) {
            return this;
        }
        int targetIdx = findIndexById(combatants, id);
        if (targetIdx < 0) {
            return this;
        }
        InitiativeCombatant current = combatants.get(targetIdx);
        InitiativeCombatant updated = current.withCurrentHp(current.currentHp + delta);
        if (updated == current) {
            return this;
        }
        List<InitiativeCombatant> copy = new ArrayList<>(combatants);
        copy.set(targetIdx, updated);
        return new InitiativeTrackerState(
                round,
                activeIndex,
                Collections.unmodifiableList(copy),
                true
        );
    }

    @NonNull
    public InitiativeTrackerState clear() {
        return empty();
    }

    private static int findIndexById(@NonNull List<InitiativeCombatant> list, @Nullable String id) {
        if (id == null) {
            return -1;
        }
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).id)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof InitiativeTrackerState)) return false;
        InitiativeTrackerState that = (InitiativeTrackerState) o;
        return round == that.round
                && activeIndex == that.activeIndex
                && combatants.equals(that.combatants);
    }

    @Override
    public int hashCode() {
        return Objects.hash(round, activeIndex, combatants);
    }
}
