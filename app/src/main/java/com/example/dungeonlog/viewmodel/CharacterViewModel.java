package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.character.LevelUpCalculator;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.repository.CharacterRepository;
import com.example.dungeonlog.data.repository.DiceRepository;
import com.example.dungeonlog.utils.DndMath;

import java.util.List;
import java.util.Random;

public class CharacterViewModel extends AndroidViewModel {

    private final CharacterRepository repository;
    private final DiceRepository diceRepository;
    private final Random random = new Random();

    public CharacterViewModel(@NonNull Application application) {
        super(application);
        this.repository = new CharacterRepository(application);
        this.diceRepository = new DiceRepository(application);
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
