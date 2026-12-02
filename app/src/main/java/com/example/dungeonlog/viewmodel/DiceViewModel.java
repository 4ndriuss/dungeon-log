package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.repository.DiceRepository;
import com.example.dungeonlog.utils.DndMath;

import java.util.List;
import java.util.Random;

public class DiceViewModel extends AndroidViewModel {

    private final DiceRepository repository;
    private final MutableLiveData<DndMath.DiceResult> latestResult = new MutableLiveData<>();
    private final Random random = new Random();

    private int sides = 20;
    private int count = 1;
    private int modifier = 0;

    public DiceViewModel(@NonNull Application application) {
        super(application);
        repository = new DiceRepository(application);
    }

    @NonNull
    public LiveData<DndMath.DiceResult> getLatestResult() {
        return latestResult;
    }

    @NonNull
    public LiveData<List<DiceRollEntity>> getRecentRolls() {
        return repository.getRecentRolls();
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

    public void setSides(int sides) {
        this.sides = sides;
    }

    public void changeCount(int delta) {
        count = Math.max(1, Math.min(20, count + delta));
    }

    public void setCount(int count) {
        this.count = Math.max(1, Math.min(20, count));
    }

    public void changeModifier(int delta) {
        modifier = Math.max(-20, Math.min(20, modifier + delta));
    }

    public void setModifier(int modifier) {
        this.modifier = Math.max(-20, Math.min(20, modifier));
    }

    public void roll() {
        DndMath.DiceResult result = DndMath.rollDice(count, sides, modifier, random);
        latestResult.setValue(result);
        repository.insert(new DiceRollEntity(
                result.expression,
                result.breakdown,
                result.modifier,
                result.total
        ));
    }

    public void clearHistory() {
        repository.clearAll();
    }
}
