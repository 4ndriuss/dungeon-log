package com.example.dungeonlog.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.ConcentrationStore;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.data.remote.Dnd5eApiService;
import com.example.dungeonlog.data.remote.Dnd5eSpellDetailDto;
import com.example.dungeonlog.data.remote.Dnd5eSpellListResponse;
import com.example.dungeonlog.data.remote.Open5eClient;
import com.example.dungeonlog.data.remote.SrdSpellDto;
import com.example.dungeonlog.data.remote.SrdSpellMapper;
import com.example.dungeonlog.data.remote.SrdSpellResponse;
import com.example.dungeonlog.data.repository.SpellbookRepository;
import com.example.dungeonlog.utils.DndMath;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import retrofit2.Call;
import retrofit2.Response;

public class SpellbookViewModel extends AndroidViewModel {

    public static final int FILTER_ALL = -1;
    public static final int FILTER_PREPARED = -2;

    private final SpellbookRepository repository;
    private final ConcentrationStore concentrationStore;
    private int characterId = -1;

    private LiveData<List<SpellEntity>> allSpells;
    private LiveData<CharacterEntity> character;
    private final MediatorLiveData<List<SpellEntity>> filteredSpells = new MediatorLiveData<>();
    private final MutableLiveData<ConcentrationState> concentrationState =
            new MutableLiveData<>(ConcentrationState.empty());

    public static final class CastResult {
        public final boolean success;
        public final int slotLevelUsed;
        public final boolean startedConcentration;
        @Nullable
        public final String replacedConcentrationSpell;

        public CastResult(
                boolean success,
                int slotLevelUsed,
                boolean startedConcentration,
                @Nullable String replacedConcentrationSpell
        ) {
            this.success = success;
            this.slotLevelUsed = slotLevelUsed;
            this.startedConcentration = startedConcentration;
            this.replacedConcentrationSpell = replacedConcentrationSpell;
        }
    }

    public static final class SrdUiState {
        public final boolean loading;
        @Nullable
        public final String error;
        @NonNull
        public final List<SrdSpellDto> spells;

        private SrdUiState(boolean loading, @Nullable String error, @NonNull List<SrdSpellDto> spells) {
            this.loading = loading;
            this.error = error;
            this.spells = spells;
        }

        @NonNull
        public static SrdUiState loading() {
            return new SrdUiState(true, null, new ArrayList<>());
        }

        @NonNull
        public static SrdUiState error(@NonNull String message) {
            return new SrdUiState(false, message, new ArrayList<>());
        }

        @NonNull
        public static SrdUiState results(@NonNull List<SrdSpellDto> spells) {
            return new SrdUiState(false, null, spells);
        }
    }

    private String searchQuery = "";
    private int filterMode = FILTER_ALL;
    private final MutableLiveData<SrdUiState> srdUiState = new MutableLiveData<>();
    private final ExecutorService srdExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService srdDetailPool = Executors.newFixedThreadPool(4);
    private final AtomicInteger srdSearchGen = new AtomicInteger(0);
    private volatile boolean open5eUnavailable = false;
    private volatile Call<?> activeSrdCall;

    public SpellbookViewModel(@NonNull Application application) {
        super(application);
        this.repository = new SpellbookRepository(application);
        this.concentrationStore = new ConcentrationStore(application);
    }

    public void init(int characterId) {
        if (this.characterId == characterId && allSpells != null) {
            refreshConcentration();
            return;
        }
        if (allSpells != null) {
            filteredSpells.removeSource(allSpells);
        }
        this.characterId = characterId;
        this.allSpells = repository.getSpellsForCharacter(characterId);
        this.character = repository.getCharacter(characterId);
        filteredSpells.addSource(allSpells, spells -> applyFilters());
        concentrationState.setValue(concentrationStore.load(characterId));
    }

    public LiveData<List<SpellEntity>> getFilteredSpells() {
        return filteredSpells;
    }

    public LiveData<CharacterEntity> getCharacter() {
        return character;
    }

    @NonNull
    public LiveData<ConcentrationState> getConcentrationState() {
        return concentrationState;
    }

    public void refreshConcentration() {
        if (characterId > 0) {
            concentrationState.setValue(concentrationStore.load(characterId));
        }
    }

    public void clearConcentration() {
        if (characterId > 0) {
            concentrationStore.clear(characterId);
        }
        concentrationState.setValue(ConcentrationState.empty());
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

    @NonNull
    public static List<Integer> availableSlotLevelsForSpell(@NonNull CharacterEntity c, int spellLevel) {
        List<Integer> available = new ArrayList<>();
        if (spellLevel <= 0 || spellLevel > DndMath.SPELL_SLOT_LEVELS) {
            return available;
        }
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);
        for (int level = spellLevel; level <= DndMath.SPELL_SLOT_LEVELS; level++) {
            int idx = level - 1;
            if (maxSlots[idx] - usedSlots[idx] > 0) {
                available.add(level);
            }
        }
        return available;
    }

