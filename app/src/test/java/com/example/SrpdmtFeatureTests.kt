package com.example

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GameToolsRepository
import com.example.data.local.LayoutPositionsCodec
import com.example.data.local.PreferencesRepository
import com.example.data.local.SrpdmtDatabase
import com.example.data.media.DevicePerformanceMonitor
import com.example.data.media.MediaStoreRepository
import com.example.data.model.AudioSourceMode
import com.example.data.model.ButtonPosition
import com.example.data.model.FloatingButtonId
import com.example.data.model.ScreenshotFormat
import com.example.data.model.VideoResolution
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SrpdmtFeatureTests {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `video resolutions compute even 16px aligned encoder dimensions`() {
        VideoResolution.entries.forEach { res ->
            val (pw, ph) = res.computeTargetDimensions(1080, 2400)
            assertEquals(0, pw % 16)
            assertEquals(0, ph % 16)
            assertTrue(ph > pw)

            val (lw, lh) = res.computeTargetDimensions(2400, 1080)
            assertEquals(0, lw % 16)
            assertEquals(0, lh % 16)
            assertTrue(lw > lh)
        }
    }

    @Test
    fun `internal audio resolves safely for android 8 and android 10 plus`() {
        assertEquals(AudioSourceMode.MUTE, AudioSourceMode.INTERNAL.resolveForApi(Build.VERSION_CODES.O))
        assertEquals(AudioSourceMode.MICROPHONE, AudioSourceMode.INTERNAL_AND_MIC.resolveForApi(Build.VERSION_CODES.P))
        assertEquals(AudioSourceMode.INTERNAL, AudioSourceMode.INTERNAL.resolveForApi(Build.VERSION_CODES.Q))
        assertEquals(AudioSourceMode.INTERNAL_AND_MIC, AudioSourceMode.INTERNAL_AND_MIC.resolveForApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
    }

    @Test
    fun `floating button layout codec and datastore save positions`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesRepository(context)
        prefs.saveButtonPosition(FloatingButtonId.RECORD, 0.77f, 0.42f)
        prefs.setButtonVisibility(FloatingButtonId.FACECAM, false)

        val cfg = prefs.floatingControlsConfig.first()
        val recPos = cfg.positions[FloatingButtonId.RECORD]
        val camPos = cfg.positions[FloatingButtonId.FACECAM]
        assertNotNull(recPos)
        assertEquals(0.77f, recPos!!.xFraction, 0.001f)
        assertEquals(0.42f, recPos.yFraction, 0.001f)
        assertEquals(false, camPos?.visible)

        val encoded = LayoutPositionsCodec.encode(
            mapOf(FloatingButtonId.SCREENSHOT to ButtonPosition(0.55f, 0.66f, true))
        )
        val decoded = LayoutPositionsCodec.decode(encoded)
        assertEquals(0.55f, decoded[FloatingButtonId.SCREENSHOT]!!.xFraction, 0.001f)
    }

    @Test
    fun `room database seeds esports profiles and custom hud layouts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SrpdmtDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = GameToolsRepository(context, db.gameProfileDao(), db.controlLayoutDao())
        repo.ensureSeeded()

        val profiles = repo.gameProfiles.first()
        val layouts = repo.controlLayouts.first()
        assertTrue(profiles.any { it.name == "Free Fire" })
        assertTrue(profiles.any { it.name == "BGMI" })
        assertTrue(layouts.size >= 3)
        db.close()
    }

    @Test
    fun `mediastore repository saves screenshots and videos and clears cache`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mediaRepo = MediaStoreRepository(context)

        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val shotUri = mediaRepo.saveScreenshotToMediaStore(
            bitmap = bmp,
            displayName = "test_shot_01",
            format = ScreenshotFormat.PNG,
            jpegQuality = 95
        )
        assertNotNull(shotUri)

        val tempVideo = File(context.cacheDir, "srpdmt_test_rec.mp4").apply {
            writeBytes(ByteArray(1024) { 1 })
        }
        val videoUri = mediaRepo.saveVideoToMediaStore(
            sourceFile = tempVideo,
            displayName = "test_match_01",
            durationMs = 5000L,
            width = 1280,
            height = 720
        )
        assertNotNull(videoUri)

        val tempLeak = File(context.cacheDir, "srpdmt_stale.tmp").apply { writeBytes(ByteArray(256)) }
        assertTrue(tempLeak.exists())
        val cleared = mediaRepo.clearTempCache()
        assertTrue(cleared >= 256L)
    }

    @Test
    fun `device performance monitor returns valid hardware telemetry`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = DevicePerformanceMonitor(context)
        val telemetry = monitor.collectTelemetry()
        assertTrue(telemetry.cpuCores >= 1)
        assertTrue(telemetry.recommendedPresetLabel.isNotBlank())
    }

    @Test
    fun `navigation cuj reaches all major feature pages`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_recorder").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recorder_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_gallery").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_tab_photos").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gaming_tools_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("tools_tab_telemetry").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shortcut_floating").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_controls_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shortcut_screenshot").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screenshot_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shortcut_facecam").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("facecam_screen").assertIsDisplayed()
    }
}
