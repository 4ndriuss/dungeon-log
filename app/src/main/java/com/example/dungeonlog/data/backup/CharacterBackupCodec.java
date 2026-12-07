package com.example.dungeonlog.data.backup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.combat.ClassFeatureCounter;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.utils.DndMath;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java JSON serializer and recursive-descent parser for {@link CharacterBackupPayload}.
 * Contains no {@code android.*} or {@code org.json.*} runtime dependencies so JVM unit tests
 * run without Android stubs or mocking.
 */
public final class CharacterBackupCodec {

    private static final int MAX_JSON_DEPTH = 64;
    private static final int MAX_FILENAME_SLUG_LENGTH = 48;

    private static final int MIN_LEVEL = 1;
    private static final int MAX_LEVEL = 20;
    private static final int MIN_MAX_HP = 1;
    private static final int MAX_HP_CAP = 999;
    private static final int MIN_ABILITY = 1;
    private static final int MAX_ABILITY = 30;
    private static final int MIN_SPELL_LEVEL = 0;
    private static final int MAX_SPELL_LEVEL = 9;
    private static final int MIN_ARMOR_CLASS = 1;
    private static final int MAX_ARMOR_CLASS = 99;
    private static final int MIN_INITIATIVE = -20;
    private static final int MAX_INITIATIVE = 50;
    private static final int MIN_SPEED = 0;
    private static final int MAX_SPEED = 300;
    private static final int MIN_PROFICIENCY = 1;
    private static final int MAX_PROFICIENCY = 9;

    private CharacterBackupCodec() {
    }

