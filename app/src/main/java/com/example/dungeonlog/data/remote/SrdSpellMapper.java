package com.example.dungeonlog.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.entity.SpellEntity;

import java.util.List;
import java.util.Locale;

public final class SrdSpellMapper {
    private SrdSpellMapper() {}

    @NonNull
    public static SpellEntity toEntity(@Nullable SrdSpellDto dto, int characterId) {
        if (dto == null) {
            dto = new SrdSpellDto();
        }
        int level = dto.levelInt == null ? 0 : Math.max(0, Math.min(9, dto.levelInt));
        String description = joinText(dto.desc);
        String higher = joinText(dto.higherLevel);
        if (higher.isEmpty()) {
            higher = joinText(dto.higher_level);
        }
        if (!higher.isEmpty()) {
            if (!description.isEmpty()) description += "\n\n";
            description += "At Higher Levels:\n" + higher;
        }

        String duration = clean(dto.duration);
        if ("yes".equalsIgnoreCase(clean(dto.concentration))) {
            if (!duration.isEmpty() && !duration.toLowerCase(Locale.US).contains("concentration")) {
                duration += " (Concentration)";
            } else if (duration.isEmpty()) {
                duration = "Concentration";
            }
        }

        String components = formatComponents(dto.components, dto.material);
        if (isYes(dto.ritual) && !components.isEmpty()
                && !components.toLowerCase(Locale.US).contains("ritual")) {
            components += " · Ritual";
        }

        return new SpellEntity(
                characterId,
                clean(dto.name),
                level,
                clean(dto.school),
                clean(dto.castingTime),
                clean(dto.range),
                duration,
                components,
                description,
                false
        );
    }

    @NonNull
    public static SpellEntity map(@Nullable SrdSpellDto dto, int characterId) {
        return toEntity(dto, characterId);
    }

    @NonNull
    private static String formatComponents(@Nullable String components, @Nullable String material) {
        String normalized = clean(components);
        if (normalized.isEmpty()) {
            normalized = "";
        } else {
            normalized = normalized.replaceAll("\\s*,\\s*", ", ");
        }
        String materialText = clean(material);
        if (!materialText.isEmpty() && !normalized.isEmpty()) {
            if (materialText.length() <= 80) {
                normalized += " (M: " + materialText + ")";
            } else {
                normalized += " (M: " + materialText.substring(0, 77).trim() + "...)";
            }
        } else if (!materialText.isEmpty()) {
            normalized = "M (" + (materialText.length() <= 80
                    ? materialText
                    : materialText.substring(0, 77).trim() + "...") + ")";
        }
        return normalized;
    }

    @NonNull
    private static String joinText(@Nullable List<String> values) {
        if (values == null || values.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String value : values) {
            String text = clean(value);
            if (!text.isEmpty()) {
                if (sb.length() > 0) sb.append("\n\n");
                sb.append(text);
            }
        }
        return sb.toString();
    }

    @NonNull
    private static String clean(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isYes(@Nullable String value) {
        String normalized = clean(value).toLowerCase(Locale.US);
        return "yes".equals(normalized) || "true".equals(normalized) || "1".equals(normalized);
    }
}
