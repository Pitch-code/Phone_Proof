package com.phoneproof.feature.reports

import com.google.common.truth.Truth.assertThat
import com.phoneproof.core.model.CheckOutcome
import com.phoneproof.core.model.CheckResult
import com.phoneproof.core.model.Confidence
import com.phoneproof.core.reports.SavedReport
import org.junit.Test

/**
 * What the shareable summary card says.
 *
 * The drawing can't be checked without a device, but what the card *claims* can — and it has to follow the
 * same honesty rule as the rest of the app: a real problem outranks everything, "can't tell" never reads as
 * a clean pass, and only the things worth acting on are listed.
 */
class ShareSummaryTest {

    private fun result(outcome: CheckOutcome, id: String, title: String) = CheckResult(
        id = id,
        title = title,
        outcome = outcome,
        confidence = Confidence.HIGH,
        headline = "$title headline",
        consequence = if (outcome == CheckOutcome.FAIL || outcome == CheckOutcome.CAUTION) "x" else null,
        action = if (outcome == CheckOutcome.FAIL || outcome == CheckOutcome.CAUTION) "y" else null,
        falsePositiveCauses = if (outcome == CheckOutcome.FAIL || outcome == CheckOutcome.CAUTION) {
            listOf("z")
        } else {
            emptyList()
        },
    )

    private fun report(vararg results: CheckResult) = SavedReport(
        id = "r1",
        createdAtEpochMs = 0,
        deviceLabel = "realme RMX5110",
        androidLabel = "Android 16 (API 36)",
        results = results.toList(),
    )

    @Test
    fun `a failure makes the headline say problems found`() {
        val s = buildShareSummary(report(result(CheckOutcome.FAIL, "a", "Battery")), "today")
        assertThat(s.headline).isEqualTo("Problems found")
    }

    @Test
    fun `cautions but no failures read as worth checking`() {
        val s = buildShareSummary(report(result(CheckOutcome.CAUTION, "a", "Vibration")), "today")
        assertThat(s.headline).isEqualTo("Worth checking before you buy")
    }

    @Test
    fun `only can't-tells never read as a clean pass`() {
        val s = buildShareSummary(report(result(CheckOutcome.UNKNOWN, "a", "IMEI")), "today")
        assertThat(s.headline).isEqualTo("Mostly fine")
    }

    @Test
    fun `all passes read as no problems found`() {
        val s = buildShareSummary(report(result(CheckOutcome.PASS, "a", "Charging")), "today")
        assertThat(s.headline).isEqualTo("No problems found")
    }

    @Test
    fun `only failures and cautions are listed, worst first`() {
        val s = buildShareSummary(
            report(
                result(CheckOutcome.PASS, "a", "Charging"),
                result(CheckOutcome.CAUTION, "b", "Vibration"),
                result(CheckOutcome.UNKNOWN, "c", "IMEI"),
                result(CheckOutcome.FAIL, "d", "Screen"),
            ),
            "today",
        )
        // Passes and can't-tells are not in a chat summary; the fail comes before the caution.
        assertThat(s.findings.map { it.title }).containsExactly("Screen", "Vibration").inOrder()
    }

    @Test
    fun `the tally names every outcome present and omits the absent ones`() {
        val s = buildShareSummary(
            report(
                result(CheckOutcome.FAIL, "a", "Screen"),
                result(CheckOutcome.PASS, "b", "Charging"),
                result(CheckOutcome.PASS, "c", "Camera"),
            ),
            "today",
        )
        assertThat(s.counts).contains("1 problem")
        assertThat(s.counts).contains("2 fine")
        assertThat(s.counts).doesNotContain("to check")
    }

    @Test
    fun `the device and date make up the subtitle`() {
        val s = buildShareSummary(report(result(CheckOutcome.PASS, "a", "Charging")), "12 Aug 2026")
        assertThat(s.device).isEqualTo("realme RMX5110")
        assertThat(s.subtitle).contains("Android 16 (API 36)")
        assertThat(s.subtitle).contains("12 Aug 2026")
    }
}
