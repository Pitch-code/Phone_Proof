package com.phoneproof.feature.gpstest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.phoneproof.checks.device.GpsCheck
import com.phoneproof.core.designsystem.theme.PhoneProofTheme
import com.phoneproof.core.designsystem.theme.ThemeMode
import androidx.compose.foundation.layout.Column
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every state of the GPS test.
 *
 * The verdict never rises above CAUTION on purpose — a roof blocks GPS as completely as a dead antenna —
 * so the copy has to keep sending the buyer outdoors rather than condemning the phone. These renders exist
 * so that balance can be read, and the results are built from the real [GpsCheck].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class GpsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outputDir: String =
        System.getProperty("phoneproof.screenshotDir") ?: "build/screenshots"

    private fun render(name: String, state: GpsUiState, themeMode: ThemeMode = ThemeMode.DARK) {
        composeRule.setContent {
            PhoneProofTheme(themeMode = themeMode) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PhoneProofTheme.colors.background)
                        .padding(20.dp),
                ) {
                    GpsScreen(
                        state = state,
                        onStart = {},
                        onStop = {},
                        onRestart = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("$outputDir/$name.png")
    }

    private fun done(fix: GpsCheck.GpsFix) =
        GpsUiState(stage = GpsStage.DONE, result = GpsCheck.evaluate(fix))

    @Test
    fun before_it_starts() {
        render("gps-1-ready", GpsUiState())
    }

    @Test
    fun searching_with_satellites_coming_in() {
        render(
            "gps-2-searching",
            GpsUiState(stage = GpsStage.SEARCHING, elapsedMillis = 20_000, satellitesSeen = 5),
        )
    }

    @Test
    fun locked_on() {
        render(
            "gps-3-pass",
            done(
                GpsCheck.GpsFix(
                    hasGps = true, locationEnabled = true, watchedMillis = 8_000,
                    satellitesSeen = 11, satellitesUsed = 8, gotFix = true, timeToFixMillis = 8_000,
                ),
            ),
        )
    }

    @Test
    fun satellites_but_no_lock_points_outdoors() {
        render(
            "gps-4-caution-indoors",
            done(
                GpsCheck.GpsFix(
                    hasGps = true, locationEnabled = true, watchedMillis = GpsCheck.FULL_WATCH_MILLIS,
                    satellitesSeen = 6, satellitesUsed = 0, gotFix = false, timeToFixMillis = null,
                ),
            ),
        )
    }

    @Test
    fun no_satellites_at_all() {
        render(
            "gps-5-no-satellites",
            done(
                GpsCheck.GpsFix(
                    hasGps = true, locationEnabled = true, watchedMillis = GpsCheck.FULL_WATCH_MILLIS,
                    satellitesSeen = 0, satellitesUsed = 0, gotFix = false, timeToFixMillis = null,
                ),
            ),
        )
    }

    @Test
    fun location_switched_off() {
        render(
            "gps-6-location-off",
            done(
                GpsCheck.GpsFix(
                    hasGps = true, locationEnabled = false, watchedMillis = 0,
                    satellitesSeen = 0, satellitesUsed = 0, gotFix = false, timeToFixMillis = null,
                ),
            ),
        )
    }

    @Test
    fun before_it_starts_in_light() {
        render("gps-7-ready-light", GpsUiState(), ThemeMode.LIGHT)
    }
}
