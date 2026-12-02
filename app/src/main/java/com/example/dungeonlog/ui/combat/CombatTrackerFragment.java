package com.example.dungeonlog.ui.combat;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.dungeonlog.R;
import com.example.dungeonlog.databinding.FragmentStubBinding;

public class CombatTrackerFragment extends Fragment {

    private FragmentStubBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStubBinding.inflate(inflater, container, false);
        binding.tvStubTitle.setText(R.string.title_combat_tracker);
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
