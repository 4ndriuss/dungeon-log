package com.example.dungeonlog;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

/**
 * Sanity check verifying the instrumented app context and package configuration.
 */
@RunWith(AndroidJUnit4.class)
public class DungeonLogAppContextTest {

    @Test
    public void targetContext_matchesExpectedApplicationPackage() {
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertNotNull(appContext);
        assertEquals("com.example.dungeonlog", appContext.getPackageName());
        assertFalse(appContext.getString(R.string.app_name).trim().isEmpty());
    }
}
