package com.example.dungeonlog.data.compendium;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rich, normalized detail model for any 5e SRD Compendium entry (rule, condition,
 * monster stat block, equipment, magic item, spell, class, species, or skill).
 */
public final class CompendiumEntry {

    public static final class StatItem {
        @NonNull public final String label;
        @NonNull public final String value;

        public StatItem(@NonNull String label, @NonNull String value) {
            this.label = label;
            this.value = value;
        }
    }

    public static final class Section {
        @NonNull public final String title;
        @NonNull public final String body;

        public Section(@NonNull String title, @NonNull String body) {
            this.title = title;
            this.body = body;
        }
    }

    public static final class RelatedLink {
        @NonNull public final CompendiumCategory category;
        @NonNull public final String index;
        @NonNull public final String name;

        public RelatedLink(@NonNull CompendiumCategory category, @NonNull String index, @NonNull String name) {
            this.category = category;
            this.index = index;
            this.name = name;
        }
    }

    public static final class MonsterActionPayload {
        @NonNull public final String name;
        public final int armorClass;
        public final int hitPoints;
        public final int dexterityModifier;
        @NonNull public final String challengeRating;

        public MonsterActionPayload(
                @NonNull String name,
                int armorClass,
                int hitPoints,
                int dexterityModifier,
                @NonNull String challengeRating
        ) {
            this.name = name;
            this.armorClass = armorClass;
            this.hitPoints = hitPoints;
            this.dexterityModifier = dexterityModifier;
            this.challengeRating = challengeRating;
        }
    }

    public static final class ItemActionPayload {
        @NonNull public final String name;
        public final double weight;
        @NonNull public final String description;

        public ItemActionPayload(@NonNull String name, double weight, @NonNull String description) {
            this.name = name;
            this.weight = weight;
            this.description = description;
        }
    }

    public static final class SpellActionPayload {
        @NonNull public final String name;
        public final int level;
        @NonNull public final String school;
        @NonNull public final String castingTime;
        @NonNull public final String range;
        @NonNull public final String duration;
        @NonNull public final String components;
        @NonNull public final String description;

        public SpellActionPayload(
                @NonNull String name,
                int level,
                @NonNull String school,
                @NonNull String castingTime,
                @NonNull String range,
                @NonNull String duration,
                @NonNull String components,
                @NonNull String description
        ) {
            this.name = name;
            this.level = level;
            this.school = school;
            this.castingTime = castingTime;
            this.range = range;
            this.duration = duration;
            this.components = components;
            this.description = description;
        }
    }

    @NonNull public final CompendiumCategory category;
    @NonNull public final String index;
    @NonNull public final String name;
    @NonNull public final String subtitle;
    public final boolean fromCache;

    public final boolean hasAbilityScores;
    public final int strength;
    public final int dexterity;
    public final int constitution;
    public final int intelligence;
    public final int wisdom;
    public final int charisma;

    @NonNull public final List<StatItem> stats;
    @NonNull public final List<Section> sections;
    @NonNull public final List<RelatedLink> relatedLinks;

    @Nullable public final MonsterActionPayload monsterAction;
    @Nullable public final ItemActionPayload itemAction;
    @Nullable public final SpellActionPayload spellAction;

    public CompendiumEntry(
            @NonNull CompendiumCategory category,
            @NonNull String index,
            @NonNull String name,
            @NonNull String subtitle,
            boolean fromCache,
            boolean hasAbilityScores,
            int strength,
            int dexterity,
            int constitution,
            int intelligence,
            int wisdom,
            int charisma,
            @NonNull List<StatItem> stats,
            @NonNull List<Section> sections,
            @NonNull List<RelatedLink> relatedLinks,
            @Nullable MonsterActionPayload monsterAction,
            @Nullable ItemActionPayload itemAction,
            @Nullable SpellActionPayload spellAction
    ) {
        this.category = category;
        this.index = index;
        this.name = name;
        this.subtitle = subtitle;
        this.fromCache = fromCache;
        this.hasAbilityScores = hasAbilityScores;
        this.strength = strength;
        this.dexterity = dexterity;
        this.constitution = constitution;
        this.intelligence = intelligence;
        this.wisdom = wisdom;
        this.charisma = charisma;
        this.stats = Collections.unmodifiableList(new ArrayList<>(stats));
        this.sections = Collections.unmodifiableList(new ArrayList<>(sections));
        this.relatedLinks = Collections.unmodifiableList(new ArrayList<>(relatedLinks));
        this.monsterAction = monsterAction;
        this.itemAction = itemAction;
        this.spellAction = spellAction;
    }

    @NonNull
    public CompendiumSummary toSummary(boolean bookmarked) {
        return new CompendiumSummary(category, index, name, subtitle, true, bookmarked);
    }
}
