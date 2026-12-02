package com.example.dungeonlog.ui.journal;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.databinding.FragmentJournalBinding;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.viewmodel.JournalViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.HashMap;
import java.util.Map;

public class JournalFragment extends Fragment {

    private FragmentJournalBinding binding;
    private JournalViewModel viewModel;
    private JournalAdapter adapter;
    private PreferencesManager preferencesManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentJournalBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(JournalViewModel.class);
        preferencesManager = new PreferencesManager(requireContext());
        NavController navController = Navigation.findNavController(view);

        adapter = new JournalAdapter(new JournalAdapter.JournalClickListener() {
            @Override
            public void onEntryClick(@NonNull JournalEntryEntity entry) {
                Bundle args = new Bundle();
                args.putInt(NavArgs.ARG_ENTRY_ID, entry.id);
                navController.navigate(R.id.action_journal_to_journalEditor, args);
            }

            @Override
            public void onEntryDelete(@NonNull JournalEntryEntity entry) {
                confirmDelete(entry);
            }
        });

        binding.recyclerJournal.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerJournal.setAdapter(adapter);

        viewModel.getAllCharacters().observe(getViewLifecycleOwner(), characters -> {
            Map<Integer, String> map = new HashMap<>();
            if (characters != null) {
                for (CharacterEntity c : characters) {
                    map.put(c.id, c.name);
                }
            }
            adapter.setCharacterNames(map);
        });

        viewModel.getFilteredEntries().observe(getViewLifecycleOwner(), entries -> {
            boolean empty = entries == null || entries.isEmpty();
            binding.layoutEmptyJournal.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerJournal.setVisibility(empty ? View.GONE : View.VISIBLE);
            adapter.submitList(entries);
        });

        binding.etJournalSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                viewModel.setSearchQuery(s == null ? "" : s.toString());
            }
        });

        binding.chipGroupJournalFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                viewModel.setCategoryFilter(JournalViewModel.FILTER_ALL);
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_filter_session) {
                viewModel.setCategoryFilter(JournalEntryEntity.CATEGORY_SESSION);
            } else if (id == R.id.chip_filter_npc) {
                viewModel.setCategoryFilter(JournalEntryEntity.CATEGORY_NPC);
            } else if (id == R.id.chip_filter_location) {
                viewModel.setCategoryFilter(JournalEntryEntity.CATEGORY_LOCATION);
            } else if (id == R.id.chip_filter_note) {
                viewModel.setCategoryFilter(JournalEntryEntity.CATEGORY_NOTE);
            } else {
                viewModel.setCategoryFilter(JournalViewModel.FILTER_ALL);
            }
        });

        binding.fabAddJournal.setOnClickListener(v ->
                navController.navigate(R.id.action_journal_to_journalEditor)
        );
    }

    private void confirmDelete(@NonNull JournalEntryEntity entry) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.delete(entry);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.journal_delete_title)
                .setMessage(R.string.journal_delete_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.delete(entry))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
