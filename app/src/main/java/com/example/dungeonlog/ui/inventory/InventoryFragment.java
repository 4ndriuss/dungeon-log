package com.example.dungeonlog.ui.inventory;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.databinding.DialogCurrencyEditBinding;
import com.example.dungeonlog.databinding.DialogItemFormBinding;
import com.example.dungeonlog.databinding.FragmentInventoryBinding;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.NavArgs;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.InventoryViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class InventoryFragment extends Fragment {

    private FragmentInventoryBinding binding;
    private InventoryViewModel viewModel;
    private PreferencesManager preferencesManager;
    private ItemAdapter adapter;

    private int characterId = -1;
    private CharacterEntity currentCharacter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentInventoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(InventoryViewModel.class);
        preferencesManager = new PreferencesManager(requireContext());

        if (getArguments() != null) {
            characterId = getArguments().getInt(NavArgs.ARG_CHARACTER_ID, -1);
        }
        if (characterId <= 0) {
            characterId = preferencesManager.getActiveCharacterId();
        }
        if (characterId <= 0) {
            Navigation.findNavController(view).popBackStack();
            return;
        }

        viewModel.init(characterId);

        adapter = new ItemAdapter(new ItemAdapter.ItemActionListener() {
            @Override
            public void onToggleEquipped(@NonNull ItemEntity item, boolean equipped) {
                viewModel.setEquipped(item.id, equipped);
            }

            @Override
            public void onChangeQuantity(@NonNull ItemEntity item, int newQuantity) {
                viewModel.setQuantity(item.id, newQuantity);
            }

            @Override
            public void onEditItem(@NonNull ItemEntity item) {
                showItemDialog(item);
            }

            @Override
            public void onDeleteItem(@NonNull ItemEntity item) {
                confirmDelete(item);
            }
        });

        binding.recyclerInventory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerInventory.setAdapter(adapter);

        viewModel.getTotalWeight().observe(getViewLifecycleOwner(), weight ->
                binding.tvInventoryTotalWeight.setText(DndMath.formatWeight(weight == null ? 0.0 : weight))
        );

        viewModel.getAllItems().observe(getViewLifecycleOwner(), items -> {
            int count = items == null ? 0 : items.size();
            binding.tvInventoryItemCount.setText(count == 1 ? "1 item" : count + " items");
        });

        viewModel.getFilteredItems().observe(getViewLifecycleOwner(), items -> {
            boolean empty = items == null || items.isEmpty();
            binding.layoutEmptyInventory.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerInventory.setVisibility(empty ? View.GONE : View.VISIBLE);
            adapter.submitList(items);
        });

        viewModel.getCharacter().observe(getViewLifecycleOwner(), character -> {
            currentCharacter = character;
            if (character != null) {
                binding.tvInventoryCoins.setText(
                        character.pp + " PP · " + character.gp + " GP · " + character.ep
                                + " EP · " + character.sp + " SP · " + character.cp + " CP"
                );
            }
        });

        binding.chipGroupInventoryFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            boolean equippedOnly = !checkedIds.isEmpty() && checkedIds.get(0) == R.id.chip_inv_equipped;
            viewModel.setEquippedOnly(equippedOnly);
        });

        binding.btnEditCoins.setOnClickListener(v -> {
            if (currentCharacter != null) {
                showCurrencyDialog(currentCharacter);
            }
        });

        binding.fabAddItem.setOnClickListener(v -> showItemDialog(null));
    }

    private void showItemDialog(@Nullable ItemEntity existing) {
        DialogItemFormBinding dialogBinding = DialogItemFormBinding.inflate(getLayoutInflater());
        if (existing != null) {
            dialogBinding.etItemName.setText(existing.name);
            dialogBinding.etItemQty.setText(String.valueOf(existing.quantity));
            dialogBinding.etItemWeight.setText(String.valueOf(existing.weight));
            dialogBinding.cbItemEquipped.setChecked(existing.equipped);
            dialogBinding.etItemDescription.setText(existing.description);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.inventory_add_item : R.string.inventory_edit_item)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                dialogBinding.tilItemName.setError(null);
                dialogBinding.tilItemQty.setError(null);
                dialogBinding.tilItemWeight.setError(null);

                String name = ValidationUtils.safeTrim(getText(dialogBinding.etItemName));
                if (name.isEmpty()) {
                    dialogBinding.tilItemName.setError(getString(R.string.error_required));
                    return;
                }

                Integer qty = ValidationUtils.parseIntOrNull(getText(dialogBinding.etItemQty));
                if (qty == null || qty < 0) {
                    dialogBinding.tilItemQty.setError("0 or higher");
                    return;
                }

                Double weight = ValidationUtils.parseDoubleOrNull(getText(dialogBinding.etItemWeight));
                if (weight == null || weight < 0.0) {
                    dialogBinding.tilItemWeight.setError("0.0 or higher");
                    return;
                }

                String description = ValidationUtils.safeTrim(getText(dialogBinding.etItemDescription));
                boolean equipped = dialogBinding.cbItemEquipped.isChecked();

                ItemEntity item = existing != null ? existing : new ItemEntity();
                item.characterId = characterId;
                item.name = name;
                item.quantity = qty;
                item.weight = weight;
                item.equipped = equipped;
                item.description = description;

                if (existing != null) {
                    viewModel.updateItem(item);
                } else {
                    viewModel.insertItem(item);
                }
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void showCurrencyDialog(@NonNull CharacterEntity c) {
        DialogCurrencyEditBinding dialogBinding = DialogCurrencyEditBinding.inflate(getLayoutInflater());
        dialogBinding.etPp.setText(String.valueOf(c.pp));
        dialogBinding.etGp.setText(String.valueOf(c.gp));
        dialogBinding.etEp.setText(String.valueOf(c.ep));
        dialogBinding.etSp.setText(String.valueOf(c.sp));
        dialogBinding.etCp.setText(String.valueOf(c.cp));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.inventory_edit_coins)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                Integer pp = ValidationUtils.parseIntOrNull(getText(dialogBinding.etPp));
                Integer gp = ValidationUtils.parseIntOrNull(getText(dialogBinding.etGp));
                Integer ep = ValidationUtils.parseIntOrNull(getText(dialogBinding.etEp));
                Integer sp = ValidationUtils.parseIntOrNull(getText(dialogBinding.etSp));
                Integer cp = ValidationUtils.parseIntOrNull(getText(dialogBinding.etCp));

                boolean valid = true;
                dialogBinding.tilPp.setError(null);
                dialogBinding.tilGp.setError(null);
                dialogBinding.tilEp.setError(null);
                dialogBinding.tilSp.setError(null);
                dialogBinding.tilCp.setError(null);

                if (pp == null || pp < 0) { dialogBinding.tilPp.setError("0+"); valid = false; }
                if (gp == null || gp < 0) { dialogBinding.tilGp.setError("0+"); valid = false; }
                if (ep == null || ep < 0) { dialogBinding.tilEp.setError("0+"); valid = false; }
                if (sp == null || sp < 0) { dialogBinding.tilSp.setError("0+"); valid = false; }
                if (cp == null || cp < 0) { dialogBinding.tilCp.setError("0+"); valid = false; }

                if (!valid) {
                    return;
                }
                viewModel.updateCurrency(cp, sp, ep, gp, pp);
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void confirmDelete(@NonNull ItemEntity item) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.deleteItem(item);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.inventory_delete_title)
                .setMessage(getString(R.string.inventory_delete_message) + "\n\n" + item.name)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.deleteItem(item))
                .show();
    }

    @NonNull
    private String getText(@NonNull android.widget.EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
