package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.ConcentrationStore;
import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.combat.DeathSaveStore;
import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.combat.InitiativeStore;
import com.example.dungeonlog.data.combat.InitiativeTrackerState;
import com.example.dungeonlog.data.combat.ShortRestResult;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.data.repository.CharacterRepository;
import com.example.dungeonlog.data.repository.DiceRepository;
import com.example.dungeonlog.data.repository.SpellbookRepository;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.ValidationUtils;

import java.util.List;
import java.util.Random;
import java.util.Set;

public class CombatViewModel extends AndroidViewModel {

    public static final class DamageOutcome {
        public final int damageApplied;
        public final int newCurrentHp;
        public final boolean concentrationBrokenByZeroHp;
        public final boolean needsConcentrationCheck;
        public final int concentrationCheckDc;
        @NonNull
        public final String concentratingSpellName;

        public DamageOutcome(
                int damageApplied,
                int newCurrentHp,
                boolean concentrationBrokenByZeroHp,
                boolean needsConcentrationCheck,
                int concentrationCheckDc,
                @NonNull String concentratingSpellName
        ) {
            this.damageApplied = damageApplied;
            this.newCurrentHp = newCurrentHp;
            this.concentrationBrokenByZeroHp = concentrationBrokenByZeroHp;
            this.needsConcentrationCheck = needsConcentrationCheck;
            this.concentrationCheckDc = concentrationCheckDc;
            this.concentratingSpellName = concentratingSpellName;
        }
    }

    public static final class ConcentrationCheckResult {
        @NonNull
        public final DndMath.DiceResult roll;
        public final int dc;
        public final boolean succeeded;
        @NonNull
        public final String spellName;

        public ConcentrationCheckResult(
                @NonNull DndMath.DiceResult roll,
                int dc,
                boolean succeeded,
                @NonNull String spellName
        ) {
            this.roll = roll;
            this.dc = dc;
            this.succeeded = succeeded;
            this.spellName = spellName;
        }
    }

    private final CharacterRepository repository;
    private final InitiativeStore initiativeStore;
    private final DeathSaveStore deathSaveStore;
    private final ConcentrationStore concentrationStore;
    private final DiceRepository diceRepository;
    private final SpellbookRepository spellbookRepository;
    private final Random random = new Random();
    private final MutableLiveData<InitiativeTrackerState> initiativeState =
            new MutableLiveData<>(InitiativeTrackerState.empty());
    private final MutableLiveData<DeathSaveState> deathSaveState =
            new MutableLiveData<>(DeathSaveState.empty());
    private final MutableLiveData<ConcentrationState> concentrationState =
            new MutableLiveData<>(ConcentrationState.empty());

    private int activeCharacterId = -1;

    public CombatViewModel(@NonNull Application application) {
        super(application);
        this.repository = new CharacterRepository(application);
        this.initiativeStore = new InitiativeStore(application);
        this.deathSaveStore = new DeathSaveStore(application);
        this.concentrationStore = new ConcentrationStore(application);
        this.diceRepository = new DiceRepository(application);
        this.spellbookRepository = new SpellbookRepository(application);
    }

    public LiveData<CharacterEntity> getCharacterById(int id) {
        initInitiative(id);
        return repository.getCharacterById(id);
    }

    public void initInitiative(int characterId) {
        if (characterId <= 0 || this.activeCharacterId == characterId) {
            return;
        }
        this.activeCharacterId = characterId;
        initiativeState.setValue(initiativeStore.load(characterId));
        deathSaveState.setValue(deathSaveStore.load(characterId));
        concentrationState.setValue(concentrationStore.load(characterId));
    }

    public void refreshConcentration() {
        if (activeCharacterId <= 0) {
            return;
        }
        concentrationState.setValue(concentrationStore.load(activeCharacterId));
    }

    @NonNull
    public LiveData<ConcentrationState> getConcentrationState() {
        return concentrationState;
    }

    @NonNull
    public LiveData<List<SpellEntity>> getCharacterSpells(int characterId) {
        return spellbookRepository.getSpellsForCharacter(characterId);
    }

    public void startConcentration(@NonNull String spellName) {
        publishConcentrationState(ConcentrationState.of(spellName));
    }

    public void clearConcentration() {
        publishConcentrationState(ConcentrationState.empty());
    }

    @NonNull
    public ConcentrationCheckResult rollConcentrationSave(@NonNull CharacterEntity c, int dc) {
        int conSaveBonus = DndMath.abilityModifier(c.constitution)
                + (DndMath.parseCsvSet(c.proficientSaves).contains("CON") ? c.proficiencyBonus : 0);
        DndMath.DiceResult roll = DndMath.rollDice(1, 20, conSaveBonus, random);
        diceRepository.insert(new DiceRollEntity(
                "CON Save (Conc.) · " + roll.expression,
                roll.breakdown,
                roll.modifier,
                roll.total
        ));
        String spellName = getCurrentConcentrationState().activeSpellName;
        boolean succeeded = dc <= 0 || roll.total >= dc;
        if (dc > 0 && roll.total < dc) {
            clearConcentration();
        }
        return new ConcentrationCheckResult(roll, dc, succeeded, spellName);
    }

