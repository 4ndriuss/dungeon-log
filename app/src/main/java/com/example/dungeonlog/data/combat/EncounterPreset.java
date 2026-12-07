package com.example.dungeonlog.data.combat;

import androidx.annotation.NonNull;

import com.example.dungeonlog.utils.DndMath;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Reusable saved DM encounter roster for the Combat Tracker's Initiative Tracker.
 */
public final class EncounterPreset {

    public static final class Member {
        @NonNull public final String name;
        public final int initiativeBonus;
        public final int maxHp;
        public final int armorClass;
        public final boolean isAlly;

        public Member(
                @NonNull String name,
                int initiativeBonus,
                int maxHp,
                int armorClass,
                boolean isAlly
        ) {
            String cleanName = name.trim();
            this.name = cleanName.isEmpty() ? "Combatant" : cleanName;
            this.initiativeBonus = Math.max(-10, Math.min(20, initiativeBonus));
            this.maxHp = Math.max(1, Math.min(999, maxHp));
            this.armorClass = Math.max(1, Math.min(50, armorClass));
            this.isAlly = isAlly;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Member)) return false;
            Member that = (Member) o;
            return initiativeBonus == that.initiativeBonus
                    && maxHp == that.maxHp
                    && armorClass == that.armorClass
                    && isAlly == that.isAlly
                    && name.equals(that.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, initiativeBonus, maxHp, armorClass, isAlly);
        }
    }

    @NonNull public final String id;
    @NonNull public final String name;
    @NonNull public final List<Member> members;

    public EncounterPreset(@NonNull String id, @NonNull String name, @NonNull List<Member> members) {
        String cleanId = id.trim();
        this.id = cleanId.isEmpty() ? UUID.randomUUID().toString() : cleanId;
        String cleanName = name.trim();
        this.name = cleanName.isEmpty() ? "Encounter" : cleanName;
        this.members = Collections.unmodifiableList(new ArrayList<>(members));
    }

    @NonNull
    public static EncounterPreset create(@NonNull String name, @NonNull List<Member> members) {
        return new EncounterPreset(UUID.randomUUID().toString(), name, members);
    }

    @NonNull
    public static EncounterPreset fromCombatants(@NonNull String name, @NonNull List<InitiativeCombatant> combatants) {
        List<Member> members = new ArrayList<>();
        for (InitiativeCombatant c : combatants) {
            if (c.characterId > 0) {
                continue; // Exclude hero row; hero rolls separately with Roll Hero
            }
            members.add(new Member(c.name, c.dexModifier, c.maxHp, c.armorClass, c.isPlayer));
        }
        return create(name, members);
    }

    @NonNull
    public List<InitiativeCombatant> rollIntoCombatants(@NonNull Random random) {
        List<InitiativeCombatant> spawned = new ArrayList<>(members.size());
        for (Member m : members) {
            DndMath.DiceResult roll = DndMath.rollDice(1, 20, m.initiativeBonus, random);
            spawned.add(InitiativeCombatant.createNpc(
                    m.name,
                    roll.total,
                    m.initiativeBonus,
                    m.maxHp,
                    m.armorClass,
                    m.isAlly
            ));
        }
        return Collections.unmodifiableList(spawned);
    }

    @NonNull
    public String formatMemberSummary() {
        if (members.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(3, members.size());
        for (int i = 0; i < limit; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(members.get(i).name);
        }
        if (members.size() > limit) {
            sb.append(" +").append(members.size() - limit);
        }
        return sb.toString();
    }

    @NonNull
    public static List<EncounterPreset> defaultPresets() {
        return Collections.unmodifiableList(Arrays.asList(
                new EncounterPreset(
                        "enc_goblin_ambush",
                        "Goblin Ambush",
                        Arrays.asList(
                                new Member("Goblin Boss", 2, 21, 17, false),
                                new Member("Goblin Scout 1", 2, 7, 15, false),
                                new Member("Goblin Scout 2", 2, 7, 15, false)
                        )
                ),
                new EncounterPreset(
                        "enc_crypt_guardians",
                        "Crypt Guardians",
                        Arrays.asList(
                                new Member("Skeleton Warrior 1", 2, 13, 13, false),
                                new Member("Skeleton Warrior 2", 2, 13, 13, false),
                                new Member("Shadow Wraith", 3, 27, 13, false)
                        )
                )
        ));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EncounterPreset)) return false;
        EncounterPreset that = (EncounterPreset) o;
        return id.equals(that.id) && name.equals(that.name) && members.equals(that.members);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, members);
    }
}
