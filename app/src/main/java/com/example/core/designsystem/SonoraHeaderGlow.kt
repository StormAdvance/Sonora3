package com.example.core.designsystem

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

/**
 * Callback allowing any main page title (Home, Library, Search, etc.) to toggle the
 * corner light bulb glow on long press (Task 10).
 */
val LocalSonoraToggleGlow = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Edge-to-edge top-left tonal accent glow drawn in perceptual stops behind
 * main page titles, extending smoothly under the status bar and fading out as the user scrolls.
 */
@Composable
fun SonoraTopLeftGlowBackdrop(
    collapseProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    headerHeight: Dp = 360.dp
) {
    val tokens = SonoraTheme.tokens
    val glowColor = tokens.headerGlowColor
    val isDark = tokens.isDark

    val colorStops = remember(glowColor, isDark) {
        val centerAlpha = if (isDark) 0.90f else 0.85f
        val midAlpha = if (isDark) 0.50f else 0.45f
        arrayOf(
            0.0f to glowColor.copy(alpha = centerAlpha),
            0.5f to glowColor.copy(alpha = midAlpha),
            1.0f to glowColor.copy(alpha = 0f)
        )
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val glowHeight = maxOf(maxWidth * 0.90f, headerHeight)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(glowHeight)
                .graphicsLayer {
                    val p = collapseProgressProvider().coerceIn(0f, 1f)
                    alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                    translationY = -p * size.height * 0.25f
                }
        ) {
            val radius = size.width * 0.90f
            val center = Offset.Zero
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = colorStops,
                    center = center,
                    radius = radius
                )
            )
        }
    }
}

/**
 * Collapsing left-aligned main page header (40sp weight 900 title scaled by user font setting,
 * tight letter spacing, tonal color with guaranteed >= 4.5:1 contrast in light and dark modes).
 * Long-pressing the title toggles the corner light bulb glow (Task 10).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraMainPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    collapseProgress: Float = 0f,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val tokens = SonoraTheme.tokens
    val fontScale = LocalSonoraFontScale.current
    val toggleGlow = LocalSonoraToggleGlow.current
    val haptic = LocalHapticFeedback.current
    val p = collapseProgress.coerceIn(0f, 1f)
    val fontSize = (lerp(40.dp, 24.dp, p).value * fontScale).sp
    val heavyWeight = sonoraHeavyWeight(tokens.themeConfig.fontPreset)
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current
    val verticalGap = with(density) { lerp(14.dp, 4.dp, p) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topInset + 8.dp, start = 20.dp, end = 16.dp, bottom = verticalGap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val titleInteraction = remember { MutableInteractionSource() }
            Text(
                text = title,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.08f,
                    fontWeight = heavyWeight,
                    letterSpacing = (-1.1 + 0.7 * p).sp
                ),
                color = tokens.headerTitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (toggleGlow != null) {
                            Modifier.combinedClickable(
                                interactionSource = titleInteraction,
                                indication = null,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleGlow()
                                }
                            )
                        } else {
                            Modifier
                        }
                    )
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
        if (!subtitle.isNullOrBlank() && p < 0.85f) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.headerTitleColor.copy(alpha = (0.72f * (1f - p * 1.2f)).coerceIn(0f, 0.72f)),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * Convenience container placing [SonoraTopLeftGlowBackdrop] edge-to-edge behind screen content.
 */
@Composable
fun SonoraGlowPageFrame(
    collapseProgressProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .sonoraAmbientBackground()
    ) {
        SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = collapseProgressProvider,
            modifier = Modifier.align(Alignment.TopStart)
        )
        content()
    }
}

/**
 * Single app-level ambient light bulb glow overlay (Task 10):
 * - Drawn ABOVE content & song cards (below dialogs/sheets), zero touches, zero semantics, no visible bulb.
 * - Fixed while scrolling, ~20% screen reach fading with zero hard edge.
 * - 3 inverse-square-like radial gradients (hot core, mid bloom, wide spill) anchored just outside top-left.
 * - Uses BlendMode.Screen in dark mode / faint BlendMode.SoftLight in light mode; NO RenderEffect blur.
 * - Brushes cached in drawWithCache (rebuilt ONLY on color/size change); alpha & scale read ONLY in graphicsLayer.
 * - Song change sequence: wait 250ms -> switch off 450ms (ease-in, radius shrinks) -> dark 180ms
 *   -> switch on new color 600ms with a single soft filament flicker & slight overshoot.
 *   Rapid skips cancel and restart from current brightness; only the final color lights; no blink if color unchanged.
 * - ±3% slow breathing while playing (steady & dimmer when paused); optional warm night light tint.
 * - Respects glowEnabled, glowIntensity, glowSize, glowBreathing, reduceMotion, battery saver, and lifecycle pause.
 */
