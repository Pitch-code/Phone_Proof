package com.phoneproof.feature.cameratest

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.phoneproof.core.designsystem.component.CheckResultCard
import com.phoneproof.core.designsystem.component.ResultActions
import com.phoneproof.core.designsystem.theme.PhoneProofTheme
import com.phoneproof.core.designsystem.theme.rememberAnimationsEnabled

/**
 * The flashlight test, on its own screen.
 *
 * No viewfinder and no camera: lighting the torch is a single system call that needs no permission, which
 * is the whole reason this is separate from the cameras. The phone cannot see its own flash, so the screen
 * lights it and asks the one question only the person holding it can answer.
 */
@Composable
fun FlashTestScreen(
    state: FlashTestUiState,
    onLightTorch: () -> Unit,
    onAnswerLit: (Boolean) -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "The phone cannot see its own flash, so this lights the torch and asks you to look. " +
                "It needs no permission at all — nothing is opened and nothing is recorded.",
            style = MaterialTheme.typography.bodyMedium,
            color = PhoneProofTheme.colors.textSecondary,
        )

        if (!state.hasFlash && state.stage == FlashStage.READY) {
            Text(
                text = "This phone reports no flash to test. If you can see one beside the rear lens, " +
                    "try the torch from the phone's own quick settings instead.",
                style = MaterialTheme.typography.bodyMedium,
                color = PhoneProofTheme.colors.caution,
            )
        }

        state.result?.let { CheckResultCard(it) }

        when (state.stage) {
            FlashStage.READY -> Primary(
                text = if (state.hasFlash) "Light the flashlight" else "Check the flashlight",
                onClick = onLightTorch,
                pulse = state.hasFlash,
            )

            FlashStage.LIT -> {
                Text(
                    text = "Look at the back of the phone. Did the flash light up?",
                    style = MaterialTheme.typography.titleMedium,
                    color = PhoneProofTheme.colors.textPrimary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                // Both answers identical, as on the speaker question. The app has no stake in which is
                // true, and drawing "Yes" as the primary action would nudge toward the reassuring answer —
                // the one that costs the buyer money.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onAnswerLit(false) },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("No", style = MaterialTheme.typography.titleMedium) }
                    OutlinedButton(
                        onClick = { onAnswerLit(true) },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Yes", style = MaterialTheme.typography.titleMedium) }
                }
            }

            FlashStage.FINISHED -> ResultActions(retestLabel = "Test again", onRetest = onRestart)
        }
    }
}

@Composable
private fun Primary(text: String, onClick: () -> Unit, pulse: Boolean = false) {
    // A slow pulse, not a flash, and a deliberate departure from "make it flash so it catches the eye".
    // WCAG 2.3.1 puts the photosensitive-seizure threshold at three flashes per second, Play's pre-launch
    // report flags flashing content, and this button sits on a screen a stranger may be handed — so a
    // flash is the wrong tool at any speed. A slow fade toward the caution amber draws the eye just as
    // well, never goes dark, and stops entirely when the phone's owner has switched animation off.
    val phase by rememberInfiniteTransition(label = "torchPulse").animateFloat(
        initialValue = 0f,
        targetValue = if (pulse && rememberAnimationsEnabled()) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "torchPulseValue",
    )

    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = lerp(
                PhoneProofTheme.colors.accent,
                PhoneProofTheme.colors.caution,
                phase * 0.55f,
            ),
            contentColor = Color.White,
        ),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
