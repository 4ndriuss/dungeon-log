package com.example.dungeonlog.ui.journal;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.databinding.FragmentJournalEditorBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.JournalViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

public class JournalEditorFragment extends Fragment {

    private FragmentJournalEditorBinding binding;
    private JournalViewModel viewModel;
    private PreferencesManager preferencesManager;

    private int entryId = -1;
    private JournalEntryEntity existingEntry;
    private boolean populated = false;

    private final List<CharacterEntity> availableCharacters = new ArrayList<>();
    @Nullable
    private Integer selectedCharacterId = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentJournalEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(JournalViewModel.class);
        preferencesManager = new PreferencesManager(requireContext());

        if (getArguments() != null) {
            entryId = getArguments().getInt(NavArgs.ARG_ENTRY_ID, -1);
        }

        viewModel.getAllCharacters().observe(getViewLifecycleOwner(), characters -> {
            availableCharacters.clear();
            if (characters != null) {
                availableCharacters.addAll(characters);
            }
            setupCharacterDropdown();
        });

        if (entryId > 0) {
            setToolbarTitle(getString(R.string.journal_edit_entry));
            binding.btnDeleteJournalEditor.setVisibility(View.VISIBLE);
            viewModel.getEntryById(entryId).observe(getViewLifecycleOwner(), entry -> {
                if (entry != null && !populated) {
                    existingEntry = entry;
                    populated = true;
                    populateEntry(entry);
                }
            });
        } else {
            setToolbarTitle(getString(R.string.journal_add_entry));
        }

        binding.btnSaveJournal.setOnClickListener(v -> saveEntry());
        binding.btnDeleteJournalEditor.setOnClickListener(v -> {
            if (existingEntry != null) {
                confirmDelete(existingEntry);
            }
        });
    }

    private void setupCharacterDropdown() {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.journal_no_character));
        int selectedIndex = 0;
        for (int i = 0; i < availableCharacters.size(); i++) {
            CharacterEntity c = availableCharacters.get(i);
            labels.add(c.name);
            if (selectedCharacterId != null && selectedCharacterId == c.id) {
                selectedIndex = i + 1;
            }
        }
        ArrayAdapter<String> dropdownAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_dropdown_item_1line,
                labels
        );
        binding.dropdownJournalCharacter.setAdapter(dropdownAdapter);
        binding.dropdownJournalCharacter.setText(labels.get(selectedIndex), false);
        binding.dropdownJournalCharacter.setOnItemClickListener((parent, view, position, id) -> {
            if (position == 0) {
                selectedCharacterId = null;
            } else if (position - 1 < availableCharacters.size()) {
                selectedCharacterId = availableCharacters.get(position - 1).id;
            }
        });
    }

    private void populateEntry(@NonNull JournalEntryEntity entry) {
        binding.etJournalTitle.setText(entry.title);
        binding.etJournalContent.setText(entry.content);
        binding.etJournalTags.setText(entry.tags);
        selectedCharacterId = entry.characterId;

        if (JournalEntryEntity.CATEGORY_NPC.equalsIgnoreCase(entry.category)) {
            binding.chipCatNpc.setChecked(true);
        } else if (JournalEntryEntity.CATEGORY_LOCATION.equalsIgnoreCase(entry.category)) {
            binding.chipCatLocation.setChecked(true);
        } else if (JournalEntryEntity.CATEGORY_NOTE.equalsIgnoreCase(entry.category)) {
            binding.chipCatNote.setChecked(true);
        } else {
            binding.chipCatSession.setChecked(true);
        }
        setupCharacterDropdown();
    }

    private void saveEntry() {
        if (entryId > 0 && existingEntry == null) {
            return;
        }
        binding.tilJournalTitle.setError(null);
        String title = ValidationUtils.safeTrim(
                binding.etJournalTitle.getText() == null ? "" : binding.etJournalTitle.getText().toString()
        );
        if (title.isEmpty()) {
            binding.tilJournalTitle.setError(getString(R.string.error_required));
            binding.etJournalTitle.requestFocus();
            return;
        }

        String content = binding.etJournalContent.getText() == null
                ? "" : binding.etJournalContent.getText().toString().trim();
        String rawTags = binding.etJournalTags.getText() == null
                ? "" : binding.etJournalTags.getText().toString();
        String normalizedTags = DndMath.toCsvString(DndMath.parseCsvSet(rawTags));
        String category = getSelectedCategory();

        JournalEntryEntity target = existingEntry != null ? existingEntry : new JournalEntryEntity();
        target.title = title;
        target.content = content;
        target.tags = normalizedTags;
        target.category = category;
        target.characterId = selectedCharacterId;

        if (existingEntry != null) {
            viewModel.update(target);
        } else {
            viewModel.insert(target);
        }
        Navigation.findNavController(requireView()).popBackStack();
    }

    @NonNull
    private String getSelectedCategory() {
        int checkedId = binding.chipGroupEditorCategory.getCheckedChipId();
        if (checkedId == R.id.chip_cat_npc) return JournalEntryEntity.CATEGORY_NPC;
        if (checkedId == R.id.chip_cat_location) return JournalEntryEntity.CATEGORY_LOCATION;
        if (checkedId == R.id.chip_cat_note) return JournalEntryEntity.CATEGORY_NOTE;
        return JournalEntryEntity.CATEGORY_SESSION;
    }

    private void confirmDelete(@NonNull JournalEntryEntity entry) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.delete(entry);
            Navigation.findNavController(requireView()).popBackStack();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.journal_delete_title)
                .setMessage(R.string.journal_delete_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    viewModel.delete(entry);
                    if (isAdded() && getView() != null) {
                        Navigation.findNavController(requireView()).popBackStack();
                    }
                })
                .show();
    }

    private void setToolbarTitle(@NonNull String title) {
        if (getActivity() instanceof AppCompatActivity) {
            ActionBar bar = ((AppCompatActivity) getActivity()).getSupportActionBar();
            if (bar != null) {
                bar.setTitle(title);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
