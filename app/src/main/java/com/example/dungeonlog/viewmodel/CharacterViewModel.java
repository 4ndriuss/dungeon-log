package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.repository.CharacterRepository;

import java.util.List;

public class CharacterViewModel extends AndroidViewModel {

    private final CharacterRepository repository;

    public CharacterViewModel(@NonNull Application application) {
        super(application);
        this.repository = new CharacterRepository(application);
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
}
