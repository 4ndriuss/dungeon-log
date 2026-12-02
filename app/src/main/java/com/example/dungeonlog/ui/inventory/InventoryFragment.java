package com.example.dungeonlog.ui.inventory;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;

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
import com.google.android.material.textfield.TextInputLayout;

public class InventoryFragment extends Fragment {

    private static final int MAX_ITEM_QUANTITY = ItemAdapter.MAX_QUANTITY;
    private static final double MAX_ITEM_WEIGHT = 99999.0;
    private static final int MAX_COIN_AMOUNT = 9999999;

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
                viewModel.setQuantity(item.id, ValidationUtils.clamp(newQuantity, 0, MAX_ITEM_QUANTITY));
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
            binding.tvInventoryItemCount.setText(
                    getResources().getQuantityString(R.plurals.inventory_item_count, count, count)
            );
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
                        getString(
                                R.string.format_currency_summary,
                                character.pp,
                                character.gp,
                                character.ep,
                                character.sp,
                                character.cp
                        )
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
                    dialogBinding.etItemName.requestFocus();
                    return;
                }

                Integer qty = validateBoundedInt(dialogBinding.tilItemQty, dialogBinding.etItemQty, MAX_ITEM_QUANTITY);
                if (qty == null) {
                    dialogBinding.etItemQty.requestFocus();
                    return;
                }

                String rawWeight = ValidationUtils.safeTrim(getText(dialogBinding.etItemWeight));
                if (rawWeight.isEmpty()) {
                    dialogBinding.tilItemWeight.setError(getString(R.string.error_required));
                    dialogBinding.etItemWeight.requestFocus();
                    return;
                }
                Double weight = ValidationUtils.parseDoubleOrNull(rawWeight);
                if (weight == null) {
                    dialogBinding.tilItemWeight.setError(getString(R.string.error_invalid_number));
                    dialogBinding.etItemWeight.requestFocus();
                    return;
                }
                if (weight < 0.0 || weight > MAX_ITEM_WEIGHT) {
                    dialogBinding.tilItemWeight.setError(getString(R.string.inventory_error_weight_range));
                    dialogBinding.etItemWeight.requestFocus();
                    return;
                }

                String description = ValidationUtils.safeTrim(getText(dialogBinding.etItemDescription));
                boolean equipped = dialogBinding.cbItemEquipped.isChecked();

                ItemEntity item = new ItemEntity();
                if (existing != null) {
                    item.id = existing.id;
                }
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
                dialogBinding.tilPp.setError(null);
                dialogBinding.tilGp.setError(null);
                dialogBinding.tilEp.setError(null);
                dialogBinding.tilSp.setError(null);
                dialogBinding.tilCp.setError(null);

                Integer pp = validateBoundedInt(dialogBinding.tilPp, dialogBinding.etPp, MAX_COIN_AMOUNT);
                Integer gp = validateBoundedInt(dialogBinding.tilGp, dialogBinding.etGp, MAX_COIN_AMOUNT);
                Integer ep = validateBoundedInt(dialogBinding.tilEp, dialogBinding.etEp, MAX_COIN_AMOUNT);
                Integer sp = validateBoundedInt(dialogBinding.tilSp, dialogBinding.etSp, MAX_COIN_AMOUNT);
                Integer cp = validateBoundedInt(dialogBinding.tilCp, dialogBinding.etCp, MAX_COIN_AMOUNT);

                if (pp == null || gp == null || ep == null || sp == null || cp == null) {
                    return;
                }
                viewModel.updateCurrency(cp, sp, ep, gp, pp);
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    @Nullable
    private Integer validateBoundedInt(@NonNull TextInputLayout til, @NonNull EditText editText, int max) {
        String raw = ValidationUtils.safeTrim(getText(editText));
        if (raw.isEmpty()) {
            til.setError(getString(R.string.error_required));
            return null;
        }
        Integer value = ValidationUtils.parseIntOrNull(raw);
        if (value == null) {
            til.setError(raw.matches("-?\\d+")
                    ? getString(R.string.error_range_int, 0, max)
                    : getString(R.string.error_invalid_number));
            return null;
        }
        if (!ValidationUtils.isInRange(value, 0, max)) {
            til.setError(getString(R.string.error_range_int, 0, max));
            return null;
        }
        return value;
    }

    private void confirmDelete(@NonNull ItemEntity item) {
        if (!preferencesManager.isConfirmDeleteEnabled()) {
            viewModel.deleteItem(item);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.inventory_delete_title)
                .setMessage(getString(R.string.inventory_delete_message, item.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.deleteItem(item))
                .show();
    }

    @NonNull
    private String getText(@NonNull EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
