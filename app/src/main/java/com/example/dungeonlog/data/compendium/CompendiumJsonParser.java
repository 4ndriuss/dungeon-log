package com.example.dungeonlog.data.compendium;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.utils.DndMath;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure-Java parser translating raw {@code https://www.dnd5eapi.co/api/2014/} JSON payloads
 * into normalized {@link CompendiumSummary} and {@link CompendiumEntry} models.
 */
public final class CompendiumJsonParser {

    private static final Pattern HEADING_PREFIX = Pattern.compile("^\\s*#{1,6}\\s+");
    private static final Pattern STAR_BULLET_PREFIX = Pattern.compile("^(\\s*)\\*\\s+");
    private static final Pattern BOLD_ITALIC = Pattern.compile("\\*\\*\\*([^*\\n]+?)\\*\\*\\*");
    private static final Pattern BOLD_STARS = Pattern.compile("\\*\\*([^*\\n]+?)\\*\\*");
    private static final Pattern BOLD_UNDERSCORES = Pattern.compile("__([^_\\n]+?)__");
    private static final Pattern ITALIC_STARS = Pattern.compile("\\*(\\S(?:[^*\\n]*?\\S)?)\\*");
    private static final Pattern ITALIC_UNDERSCORES =
            Pattern.compile("(?<![A-Za-z0-9])_(\\S(?:[^_\\n]*?\\S)?)_(?![A-Za-z0-9])");
    private static final Pattern MARKDOWN_LINK = Pattern.compile("\\[([^\\]]+)\\]\\([^)]+\\)");
    private static final Pattern EXCESS_BLANK_LINES = Pattern.compile("\\n{3,}");

    private CompendiumJsonParser() {
    }

    /**
     * Returns {@code true} if {@code rawJson} parses cleanly as a JSON object.
     */
    public static boolean isValidJsonObject(@Nullable String rawJson) {
        return parseObject(rawJson) != null;
    }

    /**
     * Parses a category list response ({@code GET api/2014/{endpoint}}) into alphabetically
     * sorted {@link CompendiumSummary} items.
     */
    @NonNull
    public static List<CompendiumSummary> parseCategoryList(
            @NonNull CompendiumCategory category,
            @Nullable String rawJson,
            @Nullable Set<String> cachedKeys,
            @Nullable Set<String> bookmarkedKeys
    ) {
        JsonObject root = parseObject(rawJson);
        if (root == null) {
            return Collections.emptyList();
        }
        JsonArray results = getArray(root, "results");
        if (results == null || results.size() == 0) {
            return Collections.emptyList();
        }

        List<CompendiumSummary> summaries = new ArrayList<>(results.size());
        for (JsonElement element : results) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject item = element.getAsJsonObject();
            String index = getString(item, "index");
            String name = getString(item, "name");
            if (index.isEmpty() || name.isEmpty()) {
                continue;
            }

            String subtitle;
            if (category == CompendiumCategory.SPELLS && hasNumber(item, "level")) {
                int level = clampSpellLevel(getInt(item, "level", 0));
                subtitle = level == 0
                        ? "Cantrip"
                        : String.format(Locale.US, "Level %d", level);
            } else {
                subtitle = category.defaultLabel;
            }

            String storageKey = category.id + ":" + index;
            boolean isCached = containsKey(cachedKeys, storageKey, index);
            boolean isBookmarked = containsKey(bookmarkedKeys, storageKey, index);

            summaries.add(new CompendiumSummary(
                    category,
                    index,
                    name,
                    subtitle,
                    isCached,
                    isBookmarked
            ));
        }

        Collections.sort(summaries, (a, b) -> {
            int cmp = String.CASE_INSENSITIVE_ORDER.compare(a.name, b.name);
            if (cmp != 0) {
                return cmp;
            }
            return a.index.compareTo(b.index);
        });
        return summaries;
    }

    /**
     * Parses a detail response ({@code GET api/2014/{endpoint}/{index}}) for any of the 9
     * supported 5e SRD endpoints into a rich {@link CompendiumEntry}.
     */
    @NonNull
    public static CompendiumEntry parseEntry(
            @NonNull CompendiumCategory category,
            @Nullable String rawJson,
            boolean fromCache
    ) {
        JsonObject root = parseObject(rawJson);
        if (root == null) {
            return emptyEntry(category, fromCache);
        }

        switch (category) {
            case RULES:
                return parseRule(root, fromCache);
            case CONDITIONS:
                return parseCondition(root, fromCache);
            case MONSTERS:
                return parseMonster(root, fromCache);
            case EQUIPMENT:
                return parseEquipment(root, fromCache);
            case MAGIC_ITEMS:
                return parseMagicItem(root, fromCache);
            case SPELLS:
                return parseSpell(root, fromCache);
            case CLASSES:
                return parseClass(root, fromCache);
            case RACES:
                return parseRace(root, fromCache);
            case SKILLS:
                return parseSkill(root, fromCache);
            case BOOKMARKS:
            default:
                return parseGeneric(category, root, fromCache);
        }
    }

    /**
     * Formats a 5e Challenge Rating ({@code 0.125 -> "1/8"}, {@code 0.25 -> "1/4"},
     * {@code 0.5 -> "1/2"}, whole numbers without {@code .0}).
     */
    @NonNull
    public static String formatChallengeRating(double cr) {
        if (Double.isNaN(cr) || Double.isInfinite(cr) || cr <= 0.0001) {
            return "0";
        }
        if (Math.abs(cr - 0.125) < 0.001) {
            return "1/8";
        }
        if (Math.abs(cr - 0.25) < 0.001) {
            return "1/4";
        }
        if (Math.abs(cr - 0.5) < 0.001) {
            return "1/2";
        }
        double rounded = Math.rint(cr);
        if (Math.abs(cr - rounded) < 0.001) {
            return String.valueOf((long) rounded);
        }
        String formatted = String.format(Locale.US, "%.2f", cr);
        while (formatted.contains(".") && (formatted.endsWith("0") || formatted.endsWith("."))) {
            formatted = formatted.substring(0, formatted.length() - 1);
        }
        return formatted;
    }

    /**
     * Lightly cleans markdown syntax for readable Android {@code TextView} display
     * while preserving markdown tables and bullet lists.
     */
    @NonNull
    public static String cleanMarkdown(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String normalized = raw.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);
        StringBuilder sb = new StringBuilder(normalized.length());

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            boolean isTableRow = trimmed.startsWith("|") || trimmed.contains(" | ");

            if (isTableRow) {
                // Keep table alignment and pipes intact; only strip bold markers if present.
                line = BOLD_ITALIC.matcher(line).replaceAll("$1");
                line = BOLD_STARS.matcher(line).replaceAll("$1");
            } else {
                line = HEADING_PREFIX.matcher(line).replaceFirst("");
                line = STAR_BULLET_PREFIX.matcher(line).replaceFirst("$1• ");
                line = MARKDOWN_LINK.matcher(line).replaceAll("$1");
                line = BOLD_ITALIC.matcher(line).replaceAll("$1");
                line = BOLD_STARS.matcher(line).replaceAll("$1");
                line = BOLD_UNDERSCORES.matcher(line).replaceAll("$1");
                line = ITALIC_STARS.matcher(line).replaceAll("$1");
                line = ITALIC_UNDERSCORES.matcher(line).replaceAll("$1");
            }

            if (i > 0) {
                sb.append('\n');
            }
            sb.append(line);
        }

        return EXCESS_BLANK_LINES.matcher(sb.toString()).replaceAll("\n\n").trim();
    }

    @NonNull
    private static CompendiumEntry parseRule(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        String desc = cleanMarkdown(getString(root, "desc"));

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        List<CompendiumEntry.Section> sections = new ArrayList<>();
        List<CompendiumEntry.RelatedLink> relatedLinks = new ArrayList<>();
        Set<String> seenLinks = new HashSet<>();

        String parentName = "";
        JsonObject parentObj = getObject(root, "parent");
        if (parentObj != null) {
            String parentIndex = getString(parentObj, "index");
            parentName = getString(parentObj, "name");
            if (!parentIndex.isEmpty() && !parentName.isEmpty() && seenLinks.add(parentIndex)) {
                relatedLinks.add(new CompendiumEntry.RelatedLink(
                        CompendiumCategory.RULES,
                        parentIndex,
                        parentName
                ));
                stats.add(new CompendiumEntry.StatItem("Parent", parentName));
            }
        }

        JsonArray children = getArray(root, "children");
        if (children == null || children.size() == 0) {
            children = getArray(root, "subsections");
        }
        int childCount = 0;
        if (children != null) {
            for (JsonElement element : children) {
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                JsonObject child = element.getAsJsonObject();
                String childIndex = getString(child, "index");
                String childName = getString(child, "name");
                if (!childIndex.isEmpty() && !childName.isEmpty() && seenLinks.add(childIndex)) {
                    relatedLinks.add(new CompendiumEntry.RelatedLink(
                            CompendiumCategory.RULES,
                            childIndex,
                            childName
                    ));
                    childCount++;
                }
            }
        }
        if (childCount > 0) {
            stats.add(new CompendiumEntry.StatItem("Subtopics", String.valueOf(childCount)));
        }

        if (!desc.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Rule", desc));
        } else if (childCount > 0) {
            sections.add(new CompendiumEntry.Section(
                    "Contents",
                    "Select a related topic below to read the detailed rules."
            ));
        }

        String subtitle = parentName.isEmpty() ? "Rule" : "Rule · " + parentName;
        return new CompendiumEntry(
                CompendiumCategory.RULES,
                index,
                name,
                subtitle,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                relatedLinks,
                null,
                null,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseCondition(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        List<String> paragraphs = getStringList(root, "desc");
        String body = joinCleanedParagraphs(paragraphs);

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        if (!paragraphs.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Effects", String.valueOf(paragraphs.size())));
        }

        List<CompendiumEntry.Section> sections = new ArrayList<>();
        if (!body.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Effects", body));
        }

        return new CompendiumEntry(
                CompendiumCategory.CONDITIONS,
                index,
                name,
                "Condition",
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                Collections.emptyList(),
                null,
                null,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseMonster(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");

        String size = getString(root, "size");
        String type = getString(root, "type");
        String subtype = getString(root, "subtype");
        String alignment = getString(root, "alignment");

        StringBuilder subtitleBuilder = new StringBuilder();
        if (!size.isEmpty()) {
            subtitleBuilder.append(size);
        }
        if (!type.isEmpty()) {
            if (subtitleBuilder.length() > 0) {
                subtitleBuilder.append(' ');
            }
            subtitleBuilder.append(type);
        }
        if (!subtype.isEmpty()) {
            subtitleBuilder.append(" (").append(subtype).append(')');
        }
        if (!alignment.isEmpty()) {
            if (subtitleBuilder.length() > 0) {
                subtitleBuilder.append(", ");
            }
            subtitleBuilder.append(alignment);
        }
        String subtitle = subtitleBuilder.length() > 0 ? subtitleBuilder.toString() : "Monster";

        int strength = getInt(root, "strength", 10);
        int dexterity = getInt(root, "dexterity", 10);
        int constitution = getInt(root, "constitution", 10);
        int intelligence = getInt(root, "intelligence", 10);
        int wisdom = getInt(root, "wisdom", 10);
        int charisma = getInt(root, "charisma", 10);

        ArmorClassInfo acInfo = parseMonsterArmorClass(root.get("armor_class"));
        int hitPoints = Math.max(0, getInt(root, "hit_points", 0));
        String hpRoll = getString(root, "hit_points_roll");
        if (hpRoll.isEmpty()) {
            hpRoll = getString(root, "hit_dice");
        }
        String hpDisplay = hpRoll.isEmpty()
                ? String.valueOf(hitPoints)
                : String.format(Locale.US, "%d (%s)", hitPoints, hpRoll);

        double crValue = getDouble(root, "challenge_rating", 0.0);
        String crFormatted = formatChallengeRating(crValue);
        int xp = Math.max(0, getInt(root, "xp", 0));
        String crDisplay = xp > 0
                ? String.format(Locale.US, "%s (%,d XP)", crFormatted, xp)
                : crFormatted;

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        stats.add(new CompendiumEntry.StatItem("Armor Class", acInfo.display));
        stats.add(new CompendiumEntry.StatItem("Hit Points", hpDisplay));

        String speedDisplay = formatMonsterSpeed(getObject(root, "speed"));
        if (!speedDisplay.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Speed", speedDisplay));
        }

        stats.add(new CompendiumEntry.StatItem("Challenge", crDisplay));

        int profBonus = getInt(root, "proficiency_bonus", 0);
        if (profBonus > 0) {
            stats.add(new CompendiumEntry.StatItem(
                    "Proficiency Bonus",
                    DndMath.formatModifier(profBonus)
            ));
        }

        List<String> savingThrows = new ArrayList<>();
        List<String> skills = new ArrayList<>();
        JsonArray proficiencies = getArray(root, "proficiencies");
        if (proficiencies != null) {
            for (JsonElement element : proficiencies) {
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                JsonObject profEntry = element.getAsJsonObject();
                int value = getInt(profEntry, "value", 0);
                String profName = getNestedString(profEntry, "proficiency", "name");
                if (profName.isEmpty()) {
                    continue;
                }
                if (profName.startsWith("Saving Throw:")) {
                    String label = profName.substring("Saving Throw:".length()).trim();
                    savingThrows.add(label + " " + DndMath.formatModifier(value));
                } else if (profName.startsWith("Skill:")) {
                    String label = profName.substring("Skill:".length()).trim();
                    skills.add(label + " " + DndMath.formatModifier(value));
                }
            }
        }
        if (!savingThrows.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Saving Throws", joinComma(savingThrows)));
        }
        if (!skills.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Skills", joinComma(skills)));
        }

        String vulnerabilities = joinComma(getStringList(root, "damage_vulnerabilities"));
        if (!vulnerabilities.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Damage Vulnerabilities", vulnerabilities));
        }
        String resistances = joinComma(getStringList(root, "damage_resistances"));
        if (!resistances.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Damage Resistances", resistances));
        }
        String immunities = joinComma(getStringList(root, "damage_immunities"));
        if (!immunities.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Damage Immunities", immunities));
        }
        String conditionImmunities = joinComma(getObjectNameList(root, "condition_immunities"));
        if (!conditionImmunities.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Condition Immunities", conditionImmunities));
        }

        String senses = formatSenses(getObject(root, "senses"));
        if (!senses.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Senses", senses));
        }

        String languages = getString(root, "languages");
        if (!languages.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Languages", languages));
        }

        List<CompendiumEntry.Section> sections = new ArrayList<>();
        addNamedFeatureSection(sections, "Special Traits", getArray(root, "special_abilities"));
        addNamedFeatureSection(sections, "Actions", getArray(root, "actions"));
        addNamedFeatureSection(sections, "Reactions", getArray(root, "reactions"));
        addNamedFeatureSection(sections, "Legendary Actions", getArray(root, "legendary_actions"));

        CompendiumEntry.MonsterActionPayload monsterAction =
                new CompendiumEntry.MonsterActionPayload(
                        name,
                        acInfo.value,
                        hitPoints,
                        DndMath.abilityModifier(dexterity),
                        crFormatted
                );

        return new CompendiumEntry(
                CompendiumCategory.MONSTERS,
                index,
                name,
                subtitle,
                fromCache,
                true,
                strength, dexterity, constitution, intelligence, wisdom, charisma,
                stats,
                sections,
                Collections.emptyList(),
                monsterAction,
                null,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseEquipment(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");

        String equipmentCategory = getNestedString(root, "equipment_category", "name");
        String weaponCategory = getString(root, "weapon_category");
        String weaponRange = getString(root, "weapon_range");
        String armorCategory = getString(root, "armor_category");

        String subtitle = buildEquipmentSubtitle(
                equipmentCategory,
                weaponCategory,
                weaponRange,
                armorCategory
        );

        double weight = Math.max(0.0, getDouble(root, "weight", 0.0));
        boolean hasWeight = hasNumber(root, "weight");

        String cost = formatCost(getObject(root, "cost"));
        String damage = formatDamage(getObject(root, "damage"));
        String twoHandedDamage = formatDamage(getObject(root, "two_handed_damage"));
        String armorClass = formatEquipmentArmorClass(getObject(root, "armor_class"));
        String range = formatWeaponRange(getObject(root, "range"));
        int strMin = getInt(root, "str_minimum", 0);
        boolean stealthDisadvantage = getBoolean(root, "stealth_disadvantage", false);
        String properties = joinComma(getObjectNameList(root, "properties"));

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        if (!equipmentCategory.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Category", equipmentCategory));
        }
        if (!cost.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Cost", cost));
        }
        if (hasWeight) {
            stats.add(new CompendiumEntry.StatItem("Weight", DndMath.formatWeight(weight)));
        }
        if (!damage.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Damage", damage));
        }
        if (!twoHandedDamage.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Two-Handed", twoHandedDamage));
        }
        if (!armorClass.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Armor Class", armorClass));
        }
        if (!range.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Range", range));
        }
        if (strMin > 0) {
            stats.add(new CompendiumEntry.StatItem("Strength", "Str " + strMin));
        }
        if (stealthDisadvantage) {
            stats.add(new CompendiumEntry.StatItem("Stealth", "Disadvantage"));
        }
        if (!properties.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Properties", properties));
        }

        String desc = joinCleanedParagraphs(getStringList(root, "desc"));
        String special = joinCleanedParagraphs(getStringList(root, "special"));

        List<CompendiumEntry.Section> sections = new ArrayList<>();
        if (!desc.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Description", desc));
        }
        if (!special.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Special", special));
        }

        List<String> summaryParts = new ArrayList<>();
        if (!subtitle.isEmpty()) {
            summaryParts.add(subtitle);
        }
        if (!damage.isEmpty()) {
            String dmgSummary = "Damage: " + damage;
            if (!twoHandedDamage.isEmpty()) {
                dmgSummary += " (2H: " + twoHandedDamage + ")";
            }
            summaryParts.add(dmgSummary);
        }
        if (!armorClass.isEmpty()) {
            summaryParts.add("AC: " + armorClass);
        }
        if (!cost.isEmpty()) {
            summaryParts.add("Cost: " + cost);
        }
        if (!properties.isEmpty()) {
            summaryParts.add("Properties: " + properties);
        }
        if (strMin > 0) {
            summaryParts.add("Str " + strMin);
        }
        if (stealthDisadvantage) {
            summaryParts.add("Stealth Disadvantage");
        }

        StringBuilder itemDesc = new StringBuilder(joinWithSeparator(summaryParts, " · "));
        if (!desc.isEmpty()) {
            if (itemDesc.length() > 0) {
                itemDesc.append("\n\n");
            }
            itemDesc.append(desc);
        }
        if (!special.isEmpty()) {
            if (itemDesc.length() > 0) {
                itemDesc.append("\n\n");
            }
            itemDesc.append(special);
        }

        CompendiumEntry.ItemActionPayload itemAction = new CompendiumEntry.ItemActionPayload(
                name,
                weight,
                itemDesc.toString()
        );

        return new CompendiumEntry(
                CompendiumCategory.EQUIPMENT,
                index,
                name,
                subtitle,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                Collections.emptyList(),
                null,
                itemAction,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseMagicItem(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        String categoryName = getNestedString(root, "equipment_category", "name");
        String rarity = getNestedString(root, "rarity", "name");

        List<String> subtitleParts = new ArrayList<>();
        if (!categoryName.isEmpty()) {
            subtitleParts.add(categoryName);
        }
        if (!rarity.isEmpty()) {
            subtitleParts.add(rarity);
        }
        String subtitle = subtitleParts.isEmpty()
                ? "Magic Item"
                : joinWithSeparator(subtitleParts, ", ");

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        if (!categoryName.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Category", categoryName));
        }
        if (!rarity.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Rarity", rarity));
        }

        String desc = joinCleanedParagraphs(getStringList(root, "desc"));
        List<CompendiumEntry.Section> sections = new ArrayList<>();
        if (!desc.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Description", desc));
        }

        double weight = Math.max(0.0, getDouble(root, "weight", 0.0));
        StringBuilder itemDesc = new StringBuilder();
        if (!subtitle.isEmpty()) {
            itemDesc.append(subtitle);
        }
        if (!desc.isEmpty()) {
            if (itemDesc.length() > 0) {
                itemDesc.append("\n\n");
            }
            itemDesc.append(desc);
        }

        CompendiumEntry.ItemActionPayload itemAction = new CompendiumEntry.ItemActionPayload(
                name,
                weight,
                itemDesc.toString()
        );

        return new CompendiumEntry(
                CompendiumCategory.MAGIC_ITEMS,
                index,
                name,
                subtitle,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                Collections.emptyList(),
                null,
                itemAction,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseSpell(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        int level = clampSpellLevel(getInt(root, "level", 0));
        String school = getNestedString(root, "school", "name");
        String castingTime = getString(root, "casting_time");
        String range = getString(root, "range");
        boolean concentration = getBoolean(root, "concentration", false);
        boolean ritual = getBoolean(root, "ritual", false);

        String duration = getString(root, "duration");
        if (concentration) {
            if (duration.isEmpty()) {
                duration = "Concentration";
            } else if (!duration.toLowerCase(Locale.US).contains("concentration")) {
                duration = duration + " (Concentration)";
            }
        }

        String components = formatSpellComponents(
                getStringList(root, "components"),
                getString(root, "material"),
                ritual
        );
        String classes = joinComma(getObjectNameList(root, "classes"));

        String subtitle;
        if (level == 0) {
            subtitle = school.isEmpty() ? "Cantrip" : school + " Cantrip";
        } else {
            String levelOrdinal = formatOrdinal(level);
            subtitle = school.isEmpty()
                    ? levelOrdinal + "-Level Spell"
                    : levelOrdinal + "-Level " + school;
        }
        if (ritual) {
            subtitle += " (Ritual)";
        }

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        stats.add(new CompendiumEntry.StatItem(
                "Level",
                level == 0 ? "Cantrip" : formatOrdinal(level) + " Level"
        ));
        if (!school.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("School", school));
        }
        if (!castingTime.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Casting Time", castingTime));
        }
        if (!range.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Range", range));
        }
        if (!components.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Components", components));
        }
        if (!duration.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Duration", duration));
        }
        if (!classes.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Classes", classes));
        }

        String desc = joinCleanedParagraphs(getStringList(root, "desc"));
        String higherLevel = joinCleanedParagraphs(getStringList(root, "higher_level"));

        List<CompendiumEntry.Section> sections = new ArrayList<>();
        if (!desc.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Description", desc));
        }
        if (!higherLevel.isEmpty()) {
            sections.add(new CompendiumEntry.Section("At Higher Levels", higherLevel));
        }

        String payloadDescription = desc;
        if (!higherLevel.isEmpty()) {
            if (!payloadDescription.isEmpty()) {
                payloadDescription += "\n\n";
            }
            payloadDescription += "At Higher Levels:\n" + higherLevel;
        }

        CompendiumEntry.SpellActionPayload spellAction = new CompendiumEntry.SpellActionPayload(
                name,
                level,
                school,
                castingTime,
                range,
                duration,
                components,
                payloadDescription
        );

        return new CompendiumEntry(
                CompendiumCategory.SPELLS,
                index,
                name,
                subtitle,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                Collections.emptyList(),
                null,
                null,
                spellAction
        );
    }

    @NonNull
    private static CompendiumEntry parseClass(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        int hitDie = Math.max(0, getInt(root, "hit_die", 0));

        String subtitle = hitDie > 0
                ? String.format(Locale.US, "Class · d%d Hit Die", hitDie)
                : "Class";

        List<String> savingThrows = getObjectNameList(root, "saving_throws");
        List<String> subclasses = getObjectNameList(root, "subclasses");

        JsonObject spellcasting = getObject(root, "spellcasting");
        String spellcastingAbility = spellcasting == null
                ? ""
                : getNestedString(spellcasting, "spellcasting_ability", "name");

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        if (hitDie > 0) {
            stats.add(new CompendiumEntry.StatItem("Hit Die", "d" + hitDie));
        }
        if (!savingThrows.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Saving Throws", joinComma(savingThrows)));
        }
        if (!spellcastingAbility.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Spellcasting", spellcastingAbility));
        }
        if (!subclasses.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Subclasses", joinComma(subclasses)));
        }

        List<CompendiumEntry.Section> sections = new ArrayList<>();

        List<String> proficiencies = getObjectNameList(root, "proficiencies");
        List<String> choiceDescs = new ArrayList<>();
        JsonArray choices = getArray(root, "proficiency_choices");
        if (choices != null) {
            for (JsonElement element : choices) {
                if (element != null && element.isJsonObject()) {
                    String choiceDesc = cleanMarkdown(getString(element.getAsJsonObject(), "desc"));
                    if (!choiceDesc.isEmpty()) {
                        choiceDescs.add("• " + choiceDesc);
                    }
                }
            }
        }
        StringBuilder profSection = new StringBuilder();
        if (!proficiencies.isEmpty()) {
            profSection.append(joinComma(proficiencies));
        }
        if (!choiceDescs.isEmpty()) {
            if (profSection.length() > 0) {
                profSection.append("\n\n");
            }
            profSection.append(joinWithSeparator(choiceDescs, "\n"));
        }
        if (profSection.length() > 0) {
            sections.add(new CompendiumEntry.Section("Proficiencies", profSection.toString()));
        }

        if (spellcasting != null) {
            JsonArray infoArray = getArray(spellcasting, "info");
            if (infoArray != null && infoArray.size() > 0) {
                List<String> blocks = new ArrayList<>();
                for (JsonElement element : infoArray) {
                    if (element == null || !element.isJsonObject()) {
                        continue;
                    }
                    JsonObject infoObj = element.getAsJsonObject();
                    String infoName = getString(infoObj, "name");
                    String infoDesc = joinCleanedParagraphs(getStringList(infoObj, "desc"));
                    if (!infoName.isEmpty() && !infoDesc.isEmpty()) {
                        blocks.add(infoName + "\n" + infoDesc);
                    } else if (!infoDesc.isEmpty()) {
                        blocks.add(infoDesc);
                    }
                }
                if (!blocks.isEmpty()) {
                    sections.add(new CompendiumEntry.Section(
                            "Spellcasting",
                            joinWithSeparator(blocks, "\n\n")
                    ));
                }
            }
        }

        return new CompendiumEntry(
                CompendiumCategory.CLASSES,
                index,
                name,
                subtitle,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                Collections.emptyList(),
                null,
                null,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseRace(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        int speed = Math.max(0, getInt(root, "speed", 0));
        String size = getString(root, "size");

        List<String> subtitleParts = new ArrayList<>();
        subtitleParts.add("Species");
        if (!size.isEmpty()) {
            subtitleParts.add(size);
        }
        if (speed > 0) {
            subtitleParts.add(speed + " ft.");
        }
        String subtitle = joinWithSeparator(subtitleParts, " · ");

        List<String> abilityBonuses = new ArrayList<>();
        JsonArray bonusesArray = getArray(root, "ability_bonuses");
        if (bonusesArray != null) {
            for (JsonElement element : bonusesArray) {
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                JsonObject bonusObj = element.getAsJsonObject();
                String scoreName = getNestedString(bonusObj, "ability_score", "name");
                int bonus = getInt(bonusObj, "bonus", 0);
                if (!scoreName.isEmpty() && bonus != 0) {
                    abilityBonuses.add(scoreName + " " + DndMath.formatModifier(bonus));
                }
            }
        }

        List<String> languages = getObjectNameList(root, "languages");
        List<String> traits = getObjectNameList(root, "traits");
        List<String> subraces = getObjectNameList(root, "subraces");

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        if (!size.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Size", size));
        }
        if (speed > 0) {
            stats.add(new CompendiumEntry.StatItem("Speed", speed + " ft."));
        }
        if (!abilityBonuses.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Ability Bonuses", joinComma(abilityBonuses)));
        }
        if (!languages.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Languages", joinComma(languages)));
        }
        if (!traits.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Traits", joinComma(traits)));
        }
        if (!subraces.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Subraces", joinComma(subraces)));
        }

        List<CompendiumEntry.Section> sections = new ArrayList<>();
        addSimpleSection(sections, "Size", cleanMarkdown(getString(root, "size_description")));
        addSimpleSection(sections, "Age", cleanMarkdown(getString(root, "age")));
        addSimpleSection(sections, "Alignment", cleanMarkdown(getString(root, "alignment")));
        addSimpleSection(sections, "Languages", cleanMarkdown(getString(root, "language_desc")));

        return new CompendiumEntry(
                CompendiumCategory.RACES,
                index,
                name,
                subtitle,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                Collections.emptyList(),
                null,
                null,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseSkill(@NonNull JsonObject root, boolean fromCache) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        String abilityScore = getNestedString(root, "ability_score", "name");

        String subtitle = abilityScore.isEmpty() ? "Skill" : "Skill · " + abilityScore;

        List<CompendiumEntry.StatItem> stats = new ArrayList<>();
        if (!abilityScore.isEmpty()) {
            stats.add(new CompendiumEntry.StatItem("Ability", abilityScore));
        }

        String desc = joinCleanedParagraphs(getStringList(root, "desc"));
        List<CompendiumEntry.Section> sections = new ArrayList<>();
        if (!desc.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Description", desc));
        }

        return new CompendiumEntry(
                CompendiumCategory.SKILLS,
                index,
                name,
                subtitle,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                stats,
                sections,
                Collections.emptyList(),
                null,
                null,
                null
        );
    }

    @NonNull
    private static CompendiumEntry parseGeneric(
            @NonNull CompendiumCategory category,
            @NonNull JsonObject root,
            boolean fromCache
    ) {
        String index = getString(root, "index");
        String name = getString(root, "name");
        String desc = joinCleanedParagraphs(getStringList(root, "desc"));
        if (desc.isEmpty()) {
            desc = cleanMarkdown(getString(root, "desc"));
        }
        List<CompendiumEntry.Section> sections = new ArrayList<>();
        if (!desc.isEmpty()) {
            sections.add(new CompendiumEntry.Section("Description", desc));
        }
        return new CompendiumEntry(
                category,
                index,
                name,
                category.defaultLabel,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                Collections.emptyList(),
                sections,
                Collections.emptyList(),
                null,
                null,
                null
        );
    }

    @NonNull
    private static CompendiumEntry emptyEntry(
            @NonNull CompendiumCategory category,
            boolean fromCache
    ) {
        return new CompendiumEntry(
                category,
                "",
                category.defaultLabel,
                category.defaultLabel,
                fromCache,
                false,
                10, 10, 10, 10, 10, 10,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                null,
                null,
                null
        );
    }

    @NonNull
    private static ArmorClassInfo parseMonsterArmorClass(@Nullable JsonElement acElement) {
        if (acElement == null || acElement.isJsonNull()) {
            return new ArmorClassInfo(10, "10");
        }
        if (acElement.isJsonPrimitive()) {
            int value = safeInt(acElement, 10);
            return new ArmorClassInfo(value, String.valueOf(value));
        }
        JsonObject firstAc = null;
        if (acElement.isJsonArray()) {
            JsonArray arr = acElement.getAsJsonArray();
            for (JsonElement item : arr) {
                if (item != null && item.isJsonObject()) {
                    firstAc = item.getAsJsonObject();
                    break;
                } else if (item != null && item.isJsonPrimitive()) {
                    int value = safeInt(item, 10);
                    return new ArmorClassInfo(value, String.valueOf(value));
                }
            }
        } else if (acElement.isJsonObject()) {
            firstAc = acElement.getAsJsonObject();
        }
        if (firstAc == null) {
            return new ArmorClassInfo(10, "10");
        }
        int value = getInt(firstAc, "value", 10);
        List<String> armorNames = getObjectNameList(firstAc, "armor");
        String type = getString(firstAc, "type");
        String display;
        if (!armorNames.isEmpty()) {
            display = value + " (" + joinComma(armorNames) + ")";
        } else if (!type.isEmpty() && !"dex".equalsIgnoreCase(type)) {
            display = value + " (" + type + ")";
        } else {
            display = String.valueOf(value);
        }
        return new ArmorClassInfo(value, display);
    }

    @NonNull
    private static String formatMonsterSpeed(@Nullable JsonObject speedObj) {
        if (speedObj == null) {
            return "";
        }
        Map<String, String> ordered = new LinkedHashMap<>();
        String[] preferredKeys = {"walk", "burrow", "climb", "fly", "swim"};
        for (String key : preferredKeys) {
            String value = getString(speedObj, key);
            if (!value.isEmpty()) {
                ordered.put(key, value);
            }
        }
        boolean hover = getBoolean(speedObj, "hover", false);
        for (Map.Entry<String, JsonElement> entry : speedObj.entrySet()) {
            String key = entry.getKey();
            if (ordered.containsKey(key) || "hover".equalsIgnoreCase(key)) {
                continue;
            }
            String value = safeString(entry.getValue());
            if (!value.isEmpty()) {
                ordered.put(key, value);
            }
        }
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, String> entry : ordered.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if ("walk".equalsIgnoreCase(key)) {
                parts.add(value);
            } else if ("fly".equalsIgnoreCase(key) && hover) {
                parts.add("fly " + value + " (hover)");
            } else {
                parts.add(key + " " + value);
            }
        }
        return joinComma(parts);
    }

    @NonNull
    private static String formatSenses(@Nullable JsonObject sensesObj) {
        if (sensesObj == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : sensesObj.entrySet()) {
            String label = entry.getKey().replace('_', ' ').trim();
            String value = safeString(entry.getValue());
            if (!label.isEmpty() && !value.isEmpty()) {
                parts.add(capitalizeFirst(label) + " " + value);
            }
        }
        return joinComma(parts);
    }

    private static void addNamedFeatureSection(
            @NonNull List<CompendiumEntry.Section> sections,
            @NonNull String title,
            @Nullable JsonArray array
    ) {
        if (array == null || array.size() == 0) {
            return;
        }
        List<String> blocks = new ArrayList<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();
            String featureName = getString(obj, "name");
            String featureDesc = cleanMarkdown(getString(obj, "desc"));
            if (!featureName.isEmpty() && !featureDesc.isEmpty()) {
                blocks.add(featureName + ".\n" + featureDesc);
            } else if (!featureName.isEmpty()) {
                blocks.add(featureName);
            } else if (!featureDesc.isEmpty()) {
                blocks.add(featureDesc);
            }
        }
        if (!blocks.isEmpty()) {
            sections.add(new CompendiumEntry.Section(title, joinWithSeparator(blocks, "\n\n")));
        }
    }

    @NonNull
    private static String buildEquipmentSubtitle(
            @NonNull String equipmentCategory,
            @NonNull String weaponCategory,
            @NonNull String weaponRange,
            @NonNull String armorCategory
    ) {
        if (!weaponCategory.isEmpty() || !weaponRange.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            if (!weaponCategory.isEmpty()) {
                sb.append(weaponCategory);
            }
            if (!weaponRange.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(weaponRange);
            }
            if (!sb.toString().toLowerCase(Locale.US).contains("weapon")) {
                sb.append(" Weapon");
            }
            return sb.toString();
        }
        if (!armorCategory.isEmpty()) {
            String lower = armorCategory.toLowerCase(Locale.US);
            if (lower.contains("armor") || lower.contains("shield")) {
                return armorCategory;
            }
            return armorCategory + " Armor";
        }
        return equipmentCategory.isEmpty() ? "Equipment" : equipmentCategory;
    }

    @NonNull
    private static String formatCost(@Nullable JsonObject costObj) {
        if (costObj == null) {
            return "";
        }
        if (!hasNumber(costObj, "quantity")) {
            return "";
        }
        int quantity = getInt(costObj, "quantity", 0);
        String unit = getString(costObj, "unit");
        return unit.isEmpty() ? String.valueOf(quantity) : quantity + " " + unit;
    }

    @NonNull
    private static String formatDamage(@Nullable JsonObject damageObj) {
        if (damageObj == null) {
            return "";
        }
        String dice = getString(damageObj, "damage_dice");
        String type = getNestedString(damageObj, "damage_type", "name");
        if (dice.isEmpty()) {
            return type;
        }
        if (type.isEmpty()) {
            return dice;
        }
        return dice + " " + type.toLowerCase(Locale.US);
    }

    @NonNull
    private static String formatEquipmentArmorClass(@Nullable JsonObject acObj) {
        if (acObj == null || !hasNumber(acObj, "base")) {
            return "";
        }
        int base = getInt(acObj, "base", 0);
        boolean dexBonus = getBoolean(acObj, "dex_bonus", false);
        if (!dexBonus) {
            return String.valueOf(base);
        }
        if (hasNumber(acObj, "max_bonus")) {
            int maxBonus = getInt(acObj, "max_bonus", 0);
            if (maxBonus > 0) {
                return String.format(Locale.US, "%d + Dex modifier (max %d)", base, maxBonus);
            }
        }
        return base + " + Dex modifier";
    }

    @NonNull
    private static String formatWeaponRange(@Nullable JsonObject rangeObj) {
        if (rangeObj == null) {
            return "";
        }
        int normal = getInt(rangeObj, "normal", 0);
        int longRange = getInt(rangeObj, "long", 0);
        if (normal <= 0 && longRange <= 0) {
            return "";
        }
        if (longRange > 0) {
            return String.format(Locale.US, "%d/%d ft.", normal, longRange);
        }
        return String.format(Locale.US, "%d ft.", normal);
    }

    @NonNull
    private static String formatSpellComponents(
            @NonNull List<String> components,
            @NonNull String material,
            boolean ritual
    ) {
        StringBuilder sb = new StringBuilder();
        if (!components.isEmpty()) {
            sb.append(joinComma(components));
        }
        if (!material.isEmpty()) {
            String trimmedMat = material.length() <= 100
                    ? material
                    : material.substring(0, 97).trim() + "...";
            if (sb.length() > 0) {
                sb.append(" (M: ").append(trimmedMat).append(')');
            } else {
                sb.append("M (").append(trimmedMat).append(')');
            }
        }
        if (ritual) {
            if (sb.length() > 0) {
                sb.append(" · Ritual");
            } else {
                sb.append("Ritual");
            }
        }
        return sb.toString();
    }

    private static void addSimpleSection(
            @NonNull List<CompendiumEntry.Section> sections,
            @NonNull String title,
            @NonNull String body
    ) {
        if (!body.isEmpty()) {
            sections.add(new CompendiumEntry.Section(title, body));
        }
    }

    private static int clampSpellLevel(int level) {
        return Math.max(0, Math.min(9, level));
    }

    @NonNull
    private static String formatOrdinal(int level) {
        switch (level) {
            case 1:
                return "1st";
            case 2:
                return "2nd";
            case 3:
                return "3rd";
            default:
                return level + "th";
        }
    }

    private static boolean containsKey(
            @Nullable Set<String> keys,
            @NonNull String storageKey,
            @NonNull String index
    ) {
        return keys != null && (keys.contains(storageKey) || keys.contains(index));
    }

    @Nullable
    private static JsonObject parseObject(@Nullable String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement root = JsonParser.parseString(rawJson);
            return root != null && root.isJsonObject() ? root.getAsJsonObject() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    @Nullable
    private static JsonObject getObject(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement el = obj.get(key);
        return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
    }

    @Nullable
    private static JsonArray getArray(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement el = obj.get(key);
        return el != null && el.isJsonArray() ? el.getAsJsonArray() : null;
    }

    @NonNull
    private static String getString(@NonNull JsonObject obj, @NonNull String key) {
        return safeString(obj.get(key));
    }

    @NonNull
    private static String getNestedString(
            @NonNull JsonObject obj,
            @NonNull String childKey,
            @NonNull String fieldKey
    ) {
        JsonObject child = getObject(obj, childKey);
        return child == null ? "" : getString(child, fieldKey);
    }

    @NonNull
    private static String safeString(@Nullable JsonElement el) {
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
            return "";
        }
        try {
            return el.getAsString().trim();
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    private static boolean hasNumber(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
            return false;
        }
        if (el.getAsJsonPrimitive().isNumber()) {
            return true;
        }
        try {
            Double.parseDouble(el.getAsString().trim());
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static int getInt(@NonNull JsonObject obj, @NonNull String key, int defaultValue) {
        return safeInt(obj.get(key), defaultValue);
    }

    private static int safeInt(@Nullable JsonElement el, int defaultValue) {
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            if (el.getAsJsonPrimitive().isNumber()) {
                return el.getAsInt();
            }
            return Integer.parseInt(el.getAsString().trim());
        } catch (RuntimeException ignored) {
            return defaultValue;
        }
    }

    private static double getDouble(
            @NonNull JsonObject obj,
            @NonNull String key,
            double defaultValue
    ) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            if (el.getAsJsonPrimitive().isNumber()) {
                return el.getAsDouble();
            }
            return Double.parseDouble(el.getAsString().trim());
        } catch (RuntimeException ignored) {
            return defaultValue;
        }
    }

    private static boolean getBoolean(
            @NonNull JsonObject obj,
            @NonNull String key,
            boolean defaultValue
    ) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            if (el.getAsJsonPrimitive().isBoolean()) {
                return el.getAsBoolean();
            }
            String text = el.getAsString().trim().toLowerCase(Locale.US);
            if ("true".equals(text) || "yes".equals(text) || "1".equals(text)) {
                return true;
            }
            if ("false".equals(text) || "no".equals(text) || "0".equals(text)) {
                return false;
            }
            return defaultValue;
        } catch (RuntimeException ignored) {
            return defaultValue;
        }
    }

    @NonNull
    private static List<String> getStringList(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        if (el.isJsonArray()) {
            for (JsonElement item : el.getAsJsonArray()) {
                String value = safeString(item);
                if (!value.isEmpty()) {
                    result.add(value);
                }
            }
        } else if (el.isJsonPrimitive()) {
            String value = safeString(el);
            if (!value.isEmpty()) {
                result.add(value);
            }
        }
        return result;
    }

    @NonNull
    private static List<String> getObjectNameList(@NonNull JsonObject obj, @NonNull String key) {
        JsonArray array = getArray(obj, key);
        if (array == null || array.size() == 0) {
            return Collections.emptyList();
        }
        List<String> names = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            if (element == null || element.isJsonNull()) {
                continue;
            }
            if (element.isJsonObject()) {
                String name = getString(element.getAsJsonObject(), "name");
                if (!name.isEmpty()) {
                    names.add(name);
                }
            } else if (element.isJsonPrimitive()) {
                String name = safeString(element);
                if (!name.isEmpty()) {
                    names.add(name);
                }
            }
        }
        return names;
    }

    @NonNull
    private static String joinCleanedParagraphs(@NonNull List<String> paragraphs) {
        if (paragraphs.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String paragraph : paragraphs) {
            String cleaned = cleanMarkdown(paragraph);
            if (!cleaned.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(cleaned);
            }
        }
        return sb.toString();
    }

    @NonNull
    private static String joinComma(@NonNull List<String> values) {
        return joinWithSeparator(values, ", ");
    }

    @NonNull
    private static String joinWithSeparator(
            @NonNull List<String> values,
            @NonNull String separator
    ) {
        StringBuilder sb = new StringBuilder();
        for (String value : values) {
            if (value == null || value.trim().isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(separator);
            }
            sb.append(value.trim());
        }
        return sb.toString();
    }

    @NonNull
    private static String capitalizeFirst(@NonNull String value) {
        if (value.isEmpty()) {
            return value;
        }
        return value.substring(0, 1).toUpperCase(Locale.US) + value.substring(1);
    }

    private static final class ArmorClassInfo {
        final int value;
        @NonNull final String display;

        ArmorClassInfo(int value, @NonNull String display) {
            this.value = value;
            this.display = display;
        }
    }
}
