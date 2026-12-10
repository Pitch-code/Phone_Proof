package com.phoneproof.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneproof.core.designsystem.theme.PhoneProofTheme
import com.phoneproof.core.model.CheckOutcome

/**
 * The outcome marker used everywhere a verdict appears.
 *
 * Deliberately renders **glyph + colour + word** together. Colour alone is never enough here:
 * the report card is designed to be photographed and forwarded, sometimes in greyscale, and
 * colour-only encoding excludes colour-blind users. A plain text glyph is also used in place of
 * an icon font so the badge survives being screenshotted at any scale.
 */
@Composable
fun OutcomeBadge(
    outcome: CheckOutcome,
    modifier: Modifier = Modifier,
    /**
     * 0 at rest, up to 1 at the peak of the slow PROBLEM breathe.
     *
     * Driven from [CheckResultCard] so the badge pulses in step with the card border it sits on, and only
     * there — lists pass nothing, so a history of past reports does not have a dozen badges breathing at
     * once. Ignored for every outcome but FAIL: a pass or a caution has no business drawing the eye.
     */
    pulse: Float = 0f,
) {
    val accent = outcome.accent()
    val isProblem = outcome == CheckOutcome.FAIL
    // On a PROBLEM badge the fill warms toward the full red and the outline strengthens as the pulse
    // rises, so the verdict marker itself breathes rather than only the card around it. The text stays
    // fully opaque throughout — fading a word in and out would hurt reading, and a buyer being able to
    // read "PROBLEM" is the whole point. At pulse 0 this is exactly the resting badge, so nothing that
    // renders a still frame (a screenshot, a phone with animation switched off) changes at all.
    val badgeFill = if (isProblem) {
        lerp(PhoneProofTheme.colors.fill(accent), accent, 0.22f * pulse)
    } else {
        PhoneProofTheme.colors.fill(accent)
    }
    val badgeOutline = if (isProblem) {
        lerp(PhoneProofTheme.colors.outline(accent), accent, 0.5f * pulse)
    } else {
        PhoneProofTheme.colors.outline(accent)
    }
    Row(
        modifier = modifier
            .background(badgeFill, RoundedCornerShape(6.dp))
            .border(1.dp, badgeOutline, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = outcome.glyph(),
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = outcome.label(),
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
    }
}

/**
 * Composable because the outcome colours now come from the active palette: green that reads on
 * near-black is far too pale on near-white, so each theme carries its own. [glyph] and [label] stay
 * plain functions — a tick is a tick in any theme.
 */
@Composable
@ReadOnlyComposable
fun CheckOutcome.accent(): Color = when (this) {
    CheckOutcome.PASS -> PhoneProofTheme.colors.pass
    CheckOutcome.CAUTION -> PhoneProofTheme.colors.caution
    CheckOutcome.FAIL -> PhoneProofTheme.colors.fail
    CheckOutcome.UNKNOWN -> PhoneProofTheme.colors.unknown
}

fun CheckOutcome.glyph(): String = when (this) {
    CheckOutcome.PASS -> "✓"
    CheckOutcome.CAUTION -> "!"
    CheckOutcome.FAIL -> "✕"
    CheckOutcome.UNKNOWN -> "?"
}

fun CheckOutcome.label(): String = when (this) {
    CheckOutcome.PASS -> "PASS"
    CheckOutcome.CAUTION -> "CHECK AGAIN"
    CheckOutcome.FAIL -> "PROBLEM"
    // "Can't tell" rather than "unknown": it names a limit of Android, not a failure of the
    // phone, and a buyer must not read it as a defect.
    CheckOutcome.UNKNOWN -> "CAN'T TELL"
}
