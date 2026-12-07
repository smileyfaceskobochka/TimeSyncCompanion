package com.smileyfaceskobochka.timesynccompanion

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Minimal instrumentation smoke test: proves the androidTest source set is wired
 * and the runner can start an app process on the emulator.
 */
@RunWith(AndroidJUnit4::class)
class ActivitySmokeTest {

    @Test
    fun applicationContextIsAvailable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
