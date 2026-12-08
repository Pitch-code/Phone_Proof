package com.phoneproof.core.device

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.phoneproof.core.diagnostics.Diagnostics
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** One reading of what the GPS receiver can see. */
data class GpsSample(
    val satellitesInView: Int,
    val satellitesUsedInFix: Int,
    val hasFix: Boolean,
)

/**
 * Where GPS readings come from.
 *
 * An interface so the state machine can be driven by a fake in a test — there is no way to summon
 * satellites on a build server.
 */
interface GpsSource {
    /** True if the device declares GPS hardware at all. */
    fun hasGps(): Boolean

    /** True if the phone's location setting (and the GPS provider) is on right now. */
    fun locationEnabled(): Boolean

    /** Satellite counts and fix state, until the collector stops. Requires location permission. */
    fun stream(): Flow<GpsSample>
}

/**
 * Watches the GPS receiver through the platform's `LocationManager`.
 *
 * Two feeds are combined: `GnssStatus` says how many satellites are in view and how many are used in a
 * fix — the number that tells "indoors" apart from "broken" — while a location update is what confirms an
 * actual position lock. The caller must hold `ACCESS_FINE_LOCATION`; the registration is still guarded,
 * because a revoked permission throws rather than returning, and that must not crash the screen.
 */
class GpsProbe(private val context: Context) : GpsSource {

    private val manager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    override fun hasGps(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)

    override fun locationEnabled(): Boolean = runCatching {
        manager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
    }.getOrDefault(false)

    @SuppressLint("MissingPermission") // The screen gates on ACCESS_FINE_LOCATION before collecting.
    override fun stream(): Flow<GpsSample> = callbackFlow {
        val lm = manager ?: run { close(); return@callbackFlow }

        var inView = 0
        var used = 0
        var fix = false

        val gnss = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                inView = status.satelliteCount
                used = (0 until status.satelliteCount).count { status.usedInFix(it) }
                trySend(GpsSample(inView, used, fix))
            }
        }

        // An explicit implementation rather than a lambda: on the API levels this app supports, the extra
        // callbacks are still abstract, and SAM conversion would not compile.
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                fix = true
                trySend(GpsSample(inView, used, true))
            }

            @Deprecated("Required on older API levels", ReplaceWith(""))
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }

        val main = Handler(Looper.getMainLooper())
        try {
            lm.registerGnssStatusCallback(gnss, main)
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper())
        } catch (error: SecurityException) {
            Diagnostics.error(TAG, "location permission missing when starting GPS watch", error)
            close(error)
            return@callbackFlow
        }

        // Emit an initial empty sample so the screen shows "searching" immediately rather than blank.
        trySend(GpsSample(0, 0, false))

        awaitClose {
            runCatching { lm.unregisterGnssStatusCallback(gnss) }
            runCatching { lm.removeUpdates(listener) }
        }
    }

    private companion object {
        const val TAG = "GpsProbe"
    }
}
