package com.andrerinas.openheadunit.utils

import android.app.Application
import android.content.Context
import com.andrerinas.openheadunit.utils.HeadUnitScreenConfig.Margins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.Config

/**
 * The phone ends up with the margins of the surface it is drawn on. The panel is the Harman gwmv2
 * one (Haval Jolion): 1920x720, of which the OEM side card leaves 1438x720 until it hides.
 */
@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [27], manifest = Config.NONE, qualifiers = "w1920dp-h720dp-land-mdpi")
class HeadUnitScreenConfigMarginsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val full = Margins(0, 180, 0, 180)
    private val besideCard = Margins(241, 180, 241, 180)

    /** What the phone was told last, and how many updates that took. */
    private var phone: Margins? = null
    private var sent = 0

    private lateinit var settings: Settings

    @Before fun newlyStartedApp() {
        context.getSharedPreferences(Settings.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        HeadUnitScreenConfig.resetForTest()
        settings = Settings(context).apply {
            resolutionId = Settings.Resolution._1920x1080.id
            fullscreenMode = Settings.FullscreenMode.IMMERSIVE
        }
    }

    private fun init() = HeadUnitScreenConfig.init(context, context.resources.displayMetrics, settings)

    /** A session announced while the surface is [width] wide. */
    private fun announceAt(width: Int) {
        init()
        HeadUnitScreenConfig.updateSurfaceDimensions(width, 720)
        HeadUnitScreenConfig.beginSession()
        phone = with(HeadUnitScreenConfig) { Margins(getLeftMargin(), getTopMargin(), getRightMargin(), getBottomMargin()) }
        sent = 0
    }

    /** What AapProjectionActivity.onSurfaceChanged() does while the transport runs. */
    private fun surface(width: Int, height: Int = 720) {
        val changed = HeadUnitScreenConfig.updateSurfaceDimensions(width, height)
        HeadUnitScreenConfig.marginsToSend(changed)?.let { phone = it; sent++ }
    }

    @Test fun thePhoneGetsTheFullWidthOnceTheSideCardHides() {
        for (start in listOf(1438, 1920)) for (scaleUpdates in listOf(false, true)) {
            newlyStartedApp()
            announceAt(start)
            assertEquals(if (start == 1438) besideCard else full, phone)

            for (width in listOf(1438, 1920, 1438, 1920)) {
                surface(width)
                assertEquals("start=$start width=$width", if (width == 1438) besideCard else full, phone)
                // Every scale update runs init(), which puts the anchor back to the full panel.
                if (scaleUpdates) init()
            }
        }
    }

    // A projection screen that is reopened gets a new surface of the same size.
    @Test fun theSameSurfaceAgainSendsNothing() {
        announceAt(1920)

        repeat(3) { surface(1920) }

        assertEquals(0, sent)
        assertEquals(full, phone)
    }

    @Test fun marginsAlreadySentAreNotSentAgain() {
        announceAt(1920)
        surface(1438)
        assertEquals(1, sent)

        surface(1438)

        assertEquals(1, sent)
    }

    // The next session is told its margins by service discovery, not compared with the last one's.
    @Test fun aNewSessionStartsFromWhatItAnnounced() {
        announceAt(1920)
        surface(1438)
        HeadUnitScreenConfig.unlockResolution()
        assertNull(HeadUnitScreenConfig.marginsToSend(surfaceChanged = false))

        announceAt(1920)
        surface(1920)

        assertEquals(0, sent)
        assertEquals(full, phone)
    }

    // The exception updateSurfaceDimensions() keeps: a surface sized to the video itself.
    @Test fun aSurfaceSizedToTheVideoIsStillIgnored() {
        announceAt(1920)

        surface(1920, 1080)

        assertEquals(0, sent)
        assertEquals(720, HeadUnitScreenConfig.getUsableHeight())
    }
}