    @NonNull
    private ConcentrationState getCurrentConcentrationState() {
        ConcentrationState value = concentrationState.getValue();
        return value != null ? value : ConcentrationState.empty();
    }

    private void publishConcentrationState(@NonNull ConcentrationState nextState) {
        concentrationState.setValue(nextState);
        if (activeCharacterId > 0) {
            if (nextState.isActive()) {
                concentrationStore.save(activeCharacterId, nextState);
            } else {
                concentrationStore.clear(activeCharacterId);
            }
        }
    }

    @NonNull
    public LiveData<DeathSaveState> getDeathSaveState() {
        return deathSaveState;
    }

    public void toggleDeathSaveSuccess(int pipIndex) {
        DeathSaveState next = getCurrentDeathSaveState().toggleSuccessPip(pipIndex);
        publishDeathSaveState(next);
    }

    public void toggleDeathSaveFailure(int pipIndex) {
        DeathSaveState next = getCurrentDeathSaveState().toggleFailurePip(pipIndex);
        publishDeathSaveState(next);
    }

    @NonNull
    public DeathSaveState.RollResult rollDeathSave(@NonNull CharacterEntity c) {
        DndMath.DiceResult roll = DndMath.rollDice(1, 20, 0, random);
        DeathSaveState.RollResult result = getCurrentDeathSaveState().applyRoll(roll.total);
        publishDeathSaveState(result.nextState);
        if (result.hpRegained > 0) {
            int newHp = DndMath.applyHealing(c.currentHp, c.maxHp, result.hpRegained);
            repository.updateHp(c.id, newHp, c.tempHp);
        }
        return result;
    }

    public void resetDeathSaves() {
        publishDeathSaveState(DeathSaveState.empty());
    }

    @NonNull
    public ShortRestResult takeShortRest(@NonNull CharacterEntity c, int diceToSpend, int dieSides) {
        int conMod = DndMath.abilityModifier(c.constitution);
        ShortRestResult result = ShortRestResult.compute(
                c.currentHp,
                c.maxHp,
                c.hitDiceTotal,
                c.hitDiceUsed,
                diceToSpend,
                dieSides,
                conMod,
                random
        );
        if (result.diceSpent > 0 || result.newCurrentHp != c.currentHp) {
            c.currentHp = result.newCurrentHp;
            c.hitDiceUsed = result.newHitDiceUsed;
            repository.update(c);
        }
        if (result.newCurrentHp > 0 && getCurrentDeathSaveState().hasAnyMarks()) {
            publishDeathSaveState(DeathSaveState.empty());
        }
        return result;
    }

    @NonNull
    private DeathSaveState getCurrentDeathSaveState() {
        DeathSaveState value = deathSaveState.getValue();
        return value != null ? value : DeathSaveState.empty();
    }

    private void publishDeathSaveState(@NonNull DeathSaveState nextState) {
        deathSaveState.setValue(nextState);
        if (activeCharacterId > 0) {
            if (nextState.hasAnyMarks()) {
                deathSaveStore.save(activeCharacterId, nextState);
            } else {
                deathSaveStore.clear(activeCharacterId);
            }
        }
    }

    @NonNull
    public LiveData<InitiativeTrackerState> getInitiativeState() {
        return initiativeState;
    }

    public void addCombatant(@NonNull InitiativeCombatant combatant) {
        InitiativeTrackerState current = getCurrentInitiativeState();
        publishInitiativeState(current.addCombatant(combatant));
    }

    @NonNull
    public DndMath.DiceResult rollHeroInitiative(@NonNull CharacterEntity character, @NonNull String fallbackName) {
        DndMath.DiceResult rollResult = DndMath.rollDice(1, 20, character.initiative, random);
        String heroName = ValidationUtils.isNotBlank(character.name)
                ? character.name.trim()
                : fallbackName;
        int dexModifier = DndMath.abilityModifier(character.dexterity);
        int maxHp = Math.max(1, character.maxHp);
        int currentHp = ValidationUtils.clamp(character.currentHp, 0, maxHp);
        int armorClass = Math.max(1, character.armorClass);

        InitiativeTrackerState current = getCurrentInitiativeState();
        InitiativeTrackerState updated = current.upsertCharacterCombatant(
                character.id,
                heroName,
                rollResult.total,
                dexModifier,
                currentHp,
                maxHp,
                armorClass
        );
        publishInitiativeState(updated);
        return rollResult;
    }

    @NonNull
    public DndMath.DiceResult rollD20WithBonus(int bonus) {
        return DndMath.rollDice(1, 20, bonus, random);
    }

    public void removeCombatant(@NonNull String combatantId) {
        InitiativeTrackerState current = getCurrentInitiativeState();
        publishInitiativeState(current.removeCombatant(combatantId));
    }

    public void adjustCombatantHp(@NonNull String combatantId, int delta) {
        InitiativeTrackerState current = getCurrentInitiativeState();
        publishInitiativeState(current.adjustCombatantHp(combatantId, delta));
    }

