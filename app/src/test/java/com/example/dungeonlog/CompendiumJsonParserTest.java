package com.example.dungeonlog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.dungeonlog.data.compendium.CompendiumCategory;
import com.example.dungeonlog.data.compendium.CompendiumEntry;
import com.example.dungeonlog.data.compendium.CompendiumJsonParser;
import com.example.dungeonlog.data.compendium.CompendiumSummary;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CompendiumJsonParserTest {

    @Test
    public void parsesSpellCategoryListSortedWithSubtitlesAndFlags() {
        String json = "{\n"
                + "  \"count\": 3,\n"
                + "  \"results\": [\n"
                + "    {\"index\": \"fireball\", \"name\": \"Fireball\", \"level\": 3, \"url\": \"/api/2014/spells/fireball\"},\n"
                + "    {\"index\": \"acid-splash\", \"name\": \"Acid Splash\", \"level\": 0, \"url\": \"/api/2014/spells/acid-splash\"},\n"
                + "    {\"index\": \"cure-wounds\", \"name\": \"Cure Wounds\", \"level\": 1, \"url\": \"/api/2014/spells/cure-wounds\"}\n"
                + "  ]\n"
                + "}";

        Set<String> cached = new HashSet<>(Collections.singletonList("spells:fireball"));
        Set<String> bookmarked = new HashSet<>(Arrays.asList("spells:acid-splash", "spells:fireball"));

        List<CompendiumSummary> list = CompendiumJsonParser.parseCategoryList(
                CompendiumCategory.SPELLS,
                json,
                cached,
                bookmarked
        );

        assertEquals(3, list.size());
        assertEquals("Acid Splash", list.get(0).name);
        assertEquals("Cantrip", list.get(0).subtitle);
        assertFalse(list.get(0).cachedOffline);
        assertTrue(list.get(0).bookmarked);

        assertEquals("Cure Wounds", list.get(1).name);
        assertEquals("Level 1", list.get(1).subtitle);
        assertFalse(list.get(1).cachedOffline);
        assertFalse(list.get(1).bookmarked);

        assertEquals("Fireball", list.get(2).name);
        assertEquals("Level 3", list.get(2).subtitle);
        assertTrue(list.get(2).cachedOffline);
        assertTrue(list.get(2).bookmarked);
    }

    @Test
    public void parsesNonSpellCategoryListWithCategorySubtitle() {
        String json = "{\n"
                + "  \"count\": 2,\n"
                + "  \"results\": [\n"
                + "    {\"index\": \"goblin\", \"name\": \"Goblin\"},\n"
                + "    {\"index\": \"aboleth\", \"name\": \"Aboleth\"}\n"
                + "  ]\n"
                + "}";

        List<CompendiumSummary> list = CompendiumJsonParser.parseCategoryList(
                CompendiumCategory.MONSTERS,
                json,
                Collections.singleton("monsters:goblin"),
                Collections.emptySet()
        );

        assertEquals(2, list.size());
        assertEquals("Aboleth", list.get(0).name);
        assertEquals("Monsters", list.get(0).subtitle);
        assertFalse(list.get(0).cachedOffline);

        assertEquals("Goblin", list.get(1).name);
        assertEquals("Monsters", list.get(1).subtitle);
        assertTrue(list.get(1).cachedOffline);
    }

    @Test
    public void parsesRuleWithParentChildrenAndMarkdown() {
        String json = "{\n"
                + "  \"index\": \"actions-in-combat\",\n"
                + "  \"name\": \"Actions in Combat\",\n"
                + "  \"desc\": \"### Taking an Action\\n\\nWhen you take your **action** on your turn, you can use *one* option:\\n* Attack\\n* Dash\\n\\n| Action | Effect |\\n| --- | --- |\\n| Dodge | Attacks have disadvantage |\",\n"
                + "  \"parent\": {\"index\": \"combat\", \"name\": \"Combat\"},\n"
                + "  \"children\": [\n"
                + "    {\"index\": \"attack\", \"name\": \"Attack\"},\n"
                + "    {\"index\": \"dash\", \"name\": \"Dash\"}\n"
                + "  ]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.RULES,
                json,
                true
        );

        assertEquals(CompendiumCategory.RULES, entry.category);
        assertEquals("actions-in-combat", entry.index);
        assertEquals("Actions in Combat", entry.name);
        assertEquals("Rule · Combat", entry.subtitle);
        assertTrue(entry.fromCache);
        assertFalse(entry.hasAbilityScores);

        assertEquals(3, entry.relatedLinks.size());
        assertEquals("combat", entry.relatedLinks.get(0).index);
        assertEquals("Combat", entry.relatedLinks.get(0).name);
        assertEquals("attack", entry.relatedLinks.get(1).index);
        assertEquals("dash", entry.relatedLinks.get(2).index);

        assertEquals(1, entry.sections.size());
        String body = entry.sections.get(0).body;
        assertFalse(body.contains("###"));
        assertFalse(body.contains("**action**"));
        assertTrue(body.contains("Taking an Action"));
        assertTrue(body.contains("action"));
        assertTrue(body.contains("• Attack"));
        assertTrue(body.contains("| Action | Effect |"));
        assertTrue(body.contains("| Dodge | Attacks have disadvantage |"));
    }

    @Test
    public void parsesTopLevelRuleWithoutDescription() {
        String json = "{\n"
                + "  \"index\": \"combat\",\n"
                + "  \"name\": \"Combat\",\n"
                + "  \"children\": [\n"
                + "    {\"index\": \"the-order-of-combat\", \"name\": \"The Order of Combat\"},\n"
                + "    {\"index\": \"cover\", \"name\": \"Cover\"}\n"
                + "  ]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.RULES,
                json,
                false
        );

        assertEquals("Combat", entry.name);
        assertEquals("Rule", entry.subtitle);
        assertEquals(2, entry.relatedLinks.size());
        assertEquals(1, entry.sections.size());
    }

    @Test
    public void parsesConditionEntry() {
        String json = "{\n"
                + "  \"index\": \"blinded\",\n"
                + "  \"name\": \"Blinded\",\n"
                + "  \"desc\": [\n"
                + "    \"- A blinded creature can't see and automatically fails any ability check that requires sight.\",\n"
                + "    \"- Attack rolls against the creature have advantage, and the creature's attack rolls have disadvantage.\"\n"
                + "  ]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.CONDITIONS,
                json,
                false
        );

        assertEquals(CompendiumCategory.CONDITIONS, entry.category);
        assertEquals("Blinded", entry.name);
        assertEquals("Condition", entry.subtitle);
        assertEquals(1, entry.sections.size());
        assertTrue(entry.sections.get(0).body.contains("can't see"));
        assertTrue(entry.sections.get(0).body.contains("attack rolls have disadvantage"));
        assertNull(entry.monsterAction);
        assertNull(entry.itemAction);
        assertNull(entry.spellAction);
    }

    @Test
    public void parsesFractionalCrMonsterAndPayload() {
        String json = "{\n"
                + "  \"index\": \"goblin\",\n"
                + "  \"name\": \"Goblin\",\n"
                + "  \"size\": \"Small\",\n"
                + "  \"type\": \"humanoid\",\n"
                + "  \"subtype\": \"goblinoid\",\n"
                + "  \"alignment\": \"neutral evil\",\n"
                + "  \"armor_class\": [{\"type\": \"armor\", \"value\": 15, \"armor\": [{\"name\": \"Leather Armor\"}, {\"name\": \"Shield\"}]}],\n"
                + "  \"hit_points\": 7,\n"
                + "  \"hit_dice\": \"2d6\",\n"
                + "  \"hit_points_roll\": \"2d6\",\n"
                + "  \"speed\": {\"walk\": \"30 ft.\"},\n"
                + "  \"strength\": 8,\n"
                + "  \"dexterity\": 14,\n"
                + "  \"constitution\": 10,\n"
                + "  \"intelligence\": 10,\n"
                + "  \"wisdom\": 8,\n"
                + "  \"charisma\": 8,\n"
                + "  \"proficiencies\": [{\"value\": 6, \"proficiency\": {\"name\": \"Skill: Stealth\"}}],\n"
                + "  \"senses\": {\"darkvision\": \"60 ft.\", \"passive_perception\": 9},\n"
                + "  \"languages\": \"Common, Goblin\",\n"
                + "  \"challenge_rating\": 0.25,\n"
                + "  \"proficiency_bonus\": 2,\n"
                + "  \"xp\": 50,\n"
                + "  \"special_abilities\": [{\"name\": \"Nimble Escape\", \"desc\": \"The goblin can take the Disengage or Hide action as a bonus action on each of its turns.\"}],\n"
                + "  \"actions\": [{\"name\": \"Scimitar\", \"desc\": \"Melee Weapon Attack: +4 to hit, reach 5 ft., one target. Hit: 5 (1d6 + 2) slashing damage.\"}]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.MONSTERS,
                json,
                false
        );

        assertEquals("Goblin", entry.name);
        assertEquals("Small humanoid (goblinoid), neutral evil", entry.subtitle);
        assertTrue(entry.hasAbilityScores);
        assertEquals(8, entry.strength);
        assertEquals(14, entry.dexterity);
        assertEquals("15 (Leather Armor, Shield)", findStat(entry, "Armor Class"));
        assertEquals("7 (2d6)", findStat(entry, "Hit Points"));
        assertEquals("30 ft.", findStat(entry, "Speed"));
        assertEquals("1/4 (50 XP)", findStat(entry, "Challenge"));
        assertEquals("Stealth +6", findStat(entry, "Skills"));

        assertNotNull(entry.monsterAction);
        assertEquals("Goblin", entry.monsterAction.name);
        assertEquals(15, entry.monsterAction.armorClass);
        assertEquals(7, entry.monsterAction.hitPoints);
        assertEquals(2, entry.monsterAction.dexterityModifier);
        assertEquals("1/4", entry.monsterAction.challengeRating);
    }

    @Test
    public void parsesAdultRedDragonWithLegendaryActionsAndImmunities() {
        String json = "{\n"
                + "  \"index\": \"adult-red-dragon\",\n"
                + "  \"name\": \"Adult Red Dragon\",\n"
                + "  \"size\": \"Huge\",\n"
                + "  \"type\": \"dragon\",\n"
                + "  \"alignment\": \"chaotic evil\",\n"
                + "  \"armor_class\": [{\"type\": \"natural\", \"value\": 19}],\n"
                + "  \"hit_points\": 256,\n"
                + "  \"hit_points_roll\": \"19d12+133\",\n"
                + "  \"speed\": {\"walk\": \"40 ft.\", \"climb\": \"40 ft.\", \"fly\": \"80 ft.\"},\n"
                + "  \"strength\": 27,\n"
                + "  \"dexterity\": 10,\n"
                + "  \"constitution\": 25,\n"
                + "  \"intelligence\": 16,\n"
                + "  \"wisdom\": 13,\n"
                + "  \"charisma\": 21,\n"
                + "  \"proficiencies\": [\n"
                + "    {\"value\": 6, \"proficiency\": {\"name\": \"Saving Throw: DEX\"}},\n"
                + "    {\"value\": 13, \"proficiency\": {\"name\": \"Saving Throw: CON\"}},\n"
                + "    {\"value\": 13, \"proficiency\": {\"name\": \"Skill: Perception\"}}\n"
                + "  ],\n"
                + "  \"damage_immunities\": [\"fire\"],\n"
                + "  \"condition_immunities\": [{\"name\": \"Frightened\"}],\n"
                + "  \"senses\": {\"blindsight\": \"60 ft.\", \"darkvision\": \"120 ft.\", \"passive_perception\": 23},\n"
                + "  \"languages\": \"Common, Draconic\",\n"
                + "  \"challenge_rating\": 17,\n"
                + "  \"proficiency_bonus\": 6,\n"
                + "  \"xp\": 18000,\n"
                + "  \"special_abilities\": [{\"name\": \"Legendary Resistance (3/Day)\", \"desc\": \"If the dragon fails a saving throw, it can choose to succeed instead.\"}],\n"
                + "  \"actions\": [{\"name\": \"Fire Breath (Recharge 5-6)\", \"desc\": \"The dragon exhales fire in a 60-foot cone.\"}],\n"
                + "  \"reactions\": [{\"name\": \"Tail Parry\", \"desc\": \"Adds +4 to AC against one melee attack.\"}],\n"
                + "  \"legendary_actions\": [{\"name\": \"Wing Attack (Costs 2 Actions)\", \"desc\": \"The dragon beats its wings.\"}]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.MONSTERS,
                json,
                true
        );

        assertEquals("Huge dragon, chaotic evil", entry.subtitle);
        assertEquals("19 (natural)", findStat(entry, "Armor Class"));
        assertEquals("40 ft., climb 40 ft., fly 80 ft.", findStat(entry, "Speed"));
        assertEquals("17 (18,000 XP)", findStat(entry, "Challenge"));
        assertEquals("+6", findStat(entry, "Proficiency Bonus"));
        assertEquals("DEX +6, CON +13", findStat(entry, "Saving Throws"));
        assertEquals("Perception +13", findStat(entry, "Skills"));
        assertEquals("fire", findStat(entry, "Damage Immunities"));
        assertEquals("Frightened", findStat(entry, "Condition Immunities"));

        assertNotNull(findSection(entry, "Special Traits"));
        assertNotNull(findSection(entry, "Actions"));
        assertNotNull(findSection(entry, "Reactions"));
        assertNotNull(findSection(entry, "Legendary Actions"));
        assertTrue(findSection(entry, "Legendary Actions").contains("Wing Attack"));

        assertNotNull(entry.monsterAction);
        assertEquals(19, entry.monsterAction.armorClass);
        assertEquals(256, entry.monsterAction.hitPoints);
        assertEquals(0, entry.monsterAction.dexterityModifier);
        assertEquals("17", entry.monsterAction.challengeRating);
    }

    @Test
    public void parsesWeaponEquipmentAndItemPayload() {
        String json = "{\n"
                + "  \"index\": \"longsword\",\n"
                + "  \"name\": \"Longsword\",\n"
                + "  \"equipment_category\": {\"name\": \"Weapon\"},\n"
                + "  \"weapon_category\": \"Martial\",\n"
                + "  \"weapon_range\": \"Melee\",\n"
                + "  \"cost\": {\"quantity\": 15, \"unit\": \"gp\"},\n"
                + "  \"damage\": {\"damage_dice\": \"1d8\", \"damage_type\": {\"name\": \"Slashing\"}},\n"
                + "  \"two_handed_damage\": {\"damage_dice\": \"1d10\", \"damage_type\": {\"name\": \"Slashing\"}},\n"
                + "  \"range\": {\"normal\": 5},\n"
                + "  \"weight\": 3,\n"
                + "  \"properties\": [{\"name\": \"Versatile\"}]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.EQUIPMENT,
                json,
                false
        );

        assertEquals("Longsword", entry.name);
        assertEquals("Martial Melee Weapon", entry.subtitle);
        assertEquals("15 gp", findStat(entry, "Cost"));
        assertEquals("3 lb", findStat(entry, "Weight"));
        assertEquals("1d8 slashing", findStat(entry, "Damage"));
        assertEquals("1d10 slashing", findStat(entry, "Two-Handed"));
        assertEquals("Versatile", findStat(entry, "Properties"));

        assertNotNull(entry.itemAction);
        assertEquals("Longsword", entry.itemAction.name);
        assertEquals(3.0, entry.itemAction.weight, 0.001);
        assertTrue(entry.itemAction.description.contains("1d8 slashing"));
        assertTrue(entry.itemAction.description.contains("15 gp"));
        assertTrue(entry.itemAction.description.contains("Versatile"));
    }

    @Test
    public void parsesArmorEquipmentAndItemPayload() {
        String json = "{\n"
                + "  \"index\": \"half-plate-armor\",\n"
                + "  \"name\": \"Half Plate Armor\",\n"
                + "  \"equipment_category\": {\"name\": \"Armor\"},\n"
                + "  \"armor_category\": \"Medium\",\n"
                + "  \"armor_class\": {\"base\": 15, \"dex_bonus\": true, \"max_bonus\": 2},\n"
                + "  \"str_minimum\": 0,\n"
                + "  \"stealth_disadvantage\": true,\n"
                + "  \"weight\": 40,\n"
                + "  \"cost\": {\"quantity\": 750, \"unit\": \"gp\"}\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.EQUIPMENT,
                json,
                false
        );

        assertEquals("Medium Armor", entry.subtitle);
        assertEquals("15 + Dex modifier (max 2)", findStat(entry, "Armor Class"));
        assertEquals("Disadvantage", findStat(entry, "Stealth"));
        assertEquals("40 lb", findStat(entry, "Weight"));

        assertNotNull(entry.itemAction);
        assertEquals(40.0, entry.itemAction.weight, 0.001);
        assertTrue(entry.itemAction.description.contains("AC: 15 + Dex modifier (max 2)"));
        assertTrue(entry.itemAction.description.contains("750 gp"));
    }

    @Test
    public void parsesMagicItemAndItemPayload() {
        String json = "{\n"
                + "  \"index\": \"bag-of-holding\",\n"
                + "  \"name\": \"Bag of Holding\",\n"
                + "  \"equipment_category\": {\"name\": \"Wondrous Items\"},\n"
                + "  \"rarity\": {\"name\": \"Uncommon\"},\n"
                + "  \"desc\": [\n"
                + "    \"Wondrous item, uncommon\",\n"
                + "    \"This bag has an interior space considerably larger than its outside dimensions.\"\n"
                + "  ]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.MAGIC_ITEMS,
                json,
                false
        );

        assertEquals("Bag of Holding", entry.name);
        assertEquals("Wondrous Items, Uncommon", entry.subtitle);
        assertEquals("Uncommon", findStat(entry, "Rarity"));

        assertNotNull(entry.itemAction);
        assertEquals("Bag of Holding", entry.itemAction.name);
        assertEquals(0.0, entry.itemAction.weight, 0.001);
        assertTrue(entry.itemAction.description.contains("Uncommon"));
        assertTrue(entry.itemAction.description.contains("interior space"));
    }

    @Test
    public void parsesSpellAndSpellPayloadWithConcentrationRitualAndClamping() {
        String json = "{\n"
                + "  \"index\": \"detect-magic\",\n"
                + "  \"name\": \"Detect Magic\",\n"
                + "  \"desc\": [\"For the duration, you sense the presence of magic within 30 feet of you.\"],\n"
                + "  \"higher_level\": [\"Range increases by 10 feet per slot level.\"],\n"
                + "  \"range\": \"Self\",\n"
                + "  \"components\": [\"V\", \"S\", \"M\"],\n"
                + "  \"material\": \"A pinch of arcane dust.\",\n"
                + "  \"ritual\": true,\n"
                + "  \"duration\": \"Up to 10 minutes\",\n"
                + "  \"concentration\": true,\n"
                + "  \"casting_time\": \"1 action\",\n"
                + "  \"level\": 1,\n"
                + "  \"school\": {\"name\": \"Divination\"},\n"
                + "  \"classes\": [{\"name\": \"Wizard\"}, {\"name\": \"Cleric\"}]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.SPELLS,
                json,
                false
        );

        assertEquals("1st-Level Divination (Ritual)", entry.subtitle);
        assertEquals("Wizard, Cleric", findStat(entry, "Classes"));
        assertNotNull(entry.spellAction);
        assertEquals("Detect Magic", entry.spellAction.name);
        assertEquals(1, entry.spellAction.level);
        assertEquals("Divination", entry.spellAction.school);
        assertEquals("1 action", entry.spellAction.castingTime);
        assertEquals("Self", entry.spellAction.range);
        assertEquals("Up to 10 minutes (Concentration)", entry.spellAction.duration);
        assertEquals("V, S, M (M: A pinch of arcane dust.) · Ritual", entry.spellAction.components);
        assertTrue(entry.spellAction.description.contains("presence of magic"));
        assertTrue(entry.spellAction.description.contains("At Higher Levels:\nRange increases"));

        String outOfBounds = "{\"index\":\"epic\",\"name\":\"Epic\",\"level\":15,\"school\":{\"name\":\"Evocation\"}}";
        CompendiumEntry clamped = CompendiumJsonParser.parseEntry(
                CompendiumCategory.SPELLS,
                outOfBounds,
                false
        );
        assertNotNull(clamped.spellAction);
        assertEquals(9, clamped.spellAction.level);
    }

    @Test
    public void parsesClassEntry() {
        String json = "{\n"
                + "  \"index\": \"wizard\",\n"
                + "  \"name\": \"Wizard\",\n"
                + "  \"hit_die\": 6,\n"
                + "  \"proficiencies\": [{\"name\": \"Daggers\"}, {\"name\": \"Quarterstaffs\"}],\n"
                + "  \"saving_throws\": [{\"name\": \"INT\"}, {\"name\": \"WIS\"}],\n"
                + "  \"proficiency_choices\": [{\"desc\": \"Choose two from Arcana, History, Insight, Investigation, Medicine, and Religion\"}],\n"
                + "  \"subclasses\": [{\"name\": \"Evocation\"}],\n"
                + "  \"spellcasting\": {\n"
                + "    \"spellcasting_ability\": {\"name\": \"INT\"},\n"
                + "    \"info\": [{\"name\": \"Spellbook\", \"desc\": [\"At 1st level, you have a spellbook containing six 1st-level wizard spells.\"]}]\n"
                + "  }\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.CLASSES,
                json,
                false
        );

        assertEquals("Wizard", entry.name);
        assertEquals("Class · d6 Hit Die", entry.subtitle);
        assertEquals("d6", findStat(entry, "Hit Die"));
        assertEquals("INT, WIS", findStat(entry, "Saving Throws"));
        assertEquals("INT", findStat(entry, "Spellcasting"));
        assertEquals("Evocation", findStat(entry, "Subclasses"));
        assertTrue(findSection(entry, "Proficiencies").contains("Daggers, Quarterstaffs"));
        assertTrue(findSection(entry, "Proficiencies").contains("Choose two from Arcana"));
        assertTrue(findSection(entry, "Spellcasting").contains("Spellbook"));
    }

    @Test
    public void parsesRaceEntry() {
        String json = "{\n"
                + "  \"index\": \"elf\",\n"
                + "  \"name\": \"Elf\",\n"
                + "  \"speed\": 30,\n"
                + "  \"ability_bonuses\": [{\"ability_score\": {\"name\": \"DEX\"}, \"bonus\": 2}],\n"
                + "  \"size\": \"Medium\",\n"
                + "  \"size_description\": \"Elves range from under 5 to over 6 feet tall.\",\n"
                + "  \"age\": \"Elves can live to be 750 years old.\",\n"
                + "  \"alignment\": \"Elves love freedom and variety.\",\n"
                + "  \"languages\": [{\"name\": \"Common\"}, {\"name\": \"Elvish\"}],\n"
                + "  \"language_desc\": \"You can speak, read, and write Common and Elvish.\",\n"
                + "  \"traits\": [{\"name\": \"Darkvision\"}, {\"name\": \"Fey Ancestry\"}],\n"
                + "  \"subraces\": [{\"name\": \"High Elf\"}]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.RACES,
                json,
                false
        );

        assertEquals("Elf", entry.name);
        assertEquals("Species · Medium · 30 ft.", entry.subtitle);
        assertEquals("Medium", findStat(entry, "Size"));
        assertEquals("30 ft.", findStat(entry, "Speed"));
        assertEquals("DEX +2", findStat(entry, "Ability Bonuses"));
        assertEquals("Common, Elvish", findStat(entry, "Languages"));
        assertEquals("Darkvision, Fey Ancestry", findStat(entry, "Traits"));
        assertEquals("High Elf", findStat(entry, "Subraces"));
        assertTrue(findSection(entry, "Age").contains("750 years"));
    }

    @Test
    public void parsesSkillEntry() {
        String json = "{\n"
                + "  \"index\": \"stealth\",\n"
                + "  \"name\": \"Stealth\",\n"
                + "  \"ability_score\": {\"name\": \"DEX\"},\n"
                + "  \"desc\": [\"Make a Dexterity (Stealth) check when you attempt to conceal yourself from enemies.\"]\n"
                + "}";

        CompendiumEntry entry = CompendiumJsonParser.parseEntry(
                CompendiumCategory.SKILLS,
                json,
                true
        );

        assertEquals("Stealth", entry.name);
        assertEquals("Skill · DEX", entry.subtitle);
        assertEquals("DEX", findStat(entry, "Ability"));
        assertTrue(findSection(entry, "Description").contains("conceal yourself"));
        assertTrue(entry.fromCache);
    }

    @Test
    public void formatsChallengeRatingsCleanly() {
        assertEquals("0", CompendiumJsonParser.formatChallengeRating(0.0));
        assertEquals("1/8", CompendiumJsonParser.formatChallengeRating(0.125));
        assertEquals("1/4", CompendiumJsonParser.formatChallengeRating(0.25));
        assertEquals("1/2", CompendiumJsonParser.formatChallengeRating(0.5));
        assertEquals("1", CompendiumJsonParser.formatChallengeRating(1.0));
        assertEquals("17", CompendiumJsonParser.formatChallengeRating(17.0));
        assertEquals("30", CompendiumJsonParser.formatChallengeRating(30.0));
    }

    @Test
    public void handlesMalformedAndNullFieldsSafely() {
        assertTrue(CompendiumJsonParser.parseCategoryList(
                CompendiumCategory.SPELLS, null, null, null).isEmpty());
        assertTrue(CompendiumJsonParser.parseCategoryList(
                CompendiumCategory.SPELLS, "{not valid json", null, null).isEmpty());
        assertTrue(CompendiumJsonParser.parseCategoryList(
                CompendiumCategory.SPELLS, "{\"results\": [null, {}, {\"index\":\"only-index\"}]}", null, null).isEmpty());

        CompendiumEntry malformed = CompendiumJsonParser.parseEntry(
                CompendiumCategory.MONSTERS, "{broken", true);
        assertNotNull(malformed);
        assertEquals(CompendiumCategory.MONSTERS, malformed.category);
        assertTrue(malformed.fromCache);

        String nullFieldsMonster = "{\n"
                + "  \"index\": \"mystery\",\n"
                + "  \"name\": \"Mystery\",\n"
                + "  \"armor_class\": null,\n"
                + "  \"hit_points\": null,\n"
                + "  \"speed\": null,\n"
                + "  \"proficiencies\": null,\n"
                + "  \"senses\": null,\n"
                + "  \"special_abilities\": null,\n"
                + "  \"actions\": null,\n"
                + "  \"challenge_rating\": null\n"
                + "}";
        CompendiumEntry safeMonster = CompendiumJsonParser.parseEntry(
                CompendiumCategory.MONSTERS, nullFieldsMonster, false);
        assertEquals("Mystery", safeMonster.name);
        assertNotNull(safeMonster.monsterAction);
        assertEquals(10, safeMonster.monsterAction.armorClass);
        assertEquals("0", safeMonster.monsterAction.challengeRating);
    }

    private static String findStat(CompendiumEntry entry, String label) {
        for (CompendiumEntry.StatItem stat : entry.stats) {
            if (label.equals(stat.label)) {
                return stat.value;
            }
        }
        return null;
    }

    private static String findSection(CompendiumEntry entry, String title) {
        for (CompendiumEntry.Section section : entry.sections) {
            if (title.equals(section.title)) {
                return section.body;
            }
        }
        return null;
    }
}
