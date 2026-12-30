package com.example.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SonoraMonoFont: FontFamily = FontFamily(
    Font(resId = R.font.jetbrains_mono, weight = FontWeight.Normal)
)

/**
 * Registers every static 400-weight bundled `.ttf` truthfully as [FontWeight.Normal]
 * so Compose/Skia actually synthesizes crisp SemiBold / Bold / ExtraBold strokes when requested
 * on a [TextStyle] instead of silently rendering thin 400-weight glyphs.
 * Always pairs with bundled Cairo Arabic fallback for seamless bilingual titles & lyrics.
 */
private fun staticFontFamily(resId: Int): FontFamily = FontFamily(
    Font(resId = resId, weight = FontWeight.Normal),
    Font(resId = R.font.cairo, weight = FontWeight.Normal)
)

private fun cairoArabicFont(): FontFamily = FontFamily(
    Font(resId = R.font.cairo, weight = FontWeight.Normal)
)

private data class FontPairRes(
    val displayRes: Int,
    val bodyRes: Int
)

private fun FontPresetId.resPair(): FontPairRes = when (this) {
    // Bold, wide, softly-rounded geometric sans (double-story 'a', clean rounded corners)
    FontPresetId.ROUNDED_BOLD -> FontPairRes(R.font.rubik, R.font.lexend)
    FontPresetId.GOOGLE_SANS_FLEX -> FontPairRes(R.font.google_sans_flex, R.font.google_sans_flex)
    FontPresetId.UNBOUNDED_MANROPE -> FontPairRes(R.font.unbounded, R.font.manrope)
    FontPresetId.SYNE_INTER -> FontPairRes(R.font.syne, R.font.inter)
    FontPresetId.BRICOLAGE_DM_SANS -> FontPairRes(R.font.bricolage_grotesque, R.font.dm_sans)
    FontPresetId.OUTFIT -> FontPairRes(R.font.outfit, R.font.outfit)
    FontPresetId.SORA_FIGTREE -> FontPairRes(R.font.sora, R.font.figtree)
    FontPresetId.SPACE_GROTESK -> FontPairRes(R.font.space_grotesk, R.font.space_grotesk)
    FontPresetId.FRAUNCES_PLUS_JAKARTA -> FontPairRes(R.font.fraunces, R.font.plus_jakarta_sans)
    FontPresetId.URBANIST -> FontPairRes(R.font.urbanist, R.font.urbanist)
    FontPresetId.LEXEND_NUNITO -> FontPairRes(R.font.lexend, R.font.nunito)
}

fun sonoraPreviewDisplayFont(preset: FontPresetId): FontFamily =
    staticFontFamily(preset.resPair().displayRes)

fun sonoraPreviewBodyFont(preset: FontPresetId): FontFamily =
    staticFontFamily(preset.resPair().bodyRes)

fun sonoraArabicFallbackFont(): FontFamily = cairoArabicFont()

/**
 * Heavy heading weight (900 / Black) for page titles, tab names, and playlist names.
 * Note: all 30 bundled TTF files in `res/font/` are static OS/2=400 files without variable `fvar`
 * axes, so Compose/Skia synthesizes Black (900) from the 400-weight outlines.
 */
fun sonoraHeavyWeight(preset: FontPresetId): FontWeight = FontWeight.Black

/**
 * Builds the full Material 3 typography scale for any of the 11 bundled font collections.
 * Static TTFs are declared as Normal so Bold / ExtraBold / Black styles render with synthetic bold.
 */
fun sonoraTypography(
    preset: FontPresetId = FontPresetId.ROUNDED_BOLD,
    isRtl: Boolean = false,
    fontScaleFactor: Float = 1f
): Typography {
    val pair = preset.resPair()
    val isRoundedBold = preset == FontPresetId.ROUNDED_BOLD
    val displayFamily = if (isRtl) cairoArabicFont() else staticFontFamily(pair.displayRes)
    val bodyFamily = if (isRtl) cairoArabicFont() else staticFontFamily(pair.bodyRes)

    val headingWeight = if (isRoundedBold) FontWeight.ExtraBold else FontWeight.Bold
    val titleWeight = if (isRoundedBold) FontWeight.Bold else FontWeight.SemiBold
    val bodyWeight = if (isRoundedBold) FontWeight.Medium else FontWeight.Normal
    val labelWeight = if (isRoundedBold) FontWeight.Bold else FontWeight.SemiBold
    val s = fontScaleFactor.coerceIn(0.8f, 1.4f)

    return Typography(
        displayLarge = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Black, fontSize = (40f * s).sp, lineHeight = (46f * s).sp, letterSpacing = (-0.8f * s).sp),
        displayMedium = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = (36f * s).sp, lineHeight = (42f * s).sp, letterSpacing = (-0.3f * s).sp),
        displaySmall = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = (32f * s).sp, lineHeight = (38f * s).sp, letterSpacing = (-0.2f * s).sp),
        headlineLarge = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = (30f * s).sp, lineHeight = (36f * s).sp, letterSpacing = (-0.2f * s).sp),
        headlineMedium = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = (26f * s).sp, lineHeight = (32f * s).sp, letterSpacing = (-0.15f * s).sp),
        headlineSmall = TextStyle(fontFamily = displayFamily, fontWeight = titleWeight, fontSize = (22f * s).sp, lineHeight = (28f * s).sp),
        titleLarge = TextStyle(fontFamily = displayFamily, fontWeight = titleWeight, fontSize = (20f * s).sp, lineHeight = (26f * s).sp),
        titleMedium = TextStyle(fontFamily = bodyFamily, fontWeight = if (isRoundedBold) FontWeight.Bold else FontWeight.Medium, fontSize = (18f * s).sp, lineHeight = (24f * s).sp),
        titleSmall = TextStyle(fontFamily = bodyFamily, fontWeight = titleWeight, fontSize = (15f * s).sp, lineHeight = (20f * s).sp),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontWeight = bodyWeight, fontSize = (16f * s).sp, lineHeight = (22f * s).sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = bodyWeight, fontSize = (14f * s).sp, lineHeight = (20f * s).sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = bodyWeight, fontSize = (12f * s).sp, lineHeight = (16f * s).sp),
        labelLarge = TextStyle(fontFamily = bodyFamily, fontWeight = labelWeight, fontSize = (14f * s).sp, lineHeight = (20f * s).sp),
        labelMedium = TextStyle(fontFamily = bodyFamily, fontWeight = labelWeight, fontSize = (12f * s).sp, lineHeight = (16f * s).sp),
        labelSmall = TextStyle(fontFamily = bodyFamily, fontWeight = labelWeight, fontSize = (11f * s).sp, lineHeight = (14f * s).sp)
    )
}