@Composable
fun SonoraCornerLightBulbOverlay(
    trackKey: Any?,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isDark: Boolean = SonoraTheme.tokens.isDark,
    reduceMotion: Boolean = SonoraTheme.tokens.motion.reduceMotion,
    enabled: Boolean = true,
    intensity: Float = 0.85f,
    sizeScale: Float = 1.0f,
    breathingEnabled: Boolean = true,
    warmNightLight: Boolean = false,
    isPlaying: Boolean = true
) {
    if (!enabled) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isBatterySaver = remember(context, isResumed) {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isPowerSaveMode == true
        }.getOrDefault(false)
    }

    val effectiveTargetColor = remember(accentColor, warmNightLight) {
        if (warmNightLight) lerp(accentColor, Color(0xFFFFC178), 0.42f) else accentColor
    }

    var displayedColor by remember { mutableStateOf(effectiveTargetColor) }
    var lastTrackKey by remember { mutableStateOf(trackKey) }
    val brightness = remember { Animatable(1f) }
    val radiusFactor = remember { Animatable(1f) }

    val allowMotion = !reduceMotion && !isBatterySaver && isResumed

    LaunchedEffect(trackKey, effectiveTargetColor, allowMotion) {
        val songChanged = trackKey != null && lastTrackKey != null && trackKey != lastTrackKey
        lastTrackKey = trackKey

        // No animation if the resolved color did not change.
        if (effectiveTargetColor == displayedColor && brightness.value >= 0.99f) {
            return@LaunchedEffect
        }

        if (!allowMotion) {
            displayedColor = effectiveTargetColor
            brightness.snapTo(1f)
            radiusFactor.snapTo(1f)
            return@LaunchedEffect
        }

        if (songChanged && effectiveTargetColor != displayedColor) {
            // 1. Wait 250ms before switching off the previous color.
            delay(250L)
            // 2. Switch off over 450ms (brightness -> 0, radius shrinks, ease-in).
            val startOff = brightness.value.coerceIn(0f, 1.1f)
            val offDuration = (450f * startOff.coerceAtLeast(0.25f)).toInt()
            brightness.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = offDuration, easing = FastOutLinearInEasing)
            )
            radiusFactor.snapTo(0.62f)
            // 3. Dark hold for 180ms.
            delay(180L)
            // 4. Switch on new color over 600ms with a single soft filament flicker & slight overshoot.
            displayedColor = effectiveTargetColor
            brightness.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 600
                    0.00f at 0
                    0.52f at 140
                    0.34f at 210 // single soft filament dip
                    1.08f at 440 // slight overshoot
                    1.00f at 600
                }
            )
            radiusFactor.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 280
                    0.82f at 0
                    1.04f at 160
                    1.00f at 280
                }
            )
        } else {
            displayedColor = effectiveTargetColor
            if (brightness.value < 0.99f) {
                brightness.animateTo(1f, tween(280))
            }
            if (radiusFactor.value < 0.99f) {
                radiusFactor.animateTo(1f, tween(280))
            }
        }
    }

    // ±3% slow breathing while playing; steady & dimmer when paused. Stops when paused/backgrounded/battery saver.
    val shouldBreathe = breathingEnabled && isPlaying && allowMotion
    val breathScale: () -> Float = if (shouldBreathe) {
        val infinite = rememberInfiniteTransition(label = "bulb_breath")
        val breathState = infinite.animateFloat(
            initialValue = 0.97f,
            targetValue = 1.03f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bulb_breath_val"
        )
        remember(breathState) { { breathState.value } }
    } else {
        val pausedDim = if (isPlaying) 1f else 0.72f
        remember(pausedDim) { { pausedDim } }
    }

    val coreColor = remember(displayedColor, isDark) {
        if (isDark) SonoraColorEngine.toneColor(displayedColor, tone = 82f, chromaScale = 1.15f)
        else SonoraColorEngine.toneColor(displayedColor, tone = 74f, chromaScale = 1.25f)
    }
    val bloomColor = remember(displayedColor, isDark) {
        if (isDark) SonoraColorEngine.toneColor(displayedColor, tone = 56f, chromaScale = 1.22f)
        else SonoraColorEngine.toneColor(displayedColor, tone = 66f, chromaScale = 1.18f)
    }
    val spillColor = remember(displayedColor, isDark) {
        if (isDark) SonoraColorEngine.toneColor(displayedColor, tone = 42f, chromaScale = 1.15f)
        else SonoraColorEngine.toneColor(displayedColor, tone = 60f, chromaScale = 1.12f)
    }

    val blendMode = if (isDark) BlendMode.Screen else BlendMode.Softlight
    val baseStrength = (if (isDark) 1f else 0.52f) * intensity.coerceIn(0f, 1.5f)
    val clampedSize = sizeScale.coerceIn(0.6f, 1.6f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val b = brightness.value.coerceIn(0f, 1.12f)
                    val breath = breathScale()
                    val rScale = (0.68f + 0.32f * b) * radiusFactor.value
                    alpha = (b * baseStrength * breath).coerceIn(0f, 1f)
                    scaleX = rScale
                    scaleY = rScale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .drawWithCache {
                    // Anchor just outside the top-left corner so there is zero visible bulb shape.
                    val reach = (maxOf(size.height * 0.24f, size.width * 0.42f)) * clampedSize
                    val origin = Offset(-reach * 0.08f, -reach * 0.08f)

                    // 3 inverse-square-like radial gradients: hot core, mid bloom, wide spill.
                    val coreRadius = reach * 0.46f
                    val bloomRadius = reach * 0.92f
                    val spillRadius = reach * 1.48f

                    val coreBrush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to Color.White.copy(alpha = if (isDark) 0.28f else 0.22f),
                            0.18f to coreColor.copy(alpha = if (isDark) 0.50f else 0.38f),
                            0.45f to coreColor.copy(alpha = if (isDark) 0.16f else 0.12f),
                            0.78f to coreColor.copy(alpha = 0.03f),
                            1.00f to Color.Transparent
                        ),
                        center = origin,
                        radius = coreRadius
                    )
                    val bloomBrush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to bloomColor.copy(alpha = if (isDark) 0.34f else 0.26f),
                            0.25f to bloomColor.copy(alpha = if (isDark) 0.18f else 0.14f),
                            0.55f to bloomColor.copy(alpha = if (isDark) 0.06f else 0.05f),
                            0.84f to bloomColor.copy(alpha = 0.015f),
                            1.00f to Color.Transparent
                        ),
                        center = origin,
                        radius = bloomRadius
                    )
                    val spillBrush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to spillColor.copy(alpha = if (isDark) 0.20f else 0.14f),
                            0.30f to spillColor.copy(alpha = if (isDark) 0.09f else 0.06f),
                            0.62f to spillColor.copy(alpha = 0.025f),
                            1.00f to Color.Transparent
                        ),
                        center = origin,
                        radius = spillRadius
                    )

                    onDrawBehind {
                        drawCircle(brush = spillBrush, radius = spillRadius, center = origin, blendMode = blendMode)
                        drawCircle(brush = bloomBrush, radius = bloomRadius, center = origin, blendMode = blendMode)
                        drawCircle(brush = coreBrush, radius = coreRadius, center = origin, blendMode = blendMode)
                    }
                }
        )
    }
}

/**
 * Retained as a lightweight no-op so no flat shadow band ever cuts across scrolled content.
 * Ambient top-left depth is rendered by [SonoraCornerLightBulbOverlay].
 */
@Composable
fun SonoraListTopShadow(
    scrollProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    height: Dp = 0.dp,
    baseColor: Color = SonoraTheme.tokens.flatBackgroundColor,
    accentTint: Color = MaterialTheme.colorScheme.primary
) {
    // Intentionally empty — replaced by SonoraCornerLightBulbOverlay above layers.
}

/**
 * Returns a 0..1 scroll progress provider for [LazyListState].
 */
fun androidx.compose.foundation.lazy.LazyListState.topShadowProgressProvider(
    fadeDistancePx: Float = 64f
): () -> Float = {
    if (firstVisibleItemIndex > 0) 1f
    else (firstVisibleItemScrollOffset / fadeDistancePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
}
