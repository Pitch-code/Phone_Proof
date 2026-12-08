package com.phoneproof.checks.device

import com.phoneproof.core.model.CheckOutcome
import com.phoneproof.core.model.CheckResult
import com.phoneproof.core.model.Confidence
import com.phoneproof.core.model.Measurement

/**
 * Whether the phone has NFC, and whether it is switched on.
 *
 * NFC is what taps-to-pay and transit cards run on, and a phone sold as having it that turns out not to —
 * or whose chip the system can no longer see — is a real let-down a buyer only discovers at a payment
 * terminal. Mid-to-upper phones in India increasingly ship it, and it is exactly the kind of spec a listing
 * claims and a buyer cannot verify by looking.
 *
 * ## What this can and cannot know
 *
 * Like the sensor inventory and the biometric check, this reads a declared capability, not a live tap. The
 * system exposes an NFC adapter when the device declares the feature; it being present and switched on is
 * strong evidence the hardware is there and usable, but the only certain proof is tapping a real card, which
 * the app cannot stage. So the wording is scoped to what is actually known, and it never condemns a phone:
 * a buyer unable to confirm NFC is not the same as a phone with broken NFC.
 */
object NfcCheck {

    /** The NFC adapter's state, mapped from the platform so the verdict stays a pure function of an enum. */
    enum class NfcAvailability {
        /** Present and switched on. */
        ON,

        /** Present but switched off. */
        OFF,

        /** No NFC adapter the system can see. */
        NO_HARDWARE,

        /** The state could not be determined. */
        UNKNOWN_STATUS,
    }

    const val CHECK_ID: String = "hardware.nfc"
    private const val TITLE = "NFC (tap to pay)"

    fun evaluate(availability: NfcAvailability): CheckResult = when (availability) {
        NfcAvailability.ON -> CheckResult(
            id = CHECK_ID,
            title = TITLE,
            outcome = CheckOutcome.PASS,
            // Medium, not high: the chip is declared and switched on, which is strong — but only a real tap
            // on a card or terminal proves the antenna end to end, and the app cannot stage one.
            confidence = Confidence.MEDIUM,
            headline = "NFC is present and switched on.",
            consequence = "The phone reports working NFC, so tap-to-pay and transit cards should work. A " +
                "real tap at a terminal is the only thing that proves it end to end.",
            measurements = listOf(Measurement("NFC", "on")),
        )

        NfcAvailability.OFF -> CheckResult(
            id = CHECK_ID,
            title = TITLE,
            outcome = CheckOutcome.UNKNOWN,
            confidence = Confidence.HIGH,
            headline = "NFC is present but switched off.",
            consequence = "The phone has NFC, but it is turned off, so it cannot be confirmed working right " +
                "now.",
            action = "Turn NFC on — Settings, then Connected devices or Connections — and scan again, or " +
                "tap a card to see it work.",
            measurements = listOf(Measurement("NFC", "present, off")),
        )

        NfcAvailability.NO_HARDWARE -> CheckResult(
            id = CHECK_ID,
            title = TITLE,
            outcome = CheckOutcome.UNKNOWN,
            confidence = Confidence.HIGH,
            headline = "No NFC detected on this phone.",
            consequence = "Either this model has no NFC, or a fitted chip is faulty enough that the system " +
                "cannot see it — and this check cannot tell those two apart.",
            action = "If the phone was sold as having NFC or tap-to-pay, treat this as a fault; if the model " +
                "never had it, this is normal.",
            measurements = listOf(Measurement("NFC", "none detected")),
        )

        NfcAvailability.UNKNOWN_STATUS -> CheckResult(
            id = CHECK_ID,
            title = TITLE,
            outcome = CheckOutcome.UNKNOWN,
            confidence = Confidence.HIGH,
            headline = "The NFC state could not be read on this phone.",
            measurements = listOf(Measurement("NFC", "not readable")),
        )
    }
}
