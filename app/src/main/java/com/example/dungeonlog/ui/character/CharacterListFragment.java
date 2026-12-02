package com.example.dungeonlog.ui.character;

import android.os.Bundle;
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
import com.example.dungeonlog.databinding.FragmentCharacterListBinding;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.SampleDataSeeder;
import com.example.dungeonlog.viewmodel.CharacterViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

public class CharacterListFragment extends Fragment {

    private FragmentCharacterListBinding binding;
    private CharacterViewModel viewModel;
    private CharacterAdapter adapter;
    private PreferencesManager preferencesManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCharacterListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CharacterViewModel.class);
        preferencesManager = new PreferencesManager(requireContext());
        NavController navController = Navigation.findNavController(view);

        adapter = new CharacterAdapter(new CharacterAdapter.CharacterClickListener() {
            @Override
            public void onCharacterClick(@NonNull CharacterEntity character) {
                preferencesManager.setActiveCharacterId(character.id);
                Bundle args = new Bundle();
                args.putInt(NavArgs.ARG_CHARACTER_ID, character.id);
                navController.navigate(R.id.action_characterList_to_characterSheet, args);
            }

            @Override
            public void onCharacterEdit(@NonNull CharacterEntity character) {
                Bundle args = new Bundle();
                args.putInt(NavArgs.ARG_CHARACTER_ID, character.id);
                navController.navigate(R.id.action_characterList_to_characterForm, args);
            }

            @Override
            public void onCharacterDelete(@NonNull CharacterEntity character) {
                confirmAndDelete(character);
            }
        });
        adapter.setActiveCharacterId(preferencesManager.getActiveCharacterId());

        binding.recyclerCharacters.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerCharacters.setAdapter(adapter);

        viewModel.getAllCharacters().observe(getViewLifecycleOwner(), characters -> {
            boolean isEmpty = characters == null || characters.isEmpty();
            binding.layoutEmptyCharacters.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            binding.recyclerCharacters.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            adapter.setActiveCharacterId(preferencesManager.getActiveCharacterId());
            adapter.submitList(characters);
        });

        View.OnClickListener openCreate = v ->
                navController.navigate(R.id.action_characterList_to_characterForm);
        binding.fabAddCharacter.setOnClickListener(openCreate);
        binding.btnEmptyCreate.setOnClickListener(openCreate);

        binding.btnEmptySeed.setOnClickListener(v -> {
            binding.btnEmptySeed.setEnabled(false);
            SampleDataSeeder.seedSampleCharacter(requireContext(), id -> {
                if (binding != null) {
                    binding.btnEmptySeed.setEnabled(true);
                    Snackbar.make(binding.getRoot(), "Sample cleric Lyra Dawnbringer added", Snackbar.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void confirmAndDelete(@NonNull CharacterEntity character) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.delete(character);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete " + character.name + "?")
                .setMessage("This also permanently removes their inventory items and spellbook entries.")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    viewModel.delete(character);
                    if (binding != null) {
                        Snackbar.make(binding.getRoot(), character.name + " deleted", Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
