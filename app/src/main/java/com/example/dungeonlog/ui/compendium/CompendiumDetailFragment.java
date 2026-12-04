package com.example.dungeonlog.ui.compendium;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.combat.InitiativeStore;
import com.example.dungeonlog.data.combat.InitiativeTrackerState;
import com.example.dungeonlog.data.compendium.CompendiumCategory;
import com.example.dungeonlog.data.compendium.CompendiumEntry;
import com.example.dungeonlog.data.compendium.CompendiumRepository;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.data.repository.InventoryRepository;
import com.example.dungeonlog.data.repository.SpellbookRepository;
import com.example.dungeonlog.databinding.FragmentCompendiumDetailBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Parchment detail reader for 5e SRD Compendium entries with monster stat blocks,
 * offline cache indicators, bookmarks, related rule links, and tabletop integrations.
 */
public class CompendiumDetailFragment extends Fragment {

    private FragmentCompendiumDetailBinding binding;
    private CompendiumRepository repository;
    private InventoryRepository inventoryRepository;
    private SpellbookRepository spellbookRepository;
    private PreferencesManager preferencesManager;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private CompendiumCategory category = CompendiumCategory.RULES;
    private String entryIndex = "";
    private String initialName = "";
    @Nullable
    private CompendiumEntry currentEntry;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentCompendiumDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = new CompendiumRepository(requireContext());
        inventoryRepository = new InventoryRepository(requireActivity().getApplication());
        spellbookRepository = new SpellbookRepository(requireActivity().getApplication());
        preferencesManager = new PreferencesManager(requireContext());

        Bundle args = getArguments();
        if (args != null) {
            category = CompendiumCategory.fromId(args.getString(NavArgs.ARG_COMPENDIUM_CATEGORY));
            entryIndex = ValidationUtils.safeTrim(args.getString(NavArgs.ARG_COMPENDIUM_INDEX));
            initialName = ValidationUtils.safeTrim(args.getString(NavArgs.ARG_COMPENDIUM_NAME));
        }

        if (!initialName.isEmpty()) {
            setToolbarTitle(initialName);
        } else {
            setToolbarTitle(category.defaultLabel);
        }

        binding.btnCompendiumRetry.setOnClickListener(v -> loadEntry(true));
        binding.btnDetailBookmark.setOnClickListener(v -> toggleBookmark());

