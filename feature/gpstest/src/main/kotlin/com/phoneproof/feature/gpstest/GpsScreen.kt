package com.phoneproof.feature.gpstest

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.phoneproof.core.designsystem.component.CheckResultCard
import com.phoneproof.core.designsystem.component.ResultActions
import com.phoneproof.core.designsystem.theme.PhoneProofTheme
import com.phoneproof.core.model.nounFor

/**
 * The GPS test's content, rendered inside the route's scrolling column (the route owns the title and the
 * permission gate, the same shape as the camera test).
 *
 * The one instruction that matters is "go outside", so it leads and is repeated: a GPS test run indoors
 * tells a buyer almost nothing, and the screen's whole job is to stop them concluding a phone is broken
 * when the only thing wrong is a roof.
 */
@Composable
fun GpsScreen(
    state: GpsUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (state.stage) {
            GpsStage.READY -> Ready(onStart = onStart)
            GpsStage.SEARCHING -> Searching(state = state, onStop = onStop)
            GpsStage.DONE -> Finished(state = state, onRestart = onRestart)
        }
    }
}

@Composable
private fun Ready(onStart: () -> Unit) {
    Text(
        text = "This checks whether the GPS can actually find where it is — the thing a knocked or faulty " +
            "receiver quietly loses, leaving navigation spinning forever.",
        style = MaterialTheme.typography.bodyLarge,
        color = PhoneProofTheme.colors.textSecondary,
    )
    Text(
        text = "Go outside, or at least to a window with open sky. GPS cannot see satellites through a " +
            "roof, so a test run indoors proves nothing — and the first fix of the day can take a minute.",
        style = MaterialTheme.typography.bodyMedium,
        color = PhoneProofTheme.colors.textTertiary,
    )
    Button(
        onClick = onStart,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PhoneProofTheme.colors.accent,
            contentColor = PhoneProofTheme.colors.onAccent,
        ),
    ) {
        Text("Start the GPS test", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Searching(state: GpsUiState, onStop: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .background(PhoneProofTheme.colors.surface, RoundedCornerShape(16.dp))
            .border(1.dp, PhoneProofTheme.colors.accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${state.remainingSeconds}s",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = PhoneProofTheme.colors.accent,
            )
            Text(
                text = "${state.satellitesSeen} ${nounFor(state.satellitesSeen, "satellite")} in view",
                style = MaterialTheme.typography.titleMedium,
                color = PhoneProofTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
                // Announced as it changes so a blind user hears satellites appear without the countdown
                // chattering every second.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                text = "Hold it with a clear view of the sky",
                style = MaterialTheme.typography.bodyMedium,
                color = PhoneProofTheme.colors.textTertiary,
                textAlign = TextAlign.Center,
            )
        }
    }

    OutlinedButton(
        onClick = onStop,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = if (state.watchedLongEnough) "Stop and see the result" else "Stop",
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun Finished(state: GpsUiState, onRestart: () -> Unit) {
    state.result?.let { CheckResultCard(it) }
    ResultActions(retestLabel = "Test again", onRetest = onRestart)
}
