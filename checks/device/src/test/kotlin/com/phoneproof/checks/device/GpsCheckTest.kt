package com.phoneproof.checks.device

import com.google.common.truth.Truth.assertThat
import com.phoneproof.core.model.CheckOutcome
import org.junit.Test

/**
 * The verdicts for the GPS fix.
 *
 * The line this holds hardest: it can never FAIL. A roof blocks GPS as completely as a broken antenna, and
 * the two are indistinguishable from a single reading — so a no-fix is always a caution that sends the
 * buyer outdoors, never a condemnation of the phone.
 */
class GpsCheckTest {

    private fun fix(
        hasGps: Boolean = true,
        locationEnabled: Boolean = true,
        watchedMillis: Long = GpsCheck.FULL_WATCH_MILLIS,
        satellitesSeen: Int = 0,
        satellitesUsed: Int = 0,
        gotFix: Boolean = false,
        timeToFixMillis: Long? = null,
    ) = GpsCheck.GpsFix(
        hasGps, locationEnabled, watchedMillis, satellitesSeen, satellitesUsed, gotFix, timeToFixMillis,
    )

    @Test
    fun `a fix is a pass`() {
        val r = GpsCheck.evaluate(fix(satellitesSeen = 9, satellitesUsed = 7, gotFix = true, timeToFixMillis = 8_000))
        assertThat(r.outcome).isEqualTo(CheckOutcome.PASS)
    }

    @Test
    fun `no hardware is unknown`() {
        assertThat(GpsCheck.evaluate(fix(hasGps = false)).outcome).isEqualTo(CheckOutcome.UNKNOWN)
    }

    @Test
    fun `location switched off is unknown, with how to turn it on`() {
        val r = GpsCheck.evaluate(fix(locationEnabled = false))
        assertThat(r.outcome).isEqualTo(CheckOutcome.UNKNOWN)
        assertThat(r.action!!.lowercase()).contains("turn on location")
    }

    @Test
    fun `too short a watch with no fix is unknown, not a verdict`() {
        val r = GpsCheck.evaluate(fix(watchedMillis = GpsCheck.MINIMUM_USEFUL_MILLIS - 1))
        assertThat(r.outcome).isEqualTo(CheckOutcome.UNKNOWN)
    }

    @Test
    fun `satellites seen but no fix is a caution that points outdoors`() {
        val r = GpsCheck.evaluate(fix(satellitesSeen = 6, gotFix = false))
        assertThat(r.outcome).isEqualTo(CheckOutcome.CAUTION)
        assertThat(r.action!!.lowercase()).contains("outside")
    }

    @Test
    fun `no satellites and no fix is still only a caution`() {
        val r = GpsCheck.evaluate(fix(satellitesSeen = 0, gotFix = false))
        assertThat(r.outcome).isEqualTo(CheckOutcome.CAUTION)
    }

    @Test
    fun `no reading ever fails the phone`() {
        listOf(
            fix(hasGps = false),
            fix(locationEnabled = false),
            fix(satellitesSeen = 0),
            fix(satellitesSeen = 8),
            fix(gotFix = true, satellitesUsed = 6, timeToFixMillis = 5000),
            fix(watchedMillis = 1000),
        ).forEach { assertThat(GpsCheck.evaluate(it).outcome).isNotEqualTo(CheckOutcome.FAIL) }
    }

    @Test
    fun `every verdict carries the gps id and title`() {
        val r = GpsCheck.evaluate(fix(gotFix = true, timeToFixMillis = 5000))
        assertThat(r.id).isEqualTo(GpsCheck.ID)
        assertThat(r.title).isEqualTo("GPS / location")
    }
}
