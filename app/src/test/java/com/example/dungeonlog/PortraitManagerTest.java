package com.example.dungeonlog;

import com.example.dungeonlog.utils.PortraitManager;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class PortraitManagerTest {

    @Test
    public void getInitials_handlesMultiWordAndSingleWordNames() {
        assertEquals("LD", PortraitManager.getInitials("Lyra Dawnbringer"));
        assertEquals("SV", PortraitManager.getInitials("Sir Reginald Vance"));
        assertEquals("TH", PortraitManager.getInitials("Thorin"));
        assertEquals("X", PortraitManager.getInitials("x"));
    }

    @Test
    public void getInitials_handlesWhitespacePunctuationAndBlankInputs() {
        assertEquals("LD", PortraitManager.getInitials("  lyra   dawnbringer  "));
        assertEquals("TO", PortraitManager.getInitials("Thorin - Oakenshield"));
        assertEquals("DA", PortraitManager.getInitials("D'Artagnan"));
        assertEquals("?", PortraitManager.getInitials(null));
        assertEquals("?", PortraitManager.getInitials(""));
        assertEquals("?", PortraitManager.getInitials("   \t\n "));
        assertEquals("?", PortraitManager.getInitials("--- !!!"));
    }

    @Test
    public void computeSampleSize_handlesSmallExactGiantAndInvalidDimensions() {
        // Small images and exact target size need no downsampling
        assertEquals(1, PortraitManager.computeSampleSize(256, 256, 512));
        assertEquals(1, PortraitManager.computeSampleSize(512, 512, 512));

        // Exact power-of-two downsampling
        assertEquals(2, PortraitManager.computeSampleSize(1024, 1024, 512));
        assertEquals(4, PortraitManager.computeSampleSize(2048, 2048, 512));
        assertEquals(8, PortraitManager.computeSampleSize(4096, 4096, 512));

        // Giant camera photo (4000x3000 -> half is 2000x1500 -> sampleSize 4 keeps min side >= 512? 3000/4=750 >= 512)
        assertEquals(4, PortraitManager.computeSampleSize(4000, 3000, 512));

        // Invalid dimensions fall back safely to 1
        assertEquals(1, PortraitManager.computeSampleSize(0, 512, 512));
        assertEquals(1, PortraitManager.computeSampleSize(512, -100, 512));
        assertEquals(1, PortraitManager.computeSampleSize(1024, 1024, 0));
        assertEquals(1, PortraitManager.computeSampleSize(-1, -1, -1));
    }

    @Test
    public void getPortraitFileName_formatsDeterministically() {
        assertEquals("character_1.jpg", PortraitManager.getPortraitFileName(1));
        assertEquals("character_42.jpg", PortraitManager.getPortraitFileName(42));
        assertEquals("character_999.jpg", PortraitManager.getPortraitFileName(999));
    }
}
