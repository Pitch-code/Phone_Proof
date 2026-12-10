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
import com.phoneproof.core.media.CameraProbe
import com.phoneproof.core.model.CheckResult

/**
 * Stateful entry point for the flashlight test.
 *
 * No permission gate, unlike the camera test next to it. Switching the torch on is a system call that asks
 * for nothing, so wrapping this in a CAMERA prompt would be requesting access it never uses — exactly the
 * kind of disproportionate ask this app is built to avoid.
 */
@Composable
fun FlashTestRoute(
    modifier: Modifier = Modifier,
    /** No-op by default, so this screen never learns whether it is part of a guided run. */
    onResults: (List<CheckResult>) -> Unit = {},
) {
    val context = LocalContext.current
    val probe = remember(context) { CameraProbe(context) }
    val viewModel: FlashTestViewModel = viewModel { FlashTestViewModel(probe) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.result) {
        onResults(listOfNotNull(state.result))
    }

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
        ScreenTitle("Flashlight")
        FlashTestScreen(
            state = state,
            onLightTorch = viewModel::lightTheTorch,
            onAnswerLit = viewModel::answerLit,
            onRestart = viewModel::restart,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
