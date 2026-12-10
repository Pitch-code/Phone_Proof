package com.phoneproof.feature.cameratest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.phoneproof.checks.media.HeardTone
import com.phoneproof.checks.media.TorchCheck
import com.phoneproof.core.designsystem.component.ScreenTitle
import com.phoneproof.core.designsystem.theme.PhoneProofTheme
import com.phoneproof.core.designsystem.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The flashlight screen, in states Robolectric cannot reach on its own.
 *
 * There is no flash here, so every verdict is constructed from [TorchCheck] — the same split that lets the
 * camera's dead-sensor case be reviewed without finding a broken phone. The container is copied from
 * `FlashTestRoute` down to the padding and the heading, so what is reviewed is what ships.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class FlashTestScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outputDir: String =
        System.getProperty("phoneproof.screenshotDir") ?: "build/screenshots"

    private fun render(name: String, state: FlashTestUiState, themeMode: ThemeMode = ThemeMode.LIGHT) {
        composeRule.setContent {
            PhoneProofTheme(themeMode = themeMode) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PhoneProofTheme.colors.background)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(Modifier.height(6.dp))
                    ScreenTitle("Flashlight")
                    FlashTestScreen(
                        state = state,
                        onLightTorch = {},
                        onAnswerLit = {},
                        onRestart = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("$outputDir/flashlight-$name.png")
    }

    @Test
    fun ready_with_a_flash() {
        // The button pulses on a real device; a still frame catches it at rest, so this is the plain state.
        render("1-ready", FlashTestUiState(stage = FlashStage.READY, hasFlash = true))
    }

    @Test
    fun the_torch_is_lit_and_the_buyer_is_asked() {
        // Measure-then-ask. Both answers weighted identically — the app has no stake in which is true, and
        // "Yes" as a primary action would nudge toward the reassuring one.
        render(
            "2-asking",
            FlashTestUiState(
                stage = FlashStage.LIT,
                hasFlash = true,
                result = TorchCheck.evaluate(flashAvailable = true, accepted = true),
            ),
        )
    }

    @Test
    fun the_buyer_saw_it_light_up() {
        render(
            "3-pass",
            FlashTestUiState(
                stage = FlashStage.FINISHED,
                hasFlash = true,
                result = TorchCheck.evaluate(flashAvailable = true, accepted = true, lit = HeardTone.YES),
            ),
        )
    }

    @Test
    fun nothing_lit_up_in_dark_mode() {
        // The FAIL card. Its border breathes on a real device; a still frame catches it at rest.
        render(
            "4-fail-dark",
            FlashTestUiState(
                stage = FlashStage.FINISHED,
                hasFlash = true,
                result = TorchCheck.evaluate(flashAvailable = true, accepted = true, lit = HeardTone.NO),
            ),
            themeMode = ThemeMode.DARK,
        )
    }

    @Test
    fun a_phone_that_reports_no_flash() {
        render(
            "5-no-flash",
            FlashTestUiState(
                stage = FlashStage.FINISHED,
                hasFlash = false,
                result = TorchCheck.evaluate(flashAvailable = false, accepted = false),
            ),
        )
    }
}
