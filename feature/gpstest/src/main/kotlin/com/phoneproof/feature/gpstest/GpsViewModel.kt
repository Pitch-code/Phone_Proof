package com.phoneproof.feature.gpstest

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phoneproof.checks.device.GpsCheck
import com.phoneproof.core.device.GpsSource
import com.phoneproof.core.model.CheckResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GpsStage {
    /** Explaining, before the search starts. */
    READY,

    /** Watching for satellites and a fix. */
    SEARCHING,

    DONE,
}

@Immutable
data class GpsUiState(
    val stage: GpsStage = GpsStage.READY,
    val elapsedMillis: Long = 0,
    val satellitesSeen: Int = 0,
    val satellitesUsed: Int = 0,
    val hasFix: Boolean = false,
    val result: CheckResult? = null,
) {
    val remainingSeconds: Int
        get() = ((GpsCheck.FULL_WATCH_MILLIS - elapsedMillis).coerceAtLeast(0) / 1000).toInt()

    val watchedLongEnough: Boolean
        get() = elapsedMillis >= GpsCheck.MINIMUM_USEFUL_MILLIS
}

/**
 * Watches for a GPS fix.
 *
 * Two feeds again: the satellite counts arrive event-driven from [GpsSource.stream], while the clock is
 * ticked in from the screen with real timestamps so the ViewModel stays testable and Android-free. The
 * moment a fix lands the next tick settles the result; otherwise the watch runs to its full length or until
 * the buyer stops it. The time-to-fix is read off the tick clock, so it is accurate to the tick interval,
 * which is all a buyer needs.
 */
class GpsViewModel(
    private val source: GpsSource,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GpsUiState())
    val uiState: StateFlow<GpsUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var startMillis = 0L

    fun start(nowMillis: Long) {
        // Two quick no-go states settle before any watching: no GPS hardware, or location switched off.
        if (!source.hasGps()) {
            settle(evaluate(watched = 0, hasGps = false, locationEnabled = false))
            return
        }
        if (!source.locationEnabled()) {
            settle(evaluate(watched = 0, hasGps = true, locationEnabled = false))
            return
        }

        startMillis = nowMillis
        _uiState.value = GpsUiState(stage = GpsStage.SEARCHING)

        streamJob = viewModelScope.launch {
            source.stream().collect { sample ->
                _uiState.update {
                    it.copy(
                        satellitesSeen = maxOf(it.satellitesSeen, sample.satellitesInView),
                        satellitesUsed = maxOf(it.satellitesUsed, sample.satellitesUsedInFix),
                        hasFix = it.hasFix || sample.hasFix,
                    )
                }
            }
        }
    }

    fun tick(nowMillis: Long) {
        if (_uiState.value.stage != GpsStage.SEARCHING) return
        val elapsed = nowMillis - startMillis
        _uiState.update { it.copy(elapsedMillis = elapsed) }
        if (_uiState.value.hasFix || elapsed >= GpsCheck.FULL_WATCH_MILLIS) finish(elapsed)
    }

    /** Ends the search early, because the seller wants the phone back. */
    fun stopEarly(nowMillis: Long) {
        if (_uiState.value.stage == GpsStage.SEARCHING) finish(nowMillis - startMillis)
    }

    private fun finish(elapsed: Long) {
        val state = _uiState.value
        settle(
            GpsCheck.evaluate(
                GpsCheck.GpsFix(
                    hasGps = true,
                    locationEnabled = true,
                    watchedMillis = elapsed,
                    satellitesSeen = state.satellitesSeen,
                    satellitesUsed = state.satellitesUsed,
                    gotFix = state.hasFix,
                    timeToFixMillis = if (state.hasFix) elapsed else null,
                ),
            ),
        )
    }

    private fun evaluate(watched: Long, hasGps: Boolean, locationEnabled: Boolean): CheckResult =
        GpsCheck.evaluate(
            GpsCheck.GpsFix(
                hasGps = hasGps,
                locationEnabled = locationEnabled,
                watchedMillis = watched,
                satellitesSeen = 0,
                satellitesUsed = 0,
                gotFix = false,
                timeToFixMillis = null,
            ),
        )

    private fun settle(result: CheckResult) {
        streamJob?.cancel()
        streamJob = null
        _uiState.update { it.copy(stage = GpsStage.DONE, result = result) }
    }

    fun restart() {
        streamJob?.cancel()
        streamJob = null
        _uiState.value = GpsUiState()
    }

    override fun onCleared() {
        streamJob?.cancel()
        super.onCleared()
    }
}
