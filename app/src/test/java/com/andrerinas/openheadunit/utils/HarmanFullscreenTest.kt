package com.andrerinas.openheadunit.utils

import android.app.Activity
import android.app.Application
import android.content.Context
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.Config

/** The Harman gwmv2 full-screen bit reaches the window only when opted in, and only in immersive mode. */
@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [27], manifest = Config.NONE)
class HarmanFullscreenTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun freshSettings() {
        context.getSharedPreferences(Settings.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Suppress("DEPRECATION")
    private fun bitIn(mode: Settings.FullscreenMode, activity: Activity): Boolean {
        SystemUI.apply(activity.window, View(activity), mode)
        return activity.window.decorView.systemUiVisibility and SystemUI.OEM_FULLSCREEN_BIT != 0
    }

    @Test fun offByDefaultInEveryMode() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        assertFalse(Settings(context).harmanFullscreen)
        for (mode in Settings.FullscreenMode.values()) assertFalse("$mode", bitIn(mode, activity))
    }

    @Test fun whenOnItFollowsTheScreenMode() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        Settings(context).harmanFullscreen = true

        // Immersive first each time, so leaving it also has to clear the bit.
        for (mode in Settings.FullscreenMode.values()) {
            bitIn(Settings.FullscreenMode.IMMERSIVE, activity)
            val immersive = mode == Settings.FullscreenMode.IMMERSIVE || mode == Settings.FullscreenMode.IMMERSIVE_WITH_NOTCH
            assertEquals("$mode", immersive, bitIn(mode, activity))
        }
    }

    @Test fun turningItOffClearsTheBit() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val settings = Settings(context)
        settings.harmanFullscreen = true
        bitIn(Settings.FullscreenMode.IMMERSIVE, activity)

        settings.harmanFullscreen = false

        assertFalse(bitIn(Settings.FullscreenMode.IMMERSIVE, activity))
    }
}