    /**
     * Builds a sanitized export file name like {@code lyra_dawnbringer_dungeonlog.json}.
     */
    @NonNull
    public static String buildExportFileName(@Nullable String characterName) {
        String raw = characterName == null ? "" : characterName.trim().toLowerCase(Locale.US);
        StringBuilder slug = new StringBuilder();
        boolean lastWasUnderscore = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                slug.append(c);
                lastWasUnderscore = false;
            } else if (!lastWasUnderscore && slug.length() > 0) {
                slug.append('_');
                lastWasUnderscore = true;
            }
            if (slug.length() >= MAX_FILENAME_SLUG_LENGTH) {
                break;
            }
        }
        while (slug.length() > 0 && slug.charAt(slug.length() - 1) == '_') {
            slug.deleteCharAt(slug.length() - 1);
        }
        String base = slug.length() == 0 ? "character" : slug.toString();
        return base + "_dungeonlog.json";
    }

    /**
     * Serializes a {@link CharacterBackupPayload} to formatted UTF-8 JSON.
     */
    @NonNull
    public static String serialize(@NonNull CharacterBackupPayload payload) {
        if (payload == null) {
            throw new IllegalArgumentException("Backup payload cannot be null");
        }
        StringBuilder sb = new StringBuilder(2048);
        sb.append("{\n");
        appendIntField(sb, 1, "schemaVersion", payload.schemaVersion, true);
        appendLongField(sb, 1, "exportedAt", payload.exportedAt, true);

        indent(sb, 1);
        appendJsonString(sb, "character");
        sb.append(": ");
        appendCharacter(sb, payload.character, 1);
        sb.append(",\n");

        indent(sb, 1);
        appendJsonString(sb, "items");
        sb.append(": ");
        appendItems(sb, payload.items, 1);
        sb.append(",\n");

        indent(sb, 1);
        appendJsonString(sb, "spells");
        sb.append(": ");
        appendSpells(sb, payload.spells, 1);
        sb.append(",\n");

        indent(sb, 1);
        appendJsonString(sb, "journalEntries");
        sb.append(": ");
        appendJournalEntries(sb, payload.journalEntries, 1);
        sb.append(",\n");

        indent(sb, 1);
        appendJsonString(sb, "classFeatures");
        sb.append(": ");
        appendClassFeatures(sb, payload.classFeatures, 1);
        sb.append(",\n");

        indent(sb, 1);
        appendJsonString(sb, "attacks");
        sb.append(": ");
        appendAttacks(sb, payload.attacks, 1);
        sb.append(",\n");

        indent(sb, 1);
        appendJsonString(sb, "deathSaves");
        sb.append(": ");
        appendDeathSaves(sb, payload.deathSaves, 1);
        sb.append(",\n");

        indent(sb, 1);
        appendJsonString(sb, "concentration");
        sb.append(": ");
        appendConcentration(sb, payload.concentration, 1);
        sb.append("\n}\n");
        return sb.toString();
    }

    /**
     * Parses, validates, and clamps a DungeonLog character backup JSON string.
     *
     * @throws IllegalArgumentException if the JSON is malformed, truncated, has wrong types,
     *                                  unsupported schemaVersion, or misses required fields.
     */
    @NonNull
    public static CharacterBackupPayload deserialize(@Nullable String json) throws IllegalArgumentException {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("Backup JSON is empty");
        }

        Object parsed = new JsonParser(json).parse();
        Map<String, Object> root = requireObject(parsed, "root");

        int schemaVersion = CharacterBackupPayload.CURRENT_SCHEMA_VERSION;
        if (root.containsKey("schemaVersion") && root.get("schemaVersion") != null) {
            Number versionNum = requireNumber(root.get("schemaVersion"), "schemaVersion");
            if (!isExactInteger(versionNum)) {
                throw new IllegalArgumentException("Field 'schemaVersion' must be an integer");
            }
            long versionLong = versionNum.longValue();
            if (versionLong < CharacterBackupPayload.MIN_SUPPORTED_SCHEMA_VERSION
                    || versionLong > CharacterBackupPayload.CURRENT_SCHEMA_VERSION) {
                throw new IllegalArgumentException(
                        "Unsupported backup schemaVersion: " + versionLong
                );
            }
            schemaVersion = (int) versionLong;
        }

        long now = System.currentTimeMillis();
        long exportedAt = readNonNegativeLong(root, "exportedAt", now);

        if (!root.containsKey("character") || root.get("character") == null) {
            throw new IllegalArgumentException("Missing required 'character' object");
        }
        Map<String, Object> charObj = requireObject(root.get("character"), "character");
        CharacterEntity character = parseCharacter(charObj, now);

        List<ItemEntity> items = parseItems(root.get("items"));
        List<SpellEntity> spells = parseSpells(root.get("spells"));
        List<JournalEntryEntity> journalEntries = parseJournalEntries(root.get("journalEntries"), now);
        List<ClassFeatureCounter> classFeatures = parseClassFeatures(root.get("classFeatures"));
        List<CharacterAttack> attacks = parseAttacks(root.get("attacks"));
        DeathSaveState deathSaves = parseDeathSaves(root.get("deathSaves"));
        ConcentrationState concentration = parseConcentration(root.get("concentration"));

        return new CharacterBackupPayload(
                schemaVersion,
                exportedAt,
                character,
                items,
                spells,
                journalEntries,
                classFeatures,
                attacks,
                deathSaves,
                concentration
        );
    }

    // -------------------------------------------------------------------------
    // Entity Serializers
    // -------------------------------------------------------------------------

    private static void appendCharacter(@NonNull StringBuilder sb, @NonNull CharacterEntity c, int depth) {
        sb.append("{\n");
        int inner = depth + 1;
        appendStringField(sb, inner, "name", c.name, true);
        appendStringField(sb, inner, "species", c.species, true);
        appendStringField(sb, inner, "characterClass", c.characterClass, true);
        appendStringField(sb, inner, "background", c.background, true);
        appendIntField(sb, inner, "level", c.level, true);
        appendIntField(sb, inner, "currentHp", c.currentHp, true);
        appendIntField(sb, inner, "maxHp", c.maxHp, true);
        appendIntField(sb, inner, "tempHp", c.tempHp, true);
        appendIntField(sb, inner, "armorClass", c.armorClass, true);
        appendIntField(sb, inner, "initiative", c.initiative, true);
        appendIntField(sb, inner, "speed", c.speed, true);
        appendIntField(sb, inner, "proficiencyBonus", c.proficiencyBonus, true);
        appendIntField(sb, inner, "strength", c.strength, true);
        appendIntField(sb, inner, "dexterity", c.dexterity, true);
        appendIntField(sb, inner, "constitution", c.constitution, true);
        appendIntField(sb, inner, "intelligence", c.intelligence, true);
        appendIntField(sb, inner, "wisdom", c.wisdom, true);
        appendIntField(sb, inner, "charisma", c.charisma, true);
        appendIntField(sb, inner, "hitDiceTotal", c.hitDiceTotal, true);
        appendIntField(sb, inner, "hitDiceUsed", c.hitDiceUsed, true);
        appendStringField(sb, inner, "conditions", c.conditions, true);
        appendStringField(sb, inner, "proficientSaves", c.proficientSaves, true);
        appendStringField(sb, inner, "proficientSkills", c.proficientSkills, true);
        appendStringField(sb, inner, "spellSlotsMax", c.spellSlotsMax, true);
        appendStringField(sb, inner, "spellSlotsUsed", c.spellSlotsUsed, true);
        appendIntField(sb, inner, "cp", c.cp, true);
        appendIntField(sb, inner, "sp", c.sp, true);
        appendIntField(sb, inner, "ep", c.ep, true);
        appendIntField(sb, inner, "gp", c.gp, true);
        appendIntField(sb, inner, "pp", c.pp, true);
        appendLongField(sb, inner, "updatedAt", c.updatedAt, false);
        indent(sb, depth);
        sb.append('}');
    }

    private static void appendItems(@NonNull StringBuilder sb, @NonNull List<ItemEntity> items, int depth) {
        if (items.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        int itemDepth = depth + 1;
        int fieldDepth = depth + 2;
        for (int i = 0; i < items.size(); i++) {
            ItemEntity item = items.get(i);
            indent(sb, itemDepth);
            sb.append("{\n");
            appendStringField(sb, fieldDepth, "name", item.name, true);
            appendIntField(sb, fieldDepth, "quantity", item.quantity, true);
            appendDoubleField(sb, fieldDepth, "weight", item.weight, true);
            appendBooleanField(sb, fieldDepth, "equipped", item.equipped, true);
            appendStringField(sb, fieldDepth, "description", item.description, false);
            indent(sb, itemDepth);
            sb.append('}');
            if (i + 1 < items.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        indent(sb, depth);
        sb.append(']');
    }

    private static void appendSpells(@NonNull StringBuilder sb, @NonNull List<SpellEntity> spells, int depth) {
        if (spells.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        int itemDepth = depth + 1;
        int fieldDepth = depth + 2;
        for (int i = 0; i < spells.size(); i++) {
            SpellEntity spell = spells.get(i);
            indent(sb, itemDepth);
            sb.append("{\n");
            appendStringField(sb, fieldDepth, "name", spell.name, true);
            appendIntField(sb, fieldDepth, "level", spell.level, true);
            appendStringField(sb, fieldDepth, "school", spell.school, true);
            appendStringField(sb, fieldDepth, "castingTime", spell.castingTime, true);
            appendStringField(sb, fieldDepth, "range", spell.range, true);
            appendStringField(sb, fieldDepth, "duration", spell.duration, true);
            appendStringField(sb, fieldDepth, "components", spell.components, true);
            appendStringField(sb, fieldDepth, "description", spell.description, true);
            appendBooleanField(sb, fieldDepth, "prepared", spell.prepared, false);
            indent(sb, itemDepth);
            sb.append('}');
            if (i + 1 < spells.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        indent(sb, depth);
        sb.append(']');
    }

    private static void appendJournalEntries(
            @NonNull StringBuilder sb,
            @NonNull List<JournalEntryEntity> entries,
            int depth
    ) {
        if (entries.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        int itemDepth = depth + 1;
        int fieldDepth = depth + 2;
        for (int i = 0; i < entries.size(); i++) {
            JournalEntryEntity entry = entries.get(i);
            indent(sb, itemDepth);
            sb.append("{\n");
            appendStringField(sb, fieldDepth, "title", entry.title, true);
            appendStringField(sb, fieldDepth, "content", entry.content, true);
            appendStringField(sb, fieldDepth, "category", entry.category, true);
            appendStringField(sb, fieldDepth, "tags", entry.tags, true);
            appendLongField(sb, fieldDepth, "createdAt", entry.createdAt, true);
            appendLongField(sb, fieldDepth, "updatedAt", entry.updatedAt, false);
            indent(sb, itemDepth);
            sb.append('}');
            if (i + 1 < entries.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        indent(sb, depth);
        sb.append(']');
    }

    private static void appendClassFeatures(
            @NonNull StringBuilder sb,
            @NonNull List<ClassFeatureCounter> features,
            int depth
    ) {
        if (features.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        int itemDepth = depth + 1;
        int fieldDepth = depth + 2;
        for (int i = 0; i < features.size(); i++) {
            ClassFeatureCounter feature = features.get(i);
            indent(sb, itemDepth);
            sb.append("{\n");
            appendStringField(sb, fieldDepth, "id", feature.id, true);
            appendStringField(sb, fieldDepth, "name", feature.name, true);
            appendIntField(sb, fieldDepth, "maxUses", feature.maxUses, true);
            appendIntField(sb, fieldDepth, "remainingUses", feature.remainingUses, true);
            appendStringField(sb, fieldDepth, "resetType", feature.resetType.name(), false);
            indent(sb, itemDepth);
            sb.append('}');
            if (i + 1 < features.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        indent(sb, depth);
        sb.append(']');
    }

    private static void appendAttacks(
            @NonNull StringBuilder sb,
            @NonNull List<CharacterAttack> attacks,
            int depth
    ) {
        if (attacks.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        int itemDepth = depth + 1;
        int fieldDepth = depth + 2;
        for (int i = 0; i < attacks.size(); i++) {
            CharacterAttack attack = attacks.get(i);
            indent(sb, itemDepth);
            sb.append("{\n");
            appendStringField(sb, fieldDepth, "id", attack.id, true);
            appendStringField(sb, fieldDepth, "name", attack.name, true);
            appendIntField(sb, fieldDepth, "attackBonus", attack.attackBonus, true);
            appendIntField(sb, fieldDepth, "damageCount", attack.damageCount, true);
            appendIntField(sb, fieldDepth, "damageSides", attack.damageSides, true);
            appendIntField(sb, fieldDepth, "damageBonus", attack.damageBonus, true);
            appendStringField(sb, fieldDepth, "damageType", attack.damageType, false);
            indent(sb, itemDepth);
            sb.append('}');
            if (i + 1 < attacks.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        indent(sb, depth);
        sb.append(']');
    }

    private static void appendDeathSaves(
            @NonNull StringBuilder sb,
            @NonNull DeathSaveState deathSaves,
            int depth
    ) {
        sb.append("{\n");
        int inner = depth + 1;
        appendIntField(sb, inner, "successes", deathSaves.successes, true);
        appendIntField(sb, inner, "failures", deathSaves.failures, false);
        indent(sb, depth);
        sb.append('}');
    }

    private static void appendConcentration(
            @NonNull StringBuilder sb,
            @NonNull ConcentrationState concentration,
            int depth
    ) {
        sb.append("{\n");
        int inner = depth + 1;
        appendStringField(sb, inner, "activeSpellName", concentration.activeSpellName, false);
        indent(sb, depth);
        sb.append('}');
    }

    // -------------------------------------------------------------------------
    // Entity Parsers & Validation
    // -------------------------------------------------------------------------

    @NonNull
    private static CharacterEntity parseCharacter(@NonNull Map<String, Object> obj, long fallbackTimestamp) {
        String name = readRequiredString(obj, "name", "character.name");

        CharacterEntity c = new CharacterEntity();
        c.id = 0;
        c.name = name;
        c.species = readOptionalString(obj, "species", "character.species", "");
        c.characterClass = readOptionalString(obj, "characterClass", "character.characterClass", "");
        c.background = readOptionalString(obj, "background", "character.background", "");

        c.level = readClampedInt(obj, "level", "character.level", 1, MIN_LEVEL, MAX_LEVEL);
        c.maxHp = readClampedInt(obj, "maxHp", "character.maxHp", 10, MIN_MAX_HP, MAX_HP_CAP);
        c.currentHp = readClampedInt(obj, "currentHp", "character.currentHp", c.maxHp, 0, c.maxHp);
        c.tempHp = readClampedInt(obj, "tempHp", "character.tempHp", 0, 0, MAX_HP_CAP);
        c.armorClass = readClampedInt(obj, "armorClass", "character.armorClass", 10, MIN_ARMOR_CLASS, MAX_ARMOR_CLASS);
        c.initiative = readClampedInt(obj, "initiative", "character.initiative", 0, MIN_INITIATIVE, MAX_INITIATIVE);
        c.speed = readClampedInt(obj, "speed", "character.speed", 30, MIN_SPEED, MAX_SPEED);
        c.proficiencyBonus = readClampedInt(
                obj,
                "proficiencyBonus",
                "character.proficiencyBonus",
                DndMath.proficiencyBonusForLevel(c.level),
                MIN_PROFICIENCY,
                MAX_PROFICIENCY
        );

        c.strength = readClampedInt(obj, "strength", "character.strength", 10, MIN_ABILITY, MAX_ABILITY);
        c.dexterity = readClampedInt(obj, "dexterity", "character.dexterity", 10, MIN_ABILITY, MAX_ABILITY);
        c.constitution = readClampedInt(obj, "constitution", "character.constitution", 10, MIN_ABILITY, MAX_ABILITY);
        c.intelligence = readClampedInt(obj, "intelligence", "character.intelligence", 10, MIN_ABILITY, MAX_ABILITY);
        c.wisdom = readClampedInt(obj, "wisdom", "character.wisdom", 10, MIN_ABILITY, MAX_ABILITY);
        c.charisma = readClampedInt(obj, "charisma", "character.charisma", 10, MIN_ABILITY, MAX_ABILITY);

        c.hitDiceTotal = readClampedInt(obj, "hitDiceTotal", "character.hitDiceTotal", c.level, MIN_LEVEL, MAX_LEVEL);
        c.hitDiceUsed = readClampedInt(obj, "hitDiceUsed", "character.hitDiceUsed", 0, 0, c.hitDiceTotal);

        c.conditions = readOptionalString(obj, "conditions", "character.conditions", "");
        c.proficientSaves = readOptionalString(obj, "proficientSaves", "character.proficientSaves", "");
        c.proficientSkills = readOptionalString(obj, "proficientSkills", "character.proficientSkills", "");

        String rawSlotsMax = readOptionalString(obj, "spellSlotsMax", "character.spellSlotsMax", "0,0,0,0,0,0,0,0,0");
        String rawSlotsUsed = readOptionalString(obj, "spellSlotsUsed", "character.spellSlotsUsed", "0,0,0,0,0,0,0,0,0");
        c.spellSlotsMax = DndMath.toIntArrayCsv(DndMath.parseIntArrayCsv(rawSlotsMax, DndMath.SPELL_SLOT_LEVELS));
        c.spellSlotsUsed = DndMath.toIntArrayCsv(DndMath.parseIntArrayCsv(rawSlotsUsed, DndMath.SPELL_SLOT_LEVELS));

        c.cp = readClampedInt(obj, "cp", "character.cp", 0, 0, Integer.MAX_VALUE);
        c.sp = readClampedInt(obj, "sp", "character.sp", 0, 0, Integer.MAX_VALUE);
        c.ep = readClampedInt(obj, "ep", "character.ep", 0, 0, Integer.MAX_VALUE);
        c.gp = readClampedInt(obj, "gp", "character.gp", 0, 0, Integer.MAX_VALUE);
        c.pp = readClampedInt(obj, "pp", "character.pp", 0, 0, Integer.MAX_VALUE);

        c.updatedAt = readNonNegativeLong(obj, "updatedAt", fallbackTimestamp);
        return c;
    }

    @NonNull
    private static List<ItemEntity> parseItems(@Nullable Object raw) {
        if (raw == null) {
            return new ArrayList<>();
        }
        List<Object> array = requireArray(raw, "items");
        List<ItemEntity> items = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            String path = "items[" + i + "]";
            Map<String, Object> obj = requireObject(array.get(i), path);
            ItemEntity item = new ItemEntity();
            item.id = 0;
            item.characterId = 0;
            item.name = readRequiredString(obj, "name", path + ".name");
            item.quantity = readClampedInt(obj, "quantity", path + ".quantity", 1, 0, Integer.MAX_VALUE);
            item.weight = readNonNegativeDouble(obj, "weight", path + ".weight", 0.0);
            item.equipped = readOptionalBoolean(obj, "equipped", path + ".equipped", false);
            item.description = readOptionalString(obj, "description", path + ".description", "");
            items.add(item);
        }
        return items;
    }

    @NonNull
    private static List<SpellEntity> parseSpells(@Nullable Object raw) {
        if (raw == null) {
            return new ArrayList<>();
        }
        List<Object> array = requireArray(raw, "spells");
        List<SpellEntity> spells = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            String path = "spells[" + i + "]";
            Map<String, Object> obj = requireObject(array.get(i), path);
            SpellEntity spell = new SpellEntity();
            spell.id = 0;
            spell.characterId = 0;
            spell.name = readRequiredString(obj, "name", path + ".name");
            spell.level = readClampedInt(obj, "level", path + ".level", 0, MIN_SPELL_LEVEL, MAX_SPELL_LEVEL);
            spell.school = readOptionalString(obj, "school", path + ".school", "");
            spell.castingTime = readOptionalString(obj, "castingTime", path + ".castingTime", "");
            spell.range = readOptionalString(obj, "range", path + ".range", "");
            spell.duration = readOptionalString(obj, "duration", path + ".duration", "");
            spell.components = readOptionalString(obj, "components", path + ".components", "");
            spell.description = readOptionalString(obj, "description", path + ".description", "");
            spell.prepared = readOptionalBoolean(obj, "prepared", path + ".prepared", false);
            spells.add(spell);
        }
        return spells;
    }

    @NonNull
    private static List<JournalEntryEntity> parseJournalEntries(@Nullable Object raw, long fallbackTimestamp) {
        if (raw == null) {
            return new ArrayList<>();
        }
        List<Object> array = requireArray(raw, "journalEntries");
        List<JournalEntryEntity> entries = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            String path = "journalEntries[" + i + "]";
            Map<String, Object> obj = requireObject(array.get(i), path);
            JournalEntryEntity entry = new JournalEntryEntity();
            entry.id = 0;
            entry.characterId = null;
            entry.title = readRequiredString(obj, "title", path + ".title");
            entry.content = readOptionalString(obj, "content", path + ".content", "");
            String rawCategory = readOptionalString(obj, "category", path + ".category", JournalEntryEntity.CATEGORY_NOTE);
            entry.category = normalizeJournalCategory(rawCategory);
            entry.tags = readOptionalString(obj, "tags", path + ".tags", "");
            entry.createdAt = readNonNegativeLong(obj, "createdAt", fallbackTimestamp);
            entry.updatedAt = readNonNegativeLong(obj, "updatedAt", entry.createdAt);
            entries.add(entry);
        }
        return entries;
    }

    @NonNull
    private static String normalizeJournalCategory(@Nullable String raw) {
        if (raw == null) {
            return JournalEntryEntity.CATEGORY_NOTE;
        }
        String upper = raw.trim().toUpperCase(Locale.US);
        if (JournalEntryEntity.CATEGORY_SESSION.equals(upper)
                || JournalEntryEntity.CATEGORY_NPC.equals(upper)
                || JournalEntryEntity.CATEGORY_LOCATION.equals(upper)
                || JournalEntryEntity.CATEGORY_NOTE.equals(upper)) {
            return upper;
        }
        return JournalEntryEntity.CATEGORY_NOTE;
    }

    @NonNull
    private static List<ClassFeatureCounter> parseClassFeatures(@Nullable Object raw) {
        if (raw == null) {
            return new ArrayList<>();
        }
        List<Object> array = requireArray(raw, "classFeatures");
        List<ClassFeatureCounter> features = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            String path = "classFeatures[" + i + "]";
            Map<String, Object> obj = requireObject(array.get(i), path);
            String id = readOptionalString(obj, "id", path + ".id", "");
            String name = readRequiredString(obj, "name", path + ".name");
            int maxUses = readClampedInt(
                    obj,
                    "maxUses",
                    path + ".maxUses",
                    ClassFeatureCounter.MIN_MAX_USES,
                    ClassFeatureCounter.MIN_MAX_USES,
                    ClassFeatureCounter.MAX_MAX_USES
            );
            int remainingUses = readClampedInt(
                    obj,
                    "remainingUses",
                    path + ".remainingUses",
                    maxUses,
                    0,
                    maxUses
            );
            String rawResetType = readOptionalString(
                    obj,
                    "resetType",
                    path + ".resetType",
                    ClassFeatureCounter.ResetType.LONG_REST.name()
            );
            ClassFeatureCounter.ResetType resetType = parseResetType(rawResetType);
            features.add(new ClassFeatureCounter(id, name, maxUses, remainingUses, resetType));
        }
        return features;
    }

    @NonNull
    private static ClassFeatureCounter.ResetType parseResetType(@Nullable String raw) {
        if (raw == null) {
            return ClassFeatureCounter.ResetType.LONG_REST;
        }
        try {
            return ClassFeatureCounter.ResetType.valueOf(raw.trim().toUpperCase(Locale.US));
        } catch (IllegalArgumentException ignored) {
            return ClassFeatureCounter.ResetType.LONG_REST;
        }
    }

    @NonNull
    private static List<CharacterAttack> parseAttacks(@Nullable Object raw) {
        if (raw == null) {
            return new ArrayList<>();
        }
        List<Object> array = requireArray(raw, "attacks");
        List<CharacterAttack> attacks = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            String path = "attacks[" + i + "]";
            Map<String, Object> obj = requireObject(array.get(i), path);
            String id = readOptionalString(obj, "id", path + ".id", "");
            String name = readRequiredString(obj, "name", path + ".name");
            int attackBonus = readClampedInt(
                    obj,
                    "attackBonus",
                    path + ".attackBonus",
                    0,
                    CharacterAttack.MIN_BONUS,
                    CharacterAttack.MAX_BONUS
            );
            int damageCount = readClampedInt(
                    obj,
                    "damageCount",
                    path + ".damageCount",
                    CharacterAttack.MIN_DICE,
                    CharacterAttack.MIN_DICE,
                    CharacterAttack.MAX_DICE
            );
            int rawDamageSides = readClampedInt(
                    obj,
                    "damageSides",
                    path + ".damageSides",
                    8,
                    Integer.MIN_VALUE,
                    Integer.MAX_VALUE
            );
            int damageSides = CharacterAttack.sanitizeDamageSides(rawDamageSides);
            int damageBonus = readClampedInt(
                    obj,
                    "damageBonus",
                    path + ".damageBonus",
                    0,
                    CharacterAttack.MIN_BONUS,
                    CharacterAttack.MAX_BONUS
            );
            String damageType = readOptionalString(obj, "damageType", path + ".damageType", "");
            attacks.add(new CharacterAttack(
                    id,
                    name,
                    attackBonus,
                    damageCount,
                    damageSides,
                    damageBonus,
                    damageType
            ));
        }
        return attacks;
    }

    @NonNull
    private static DeathSaveState parseDeathSaves(@Nullable Object raw) {
        if (raw == null) {
            return DeathSaveState.empty();
        }
        Map<String, Object> obj = requireObject(raw, "deathSaves");
        int successes = readClampedInt(
                obj,
                "successes",
                "deathSaves.successes",
                0,
                0,
                DeathSaveState.MAX_MARKS
        );
        int failures = readClampedInt(
                obj,
                "failures",
                "deathSaves.failures",
                0,
                0,
                DeathSaveState.MAX_MARKS
        );
        return new DeathSaveState(successes, failures);
    }

    @NonNull
    private static ConcentrationState parseConcentration(@Nullable Object raw) {
        if (raw == null) {
            return ConcentrationState.empty();
        }
        Map<String, Object> obj = requireObject(raw, "concentration");
        String activeSpellName = readOptionalString(
                obj,
                "activeSpellName",
                "concentration.activeSpellName",
                ""
        );
        return ConcentrationState.of(activeSpellName);
    }

    // -------------------------------------------------------------------------
    // Typed Field Readers
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    @NonNull
    private static Map<String, Object> requireObject(@Nullable Object value, @NonNull String path) {
        if (!(value instanceof Map)) {
            throw new IllegalArgumentException("Expected JSON object at '" + path + "'");
        }
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    @NonNull
    private static List<Object> requireArray(@Nullable Object value, @NonNull String path) {
        if (!(value instanceof List)) {
            throw new IllegalArgumentException("Expected JSON array at '" + path + "'");
        }
        return (List<Object>) value;
    }

    @NonNull
    private static Number requireNumber(@Nullable Object value, @NonNull String path) {
        if (!(value instanceof Number)) {
            throw new IllegalArgumentException("Expected number at '" + path + "'");
        }
        return (Number) value;
    }

    @NonNull
    private static String readRequiredString(
            @NonNull Map<String, Object> obj,
            @NonNull String key,
            @NonNull String path
    ) {
        Object value = obj.get(key);
        if (!(value instanceof String)) {
            throw new IllegalArgumentException("Missing or invalid required string '" + path + "'");
        }
        String trimmed = ((String) value).trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Required field '" + path + "' cannot be blank");
        }
        return trimmed;
    }

    @NonNull
    private static String readOptionalString(
            @NonNull Map<String, Object> obj,
            @NonNull String key,
            @NonNull String path,
            @NonNull String defaultValue
    ) {
        if (!obj.containsKey(key) || obj.get(key) == null) {
            return defaultValue;
        }
        Object value = obj.get(key);
        if (!(value instanceof String)) {
            throw new IllegalArgumentException("Expected string at '" + path + "'");
        }
        return (String) value;
    }

    private static boolean readOptionalBoolean(
            @NonNull Map<String, Object> obj,
            @NonNull String key,
            @NonNull String path,
            boolean defaultValue
    ) {
        if (!obj.containsKey(key) || obj.get(key) == null) {
            return defaultValue;
        }
        Object value = obj.get(key);
        if (!(value instanceof Boolean)) {
            throw new IllegalArgumentException("Expected boolean at '" + path + "'");
        }
        return (Boolean) value;
    }

    private static int readClampedInt(
            @NonNull Map<String, Object> obj,
            @NonNull String key,
            @NonNull String path,
            int defaultValue,
            int min,
            int max
    ) {
        if (!obj.containsKey(key) || obj.get(key) == null) {
            return defaultValue;
        }
        Number num = requireNumber(obj.get(key), path);
        return clampToInt(num, min, max);
    }

    private static double readNonNegativeDouble(
            @NonNull Map<String, Object> obj,
            @NonNull String key,
            @NonNull String path,
            double defaultValue
    ) {
        if (!obj.containsKey(key) || obj.get(key) == null) {
            return defaultValue;
        }
        Number num = requireNumber(obj.get(key), path);
        double value = num.doubleValue();
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0.0) {
            return 0.0;
        }
        return value;
    }

    private static long readNonNegativeLong(
            @NonNull Map<String, Object> obj,
            @NonNull String key,
            long defaultValue
    ) {
        if (!obj.containsKey(key) || obj.get(key) == null) {
            return defaultValue;
        }
        Number num = requireNumber(obj.get(key), key);
        long value;
        if (num instanceof Long || num instanceof Integer) {
            value = num.longValue();
        } else {
            double d = num.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d) || d <= 0.0) {
                return 0L;
            }
            if (d >= Long.MAX_VALUE) {
                return Long.MAX_VALUE;
            }
            value = Math.round(d);
        }
        return Math.max(0L, value);
    }

    private static int clampToInt(@NonNull Number number, int min, int max) {
        if (number instanceof Long || number instanceof Integer) {
            long value = number.longValue();
            if (value < min) {
                return min;
            }
            if (value > max) {
                return max;
            }
            return (int) value;
        }
        double value = number.doubleValue();
        if (Double.isNaN(value) || value <= min) {
            return min;
        }
        if (value >= max) {
            return max;
        }
        return (int) Math.round(value);
    }

    private static boolean isExactInteger(@NonNull Number number) {
        if (number instanceof Long || number instanceof Integer) {
            return true;
        }
        double d = number.doubleValue();
        return !Double.isNaN(d) && !Double.isInfinite(d) && Math.floor(d) == d;
    }

    // -------------------------------------------------------------------------
    // JSON Formatting Helpers
    // -------------------------------------------------------------------------

    private static void indent(@NonNull StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) {
            sb.append("  ");
        }
    }

    private static void appendStringField(
            @NonNull StringBuilder sb,
            int depth,
            @NonNull String key,
            @Nullable String value,
            boolean trailingComma
    ) {
        indent(sb, depth);
        appendJsonString(sb, key);
        sb.append(": ");
        appendJsonString(sb, value == null ? "" : value);
        if (trailingComma) {
            sb.append(',');
        }
        sb.append('\n');
    }

    private static void appendIntField(
            @NonNull StringBuilder sb,
            int depth,
            @NonNull String key,
            int value,
            boolean trailingComma
    ) {
        indent(sb, depth);
        appendJsonString(sb, key);
        sb.append(": ").append(value);
        if (trailingComma) {
            sb.append(',');
        }
        sb.append('\n');
    }

    private static void appendLongField(
            @NonNull StringBuilder sb,
            int depth,
            @NonNull String key,
            long value,
            boolean trailingComma
    ) {
        indent(sb, depth);
        appendJsonString(sb, key);
        sb.append(": ").append(value);
        if (trailingComma) {
            sb.append(',');
        }
        sb.append('\n');
    }

    private static void appendDoubleField(
            @NonNull StringBuilder sb,
            int depth,
            @NonNull String key,
            double value,
            boolean trailingComma
    ) {
        indent(sb, depth);
        appendJsonString(sb, key);
        double safe = (Double.isNaN(value) || Double.isInfinite(value)) ? 0.0 : value;
        sb.append(": ").append(Double.toString(safe));
        if (trailingComma) {
            sb.append(',');
        }
        sb.append('\n');
    }

    private static void appendBooleanField(
            @NonNull StringBuilder sb,
            int depth,
            @NonNull String key,
            boolean value,
            boolean trailingComma
    ) {
        indent(sb, depth);
        appendJsonString(sb, key);
        sb.append(": ").append(value ? "true" : "false");
        if (trailingComma) {
            sb.append(',');
        }
        sb.append('\n');
    }

    private static void appendJsonString(@NonNull StringBuilder sb, @NonNull String text) {
        sb.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format(Locale.US, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    // -------------------------------------------------------------------------
    // Recursive-Descent RFC 8259 JSON Parser
    // -------------------------------------------------------------------------

    private static final class JsonParser {
        private final String input;
        private final int length;
        private int pos;

        JsonParser(@NonNull String input) {
            this.input = input;
            this.length = input.length();
            this.pos = 0;
            // Gracefully ignore leading UTF-8 BOM if present.
            if (this.length > 0 && this.input.charAt(0) == '\uFEFF') {
                this.pos = 1;
            }
        }

        @Nullable
        Object parse() {
            skipWhitespace();
            if (pos >= length) {
                throw error("Unexpected end of JSON input");
            }
            Object value = parseValue(0);
            skipWhitespace();
            if (pos != length) {
                throw error("Unexpected trailing character '" + input.charAt(pos) + "'");
            }
            return value;
        }

        @Nullable
        private Object parseValue(int depth) {
            if (depth > MAX_JSON_DEPTH) {
                throw error("JSON nesting exceeds maximum depth of " + MAX_JSON_DEPTH);
            }
            skipWhitespace();
            if (pos >= length) {
                throw error("Unexpected end of JSON input while reading value");
            }
            char c = input.charAt(pos);
            switch (c) {
                case '{':
                    return parseObject(depth + 1);
                case '[':
                    return parseArray(depth + 1);
                case '"':
                    return parseString();
                case 't':
                    return parseLiteral("true", Boolean.TRUE);
                case 'f':
                    return parseLiteral("false", Boolean.FALSE);
                case 'n':
                    return parseLiteral("null", null);
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return parseNumber();
                    }
                    throw error("Unexpected character '" + c + "'");
            }
        }

        @NonNull
        private Map<String, Object> parseObject(int depth) {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (pos < length && input.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (pos >= length || input.charAt(pos) != '"') {
                    throw error("Expected string key in JSON object");
                }
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue(depth);
                map.put(key, value);
                skipWhitespace();
                if (pos >= length) {
                    throw error("Unterminated JSON object");
                }
                char next = input.charAt(pos);
                if (next == '}') {
                    pos++;
                    return map;
                }
                if (next != ',') {
                    throw error("Expected ',' or '}' in JSON object");
                }
                pos++;
            }
        }

        @NonNull
        private List<Object> parseArray(int depth) {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (pos < length && input.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue(depth));
                skipWhitespace();
                if (pos >= length) {
                    throw error("Unterminated JSON array");
                }
                char next = input.charAt(pos);
                if (next == ']') {
                    pos++;
                    return list;
                }
                if (next != ',') {
                    throw error("Expected ',' or ']' in JSON array");
                }
                pos++;
            }
        }

        @NonNull
        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < length) {
                char c = input.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= length) {
                        throw error("Unterminated escape sequence in string");
                    }
                    char esc = input.charAt(pos++);
                    switch (esc) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            sb.append(parseUnicodeEscape());
                            break;
                        default:
                            throw error("Invalid escape sequence '\\" + esc + "'");
                    }
                } else if (c < 0x20) {
                    throw error("Unescaped control character in JSON string");
                } else {
                    sb.append(c);
                }
            }
            throw error("Unterminated JSON string");
        }

        private char parseUnicodeEscape() {
            if (pos + 4 > length) {
                throw error("Incomplete unicode escape sequence");
            }
            int codePoint = 0;
            for (int i = 0; i < 4; i++) {
                char hex = input.charAt(pos++);
                int digit = Character.digit(hex, 16);
                if (digit < 0) {
                    throw error("Invalid hex digit '" + hex + "' in unicode escape");
                }
                codePoint = (codePoint << 4) | digit;
            }
            return (char) codePoint;
        }

        @NonNull
        private Number parseNumber() {
            int start = pos;
            if (input.charAt(pos) == '-') {
                pos++;
                if (pos >= length) {
                    throw error("Invalid number: trailing '-'");
                }
            }
            char firstDigit = input.charAt(pos);
            if (firstDigit == '0') {
                pos++;
                if (pos < length && isDigit(input.charAt(pos))) {
                    throw error("Invalid number: leading zeros are not permitted");
                }
            } else if (firstDigit >= '1' && firstDigit <= '9') {
                pos++;
                while (pos < length && isDigit(input.charAt(pos))) {
                    pos++;
                }
            } else {
                throw error("Invalid number starting with '" + firstDigit + "'");
            }

            boolean isFloating = false;
            if (pos < length && input.charAt(pos) == '.') {
                isFloating = true;
                pos++;
                if (pos >= length || !isDigit(input.charAt(pos))) {
                    throw error("Invalid number: expected digit after decimal point");
                }
                while (pos < length && isDigit(input.charAt(pos))) {
                    pos++;
                }
            }

            if (pos < length && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
                isFloating = true;
                pos++;
                if (pos < length && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) {
                    pos++;
                }
                if (pos >= length || !isDigit(input.charAt(pos))) {
                    throw error("Invalid number: expected exponent digits");
                }
                while (pos < length && isDigit(input.charAt(pos))) {
                    pos++;
                }
            }

            String token = input.substring(start, pos);
            if (!isFloating) {
                try {
                    return Long.parseLong(token);
                } catch (NumberFormatException ignored) {
                    // Fall through to double parsing for very large numbers
                }
            }
            try {
                double d = Double.parseDouble(token);
                if (Double.isNaN(d) || Double.isInfinite(d)) {
                    throw error("Numeric value out of range: " + token);
                }
                return d;
            } catch (NumberFormatException e) {
                throw error("Invalid numeric literal: " + token);
            }
        }

        @Nullable
        private Object parseLiteral(@NonNull String literal, @Nullable Object value) {
            if (!input.startsWith(literal, pos)) {
                throw error("Invalid literal, expected '" + literal + "'");
            }
            pos += literal.length();
            return value;
        }

        private void expect(char expected) {
            if (pos >= length || input.charAt(pos) != expected) {
                throw error("Expected '" + expected + "'");
            }
            pos++;
        }

        private void skipWhitespace() {
            while (pos < length) {
                char c = input.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        @NonNull
        private IllegalArgumentException error(@NonNull String message) {
            return new IllegalArgumentException(message + " at index " + pos);
        }
    }
}
