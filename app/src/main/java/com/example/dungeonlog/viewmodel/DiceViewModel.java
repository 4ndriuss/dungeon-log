package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.dungeonlog.data.dice.DicePreset;
import com.example.dungeonlog.data.dice.DicePresetStore;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.repository.DiceRepository;
import com.example.dungeonlog.utils.DndMath;

import java.util.List;
import java.util.Random;

public class DiceViewModel extends AndroidViewModel {

    private final DiceRepository repository;
    private final DicePresetStore presetStore;
    private final MutableLiveData<DndMath.DiceResult> latestResult = new MutableLiveData<>();
    private final MutableLiveData<List<DicePreset>> presets = new MutableLiveData<>();
    private final Random random = new Random();

    private int sides = 20;
    private int count = 1;
    private int modifier = 0;
    private DndMath.RollMode rollMode = DndMath.RollMode.NORMAL;

    public DiceViewModel(@NonNull Application application) {
        super(application);
        repository = new DiceRepository(application);
        presetStore = new DicePresetStore(application);
        presets.setValue(presetStore.load());
    }

    @NonNull
    public LiveData<DndMath.DiceResult> getLatestResult() {
        return latestResult;
    }

    @NonNull
    public LiveData<List<DiceRollEntity>> getRecentRolls() {
        return repository.getRecentRolls();
    }

    @NonNull
    public LiveData<List<DicePreset>> getPresets() {
        return presets;
    }

    public int getSides() {
        return sides;
    }

    public int getCount() {
        return count;
    }

    public int getModifier() {
        return modifier;
    }

    @NonNull
    public DndMath.RollMode getRollMode() {
        return rollMode;
    }

    public boolean isD20RollModeAvailable() {
        return sides == 20 && count == 1;
    }

    public void setSides(int sides) {
        this.sides = sides;
        if (!isD20RollModeAvailable()) {
            this.rollMode = DndMath.RollMode.NORMAL;
        }
    }

    public void changeCount(int delta) {
        setCount(count + delta);
    }

    public void setCount(int count) {
        this.count = Math.max(1, Math.min(20, count));
        if (!isD20RollModeAvailable()) {
            this.rollMode = DndMath.RollMode.NORMAL;
        }
    }

    public void changeModifier(int delta) {
        modifier = Math.max(-20, Math.min(20, modifier + delta));
    }

    public void setModifier(int modifier) {
        this.modifier = Math.max(-20, Math.min(20, modifier));
    }

    public void setRollMode(@NonNull DndMath.RollMode mode) {
        this.rollMode = isD20RollModeAvailable() ? mode : DndMath.RollMode.NORMAL;
    }

    @NonNull
    public String getFormattedFormula() {
        if (isD20RollModeAvailable()) {
            return DndMath.formatD20Expression(modifier, rollMode);
        }
        return DndMath.formatDiceExpression(count, sides, modifier);
    }

    public void roll() {
        DndMath.DiceResult result = isD20RollModeAvailable() && rollMode != DndMath.RollMode.NORMAL
                ? DndMath.rollD20(modifier, rollMode, random)
                : DndMath.rollDice(count, sides, modifier, random);
        latestResult.setValue(result);
        repository.insert(new DiceRollEntity(
                result.expression,
                result.breakdown,
                result.modifier,
                result.total
        ));
    }

    public void saveCurrentAsPreset(@NonNull String name) {
        DicePreset preset = DicePreset.create(
                name,
                count,
                sides,
                modifier,
                isD20RollModeAvailable() ? rollMode : DndMath.RollMode.NORMAL
        );
        presets.setValue(presetStore.add(preset));
    }

    public void deletePreset(@NonNull String presetId) {
        presets.setValue(presetStore.remove(presetId));
    }

    public void rollPreset(@NonNull DicePreset preset) {
        this.sides = preset.sides;
        this.count = preset.count;
        this.modifier = preset.modifier;
        this.rollMode = preset.rollMode;

        DndMath.DiceResult raw = preset.roll(random);
        String labeledExpression = preset.name + " · " + raw.expression;
        DndMath.DiceResult labeled = new DndMath.DiceResult(
                labeledExpression,
                raw.breakdown,
                raw.rolls,
                raw.modifier,
                raw.total,
                raw.isNatural20,
                raw.isNatural1
        );
        latestResult.setValue(labeled);
        repository.insert(new DiceRollEntity(
                labeled.expression,
                labeled.breakdown,
                labeled.modifier,
                labeled.total
        ));
    }

    public void clearHistory() {
        repository.clearAll();
    }
}