    public void nextInitiativeTurn() {
        InitiativeTrackerState current = getCurrentInitiativeState();
        publishInitiativeState(current.nextTurn());
    }

    public void previousInitiativeTurn() {
        InitiativeTrackerState current = getCurrentInitiativeState();
        publishInitiativeState(current.previousTurn());
    }

    public void clearInitiative() {
        InitiativeTrackerState cleared = getCurrentInitiativeState().clear();
        initiativeState.setValue(cleared);
        if (activeCharacterId > 0) {
            initiativeStore.clear(activeCharacterId);
        }
    }

    @NonNull
    private InitiativeTrackerState getCurrentInitiativeState() {
        InitiativeTrackerState value = initiativeState.getValue();
        return value != null ? value : InitiativeTrackerState.empty();
    }

    private void publishInitiativeState(@NonNull InitiativeTrackerState nextState) {
        initiativeState.setValue(nextState);
        if (activeCharacterId > 0) {
            initiativeStore.save(activeCharacterId, nextState);
        }
    }

    @NonNull
    public DamageOutcome applyDamage(@NonNull CharacterEntity c, int amount) {
        if (amount <= 0) {
            return new DamageOutcome(0, c.currentHp, false, false, 0, "");
        }
        int[] updated = DndMath.applyDamage(c.currentHp, c.tempHp, amount);
        repository.updateHp(c.id, updated[0], updated[1]);

        ConcentrationState current = getCurrentConcentrationState();
        if (current.isActive()) {
            String spellName = current.activeSpellName;
            if (updated[0] <= 0) {
                clearConcentration();
                return new DamageOutcome(amount, updated[0], true, false, 0, spellName);
            }
            int dc = ConcentrationState.concentrationCheckDc(amount);
            return new DamageOutcome(amount, updated[0], false, true, dc, spellName);
        }
        return new DamageOutcome(amount, updated[0], false, false, 0, "");
    }

    public void applyHealing(@NonNull CharacterEntity c, int amount) {
        if (amount <= 0) {
            return;
        }
        int newHp = DndMath.applyHealing(c.currentHp, c.maxHp, amount);
        repository.updateHp(c.id, newHp, c.tempHp);
        if (newHp > 0 && getCurrentDeathSaveState().hasAnyMarks()) {
            publishDeathSaveState(DeathSaveState.empty());
        }
    }

    public void adjustTempHp(@NonNull CharacterEntity c, int delta) {
        int newTemp = Math.max(0, c.tempHp + delta);
        repository.updateHp(c.id, c.currentHp, newTemp);
    }

    public void setTempHp(@NonNull CharacterEntity c, int value) {
        repository.updateHp(c.id, c.currentHp, Math.max(0, value));
    }

    public void adjustHitDiceUsed(@NonNull CharacterEntity c, int delta) {
        int total = Math.max(1, c.hitDiceTotal);
        int newUsed = Math.max(0, Math.min(total, c.hitDiceUsed + delta));
        repository.updateHitDice(c.id, newUsed);
    }

    public void toggleCondition(@NonNull CharacterEntity c, @NonNull String condition) {
        Set<String> active = DndMath.parseCsvSet(c.conditions);
        if (active.contains(condition)) {
            active.remove(condition);
        } else {
            active.add(condition);
        }
        repository.updateConditions(c.id, DndMath.toCsvString(active));
    }

    public void adjustSpellSlotUsed(@NonNull CharacterEntity c, int levelIndex, int delta) {
        if (levelIndex < 0 || levelIndex >= DndMath.SPELL_SLOT_LEVELS) {
            return;
        }
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);
        int updated = Math.max(0, Math.min(maxSlots[levelIndex], usedSlots[levelIndex] + delta));
        usedSlots[levelIndex] = updated;
        repository.updateSpellSlots(c.id, DndMath.toIntArrayCsv(maxSlots), DndMath.toIntArrayCsv(usedSlots));
    }

    public void updateSpellSlotsMax(@NonNull CharacterEntity c, @NonNull int[] newMax) {
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);
        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            newMax[i] = Math.max(0, Math.min(9, newMax[i]));
            usedSlots[i] = Math.min(usedSlots[i], newMax[i]);
        }
        repository.updateSpellSlots(c.id, DndMath.toIntArrayCsv(newMax), DndMath.toIntArrayCsv(usedSlots));
    }

    public void takeLongRest(@NonNull CharacterEntity c) {
        c.currentHp = Math.max(1, c.maxHp);
        c.tempHp = 0;
        int totalDice = Math.max(1, c.hitDiceTotal);
        int recoverDice = Math.max(1, totalDice / 2);
        c.hitDiceUsed = Math.max(0, c.hitDiceUsed - recoverDice);
        c.spellSlotsUsed = "0,0,0,0,0,0,0,0,0";
        repository.update(c);
        if (getCurrentDeathSaveState().hasAnyMarks()) {
            publishDeathSaveState(DeathSaveState.empty());
        }
        if (getCurrentConcentrationState().isActive()) {
            clearConcentration();
        }
    }
}
