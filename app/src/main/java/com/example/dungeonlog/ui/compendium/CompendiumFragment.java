package com.example.dungeonlog.ui.compendium;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.compendium.CompendiumCategory;
import com.example.dungeonlog.data.compendium.CompendiumSummary;
import com.example.dungeonlog.databinding.FragmentCompendiumBinding;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.viewmodel.CompendiumViewModel;

public class CompendiumFragment extends Fragment {

    private FragmentCompendiumBinding binding;
    private CompendiumViewModel viewModel;
    private CompendiumAdapter adapter;
    private boolean suppressSearchCallback = false;
    private boolean suppressChipCallback = false;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentCompendiumBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CompendiumViewModel.class);
        NavController navController = Navigation.findNavController(view);

        adapter = new CompendiumAdapter(new CompendiumAdapter.Listener() {
            @Override
            public void onEntryClick(@NonNull CompendiumSummary entry) {
                if (navController.getCurrentDestination() != null
                        && navController.getCurrentDestination().getId() == R.id.compendiumFragment) {
                    Bundle args = new Bundle();
                    args.putString(NavArgs.ARG_COMPENDIUM_CATEGORY, entry.category.id);
                    args.putString(NavArgs.ARG_COMPENDIUM_INDEX, entry.index);
                    args.putString(NavArgs.ARG_COMPENDIUM_NAME, entry.name);
                    navController.navigate(R.id.action_compendium_to_detail, args);
                }
            }

            @Override
            public void onBookmarkToggle(@NonNull CompendiumSummary entry) {
                viewModel.toggleBookmark(entry);
            }
        });

        binding.recyclerCompendium.setLayoutManager(new LinearLayoutManager(requireContext()));
        RecyclerView.ItemAnimator animator = binding.recyclerCompendium.getItemAnimator();
        if (animator instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) animator).setSupportsChangeAnimations(false);
        }
        binding.recyclerCompendium.setAdapter(adapter);

        binding.etCompendiumSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!suppressSearchCallback) {
                    viewModel.setSearchQuery(s == null ? "" : s.toString());
                }
            }
        });

        binding.etCompendiumSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                InputMethodManager imm = (InputMethodManager) requireContext()
                        .getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
                }
                v.clearFocus();
                return true;
            }
            return false;
        });

        binding.chipGroupCompendiumCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (suppressChipCallback || checkedIds.isEmpty()) {
                return;
            }
            viewModel.selectCategory(categoryFromChipId(checkedIds.get(0)));
        });

        binding.btnCompendiumRefresh.setOnClickListener(v -> viewModel.refreshCurrentCategory());
        binding.btnCompendiumRetry.setOnClickListener(v -> viewModel.refreshCurrentCategory());

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::renderState);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshBookmarksIfSelected();
            viewModel.syncVisibleItemsOnResume();
        }
    }

    private void renderState(@Nullable CompendiumViewModel.UiState state) {
        if (binding == null || state == null) {
            return;
        }

        syncSelectedChip(state.selectedCategory);
        syncSearchInput(state.searchQuery);

        String categoryLabel = getString(CompendiumAdapter.categoryLabelRes(state.selectedCategory));
        binding.btnCompendiumRefresh.setEnabled(!state.loading);

        if (state.loading) {
            binding.tvCompendiumStatus.setText(getString(R.string.compendium_status_loading, categoryLabel));
            binding.layoutCompendiumLoading.setVisibility(View.VISIBLE);
            binding.layoutCompendiumError.setVisibility(View.GONE);
            binding.layoutCompendiumEmpty.setVisibility(View.GONE);
            binding.recyclerCompendium.setVisibility(View.GONE);
            return;
        }

        if (state.error != null) {
            binding.tvCompendiumStatus.setText(R.string.compendium_status_offline);
            String message = state.error.trim();
            binding.tvCompendiumErrorBody.setText(
                    message.isEmpty() ? getString(R.string.compendium_error_default_body) : message
            );
            binding.layoutCompendiumLoading.setVisibility(View.GONE);
            binding.layoutCompendiumError.setVisibility(View.VISIBLE);
            binding.layoutCompendiumEmpty.setVisibility(View.GONE);
            binding.recyclerCompendium.setVisibility(View.GONE);
            return;
        }

        String trimmedQuery = state.searchQuery.trim();
        if (trimmedQuery.isEmpty()) {
            binding.tvCompendiumStatus.setText(getResources().getQuantityString(
                    R.plurals.compendium_result_count,
                    state.totalCount,
                    state.totalCount
            ));
        } else {
            binding.tvCompendiumStatus.setText(getString(
                    R.string.compendium_result_filtered_count,
                    state.items.size(),
                    state.totalCount
            ));
        }

        adapter.submitList(state.items);

        if (state.items.isEmpty()) {
            if (state.selectedCategory == CompendiumCategory.BOOKMARKS && state.totalCount == 0) {
                binding.ivCompendiumEmptyIcon.setImageResource(R.drawable.ic_bookmark_outline);
                binding.tvCompendiumEmptyTitle.setText(R.string.compendium_empty_saved_title);
                binding.tvCompendiumEmptyBody.setText(R.string.compendium_empty_saved_body);
            } else if (!trimmedQuery.isEmpty()) {
                binding.ivCompendiumEmptyIcon.setImageResource(R.drawable.ic_search);
                binding.tvCompendiumEmptyTitle.setText(R.string.compendium_empty_search_title);
                binding.tvCompendiumEmptyBody.setText(getString(
                        R.string.compendium_empty_search_body,
                        trimmedQuery,
                        categoryLabel
                ));
            } else {
                binding.ivCompendiumEmptyIcon.setImageResource(R.drawable.ic_compendium);
                binding.tvCompendiumEmptyTitle.setText(R.string.compendium_empty_category_title);
                binding.tvCompendiumEmptyBody.setText(R.string.compendium_empty_category_body);
            }

            binding.layoutCompendiumLoading.setVisibility(View.GONE);
            binding.layoutCompendiumError.setVisibility(View.GONE);
            binding.layoutCompendiumEmpty.setVisibility(View.VISIBLE);
            binding.recyclerCompendium.setVisibility(View.GONE);
        } else {
            binding.layoutCompendiumLoading.setVisibility(View.GONE);
            binding.layoutCompendiumError.setVisibility(View.GONE);
            binding.layoutCompendiumEmpty.setVisibility(View.GONE);
            binding.recyclerCompendium.setVisibility(View.VISIBLE);
        }
    }

    private void syncSelectedChip(@NonNull CompendiumCategory category) {
        int targetChipId = chipIdForCategory(category);
        if (binding.chipGroupCompendiumCategory.getCheckedChipId() == targetChipId) {
            return;
        }
        suppressChipCallback = true;
        binding.chipGroupCompendiumCategory.check(targetChipId);
        suppressChipCallback = false;

        View chipView = binding.chipGroupCompendiumCategory.findViewById(targetChipId);
        if (chipView != null) {
            binding.scrollCompendiumChips.post(() -> {
                if (binding != null) {
                    int targetScrollX = Math.max(0, chipView.getLeft() - (binding.scrollCompendiumChips.getWidth() / 4));
                    binding.scrollCompendiumChips.smoothScrollTo(targetScrollX, 0);
                }
            });
        }
    }

    private void syncSearchInput(@NonNull String query) {
        Editable currentEditable = binding.etCompendiumSearch.getText();
        String current = currentEditable == null ? "" : currentEditable.toString();
        if (current.equals(query)) {
            return;
        }
        suppressSearchCallback = true;
        binding.etCompendiumSearch.setText(query);
        binding.etCompendiumSearch.setSelection(query.length());
        suppressSearchCallback = false;
    }

    @IdRes
    private static int chipIdForCategory(@NonNull CompendiumCategory category) {
        switch (category) {
            case BOOKMARKS:
                return R.id.chip_category_bookmarks;
            case CONDITIONS:
                return R.id.chip_category_conditions;
            case MONSTERS:
                return R.id.chip_category_monsters;
            case EQUIPMENT:
                return R.id.chip_category_equipment;
            case MAGIC_ITEMS:
                return R.id.chip_category_magic_items;
            case SPELLS:
                return R.id.chip_category_spells;
            case CLASSES:
                return R.id.chip_category_classes;
            case RACES:
                return R.id.chip_category_races;
            case SKILLS:
                return R.id.chip_category_skills;
            case RULES:
            default:
                return R.id.chip_category_rules;
        }
    }

    @NonNull
    private static CompendiumCategory categoryFromChipId(@IdRes int chipId) {
        if (chipId == R.id.chip_category_bookmarks) {
            return CompendiumCategory.BOOKMARKS;
        } else if (chipId == R.id.chip_category_conditions) {
            return CompendiumCategory.CONDITIONS;
        } else if (chipId == R.id.chip_category_monsters) {
            return CompendiumCategory.MONSTERS;
        } else if (chipId == R.id.chip_category_equipment) {
            return CompendiumCategory.EQUIPMENT;
        } else if (chipId == R.id.chip_category_magic_items) {
            return CompendiumCategory.MAGIC_ITEMS;
        } else if (chipId == R.id.chip_category_spells) {
            return CompendiumCategory.SPELLS;
        } else if (chipId == R.id.chip_category_classes) {
            return CompendiumCategory.CLASSES;
        } else if (chipId == R.id.chip_category_races) {
            return CompendiumCategory.RACES;
        } else if (chipId == R.id.chip_category_skills) {
            return CompendiumCategory.SKILLS;
        }
        return CompendiumCategory.RULES;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
