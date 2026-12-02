package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.repository.CharacterRepository;
import com.example.dungeonlog.data.repository.JournalRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JournalViewModel extends AndroidViewModel {

    public static final String FILTER_ALL = "ALL";

    private final JournalRepository journalRepository;
    private final CharacterRepository characterRepository;

    private final LiveData<List<JournalEntryEntity>> allEntries;
    private final MediatorLiveData<List<JournalEntryEntity>> filteredEntries = new MediatorLiveData<>();

    private String currentQuery = "";
    private String currentCategory = FILTER_ALL;

    public JournalViewModel(@NonNull Application application) {
        super(application);
        this.journalRepository = new JournalRepository(application);
        this.characterRepository = new CharacterRepository(application);
        this.allEntries = journalRepository.getAllEntries();

        filteredEntries.addSource(allEntries, entries -> applyFilters());
    }

    public LiveData<List<JournalEntryEntity>> getFilteredEntries() {
        return filteredEntries;
    }

    public LiveData<JournalEntryEntity> getEntryById(int id) {
        return journalRepository.getEntryById(id);
    }

    public LiveData<List<CharacterEntity>> getAllCharacters() {
        return characterRepository.getAllCharacters();
    }

    public void setSearchQuery(@Nullable String query) {
        currentQuery = query == null ? "" : query.trim();
        applyFilters();
    }

    public void setCategoryFilter(@NonNull String category) {
        currentCategory = category;
        applyFilters();
    }

    private void applyFilters() {
        List<JournalEntryEntity> source = allEntries.getValue();
        filteredEntries.setValue(filterList(source, currentQuery, currentCategory));
    }

    @NonNull
    public static List<JournalEntryEntity> filterList(
            @Nullable List<JournalEntryEntity> source,
            @Nullable String query,
            @Nullable String category
    ) {
        List<JournalEntryEntity> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.US);
        String normalizedCat = category == null ? FILTER_ALL : category;

        for (JournalEntryEntity entry : source) {
            if (!FILTER_ALL.equals(normalizedCat) && !normalizedCat.equalsIgnoreCase(entry.category)) {
                continue;
            }
            if (!normalizedQuery.isEmpty()) {
                boolean matchesTitle = entry.title.toLowerCase(Locale.US).contains(normalizedQuery);
                boolean matchesContent = entry.content.toLowerCase(Locale.US).contains(normalizedQuery);
                boolean matchesTags = entry.tags.toLowerCase(Locale.US).contains(normalizedQuery);
                if (!matchesTitle && !matchesContent && !matchesTags) {
                    continue;
                }
            }
            result.add(entry);
        }
        return result;
    }

    public void insert(@NonNull JournalEntryEntity entry) {
        journalRepository.insert(entry);
    }

    public void update(@NonNull JournalEntryEntity entry) {
        journalRepository.update(entry);
    }

    public void delete(@NonNull JournalEntryEntity entry) {
        journalRepository.delete(entry);
    }
}