    @NonNull
    public CastResult castSpell(@NonNull CharacterEntity c, @NonNull SpellEntity spell, int slotLevel) {
        int usedSlotLevel = 0;
        if (spell.level > 0) {
            if (slotLevel < spell.level || slotLevel > DndMath.SPELL_SLOT_LEVELS) {
                return new CastResult(false, 0, false, null);
            }
            int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
            int[] usedSlots = DndMath.parseIntArrayCsv(c.spellSlotsUsed, DndMath.SPELL_SLOT_LEVELS);
            int idx = slotLevel - 1;
            if (maxSlots[idx] - usedSlots[idx] <= 0) {
                return new CastResult(false, 0, false, null);
            }
            adjustSpellSlotUsed(c, idx, 1);
            usedSlotLevel = slotLevel;
        }

        boolean needsConc = ConcentrationState.requiresConcentration(spell.duration);
        String replaced = null;
        if (needsConc) {
            int targetCharId = c.id > 0 ? c.id : characterId;
            ConcentrationState prior = targetCharId > 0
                    ? concentrationStore.load(targetCharId)
                    : concentrationState.getValue();
            String trimmedName = spell.name.trim();
            if (prior != null && prior.isActive()
                    && !prior.activeSpellName.equalsIgnoreCase(trimmedName)) {
                replaced = prior.activeSpellName;
            }
            ConcentrationState next = ConcentrationState.of(trimmedName);
            if (targetCharId > 0) {
                concentrationStore.save(targetCharId, next);
            }
            concentrationState.setValue(next);
        }

        return new CastResult(true, usedSlotLevel, needsConc, replaced);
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

    public LiveData<SrdUiState> getSrdUiState() {
        return srdUiState;
    }

    public void searchSrdSpells(@Nullable String query, @Nullable Integer levelFilter) {
        final int gen = srdSearchGen.incrementAndGet();
        Call<?> previous = activeSrdCall;
        if (previous != null) {
            previous.cancel();
        }
        srdUiState.setValue(SrdUiState.loading());

        final String normalizedQuery = query == null ? "" : query.trim();
        srdExecutor.execute(() -> {
            List<SrdSpellDto> results = null;
            if (!open5eUnavailable) {
                results = fetchFromOpen5e(normalizedQuery, levelFilter, gen);
                if (gen != srdSearchGen.get()) {
                    return;
                }
                if (results == null) {
                    open5eUnavailable = true;
                }
            }
            if (results == null) {
                results = fetchFromDnd5eFallback(normalizedQuery, levelFilter, gen);
            }
            if (gen != srdSearchGen.get()) {
                return;
            }
            if (results == null) {
                open5eUnavailable = false;
                srdUiState.postValue(SrdUiState.error(
                        getApplication().getString(R.string.srd_lookup_offline)
                ));
            } else {
                srdUiState.postValue(SrdUiState.results(results));
            }
        });
    }

    @Nullable
    private List<SrdSpellDto> fetchFromOpen5e(
            @NonNull String query,
            @Nullable Integer levelFilter,
            int gen
    ) {
        try {
            Call<SrdSpellResponse> call = Open5eClient.getInstance().getApi().searchSpells(
                    "wotc-srd",
                    query,
                    levelFilter,
                    25
            );
            activeSrdCall = call;
            Response<SrdSpellResponse> response = call.execute();
            if (gen != srdSearchGen.get() || !response.isSuccessful()) {
                return null;
            }
            SrdSpellResponse body = response.body();
            return body == null || body.results == null ? new ArrayList<>() : body.results;
        } catch (Exception ignored) {
            return null;
        }
    }

    @Nullable
    private List<SrdSpellDto> fetchFromDnd5eFallback(
            @NonNull String query,
            @Nullable Integer levelFilter,
            int gen
    ) {
        try {
            Dnd5eApiService fallbackApi = Open5eClient.getInstance().getFallbackApi();
            Call<Dnd5eSpellListResponse> listCall = fallbackApi.listSpells(
                    query.isEmpty() ? null : query,
                    levelFilter
            );
            activeSrdCall = listCall;
            Response<Dnd5eSpellListResponse> listResponse = listCall.execute();
            if (gen != srdSearchGen.get() || !listResponse.isSuccessful()) {
                return null;
            }
            Dnd5eSpellListResponse listBody = listResponse.body();
            if (listBody == null || listBody.results == null || listBody.results.isEmpty()) {
                return new ArrayList<>();
            }

            int limit = Math.min(12, listBody.results.size());
            List<Future<SrdSpellDto>> futures = new ArrayList<>(limit);
            for (int i = 0; i < limit; i++) {
                final Dnd5eSpellListResponse.Summary summary = listBody.results.get(i);
                if (summary == null || summary.index == null || summary.index.trim().isEmpty()) {
                    continue;
                }
                futures.add(srdDetailPool.submit(() -> {
                    if (gen != srdSearchGen.get()) {
                        return null;
                    }
                    try {
                        Response<Dnd5eSpellDetailDto> detailResp =
                                fallbackApi.getSpellDetail(summary.index).execute();
                        if (detailResp.isSuccessful() && detailResp.body() != null) {
                            return SrdSpellMapper.fromDnd5eDetail(detailResp.body());
                        }
                    } catch (Exception ignored) {
                        // Fall back to summary-only card below if a single detail fails.
                    }
                    SrdSpellDto minimal = new SrdSpellDto();
                    minimal.slug = summary.index;
                    minimal.name = summary.name;
                    minimal.levelInt = summary.level == null ? 0 : summary.level;
                    return minimal;
                }));
            }

            List<SrdSpellDto> hydrated = new ArrayList<>(futures.size());
            for (Future<SrdSpellDto> future : futures) {
                if (gen != srdSearchGen.get()) {
                    return null;
                }
                SrdSpellDto item = future.get();
                if (item != null) {
                    hydrated.add(item);
                }
            }
            return hydrated;
        } catch (Exception ignored) {
            return null;
        }
    }

    public void importSrdSpell(@NonNull SrdSpellDto dto) {
        if (characterId > 0) {
            repository.insert(SrdSpellMapper.toEntity(dto, characterId));
        }
    }

    @Override
    protected void onCleared() {
        srdSearchGen.incrementAndGet();
        Call<?> call = activeSrdCall;
        if (call != null) {
            call.cancel();
        }
        srdExecutor.shutdownNow();
        srdDetailPool.shutdownNow();
    }
}
