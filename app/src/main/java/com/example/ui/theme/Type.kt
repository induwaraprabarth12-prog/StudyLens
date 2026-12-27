package com.example.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.R

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val NotoSansSinhalaFamily = FontFamily(
    Font(R.font.noto_sans_sinhala, FontWeight.Normal),
    Font(R.font.noto_sans_sinhala, FontWeight.Medium),
    Font(R.font.noto_sans_sinhala, FontWeight.SemiBold),
    Font(R.font.noto_sans_sinhala, FontWeight.Bold),
)

val NotoSansTamilFamily = FontFamily(
    Font(R.font.noto_sans_tamil, FontWeight.Normal),
    Font(R.font.noto_sans_tamil, FontWeight.Medium),
    Font(R.font.noto_sans_tamil, FontWeight.SemiBold),
    Font(R.font.noto_sans_tamil, FontWeight.Bold),
)

val StudyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
    ),
)

private enum class ScriptRun {
    LATIN,
    SINHALA,
    TAMIL,
}

private fun Char.scriptRun(): ScriptRun = when (this.code) {
    in 0x0D80..0x0DFF, 0x200C, 0x200D -> ScriptRun.SINHALA
    in 0x0B80..0x0BFF -> ScriptRun.TAMIL
    else -> ScriptRun.LATIN
}

fun String.containsIndicScript(): Boolean = any {
    it.code in 0x0D80..0x0DFF || it.code in 0x0B80..0x0BFF
}

fun resolveInputFontFamily(text: String): FontFamily {
    val hasSinhala = text.any { it.code in 0x0D80..0x0DFF }
    val hasTamil = text.any { it.code in 0x0B80..0x0BFF }
    return when {
        hasSinhala && !hasTamil -> NotoSansSinhalaFamily
        hasTamil && !hasSinhala -> NotoSansTamilFamily
        hasSinhala && hasTamil -> FontFamily.Default
        else -> InterFamily
    }
}

private fun appendScriptStyled(
    builder: AnnotatedString.Builder,
    segment: String,
    bold: Boolean,
    baseWeight: FontWeight?,
) {
    if (segment.isEmpty()) return
    var start = 0
    while (start < segment.length) {
        val currentScript = segment[start].scriptRun()
        var end = start + 1
        while (end < segment.length) {
            val ch = segment[end]
            // Keep ZWJ/ZWNJ glued to Sinhala/Tamil shaping runs and avoid splitting spaces mid-run
            val nextScript = if (ch == ' ' || ch == '\u200D' || ch == '\u200C') {
                currentScript
            } else {
                ch.scriptRun()
            }
            if (nextScript != currentScript) break
            end++
        }
        val chunk = segment.substring(start, end)
        val fontFamily = when (currentScript) {
            ScriptRun.SINHALA -> NotoSansSinhalaFamily
            ScriptRun.TAMIL -> NotoSansTamilFamily
            ScriptRun.LATIN -> null
        }
        val weight = if (bold) FontWeight.SemiBold else baseWeight
        if (fontFamily != null || bold) {
            builder.pushStyle(SpanStyle(fontFamily = fontFamily, fontWeight = weight))
            builder.append(chunk)
            builder.pop()
        } else {
            builder.append(chunk)
        }
        start = end
    }
}

fun buildMultilingualAnnotatedString(
    text: String,
    baseWeight: FontWeight? = null,
    parseBoldMarkers: Boolean = false,
): AnnotatedString = buildAnnotatedString {
    if (!parseBoldMarkers || !text.contains("**")) {
        appendScriptStyled(this, text, bold = false, baseWeight = baseWeight)
        return@buildAnnotatedString
    }
    var idx = 0
    var inBold = false
    while (idx < text.length) {
        val marker = text.indexOf("**", startIndex = idx)
        if (marker == -1) {
            appendScriptStyled(this, text.substring(idx), bold = inBold, baseWeight = baseWeight)
            break
        }
        if (marker > idx) {
            appendScriptStyled(this, text.substring(idx, marker), bold = inBold, baseWeight = baseWeight)
        }
        inBold = !inBold
        idx = marker + 2
    }
}

/**
 * Renders Unicode text with automatic script-aware Noto Sans Sinhala / Noto Sans Tamil
 * font spans and extra line height so Sinhala/Tamil vowel signs never clip vertically.
 */
@Composable
fun MultilingualText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    parseBoldMarkers: Boolean = false,
) {
    val hasIndic = remember(text) { text.containsIndicScript() }
    val annotated = remember(text, style.fontWeight, parseBoldMarkers) {
        buildMultilingualAnnotatedString(
            text = text,
            baseWeight = style.fontWeight,
            parseBoldMarkers = parseBoldMarkers,
        )
    }
    val adjustedStyle = if (hasIndic && style.lineHeight.isSp) {
        style.copy(
            lineHeight = (style.lineHeight.value + 5f).sp,
            letterSpacing = 0.sp,
        )
    } else {
        style
    }

    Text(
        text = annotated,
        modifier = modifier,
        color = color,
        style = adjustedStyle,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
    )
}
