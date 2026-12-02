package com.example.dungeonlog.utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class ValidationUtils {

    private ValidationUtils() {
    }

    public static boolean isNotBlank(@Nullable String text) {
        return text != null && !text.trim().isEmpty();
    }

    @NonNull
    public static String safeTrim(@Nullable String text) {
        return text == null ? "" : text.trim();
    }

    @Nullable
    public static Integer parseIntOrNull(@Nullable String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable
    public static Double parseDoubleOrNull(@Nullable String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            double value = Double.parseDouble(text.trim());
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static int parseIntOrDefault(@Nullable String text, int defaultValue) {
        Integer parsed = parseIntOrNull(text);
        return parsed != null ? parsed : defaultValue;
    }

    public static double parseDoubleOrDefault(@Nullable String text, double defaultValue) {
        Double parsed = parseDoubleOrNull(text);
        return parsed != null ? parsed : defaultValue;
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static boolean isInRange(int value, int min, int max) {
        return value >= min && value <= max;
    }
}
