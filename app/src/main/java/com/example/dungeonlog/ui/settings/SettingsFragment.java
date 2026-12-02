package com.example.dungeonlog.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.dungeonlog.R;
import com.example.dungeonlog.databinding.FragmentSettingsBinding;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.SampleDataSeeder;
import com.google.android.material.snackbar.Snackbar;

public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private PreferencesManager preferencesManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        preferencesManager = new PreferencesManager(requireContext());

        int currentTheme = preferencesManager.getThemeMode();
        if (currentTheme == PreferencesManager.THEME_LIGHT) {
            binding.radioThemeLight.setChecked(true);
        } else if (currentTheme == PreferencesManager.THEME_SYSTEM) {
            binding.radioThemeSystem.setChecked(true);
        } else {
            binding.radioThemeDark.setChecked(true);
        }

        binding.radioGroupTheme.setOnCheckedChangeListener((group, checkedId) -> {
            int newMode = PreferencesManager.THEME_DARK;
            if (checkedId == R.id.radio_theme_light) {
                newMode = PreferencesManager.THEME_LIGHT;
            } else if (checkedId == R.id.radio_theme_system) {
                newMode = PreferencesManager.THEME_SYSTEM;
            }
            if (newMode != preferencesManager.getThemeMode()) {
                preferencesManager.setThemeMode(newMode);
            }
        });

        binding.switchConfirmDelete.setChecked(preferencesManager.isConfirmDeleteEnabled());
        binding.switchConfirmDelete.setOnCheckedChangeListener((buttonView, isChecked) ->
                preferencesManager.setConfirmDeleteEnabled(isChecked)
        );

        binding.btnSeedSample.setOnClickListener(v -> {
            binding.btnSeedSample.setEnabled(false);
            SampleDataSeeder.seedSampleCharacter(requireContext(), characterId -> {
                if (binding != null) {
                    binding.btnSeedSample.setEnabled(true);
                    Snackbar.make(binding.getRoot(), "Added Lyra Dawnbringer with gear, spells, and notes", Snackbar.LENGTH_SHORT).show();
                }
            });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
