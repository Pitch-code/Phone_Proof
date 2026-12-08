package com.phoneproof.feature.gpstest

import android.Manifest
import android.os.SystemClock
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.phoneproof.core.designsystem.component.ScreenTitle
import com.phoneproof.core.designsystem.theme.PhoneProofTheme
import com.phoneproof.core.device.GpsProbe
import com.phoneproof.core.model.CheckResult
import com.phoneproof.core.permissions.PermissionGate
import kotlinx.coroutines.delay

/**
 * Stateful entry point for the GPS test.
 *
 * Location is the one permission this app deliberately held off until a feature genuinely needed it, so it
 * is requested here, at the point of use, with the reason on screen — never on launch. The rationale is
 * blunt about the limit the whole feature turns on: nothing is stored or sent, and refusing costs only this
 * one check.
 */
@Composable
fun GpsRoute(
    modifier: Modifier = Modifier,
    /** No-op by default, so this screen never learns whether it is part of a guided run. */
    onResults: (List<CheckResult>) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PhoneProofTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        ScreenTitle("GPS / location")

        PermissionGate(
            permission = Manifest.permission.ACCESS_FINE_LOCATION,
            title = "Testing GPS needs the location permission",
            rationale = "The test reads only whether the GPS can find satellites and lock a position. " +
                "Your location is used on the phone to run the test and is never stored or sent anywhere. " +
                "Refusing is fine — every other check still works, and a refused permission is never " +
                "reported as a fault in the phone.",
        ) {
            Granted(onResults = onResults)
        }
    }
}

@Composable
private fun Granted(onResults: (List<CheckResult>) -> Unit) {
    val context = LocalContext.current
    val probe = remember(context) { GpsProbe(context) }
    val viewModel: GpsViewModel = viewModel { GpsViewModel(probe) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // The clock, ticked from the composition with elapsed-real-time so a wall-clock change cannot lurch it.
    LaunchedEffect(state.stage) {
        if (state.stage == GpsStage.SEARCHING) {
            while (true) {
                viewModel.tick(SystemClock.elapsedRealtime())
                delay(TICK_MILLIS)
            }
        }
    }

    LaunchedEffect(state.result) { state.result?.let { onResults(listOf(it)) } }

    GpsScreen(
        state = state,
        onStart = { viewModel.start(SystemClock.elapsedRealtime()) },
        onStop = { viewModel.stopEarly(SystemClock.elapsedRealtime()) },
        onRestart = viewModel::restart,
        modifier = Modifier.fillMaxSize(),
    )
}

private const val TICK_MILLIS: Long = 250
