package com.phoneproof.feature.cameratest

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.phoneproof.checks.media.HeardTone
import com.phoneproof.checks.media.TorchCheck
import com.phoneproof.core.media.CameraProbe
import com.phoneproof.core.model.CheckResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FlashStage {
    /** Nothing lit yet. */
    READY,

    /** The torch is on and the buyer is being asked whether they can see it. */
    LIT,

    /** A verdict has been reached. */
    FINISHED,
}

@Immutable
data class FlashTestUiState(
    val stage: FlashStage = FlashStage.READY,
    val hasFlash: Boolean = false,
    val result: CheckResult? = null,
)

/**
 * Drives the flashlight test on its own, separate from the cameras.
 *
 * Split out of the camera test on request, and the split earns its keep: switching the torch on needs no
 * permission at all — `CameraManager.setTorchMode` asks for nothing — while opening a camera needs CAMERA.
 * Folded together, a buyer who refused the camera permission could not reach the flashlight either, so the
 * one hardware check that costs nothing was gated behind the one that costs the most.
 *
 * Measure-then-ask, the same shape as the speaker and the torch's old home: the phone cannot see its own
 * flash, so the app lights it, confirms the platform accepted the request, and records what the buyer saw
 * as the buyer's own answer.
 */
class FlashTestViewModel(
    private val probe: CameraProbe,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FlashTestUiState(hasFlash = hasFlash()))
    val uiState: StateFlow<FlashTestUiState> = _uiState.asStateFlow()

    private fun hasFlash(): Boolean = probe.inventory().any { it.hasFlash }

    fun lightTheTorch() {
        val flashAvailable = _uiState.value.hasFlash
        val accepted = if (flashAvailable) probe.setTorch(true) else false
        _uiState.value = _uiState.value.copy(
            // Only asks when the torch is actually lit. If the platform refused, or there is no flash,
            // the verdict is already final and asking "did you see it?" would be asking about something
            // the app never attempted.
            stage = if (flashAvailable && accepted) FlashStage.LIT else FlashStage.FINISHED,
            result = TorchCheck.evaluate(flashAvailable = flashAvailable, accepted = accepted),
        )
    }

    fun answerLit(lit: Boolean) {
        probe.setTorch(false)
        _uiState.value = _uiState.value.copy(
            stage = FlashStage.FINISHED,
            result = TorchCheck.evaluate(
                flashAvailable = true,
                accepted = true,
                lit = if (lit) HeardTone.YES else HeardTone.NO,
            ),
        )
    }

    fun restart() {
        probe.setTorch(false)
        _uiState.value = FlashTestUiState(hasFlash = hasFlash())
    }

    /**
     * Turns the torch off on the way out.
     *
     * Without this, a buyer who leaves mid-question hands back a phone with the flash blazing and no
     * obvious way to stop it — the app's own control is gone with the screen. Leaving a stranger's torch
     * on is also a fast way to heat the phone and flatten the battery it is about to be judged on.
     */
    override fun onCleared() {
        probe.setTorch(false)
        super.onCleared()
    }
}
