package com.example.dungeonlog.ui.dashboard;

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

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.databinding.FragmentDashboardBinding;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PortraitManager;
import com.example.dungeonlog.utils.SampleDataSeeder;
import com.example.dungeonlog.viewmodel.DashboardViewModel;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;

public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;
    private CharacterEntity currentHero;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);

        NavController navController = Navigation.findNavController(view);

        viewModel.getActiveCharacter().observe(getViewLifecycleOwner(), this::bindHero);
        viewModel.getCharacterCount().observe(getViewLifecycleOwner(), count ->
                binding.tvCharacterCount.setText(String.valueOf(count == null ? 0 : count))
        );
        viewModel.getJournalCount().observe(getViewLifecycleOwner(), count ->
                binding.tvJournalCount.setText(String.valueOf(count == null ? 0 : count))
        );
        viewModel.getRecentRolls().observe(getViewLifecycleOwner(), rolls -> {
            if (rolls == null || rolls.isEmpty()) {
                binding.cardRecentRoll.setVisibility(View.GONE);
            } else {
                DiceRollEntity latest = rolls.get(0);
                binding.cardRecentRoll.setVisibility(View.VISIBLE);
                binding.tvLastRollExpression.setText(latest.expression);
                binding.tvLastRollBreakdown.setText(latest.breakdown);
                binding.tvLastRollTotal.setText(String.valueOf(latest.total));
            }
        });

        binding.btnOpenCombat.setOnClickListener(v -> {
            if (currentHero != null) {
                Bundle args = new Bundle();
                args.putInt(NavArgs.ARG_CHARACTER_ID, currentHero.id);
                navController.navigate(R.id.action_dashboard_to_combatTracker, args);
            }
        });

        binding.btnOpenSheet.setOnClickListener(v -> {
            if (currentHero != null) {
                Bundle args = new Bundle();
                args.putInt(NavArgs.ARG_CHARACTER_ID, currentHero.id);
                navController.navigate(R.id.action_dashboard_to_characterSheet, args);
            }
        });

        View.OnClickListener openNewCharacter = v ->
                navController.navigate(R.id.action_dashboard_to_characterForm);
        binding.btnEmptyCreateCharacter.setOnClickListener(openNewCharacter);
        binding.btnQuickNewCharacter.setOnClickListener(openNewCharacter);

        binding.btnEmptyLoadSample.setOnClickListener(v -> {
            binding.btnEmptyLoadSample.setEnabled(false);
            SampleDataSeeder.seedSampleCharacter(requireContext(), id -> {
                if (isAdded() && binding != null) {
                    binding.btnEmptyLoadSample.setEnabled(true);
                    viewModel.refreshActiveCharacterSelection();
                    Snackbar.make(binding.getRoot(), R.string.sample_cleric_added, Snackbar.LENGTH_SHORT).show();
                }
            });
        });

        binding.btnQuickNewNote.setOnClickListener(v ->
                navController.navigate(R.id.action_dashboard_to_journalEditor)
        );

        binding.btnQuickDice.setOnClickListener(v -> switchBottomTab(R.id.diceRollerFragment));
        binding.cardStatCharacters.setOnClickListener(v -> switchBottomTab(R.id.characterListFragment));
        binding.cardStatJournal.setOnClickListener(v -> switchBottomTab(R.id.journalFragment));
        binding.cardRecentRoll.setOnClickListener(v -> switchBottomTab(R.id.diceRollerFragment));
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshActiveCharacterSelection();
        }
        if (currentHero != null && binding != null) {
            PortraitManager.bindPortrait(
                    requireContext(),
                    currentHero.id,
                    currentHero.name,
                    binding.ivHeroPortrait,
                    binding.tvHeroPortraitInitials
            );
        }
    }

    private void bindHero(@Nullable CharacterEntity hero) {
        currentHero = hero;
        if (hero == null) {
            binding.cardActiveHero.setVisibility(View.GONE);
            binding.cardEmptyHero.setVisibility(View.VISIBLE);
            return;
        }
        binding.cardEmptyHero.setVisibility(View.GONE);
        binding.cardActiveHero.setVisibility(View.VISIBLE);

        PortraitManager.bindPortrait(
                requireContext(),
                hero.id,
                hero.name,
                binding.ivHeroPortrait,
                binding.tvHeroPortraitInitials
        );
        binding.tvHeroName.setText(hero.name);
        binding.tvHeroSubtitle.setText(buildSubtitle(hero));
        binding.tvHeroAc.setText(String.valueOf(hero.armorClass));

        int maxHp = Math.max(1, hero.maxHp);
        int currentHp = Math.max(0, hero.currentHp);
        binding.tvHeroHp.setText(getString(R.string.format_fraction_spaced, currentHp, maxHp));
        binding.progressHeroHp.setMax(maxHp);
        binding.progressHeroHp.setProgress(Math.min(currentHp, maxHp));

        if (hero.tempHp > 0) {
            binding.tvHeroTempHp.setVisibility(View.VISIBLE);
            binding.tvHeroTempHp.setText(getString(R.string.dashboard_temp_hp, hero.tempHp));
        } else {
            binding.tvHeroTempHp.setVisibility(View.GONE);
        }
    }

    @NonNull
    private String buildSubtitle(@NonNull CharacterEntity hero) {
        StringBuilder sb = new StringBuilder(getString(R.string.format_level_short, hero.level));
        if (!hero.species.isEmpty()) {
            sb.append(" · ").append(hero.species);
        }
        if (!hero.characterClass.isEmpty()) {
            sb.append(" ").append(hero.characterClass);
        }
        return sb.toString();
    }

    private void switchBottomTab(int destinationId) {
        if (getActivity() == null) {
            return;
        }
        BottomNavigationView bottomNav = getActivity().findViewById(R.id.bottom_navigation);
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(destinationId);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
