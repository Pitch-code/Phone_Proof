package com.phoneproof.core.device

import android.content.Context
import android.nfc.NfcAdapter
import com.phoneproof.checks.device.NfcCheck.NfcAvailability
import com.phoneproof.core.diagnostics.Diagnostics

/**
 * Reads the NFC adapter's state.
 *
 * The whole Android-specific part of the NFC check: a null adapter means the device declares no NFC, and
 * otherwise `isEnabled` says whether it is switched on. Reading this requires no permission — the NFC
 * permission is only needed to actually exchange data with a tag, which the app never does.
 */
class NfcProbe(private val context: Context) {

    fun read(): NfcAvailability = runCatching {
        when (val adapter = NfcAdapter.getDefaultAdapter(context)) {
            null -> NfcAvailability.NO_HARDWARE
            else -> if (adapter.isEnabled) NfcAvailability.ON else NfcAvailability.OFF
        }
    }.onFailure {
        Diagnostics.error(TAG, "could not read the NFC state", it)
    }.getOrDefault(NfcAvailability.UNKNOWN_STATUS)

    private companion object {
        const val TAG = "NfcProbe"
    }
}