        loadEntry(false);
    }

    private void loadEntry(boolean forceRefresh) {
        if (binding == null) {
            return;
        }
        if (entryIndex.isEmpty()) {
            showErrorState(getString(R.string.compendium_detail_error_missing_index), false);
            return;
        }

        showLoadingState();
        if (repository == null) {
            repository = new CompendiumRepository(requireContext());
        }

        repository.loadEntry(category, entryIndex, forceRefresh, new CompendiumRepository.Callback<>() {
            @Override
            public void onSuccess(@NonNull CompendiumEntry result) {
                runOnUiIfAttached(() -> bindEntry(result));
            }

            @Override
            public void onError(@NonNull String message) {
                runOnUiIfAttached(() -> showErrorState(message, true));
            }
        });
    }

    private void runOnUiIfAttached(@NonNull Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (isAdded() && binding != null) {
                action.run();
            }
            return;
        }
        mainHandler.post(() -> {
            if (isAdded() && binding != null) {
                action.run();
            }
        });
    }

    private void showLoadingState() {
        binding.layoutCompendiumLoading.setVisibility(View.VISIBLE);
        binding.layoutCompendiumError.setVisibility(View.GONE);
        binding.scrollCompendiumContent.setVisibility(View.GONE);
    }

    private void showErrorState(@NonNull String message, boolean showRetry) {
        binding.layoutCompendiumLoading.setVisibility(View.GONE);
        binding.layoutCompendiumError.setVisibility(View.VISIBLE);
        binding.scrollCompendiumContent.setVisibility(View.GONE);
        binding.tvCompendiumErrorMessage.setText(message);
        binding.btnCompendiumRetry.setVisibility(showRetry ? View.VISIBLE : View.GONE);
    }

    private void showContentState() {
        binding.layoutCompendiumLoading.setVisibility(View.GONE);
        binding.layoutCompendiumError.setVisibility(View.GONE);
        binding.scrollCompendiumContent.setVisibility(View.VISIBLE);
    }

    private void bindEntry(@NonNull CompendiumEntry entry) {
        currentEntry = entry;

        String titleText = ValidationUtils.safeTrim(entry.name);
        if (!titleText.isEmpty()) {
            setToolbarTitle(titleText);
        }

        binding.tvDetailCategoryPill.setText(entry.category.defaultLabel);
        binding.tvDetailCachedPill.setVisibility(entry.fromCache ? View.VISIBLE : View.GONE);
        binding.tvDetailTitle.setText(titleText);

        String subtitleText = ValidationUtils.safeTrim(entry.subtitle);
        if (subtitleText.isEmpty()) {
            binding.tvDetailSubtitle.setVisibility(View.GONE);
        } else {
            binding.tvDetailSubtitle.setVisibility(View.VISIBLE);
            binding.tvDetailSubtitle.setText(subtitleText);
        }

        boolean bookmarked = repository != null && repository.isBookmarked(entry.category, entry.index);
        updateBookmarkButton(bookmarked);

        bindActionableButton(entry);
        bindStats(entry.stats);
        bindAbilityScores(entry);
        bindSections(entry.sections);
        bindRelatedLinks(entry.relatedLinks);

        showContentState();
    }

    private void toggleBookmark() {
        if (currentEntry == null || repository == null || binding == null) {
            return;
        }
        boolean currentlyBookmarked = repository.isBookmarked(currentEntry.category, currentEntry.index);
        boolean nowBookmarked = repository.toggleBookmark(currentEntry.toSummary(currentlyBookmarked));
        updateBookmarkButton(nowBookmarked);

        String displayName = ValidationUtils.safeTrim(currentEntry.name);
        int msgRes = nowBookmarked
                ? R.string.compendium_detail_bookmark_added
                : R.string.compendium_detail_bookmark_removed;
        Snackbar.make(binding.getRoot(), getString(msgRes, displayName), Snackbar.LENGTH_SHORT).show();
    }

    private void updateBookmarkButton(boolean bookmarked) {
        if (binding == null) {
            return;
        }
        binding.btnDetailBookmark.setImageResource(
                bookmarked ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_outline
        );
        int tintColor = ContextCompat.getColor(
                requireContext(),
                bookmarked ? R.color.text_on_parchment : R.color.text_on_parchment_muted
        );
        ImageViewCompat.setImageTintList(binding.btnDetailBookmark, ColorStateList.valueOf(tintColor));
        binding.btnDetailBookmark.setContentDescription(getString(
                bookmarked
                        ? R.string.compendium_detail_cd_bookmark_remove
                        : R.string.compendium_detail_cd_bookmark_add
        ));
    }

    private void bindActionableButton(@NonNull CompendiumEntry entry) {
        if (entry.monsterAction != null) {
            CompendiumEntry.MonsterActionPayload payload = entry.monsterAction;
            binding.btnDetailAction.setVisibility(View.VISIBLE);
            binding.btnDetailAction.setText(R.string.compendium_action_roll_initiative);
            binding.btnDetailAction.setIconResource(R.drawable.ic_combat);
            binding.btnDetailAction.setOnClickListener(v -> handleMonsterAction(payload));
        } else if (entry.itemAction != null) {
            CompendiumEntry.ItemActionPayload payload = entry.itemAction;
            binding.btnDetailAction.setVisibility(View.VISIBLE);
            binding.btnDetailAction.setText(R.string.compendium_action_add_to_pack);
            binding.btnDetailAction.setIconResource(R.drawable.ic_inventory);
            binding.btnDetailAction.setOnClickListener(v -> handleItemAction(payload));
        } else if (entry.spellAction != null) {
            CompendiumEntry.SpellActionPayload payload = entry.spellAction;
            binding.btnDetailAction.setVisibility(View.VISIBLE);
            binding.btnDetailAction.setText(R.string.compendium_action_add_to_spellbook);
            binding.btnDetailAction.setIconResource(R.drawable.ic_spellbook);
            binding.btnDetailAction.setOnClickListener(v -> handleSpellAction(payload));
        } else {
            binding.btnDetailAction.setVisibility(View.GONE);
            binding.btnDetailAction.setOnClickListener(null);
        }
    }

    private void handleMonsterAction(@NonNull CompendiumEntry.MonsterActionPayload payload) {
        if (binding == null) {
            return;
        }
        int activeCharacterId = preferencesManager.getActiveCharacterId();
        if (activeCharacterId <= 0) {
            Snackbar.make(
                    binding.getRoot(),
                    R.string.compendium_action_no_active_character,
                    Snackbar.LENGTH_SHORT
            ).show();
            return;
        }

        DndMath.DiceResult rollResult = DndMath.rollDice(1, 20, payload.dexterityModifier, random);
        InitiativeCombatant combatant = CompendiumActionMapper.toMonsterCombatant(payload, rollResult.total);

        InitiativeStore initiativeStore = new InitiativeStore(requireContext());
        InitiativeTrackerState currentState = initiativeStore.load(activeCharacterId);
        initiativeStore.save(activeCharacterId, currentState.addCombatant(combatant));

        String displayName = combatant.name.isEmpty() && currentEntry != null
                ? currentEntry.name
                : combatant.name;
        Snackbar.make(
                binding.getRoot(),
                getString(R.string.compendium_action_added_initiative, displayName, rollResult.total),
                Snackbar.LENGTH_SHORT
        ).show();
    }

    private void handleItemAction(@NonNull CompendiumEntry.ItemActionPayload payload) {
        if (binding == null) {
            return;
        }
        int activeCharacterId = preferencesManager.getActiveCharacterId();
        if (activeCharacterId <= 0) {
            Snackbar.make(
                    binding.getRoot(),
                    R.string.compendium_action_no_active_character,
                    Snackbar.LENGTH_SHORT
            ).show();
            return;
        }

        ItemEntity item = CompendiumActionMapper.toItemEntity(activeCharacterId, payload);
        inventoryRepository.insert(item);

        String displayName = item.name.isEmpty() && currentEntry != null
                ? currentEntry.name
                : item.name;
        Snackbar.make(
                binding.getRoot(),
                getString(R.string.compendium_action_added_pack, displayName),
                Snackbar.LENGTH_SHORT
        ).show();
    }

    private void handleSpellAction(@NonNull CompendiumEntry.SpellActionPayload payload) {
        if (binding == null) {
            return;
        }
        int activeCharacterId = preferencesManager.getActiveCharacterId();
        if (activeCharacterId <= 0) {
            Snackbar.make(
                    binding.getRoot(),
                    R.string.compendium_action_no_active_character,
                    Snackbar.LENGTH_SHORT
            ).show();
            return;
        }

        SpellEntity spell = CompendiumActionMapper.toSpellEntity(activeCharacterId, payload);
        spellbookRepository.insert(spell);

        String displayName = spell.name.isEmpty() && currentEntry != null
                ? currentEntry.name
                : spell.name;
        Snackbar.make(
                binding.getRoot(),
                getString(R.string.compendium_action_added_spellbook, displayName),
                Snackbar.LENGTH_SHORT
        ).show();
    }

    private void bindStats(@NonNull List<CompendiumEntry.StatItem> stats) {
        binding.containerDetailStats.removeAllViews();

        List<CompendiumEntry.StatItem> validStats = new ArrayList<>();
        for (CompendiumEntry.StatItem item : stats) {
            if (item != null
                    && ValidationUtils.isNotBlank(item.label)
                    && ValidationUtils.isNotBlank(item.value)) {
                validStats.add(item);
            }
        }

        if (validStats.isEmpty()) {
            binding.cardDetailStats.setVisibility(View.GONE);
            return;
        }

        binding.cardDetailStats.setVisibility(View.VISIBLE);
        int gapSm = getResources().getDimensionPixelSize(R.dimen.space_sm);
        int gapMd = getResources().getDimensionPixelSize(R.dimen.space_md);

        for (int i = 0; i < validStats.size(); i += 2) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBaselineAligned(false);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) {
                rowParams.topMargin = gapMd;
            }
            row.setLayoutParams(rowParams);

            row.addView(buildStatCell(validStats.get(i), true, gapSm));

            if (i + 1 < validStats.size()) {
                row.addView(buildStatCell(validStats.get(i + 1), false, gapSm));
            } else {
                Space spacer = new Space(requireContext());
                LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                );
                spacer.setLayoutParams(spacerParams);
                row.addView(spacer);
            }

            binding.containerDetailStats.addView(row);
        }
    }

    @NonNull
    private LinearLayout buildStatCell(
            @NonNull CompendiumEntry.StatItem stat,
            boolean isFirstColumn,
            int gapSm
    ) {
        LinearLayout cell = new LinearLayout(requireContext());
        cell.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
        );
        if (isFirstColumn) {
            params.setMarginEnd(gapSm);
        }
        cell.setLayoutParams(params);

        TextView tvLabel = new TextView(requireContext());
        TextViewCompat.setTextAppearance(tvLabel, R.style.TextAppearance_DungeonLog_StatLabel);
        tvLabel.setText(stat.label.trim());

        TextView tvValue = new TextView(requireContext());
        tvValue.setText(stat.value.trim());
        tvValue.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        tvValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvValue.setTypeface(tvValue.getTypeface(), android.graphics.Typeface.BOLD);
        tvValue.setFontFeatureSettings("tnum");
        tvValue.setTextIsSelectable(true);
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        valueParams.topMargin = dpToPx(2);
        tvValue.setLayoutParams(valueParams);

        cell.addView(tvLabel);
        cell.addView(tvValue);
        return cell;
    }

    private void bindAbilityScores(@NonNull CompendiumEntry entry) {
        if (!entry.hasAbilityScores) {
            binding.cardDetailAbilities.setVisibility(View.GONE);
            return;
        }
        binding.cardDetailAbilities.setVisibility(View.VISIBLE);
        bindAbility(entry.strength, binding.tvAbilityStrMod, binding.tvAbilityStrScore);
        bindAbility(entry.dexterity, binding.tvAbilityDexMod, binding.tvAbilityDexScore);
        bindAbility(entry.constitution, binding.tvAbilityConMod, binding.tvAbilityConScore);
        bindAbility(entry.intelligence, binding.tvAbilityIntMod, binding.tvAbilityIntScore);
        bindAbility(entry.wisdom, binding.tvAbilityWisMod, binding.tvAbilityWisScore);
        bindAbility(entry.charisma, binding.tvAbilityChaMod, binding.tvAbilityChaScore);
    }

    private void bindAbility(int score, @NonNull TextView modView, @NonNull TextView scoreView) {
        int mod = DndMath.abilityModifier(score);
        modView.setText(DndMath.formatModifier(mod));
        scoreView.setText(String.valueOf(score));
    }

    private void bindSections(@NonNull List<CompendiumEntry.Section> sections) {
        binding.containerDetailSections.removeAllViews();

        List<CompendiumEntry.Section> validSections = new ArrayList<>();
        for (CompendiumEntry.Section section : sections) {
            if (section != null && (ValidationUtils.isNotBlank(section.title)
                    || ValidationUtils.isNotBlank(section.body))) {
                validSections.add(section);
            }
        }

        if (validSections.isEmpty()) {
            binding.containerDetailSections.setVisibility(View.GONE);
            return;
        }

        binding.containerDetailSections.setVisibility(View.VISIBLE);
        int cardPadding = getResources().getDimensionPixelSize(R.dimen.space_lg);
        int cardRadius = getResources().getDimensionPixelSize(R.dimen.card_radius);
        int cardStroke = getResources().getDimensionPixelSize(R.dimen.card_stroke);
        int gapSm = getResources().getDimensionPixelSize(R.dimen.space_sm);
        int gapMd = getResources().getDimensionPixelSize(R.dimen.space_md);

        int bgColor = ContextCompat.getColor(requireContext(), R.color.surface_card);
        int strokeColor = ContextCompat.getColor(requireContext(), R.color.stroke_subtle);
        int bodyColor = ContextCompat.getColor(requireContext(), R.color.text_primary);

        for (int i = 0; i < validSections.size(); i++) {
            CompendiumEntry.Section section = validSections.get(i);

            MaterialCardView card = new MaterialCardView(requireContext());
            card.setCardBackgroundColor(bgColor);
            card.setStrokeColor(strokeColor);
            card.setStrokeWidth(cardStroke);
            card.setRadius(cardRadius);
            card.setCardElevation(0f);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) {
                cardParams.topMargin = gapMd;
            }
            card.setLayoutParams(cardParams);

            LinearLayout inner = new LinearLayout(requireContext());
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(cardPadding, cardPadding, cardPadding, cardPadding);

            String title = ValidationUtils.safeTrim(section.title);
            String body = ValidationUtils.safeTrim(section.body);

            if (!title.isEmpty()) {
                TextView tvTitle = new TextView(requireContext());
                TextViewCompat.setTextAppearance(tvTitle, R.style.TextAppearance_DungeonLog_SectionHeader);
                tvTitle.setText(title);
                inner.addView(tvTitle);
            }

            if (!body.isEmpty()) {
                TextView tvBody = new TextView(requireContext());
                tvBody.setText(body);
                tvBody.setTextColor(bodyColor);
                tvBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                tvBody.setLineSpacing(dpToPx(3), 1f);
                tvBody.setTextIsSelectable(true);
                if (!title.isEmpty()) {
                    LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );
                    bodyParams.topMargin = gapSm;
                    tvBody.setLayoutParams(bodyParams);
                }
                inner.addView(tvBody);
            }

            card.addView(inner);
            binding.containerDetailSections.addView(card);
        }
    }

    private void bindRelatedLinks(@NonNull List<CompendiumEntry.RelatedLink> relatedLinks) {
        binding.chipGroupDetailRelated.removeAllViews();

        List<CompendiumEntry.RelatedLink> validLinks = new ArrayList<>();
        for (CompendiumEntry.RelatedLink link : relatedLinks) {
            if (link != null
                    && ValidationUtils.isNotBlank(link.index)
                    && ValidationUtils.isNotBlank(link.name)) {
                validLinks.add(link);
            }
        }

        if (validLinks.isEmpty()) {
            binding.cardDetailRelated.setVisibility(View.GONE);
            return;
        }

        binding.cardDetailRelated.setVisibility(View.VISIBLE);
        int textColor = ContextCompat.getColor(requireContext(), R.color.text_primary);

        for (CompendiumEntry.RelatedLink link : validLinks) {
            Chip chip = new Chip(requireContext());
            chip.setText(link.name.trim());
            chip.setCheckable(false);
            chip.setClickable(true);
            chip.setChipBackgroundColorResource(R.color.surface_card_elevated);
            chip.setTextColor(textColor);
            chip.setChipStrokeColorResource(R.color.stroke_subtle);
            chip.setChipStrokeWidth(dpToPx(1));
            chip.setOnClickListener(v -> navigateToRelated(link));
            binding.chipGroupDetailRelated.addView(chip);
        }
    }

    private void navigateToRelated(@NonNull CompendiumEntry.RelatedLink link) {
        if (!isAdded() || getView() == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(NavArgs.ARG_COMPENDIUM_CATEGORY, link.category.id);
        args.putString(NavArgs.ARG_COMPENDIUM_INDEX, link.index.trim());
        args.putString(NavArgs.ARG_COMPENDIUM_NAME, link.name.trim());

        NavController nav = Navigation.findNavController(requireView());
        int selfId = nav.getCurrentDestination() != null ? nav.getCurrentDestination().getId() : 0;
        if (selfId != 0) {
            nav.navigate(selfId, args);
        }
    }

    private void setToolbarTitle(@NonNull String title) {
        if (getActivity() instanceof AppCompatActivity) {
            ActionBar bar = ((AppCompatActivity) getActivity()).getSupportActionBar();
            if (bar != null) {
                bar.setTitle(title);
            }
        }
    }

    private int dpToPx(int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        ));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mainHandler.removeCallbacksAndMessages(null);
        if (repository != null) {
            repository.shutdown();
            repository = null;
        }
        binding = null;
    }
}
