package com.phoneproof.feature.reports

import com.phoneproof.core.model.CheckOutcome
import com.phoneproof.core.reports.SavedReport

/**
 * The content of the shareable summary card, with no drawing in it.
 *
 * Split from the renderer so the thing that decides *what the card says* is pure and testable, while
 * [ReportImageWriter] only puts pixels on a bitmap. The card is deliberately a **summary**, not the whole
 * report: it names the phone, the one-line headline, the tally, and what was found worth acting on — but
 * not every measurement. The full, formal, printable document stays the Premium PDF; this is the free,
 * branded thing a buyer forwards on WhatsApp.
 */
data class ShareSummary(
    val device: String,
    val subtitle: String,
    val headline: String,
    val counts: String,
    val findings: List<Finding>,
) {
    data class Finding(val outcome: CheckOutcome, val title: String, val headline: String)
}

/**
 * Builds the summary from a saved report.
 *
 * The headline follows the same honesty rule as the rest of the app: a report full of things the app could
 * not measure must never read as a clean bill of health, so "can't tell" outranks a plain pass but a real
 * problem outranks everything.
 */
fun buildShareSummary(report: SavedReport, dateLabel: String): ShareSummary {
    val fails = report.results.count { it.outcome == CheckOutcome.FAIL }
    val cautions = report.results.count { it.outcome == CheckOutcome.CAUTION }
    val unknowns = report.unknownCount
    val passes = report.passCount

    val headline = when {
        fails > 0 -> "Problems found"
        cautions > 0 -> "Worth checking before you buy"
        unknowns > 0 -> "Mostly fine"
        else -> "No problems found"
    }

    // Counts in order of seriousness, zeros omitted, each a countable noun the plural rule can handle.
    val counts = buildList {
        if (fails > 0) add("$fails ${plural(fails, "problem")}")
        if (cautions > 0) add("$cautions to check")
        if (unknowns > 0) add("$unknowns can't tell")
        if (passes > 0) add("$passes fine")
    }.joinToString("  ·  ").ifEmpty { "Nothing measured" }

    // Only what the buyer should act on: the fails and cautions, worst first. Not the passes, and not the
    // can't-tells — those belong in the full report, not a chat summary.
    val findings = report.results
        .filter { it.outcome == CheckOutcome.FAIL || it.outcome == CheckOutcome.CAUTION }
        .sortedBy { if (it.outcome == CheckOutcome.FAIL) 0 else 1 }
        .map { ShareSummary.Finding(it.outcome, it.title, it.headline) }

    return ShareSummary(
        device = report.deviceLabel.ifBlank { "This phone" },
        subtitle = listOf(report.androidLabel, dateLabel).filter { it.isNotBlank() }.joinToString("  ·  "),
        headline = headline,
        counts = counts,
        findings = findings,
    )
}

private fun plural(count: Int, noun: String): String = if (count == 1) noun else "${noun}s"
