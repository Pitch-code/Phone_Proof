package com.phoneproof.feature.reports

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import com.phoneproof.core.model.CheckOutcome
import com.phoneproof.core.reports.SavedReport
import java.io.File

/**
 * Draws a report's summary to a single PNG, for sharing on chat apps.
 *
 * The sibling of [ReportPdfWriter], and deliberately dumb in the same way: what the card *says* is decided
 * by [buildShareSummary], which is pure and tested. This class lays that out on one tall bitmap and nothing
 * more. There is no emulator here to eyeball the result, so the drawing is kept simple and every step is
 * guarded — a buyer tapping Share must never crash the screen showing their report.
 *
 * A **summary**, not the whole report: phone, headline, tally, and the findings worth acting on. The full
 * printable document is the Premium PDF; this is the free, branded card that spreads on WhatsApp.
 */
class ReportImageWriter(private val context: Context) {

    /** Renders [report] to a PNG in the FileProvider's shared directory and returns the file. */
    fun write(report: SavedReport, dateLabel: String): File {
        val summary = buildShareSummary(report, dateLabel)

        // Two passes over the same layout: once to measure the height with a null canvas, once to draw.
        val height = layout(canvas = null, summary = summary)
        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
        layout(canvas = canvas, summary = summary)

        val directory = File(context.cacheDir, SHARED_DIRECTORY).apply { mkdirs() }
        val file = File(directory, fileNameFor(report))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    /**
     * Lays the card out top to bottom, drawing if [canvas] is non-null, and returns the final height.
     *
     * The same code measures and draws so the two can never disagree about where things sit.
     */
    private fun layout(canvas: Canvas?, summary: ShareSummary): Int {
        var y = PADDING.toFloat()

        // Wordmark. The dot on "PhoneProof" is the brand green, the only colour in the header.
        y += ascent(brandPaint)
        canvas?.drawText("PhoneProof", PADDING.toFloat(), y, brandPaint)
        val markWidth = brandPaint.measureText("PhoneProof")
        canvas?.drawText(".", PADDING + markWidth, y, brandDotPaint)
        y += descent(brandPaint) + 6f

        y += ascent(captionPaint)
        canvas?.drawText("Used-phone inspection", PADDING.toFloat(), y, captionPaint)
        y += descent(captionPaint) + 40f

        // Phone and when.
        y += ascent(devicePaint)
        canvas?.drawText(clip(summary.device, devicePaint), PADDING.toFloat(), y, devicePaint)
        y += descent(devicePaint) + 6f
        if (summary.subtitle.isNotEmpty()) {
            y += ascent(captionPaint)
            canvas?.drawText(clip(summary.subtitle, captionPaint), PADDING.toFloat(), y, captionPaint)
            y += descent(captionPaint)
        }
        y += 34f

        // Headline verdict, coloured by the worst finding.
        val headlinePaint = headlinePaintFor(summary)
        y += ascent(headlinePaint)
        canvas?.drawText(summary.headline, PADDING.toFloat(), y, headlinePaint)
        y += descent(headlinePaint) + 10f

        y += ascent(countsPaint)
        canvas?.drawText(clip(summary.counts, countsPaint), PADDING.toFloat(), y, countsPaint)
        y += descent(countsPaint) + 30f

        // Findings worth acting on, each a coloured title and a wrapped line beneath it.
        summary.findings.forEach { finding ->
            val titlePaint = findingTitlePaint(finding.outcome)
            y += ascent(titlePaint)
            canvas?.drawText("• ${finding.title}", PADDING.toFloat(), y, titlePaint)
            y += descent(titlePaint) + 4f

            val wrapped = StaticLayout.Builder
                .obtain(finding.headline, 0, finding.headline.length, bodyPaint, CONTENT_WIDTH)
                .setLineSpacing(4f, 1f)
                .build()
            canvas?.let { c ->
                c.save()
                c.translate(PADDING.toFloat(), y)
                wrapped.draw(c)
                c.restore()
            }
            y += wrapped.height + 22f
        }

        if (summary.findings.isEmpty()) {
            y += ascent(bodyPaint)
            canvas?.drawText("Every check that ran came back fine.", PADDING.toFloat(), y, bodyPaint)
            y += descent(bodyPaint) + 22f
        }

        y += 16f
        y += ascent(footerPaint)
        canvas?.drawText("Tested free with PhoneProof on Google Play", PADDING.toFloat(), y, footerPaint)
        y += descent(footerPaint)

        return (y + PADDING).toInt()
    }

    private fun headlinePaintFor(summary: ShareSummary): Paint {
        val worst = summary.findings.firstOrNull()?.outcome
        return title2Paint(colourFor(worst ?: CheckOutcome.PASS))
    }

    private fun findingTitlePaint(outcome: CheckOutcome) = TextPaint().apply {
        isAntiAlias = true
        textSize = 34f
        color = colourFor(outcome)
        typeface = BOLD
    }

    private fun colourFor(outcome: CheckOutcome?): Int = when (outcome) {
        CheckOutcome.PASS -> Color.rgb(21, 128, 61)
        CheckOutcome.CAUTION -> Color.rgb(180, 83, 9)
        CheckOutcome.FAIL -> Color.rgb(190, 24, 40)
        else -> Color.rgb(82, 82, 91)
    }

    /** Truncates a single-line string to the content width with an ellipsis, so it never overruns. */
    private fun clip(text: String, paint: Paint): String {
        if (paint.measureText(text) <= CONTENT_WIDTH) return text
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + "…") > CONTENT_WIDTH) end--
        return text.substring(0, end).trimEnd() + "…"
    }

    private fun ascent(paint: Paint) = -paint.fontMetrics.ascent
    private fun descent(paint: Paint) = paint.fontMetrics.descent

    private val brandPaint = Paint().apply {
        isAntiAlias = true; textSize = 60f; color = Color.rgb(24, 24, 27); typeface = BOLD
    }
    private val brandDotPaint = Paint().apply {
        isAntiAlias = true; textSize = 60f; color = Color.rgb(22, 163, 74); typeface = BOLD
    }
    private val captionPaint = Paint().apply {
        isAntiAlias = true; textSize = 28f; color = Color.rgb(113, 113, 122); typeface = REGULAR
    }
    private val devicePaint = Paint().apply {
        isAntiAlias = true; textSize = 46f; color = Color.rgb(24, 24, 27); typeface = BOLD
    }
    private val countsPaint = Paint().apply {
        isAntiAlias = true; textSize = 30f; color = Color.rgb(82, 82, 91); typeface = REGULAR
    }
    private val bodyPaint = TextPaint().apply {
        isAntiAlias = true; textSize = 30f; color = Color.rgb(82, 82, 91); typeface = REGULAR
    }
    private val footerPaint = Paint().apply {
        isAntiAlias = true; textSize = 26f; color = Color.rgb(140, 140, 148); typeface = REGULAR
    }

    private fun title2Paint(colour: Int) = Paint().apply {
        isAntiAlias = true; textSize = 44f; color = colour; typeface = BOLD
    }

    private fun fileNameFor(report: SavedReport): String {
        val device = report.deviceLabel
            .map { if (it.isLetterOrDigit()) it else '-' }
            .joinToString("")
            .trim('-')
            .take(40)
            .ifBlank { "phone" }
        return "PhoneProof-$device-${report.id}.png"
    }

    private companion object {
        const val WIDTH = 1080
        const val PADDING = 64
        const val CONTENT_WIDTH = WIDTH - PADDING * 2
        const val SHARED_DIRECTORY = "shared"

        val REGULAR: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        val BOLD: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
}
