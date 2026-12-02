package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.repository.InventoryRepository;

import java.util.ArrayList;
import java.util.List;

public class InventoryViewModel extends AndroidViewModel {

    private final InventoryRepository repository;
    private int characterId = -1;

    private LiveData<List<ItemEntity>> allItems;
    private LiveData<Double> totalWeight;
    private LiveData<CharacterEntity> character;
    private final MediatorLiveData<List<ItemEntity>> filteredItems = new MediatorLiveData<>();

    private boolean equippedOnly = false;

    public InventoryViewModel(@NonNull Application application) {
        super(application);
        this.repository = new InventoryRepository(application);
    }

    public void init(int characterId) {
        if (this.characterId == characterId && allItems != null) {
            return;
        }
        if (allItems != null) {
            filteredItems.removeSource(allItems);
        }
        this.characterId = characterId;
        this.allItems = repository.getItemsForCharacter(characterId);
        this.totalWeight = repository.getTotalWeightForCharacter(characterId);
        this.character = repository.getCharacter(characterId);
        filteredItems.addSource(allItems, items -> applyFilter());
    }

    public LiveData<List<ItemEntity>> getFilteredItems() {
        return filteredItems;
    }

    public LiveData<List<ItemEntity>> getAllItems() {
        return allItems;
    }

    public LiveData<Double> getTotalWeight() {
        return totalWeight;
    }

    public LiveData<CharacterEntity> getCharacter() {
        return character;
    }

    public void setEquippedOnly(boolean equippedOnly) {
        this.equippedOnly = equippedOnly;
        applyFilter();
    }

    private void applyFilter() {
        List<ItemEntity> source = allItems == null ? null : allItems.getValue();
        filteredItems.setValue(filterItems(source, equippedOnly));
    }

    @NonNull
    public static List<ItemEntity> filterItems(@Nullable List<ItemEntity> source, boolean equippedOnly) {
        List<ItemEntity> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        for (ItemEntity item : source) {
            if (!equippedOnly || item.equipped) {
                result.add(item);
            }
        }
        return result;
    }

    public static double calculateTotalWeight(@Nullable List<ItemEntity> items) {
        if (items == null) {
            return 0.0;
        }
        double sum = 0.0;
        for (ItemEntity item : items) {
            sum += Math.max(0.0, item.weight) * Math.max(0, item.quantity);
        }
        return sum;
    }

    public void insertItem(@NonNull ItemEntity item) {
        repository.insert(item);
    }

    public void updateItem(@NonNull ItemEntity item) {
        repository.update(item);
    }

    public void deleteItem(@NonNull ItemEntity item) {
        repository.delete(item);
    }

    public void setEquipped(int itemId, boolean equipped) {
        repository.setEquipped(itemId, equipped);
    }

    public void setQuantity(int itemId, int quantity) {
        repository.setQuantity(itemId, Math.max(0, quantity));
    }

    public void updateCurrency(int cp, int sp, int ep, int gp, int pp) {
        if (characterId > 0) {
            repository.updateCurrency(characterId, cp, sp, ep, gp, pp);
        }
    }
}
