package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.dungeonlog.data.character.AttackStore;
import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.character.LevelUpCalculator;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.repository.CharacterRepository;
import com.example.dungeonlog.data.repository.DiceRepository;
import com.example.dungeonlog.utils.DndMath;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class CharacterViewModel extends AndroidViewModel {

    private final CharacterRepository repository;
    private final DiceRepository diceRepository;
    private final AttackStore attackStore;
    private final Random random = new Random();
    private final MutableLiveData<List<CharacterAttack>> attacks =
            new MutableLiveData<>(Collections.emptyList());

    private int activeAttacksCharacterId = -1;

    public CharacterViewModel(@NonNull Application application) {
        super(application);
        this.repository = new CharacterRepository(application);
        this.diceRepository = new DiceRepository(application);
        this.attackStore = new AttackStore(application);
    }

    public LiveData<List<CharacterEntity>> getAllCharacters() {
        return repository.getAllCharacters();
    }

    public LiveData<CharacterEntity> getCharacterById(int id) {
        return repository.getCharacterById(id);
    }

    public void insert(@NonNull CharacterEntity character, @Nullable CharacterRepository.InsertCallback callback) {
        repository.insert(character, callback);
    }

    public void update(@NonNull CharacterEntity character) {
        repository.update(character);
    }

    public void delete(@NonNull CharacterEntity character) {
        repository.delete(character);
    }

    public void ensureAttacksLoaded(@NonNull CharacterEntity character) {
        if (character.id <= 0 || activeAttacksCharacterId == character.id) {
            return;
        }
        activeAttacksCharacterId = character.id;
        attacks.setValue(attackStore.loadOrSeedDefaults(character));
    }

    @NonNull
    public LiveData<List<CharacterAttack>> getAttacks() {
        return attacks;
    }

    public void addAttack(@NonNull CharacterAttack attack) {
        if (activeAttacksCharacterId <= 0) {
            return;
        }
        List<CharacterAttack> next = new ArrayList<>(getCurrentAttacks());
        next.add(attack);
        publishAttacks(next);
    }

    public void deleteAttack(@NonNull String attackId) {
        if (activeAttacksCharacterId <= 0) {
            return;
        }
        List<CharacterAttack> next = new ArrayList<>();
        for (CharacterAttack a : getCurrentAttacks()) {
            if (!a.id.equals(attackId)) {
                next.add(a);
            }
        }
        publishAttacks(next);
    }

    @NonNull
    private List<CharacterAttack> getCurrentAttacks() {
        List<CharacterAttack> value = attacks.getValue();
        return value != null ? value : Collections.emptyList();
    }

    private void publishAttacks(@NonNull List<CharacterAttack> next) {
        List<CharacterAttack> immutable = Collections.unmodifiableList(new ArrayList<>(next));
        attacks.setValue(immutable);
        if (activeAttacksCharacterId > 0) {
            attackStore.save(activeAttacksCharacterId, immutable);
        }
    }

    @NonNull
    public DndMath.DiceResult rollWeaponAttack(
            @NonNull CharacterAttack attack,
            @NonNull DndMath.RollMode mode
    ) {
        DndMath.DiceResult result = attack.rollAttack(mode, random);
        diceRepository.insert(new DiceRollEntity(
                attack.name + " (Hit) · " + result.expression,
                result.breakdown,
                result.modifier,
                result.total
        ));
        return result;
    }

    @NonNull
    public DndMath.DiceResult rollWeaponDamage(
            @NonNull CharacterAttack attack,
            boolean isCritical
    ) {
        DndMath.DiceResult result = attack.rollDamage(isCritical, random);
        String suffix = isCritical ? " (CRIT Dmg) · " : " (Dmg) · ";
        diceRepository.insert(new DiceRollEntity(
                attack.name + suffix + result.expression,
                result.breakdown,
                result.modifier,
                result.total
        ));
        return result;
    }

    @NonNull
    public DndMath.DiceResult rollCheck(
            @NonNull String label,
            int modifier,
            @NonNull DndMath.RollMode mode
    ) {
        DndMath.DiceResult result = DndMath.rollD20(modifier, mode, random);
        diceRepository.insert(new DiceRollEntity(
                label + " · " + result.expression,
                result.breakdown,
                result.modifier,
                result.total
        ));
        return result;
    }

    public int rollHitDie(int hitDieSides) {
        int safeSides = Math.max(2, hitDieSides);
        return random.nextInt(safeSides) + 1;
    }

    @NonNull
    public LevelUpCalculator.LevelUpPlan levelUp(
            @NonNull CharacterEntity character,
            int hitDieSides,
            int rawHpRoll,
            @Nullable String asiAbility1,
            @Nullable String asiAbility2
    ) {
        LevelUpCalculator.LevelUpPlan plan = LevelUpCalculator.buildPlan(
                character,
                hitDieSides,
                rawHpRoll,
                asiAbility1,
                asiAbility2
        );
        plan.applyTo(character);
        repository.update(character);
        return plan;
    }
}
