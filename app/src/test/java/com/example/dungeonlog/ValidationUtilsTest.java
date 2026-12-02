package com.example.dungeonlog;

import com.example.dungeonlog.utils.ValidationUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ValidationUtilsTest {

    @Test
    public void isNotBlank_checksNullEmptyAndWhitespace() {
        assertFalse(ValidationUtils.isNotBlank(null));
        assertFalse(ValidationUtils.isNotBlank(""));
        assertFalse(ValidationUtils.isNotBlank("   \t\n "));
        assertTrue(ValidationUtils.isNotBlank("Aria"));
    }

    @Test
    public void parseNumbers_handlesValidAndInvalidInput() {
        assertEquals(Integer.valueOf(18), ValidationUtils.parseIntOrNull(" 18 "));
        assertNull(ValidationUtils.parseIntOrNull("abc"));
        assertEquals(10, ValidationUtils.parseIntOrDefault("bad", 10));

        assertEquals(Double.valueOf(2.5), ValidationUtils.parseDoubleOrNull("2.5"));
        assertNull(ValidationUtils.parseDoubleOrNull("NaN"));
        assertEquals(0.0, ValidationUtils.parseDoubleOrDefault("", 0.0), 0.001);
    }

    @Test
    public void clampAndRange_enforceBounds() {
        assertEquals(1, ValidationUtils.clamp(-5, 1, 20));
        assertEquals(20, ValidationUtils.clamp(99, 1, 20));
        assertEquals(12, ValidationUtils.clamp(12, 1, 20));
        assertTrue(ValidationUtils.isInRange(1, 1, 20));
        assertFalse(ValidationUtils.isInRange(0, 1, 20));
    }
}
