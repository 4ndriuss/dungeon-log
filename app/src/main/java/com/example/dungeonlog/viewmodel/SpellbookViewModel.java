package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.data.remote.Open5eClient;
import com.example.dungeonlog.data.remote.SrdSpellDto;
import com.example.dungeonlog.data.remote.SrdSpellMapper;
import com.example.dungeonlog.data.remote.SrdSpellResponse;
import com.example.dungeonlog.data.repository.SpellbookRepository;
import com.example.dungeonlog.utils.DndMath;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SpellbookViewModel extends AndroidViewModel {

    public static final int FILTER_ALL = -1;
    public static final int FILTER_PREPARED = -2;

    private final SpellbookRepository repository;
    private int characterId = -1;

    private LiveData<List<SpellEntity>> allSpells;
    private LiveData<CharacterEntity> character;
    private final MediatorLiveData<List<SpellEntity>> filteredSpells = new MediatorLiveData<>();

    private String searchQuery = "";
    private int filterMode = FILTER_ALL;
    private final MutableLiveData<List<SrdSpellDto>> srdSpells = new MutableLiveData<>();
    private final MutableLiveData<Boolean> srdLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> srdError = new MutableLiveData<>();
    private Call<SrdSpellResponse> srdCall;

    public SpellbookViewModel(@NonNull Application application) {
        super(application);
        this.repository = new SpellbookRepository(application);
    }

    public void init(int characterId) {
        if (this.characterId == characterId && allSpells != null) {
            return;
        }
        if (allSpells != null) {
            filteredSpells.removeSource(allSpells);
        }
        this.characterId = characterId;
        this.allSpells = repository.getSpellsForCharacter(characterId);
        this.character = repository.getCharacter(characterId);
        filteredSpells.addSource(allSpells, spells -> applyFilters());
    }

    public LiveData<List<SpellEntity>> getFilteredSpells() {
        return filteredSpells;
    }

    public LiveData<CharacterEntity> getCharacter() {
        return character;
    }

    public void setSearchQuery(@Nullable String query) {
        this.searchQuery = query == null ? "" : query.trim();
        applyFilters();
    }

    /**
     * @param mode FILTER_ALL (-1), FILTER_PREPARED (-2), or spell level 0..9
     */
    public void setFilterMode(int mode) {
        this.filterMode = mode;
        applyFilters();
    }

    private void applyFilters() {
        List<SpellEntity> source = allSpells == null ? null : allSpells.getValue();
        filteredSpells.setValue(filterSpells(source, searchQuery, filterMode));
    }

    @NonNull
    public static List<SpellEntity> filterSpells(
            @Nullable List<SpellEntity> source,
            @Nullable String query,
            int filterMode
    ) {
        List<SpellEntity> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.US);

        for (SpellEntity spell : source) {
            if (filterMode == FILTER_PREPARED && !spell.prepared) {
                continue;
            } else if (filterMode >= 0 && spell.level != filterMode) {
                continue;
            }
            if (!normalizedQuery.isEmpty()) {
                boolean matchName = spell.name.toLowerCase(Locale.US).contains(normalizedQuery);
                boolean matchSchool = spell.school.toLowerCase(Locale.US).contains(normalizedQuery);
                boolean matchDesc = spell.description.toLowerCase(Locale.US).contains(normalizedQuery);
                if (!matchName && !matchSchool && !matchDesc) {
                    continue;
                }
            }
            result.add(spell);
        }
        return result;
    }

    public static int clampSlotUsed(int currentUsed, int maxSlots, int delta) {
        int safeMax = Math.max(0, maxSlots);
        return Math.max(0, Math.min(safeMax, currentUsed + delta));
    }

    public void insertSpell(@NonNull SpellEntity spell) {
        repository.insert(spell);
    }

    public void updateSpell(@NonNull SpellEntity spell) {
        repository.update(spell);
    }

    public void deleteSpell(@NonNull SpellEntity spell) {
        repository.delete(spell);
    }

    public void setPrepared(int spellId, boolean prepared) {
        repository.setPrepared(spellId, prepared);
    }

    public void adjustSpellSlotUsed(@NonNull CharacterEntity c, int levelIndex, int delta) {
        if (levelIndex < 0 || levelIndex >= DndMath.SPELL_SLOT_LEVELS) {
            return;
        }
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);
        usedSlots[levelIndex] = clampSlotUsed(usedSlots[levelIndex], maxSlots[levelIndex], delta);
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

    public void resetUsedSpellSlots(@NonNull CharacterEntity c) {
        repository.updateSpellSlots(c.id, c.spellSlotsMax, "0,0,0,0,0,0,0,0,0");
    }

    public LiveData<List<SrdSpellDto>> getSrdSpells() {
        return srdSpells;
    }

    public LiveData<Boolean> getSrdLoading() {
        return srdLoading;
    }

    public LiveData<String> getSrdError() {
        return srdError;
    }

    public void searchSrdSpells(@Nullable String query, @Nullable Integer levelFilter) {
        if (srdCall != null) {
            srdCall.cancel();
        }
        srdLoading.setValue(true);
        srdError.setValue(null);
        srdSpells.setValue(new ArrayList<>());

        String normalizedQuery = query == null ? "" : query.trim();
        srdCall = Open5eClient.getInstance().getApi().searchSpells(
                "wotc-srd",
                normalizedQuery,
                levelFilter,
                25
        );
        srdCall.enqueue(new Callback<SrdSpellResponse>() {
            @Override
            public void onResponse(@NonNull Call<SrdSpellResponse> call,
                                   @NonNull Response<SrdSpellResponse> response) {
                srdLoading.setValue(false);
                if (!response.isSuccessful()) {
                    srdError.setValue(getApplication().getString(R.string.srd_lookup_error));
                    return;
                }
                SrdSpellResponse body = response.body();
                srdSpells.setValue(body == null || body.results == null
                        ? new ArrayList<>()
                        : body.results);
            }

            @Override
            public void onFailure(@NonNull Call<SrdSpellResponse> call,
                                  @NonNull Throwable throwable) {
                srdLoading.setValue(false);
                if (!call.isCanceled()) {
                    srdError.setValue(getApplication().getString(R.string.srd_lookup_offline));
                }
            }
        });
    }

    public void importSrdSpell(@NonNull SrdSpellDto dto) {
        if (characterId > 0) {
            repository.insert(SrdSpellMapper.toEntity(dto, characterId));
        }
    }

    @Override
    protected void onCleared() {
        if (srdCall != null) {
            srdCall.cancel();
        }
    }
}
