package com.phoneproof.checks.device

import com.phoneproof.core.model.CheckOutcome
import com.phoneproof.core.model.CheckResult
import com.phoneproof.core.model.Confidence
import com.phoneproof.core.model.Measurement

/**
 * Whether the GPS can actually find where it is.
 *
 * A dead or weak GPS is a common used-phone fault — a knocked antenna, a cheap replacement part, water —
 * and it is invisible until the buyer is lost with a navigation app spinning. Nobody checks it in a shop,
 * because it needs a minute and a clear sky.
 *
 * ## Why this can never be a FAIL
 *
 * The one thing that blocks GPS more often than a broken antenna is a **roof**. Indoors, a perfectly good
 * GPS sees nothing — and the app cannot tell "indoors" from "faulty" from a reading alone. So the ceiling
 * here is CAUTION, and every negative verdict's first instruction is "go outside and try again". Only a
 * phone that still cannot see the sky outdoors is likely faulty, and that judgement is left to the buyer
 * standing there, not asserted by the app.
 */
object GpsCheck {

    /**
     * The result of watching for a GPS fix.
     *
     * [satellitesSeen] is the most satellites in view at once during the watch; [satellitesUsed] the most
     * actually used in a fix. The gap between "seen" and "a fix" is the whole diagnostic: satellites in
     * view but no fix is the signature of being indoors, not of a broken receiver.
     */
    data class GpsFix(
        val hasGps: Boolean,
        val locationEnabled: Boolean,
        val watchedMillis: Long,
        val satellitesSeen: Int,
        val satellitesUsed: Int,
        val gotFix: Boolean,
        val timeToFixMillis: Long?,
    )

    /** Below this, no-fix proves nothing: a cold GPS can take a minute outdoors, longer the first time. */
    const val MINIMUM_USEFUL_MILLIS: Long = 15_000

    /** How long the watch runs when the buyer lets it. */
    const val FULL_WATCH_MILLIS: Long = 90_000

    const val ID: String = "hardware.gps"
    const val TITLE: String = "GPS / location"

    fun evaluate(fix: GpsFix): CheckResult {
        val seconds = fix.watchedMillis / 1000
        val measurements = buildList {
            add(Measurement("Satellites seen", fix.satellitesSeen.toString()))
            if (fix.gotFix) {
                add(Measurement("Satellites used", fix.satellitesUsed.toString()))
                fix.timeToFixMillis?.let { add(Measurement("Locked on in", "${it / 1000}", "s")) }
            } else {
                add(Measurement("Watched for", seconds.toString(), "s"))
            }
        }

        if (!fix.hasGps) {
            return CheckResult(
                id = ID,
                title = TITLE,
                outcome = CheckOutcome.UNKNOWN,
                confidence = Confidence.HIGH,
                headline = "This phone reports no GPS hardware.",
                consequence = "Either the model genuinely has no GPS, or the system cannot see a fitted " +
                    "receiver — this check cannot tell those apart.",
                action = "If the phone is meant to do navigation, treat this as a fault; a few Wi-Fi-only " +
                    "tablets have no GPS and for those it is normal.",
                measurements = listOf(Measurement("GPS", "none detected")),
            )
        }

        if (!fix.locationEnabled) {
            return CheckResult(
                id = ID,
                title = TITLE,
                outcome = CheckOutcome.UNKNOWN,
                confidence = Confidence.HIGH,
                headline = "Location is switched off, so GPS could not be tested.",
                consequence = "The phone's location setting is off, which stops any app from using GPS.",
                action = "Turn on Location in the phone's quick settings or Settings, then run this again.",
                measurements = listOf(Measurement("GPS", "location off")),
            )
        }

        if (fix.gotFix) {
            return CheckResult(
                id = ID,
                title = TITLE,
                outcome = CheckOutcome.PASS,
                // Medium: a fix proves the receiver works now; it does not promise accuracy in a canyon of
                // tall buildings, which is a property of the sky, not the phone.
                confidence = Confidence.MEDIUM,
                headline = "GPS locked onto your position.",
                consequence = "The receiver found and used satellites, so navigation and maps will work. " +
                    "The first fix of the day is always the slowest; after that it is quicker.",
                measurements = measurements,
            )
        }

        if (fix.watchedMillis < MINIMUM_USEFUL_MILLIS) {
            return CheckResult(
                id = ID,
                title = TITLE,
                outcome = CheckOutcome.UNKNOWN,
                confidence = Confidence.HIGH,
                headline = "Not watched long enough to say.",
                consequence = "GPS can take a minute to lock on, especially the first time or indoors.",
                action = "Run it again outdoors with a clear view of the sky and give it the full " +
                    "${FULL_WATCH_MILLIS / 1000} seconds.",
                measurements = measurements,
            )
        }

        val sawSatellites = fix.satellitesSeen > 0
        return CheckResult(
            id = ID,
            title = TITLE,
            // Never a FAIL: a roof blocks GPS as completely as a dead antenna, and from one reading they
            // look identical. A caution that points outdoors is the honest ceiling.
            outcome = CheckOutcome.CAUTION,
            confidence = Confidence.MEDIUM,
            headline = if (sawSatellites) {
                "Saw ${fix.satellitesSeen} satellites but could not lock a position in $seconds seconds."
            } else {
                "No satellites seen in $seconds seconds."
            },
            consequence = if (sawSatellites) {
                "The receiver can see satellites, so it is probably working — a position usually fails to " +
                    "lock only because you are indoors or hemmed in by tall buildings."
            } else {
                "This is almost always because the phone is indoors: GPS cannot see satellites through a " +
                    "roof. A genuinely dead receiver looks the same from here, which is why the next step " +
                    "is to rule out the sky."
            },
            action = "Go outside, away from buildings, and run it again with a clear view of the sky. If " +
                "it still cannot lock on outdoors, the GPS is likely faulty — worth a real discount or " +
                "walking away.",
            measurements = measurements,
            falsePositiveCauses = listOf(
                "Being indoors or under a roof, which blocks GPS entirely — the commonest cause by far.",
                "A thick or metal-backed case, or a hand over the top of the phone, shielding the antenna.",
                "Too short a watch: a cold receiver can take well over a minute to find its first fix.",
            ),
        )
    }
}
