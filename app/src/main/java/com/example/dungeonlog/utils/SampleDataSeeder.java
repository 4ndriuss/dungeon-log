package com.example.dungeonlog.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

public final class SampleDataSeeder {

    public interface SeedCallback {
        void onSeeded(int characterId);
    }

    private SampleDataSeeder() {
    }

    public static void seedSampleCharacter(@NonNull Context context, @Nullable SeedCallback callback) {
        DungeonLogDatabase db = DungeonLogDatabase.getInstance(context);
        PreferencesManager prefs = new PreferencesManager(context);
        Handler mainHandler = new Handler(Looper.getMainLooper());

        DungeonLogDatabase.databaseWriteExecutor.execute(() -> {
            CharacterEntity hero = new CharacterEntity();
            hero.name = "Lyra Dawnbringer";
            hero.species = "Half-Elf";
            hero.characterClass = "Cleric";
            hero.background = "Acolyte";
            hero.level = 5;
            hero.maxHp = 38;
            hero.currentHp = 34;
            hero.tempHp = 5;
            hero.armorClass = 18;
            hero.initiative = 1;
            hero.speed = 30;
            hero.proficiencyBonus = 3;
            hero.strength = 14;
            hero.dexterity = 12;
            hero.constitution = 14;
            hero.intelligence = 10;
            hero.wisdom = 18;
            hero.charisma = 13;
            hero.hitDiceTotal = 5;
            hero.hitDiceUsed = 1;
            hero.conditions = "";
            hero.proficientSaves = "WIS,CHA";
            hero.proficientSkills = "Insight,Medicine,Perception,Religion";
            hero.spellSlotsMax = "4,3,2,0,0,0,0,0,0";
            hero.spellSlotsUsed = "1,1,0,0,0,0,0,0,0";
            hero.gp = 47;
            hero.sp = 15;
            hero.cp = 8;
            hero.updatedAt = System.currentTimeMillis();

            int charId = (int) db.characterDao().insert(hero);
            prefs.setActiveCharacterId(charId);

            db.itemDao().insert(new ItemEntity(charId, "Mace of Morning", 1, 4.0, true, "Silvered flanged mace blessed at the Sun Spire."));
            db.itemDao().insert(new ItemEntity(charId, "Chain Mail", 1, 55.0, true, "Heavy interlocking metal armor."));
            db.itemDao().insert(new ItemEntity(charId, "Steel Shield", 1, 6.0, true, "Emblazoned with a rising sun sigil."));
            db.itemDao().insert(new ItemEntity(charId, "Healing Draught", 2, 0.5, false, "Restores vitality when drunk as an action."));
            db.itemDao().insert(new ItemEntity(charId, "Explorer's Pack", 1, 10.0, false, "Bedroll, rations, torches, hemp rope, and waterskin."));

            db.spellDao().insert(new SpellEntity(charId, "Radiant Flame", 0, "Evocation", "1 Action", "60 ft", "Instantaneous", "V, S", "Call down a pillar of searing light onto a foe.", true));
            db.spellDao().insert(new SpellEntity(charId, "Mending Touch", 1, "Evocation", "1 Action", "Touch", "Instantaneous", "V, S", "Channel restorative warmth to close wounds on an ally.", true));
            db.spellDao().insert(new SpellEntity(charId, "Guiding Star", 1, "Evocation", "1 Action", "120 ft", "1 round", "V, S", "Launch a streak of starlight that illuminates the target for the next strike.", true));
            db.spellDao().insert(new SpellEntity(charId, "Sanctuary Ward", 2, "Abjuration", "1 Bonus Action", "30 ft", "1 minute", "V, S, M", "Surround an ally in protective radiance that turns aside attacks.", true));
            db.spellDao().insert(new SpellEntity(charId, "Beacon of Dawn", 3, "Evocation", "1 Action", "Self (15 ft)", "Concentration, 10 min", "V, S, M", "Radiant spirits orbit you, hindering hostile creatures nearby.", false));

            db.journalDao().insert(new JournalEntryEntity(
                    charId,
                    "Session 4 — The Sunken Belltower",
                    "Tracked the lantern thieves down into the flooded crypts beneath Oakhaven. Recovered the brass seal and agreed to meet Magistrate Vane at dawn.",
                    JournalEntryEntity.CATEGORY_SESSION,
                    "oakhaven,crypts,quest"
            ));
            db.journalDao().insert(new JournalEntryEntity(
                    charId,
                    "Magistrate Corwin Vane",
                    "Stern harbor official in Oakhaven. Speaks curtly but paid the party fairly and hinted at smugglers operating past the eastern reef.",
                    JournalEntryEntity.CATEGORY_NPC,
                    "oakhaven,ally"
            ));

            if (callback != null) {
                mainHandler.post(() -> callback.onSeeded(charId));
            }
        });
    }
}
