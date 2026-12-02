package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.repository.CharacterRepository;
import com.example.dungeonlog.data.repository.DiceRepository;
import com.example.dungeonlog.data.repository.JournalRepository;
import com.example.dungeonlog.utils.PreferencesManager;

import java.util.List;

public class DashboardViewModel extends AndroidViewModel {

    private final CharacterRepository characterRepository;
    private final JournalRepository journalRepository;
    private final DiceRepository diceRepository;
    private final PreferencesManager preferencesManager;

    private final LiveData<List<CharacterEntity>> allCharacters;
    private final MediatorLiveData<CharacterEntity> activeCharacter = new MediatorLiveData<>();

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        this.characterRepository = new CharacterRepository(application);
        this.journalRepository = new JournalRepository(application);
        this.diceRepository = new DiceRepository(application);
        this.preferencesManager = new PreferencesManager(application);
        this.allCharacters = characterRepository.getAllCharacters();

        activeCharacter.addSource(allCharacters, this::resolveActiveCharacter);
    }

    private void resolveActiveCharacter(List<CharacterEntity> characters) {
        if (characters == null || characters.isEmpty()) {
            activeCharacter.setValue(null);
            return;
        }
        int savedId = preferencesManager.getActiveCharacterId();
        for (CharacterEntity c : characters) {
            if (c.id == savedId) {
                activeCharacter.setValue(c);
                return;
            }
        }
        CharacterEntity fallback = characters.get(0);
        preferencesManager.setActiveCharacterId(fallback.id);
        activeCharacter.setValue(fallback);
    }

    public void refreshActiveCharacterSelection() {
        resolveActiveCharacter(allCharacters.getValue());
    }

    public LiveData<CharacterEntity> getActiveCharacter() {
        return activeCharacter;
    }

    public LiveData<Integer> getCharacterCount() {
        return characterRepository.getCharacterCount();
    }

    public LiveData<Integer> getJournalCount() {
        return journalRepository.getEntryCount();
    }

    public LiveData<List<DiceRollEntity>> getRecentRolls() {
        return diceRepository.getRecentRolls(3);
    }
}
