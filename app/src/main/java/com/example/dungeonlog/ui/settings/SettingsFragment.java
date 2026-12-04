package com.example.dungeonlog.ui.settings;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.dungeonlog.R;
import com.example.dungeonlog.data.backup.BackupRepository;
import com.example.dungeonlog.data.backup.CharacterBackupCodec;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.databinding.FragmentSettingsBinding;
import com.example.dungeonlog.utils.PreferencesManager;
import com.example.dungeonlog.utils.SampleDataSeeder;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class SettingsFragment extends Fragment {

    private static final String STATE_PENDING_EXPORT_ID = "pending_export_character_id";
    private static final String STATE_PENDING_EXPORT_NAME = "pending_export_character_name";
    private static final int MAX_IMPORT_BYTES = 5 * 1024 * 1024;
    private static final int IO_BUFFER_SIZE = 8192;

    private FragmentSettingsBinding binding;
    private PreferencesManager preferencesManager;
    private BackupRepository backupRepository;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private int pendingExportCharacterId = -1;
    @Nullable
    private String pendingExportCharacterName;

    private final ActivityResultLauncher<String> exportDocumentLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("application/json"),
                    this::onExportDocumentSelected
            );

    private final ActivityResultLauncher<String[]> importDocumentLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    this::onImportDocumentSelected
            );

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            pendingExportCharacterId = savedInstanceState.getInt(STATE_PENDING_EXPORT_ID, -1);
            pendingExportCharacterName = savedInstanceState.getString(STATE_PENDING_EXPORT_NAME);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_PENDING_EXPORT_ID, pendingExportCharacterId);
        outState.putString(STATE_PENDING_EXPORT_NAME, pendingExportCharacterName);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Context appContext = requireContext().getApplicationContext();
        preferencesManager = new PreferencesManager(appContext);
        backupRepository = new BackupRepository(appContext);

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
                if (isAdded() && binding != null) {
                    binding.btnSeedSample.setEnabled(true);
                    Snackbar.make(binding.getRoot(), R.string.settings_seed_snackbar, Snackbar.LENGTH_SHORT).show();
                }
            });
        });

        binding.btnExportCharacter.setOnClickListener(v -> startExportFlow());
        binding.btnImportCharacter.setOnClickListener(v ->
                importDocumentLauncher.launch(new String[]{"application/json", "text/plain"})
        );
    }

    private void startExportFlow() {
        if (binding == null) {
            return;
        }
        binding.btnExportCharacter.setEnabled(false);
        backupRepository.getAllCharacters(characters -> {
            if (!isAdded() || binding == null) {
                return;
            }
            binding.btnExportCharacter.setEnabled(true);
            if (characters.isEmpty()) {
                Snackbar.make(binding.getRoot(), R.string.settings_backup_no_characters, Snackbar.LENGTH_SHORT).show();
                return;
            }
            showExportCharacterChooser(characters);
        });
    }

    private void showExportCharacterChooser(@NonNull List<CharacterEntity> characters) {
        CharSequence[] labels = new CharSequence[characters.size()];
        for (int i = 0; i < characters.size(); i++) {
            CharacterEntity character = characters.get(i);
            String cls = character.characterClass.trim();
            if (cls.isEmpty()) {
                labels[i] = getString(
                        R.string.settings_backup_character_label_no_class,
                        character.name,
                        character.level
                );
            } else {
                labels[i] = getString(
                        R.string.settings_backup_character_label,
                        character.name,
                        character.level,
                        cls
                );
            }
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_backup_choose_character_title)
                .setItems(labels, (dialog, which) -> {
                    CharacterEntity selected = characters.get(which);
                    pendingExportCharacterId = selected.id;
                    pendingExportCharacterName = selected.name;
                    String fileName = CharacterBackupCodec.buildExportFileName(selected.name);
                    exportDocumentLauncher.launch(fileName);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void onExportDocumentSelected(@Nullable Uri uri) {
        int characterId = pendingExportCharacterId;
        String characterName = pendingExportCharacterName;
        pendingExportCharacterId = -1;
        pendingExportCharacterName = null;

        if (uri == null || characterId <= 0 || !isAdded()) {
            return;
        }

        if (binding != null) {
            binding.btnExportCharacter.setEnabled(false);
        }

        Context appContext = requireContext().getApplicationContext();
        BackupRepository repo = backupRepository != null ? backupRepository : new BackupRepository(appContext);

        DungeonLogDatabase.databaseWriteExecutor.execute(() -> {
            try {
                String json = repo.exportCharacterJsonSync(characterId);
                try (OutputStream outputStream = appContext.getContentResolver().openOutputStream(uri)) {
                    if (outputStream == null) {
                        throw new IOException("Unable to open output stream for backup file");
                    }
                    outputStream.write(json.getBytes(StandardCharsets.UTF_8));
                    outputStream.flush();
                }
                String resolvedName = characterName != null && !characterName.trim().isEmpty()
                        ? characterName
                        : "";
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.btnExportCharacter.setEnabled(true);
                        Snackbar.make(
                                binding.getRoot(),
                                getString(R.string.settings_backup_export_success, resolvedName),
                                Snackbar.LENGTH_LONG
                        ).show();
                    }
                });
            } catch (IOException | RuntimeException e) {
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.btnExportCharacter.setEnabled(true);
                        Snackbar.make(
                                binding.getRoot(),
                                R.string.settings_backup_export_error,
                                Snackbar.LENGTH_LONG
                        ).show();
                    }
                });
            }
        });
    }

    private void onImportDocumentSelected(@Nullable Uri uri) {
        if (uri == null || !isAdded()) {
            return;
        }

        if (binding != null) {
            binding.btnImportCharacter.setEnabled(false);
        }

        Context appContext = requireContext().getApplicationContext();
        BackupRepository repo = backupRepository != null ? backupRepository : new BackupRepository(appContext);
        PreferencesManager prefs = preferencesManager != null ? preferencesManager : new PreferencesManager(appContext);

        DungeonLogDatabase.databaseWriteExecutor.execute(() -> {
            try {
                String json = readUtf8Document(appContext, uri);
                BackupRepository.ImportResult result = repo.importCharacterJsonSync(json);
                prefs.setActiveCharacterId(result.characterId);
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.btnImportCharacter.setEnabled(true);
                        String itemsText = getResources().getQuantityString(
                                R.plurals.settings_backup_item_count,
                                result.itemCount,
                                result.itemCount
                        );
                        String spellsText = getResources().getQuantityString(
                                R.plurals.settings_backup_spell_count,
                                result.spellCount,
                                result.spellCount
                        );
                        String notesText = getResources().getQuantityString(
                                R.plurals.settings_backup_note_count,
                                result.journalEntryCount,
                                result.journalEntryCount
                        );
                        String message = getString(
                                R.string.settings_backup_import_success,
                                result.characterName,
                                itemsText,
                                spellsText,
                                notesText
                        );
                        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                    }
                });
            } catch (BackupTooLargeException e) {
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.btnImportCharacter.setEnabled(true);
                        Snackbar.make(
                                binding.getRoot(),
                                R.string.settings_backup_import_too_large,
                                Snackbar.LENGTH_LONG
                        ).show();
                    }
                });
            } catch (IllegalArgumentException e) {
                String detail = e.getMessage() != null && !e.getMessage().trim().isEmpty()
                        ? e.getMessage().trim()
                        : "";
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.btnImportCharacter.setEnabled(true);
                        Snackbar.make(
                                binding.getRoot(),
                                getString(R.string.settings_backup_import_invalid, detail),
                                Snackbar.LENGTH_LONG
                        ).show();
                    }
                });
            } catch (IOException | RuntimeException e) {
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.btnImportCharacter.setEnabled(true);
                        Snackbar.make(
                                binding.getRoot(),
                                R.string.settings_backup_import_io_error,
                                Snackbar.LENGTH_LONG
                        ).show();
                    }
                });
            }
        });
    }

    @NonNull
    private static String readUtf8Document(@NonNull Context context, @NonNull Uri uri)
            throws IOException, BackupTooLargeException {
        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException("Unable to open input stream for backup file");
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[IO_BUFFER_SIZE];
            int totalRead = 0;
            int read;
            while ((read = inputStream.read(chunk)) != -1) {
                totalRead += read;
                if (totalRead > MAX_IMPORT_BYTES) {
                    throw new BackupTooLargeException();
                }
                buffer.write(chunk, 0, read);
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static final class BackupTooLargeException extends Exception {
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
