package com.phoneproof.checks.device

import com.google.common.truth.Truth.assertThat
import com.phoneproof.checks.device.NfcCheck.NfcAvailability
import com.phoneproof.core.model.CheckOutcome
import org.junit.Test

/**
 * The verdicts for NFC.
 *
 * Same honesty as the other declared-capability checks: a buyer who cannot confirm NFC is never the same as
 * a phone with broken NFC, so the check only ever passes on a positive signal and never fails a phone.
 */
class NfcCheckTest {

    @Test
    fun `present and on is a pass`() {
        assertThat(NfcCheck.evaluate(NfcAvailability.ON).outcome).isEqualTo(CheckOutcome.PASS)
    }

    @Test
    fun `present but off cannot be confirmed, so it is unknown and says how to turn it on`() {
        val result = NfcCheck.evaluate(NfcAvailability.OFF)
        assertThat(result.outcome).isEqualTo(CheckOutcome.UNKNOWN)
        assertThat(result.action).isNotNull()
        assertThat(result.action!!.lowercase()).contains("turn nfc on")
    }

    @Test
    fun `no hardware is unknown, because absence and a dead chip look identical from here`() {
        assertThat(NfcCheck.evaluate(NfcAvailability.NO_HARDWARE).outcome).isEqualTo(CheckOutcome.UNKNOWN)
    }

    @Test
    fun `an unreadable state says so`() {
        assertThat(NfcCheck.evaluate(NfcAvailability.UNKNOWN_STATUS).outcome).isEqualTo(CheckOutcome.UNKNOWN)
    }

    @Test
    fun `no state ever fails the phone`() {
        NfcAvailability.entries.forEach { availability ->
            assertThat(NfcCheck.evaluate(availability).outcome).isNotEqualTo(CheckOutcome.FAIL)
        }
    }

    @Test
    fun `every verdict carries the nfc id and title`() {
        NfcAvailability.entries.forEach { availability ->
            val result = NfcCheck.evaluate(availability)
            assertThat(result.id).isEqualTo(NfcCheck.CHECK_ID)
            assertThat(result.title).isEqualTo("NFC (tap to pay)")
        }
    }
}
