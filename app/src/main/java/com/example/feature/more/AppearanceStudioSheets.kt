package com.example.feature.more

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import com.example.core.designsystem.LocalSonoraBackdrop
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.LocalSonoraSky
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.skydoves.cloudy.rememberSky
import com.skydoves.cloudy.sky
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import com.example.core.designsystem.AlbumArtGestureAction
import com.example.core.designsystem.AmbientEffectId
import com.example.core.designsystem.BackgroundStyleId
import com.example.core.designsystem.ElementShapeConfig
import com.example.core.designsystem.FontPresetId
import com.example.core.designsystem.GestureConfig
import com.example.core.designsystem.GlassConfig
import com.example.core.designsystem.GlassStyle
import com.example.core.designsystem.GlassSurface
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.ProgressBarStyleId
import com.example.core.designsystem.ShapeChoice
import com.example.core.designsystem.ShapePresetId
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraAnimatedBackground
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.TrackTransitionId
import com.example.core.designsystem.VibrantPaletteChoice
import com.example.core.designsystem.glassFallbackExplanation
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.sonoraPreviewBodyFont
import com.example.core.designsystem.sonoraPreviewDisplayFont
import com.example.core.library.tags.MultiValueConfig
import com.example.feature.player.SonoraProgressBar
import com.example.feature.player.applyTrackTransition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassStudioSheet(
    current: GlassConfig,
    onUpdate: (GlassConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val apiLevel = SonoraTheme.tokens.apiLevel
    val styles = GlassStyle.entries
    val initialIndex = remember { styles.indexOf(current.style).coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { styles.size })
    val scope = rememberCoroutineScope()

    // Dedicated local backdrop strictly behind the preview cards so glass never samples itself.
    val previewHaze = rememberHazeState()
    val previewBackdrop = rememberLayerBackdrop()
    val previewSky = rememberSky()

    val infinite = rememberInfiniteTransition(label = "glass_preview_motion")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glass_preview_phase"
    )

    val activeStyle = styles[pagerState.currentPage]
    val fallbackNote = glassFallbackExplanation(activeStyle, apiLevel)

    LaunchedEffect(current.style) {
        val target = styles.indexOf(current.style)
        if (target >= 0 && target != pagerState.currentPage) {
            pagerState.animateScrollToPage(target)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("Glass & blur", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Swipe cards to compare styles live over moving color.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Full-width swipeable stage: animated artwork lives STRICTLY behind the glass cards.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(212.dp)
            ) {
                // Background layer recorded into previewBackdrop, previewSky, and previewHaze
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(previewBackdrop)
                        .sky(previewSky)
                        .hazeSource(previewHaze)
                ) {
                    val w = size.width
                    val h = size.height
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF1A103D),
                                Color(0xFF0E3B5E),
                                Color(0xFF42124D)
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                    )
                    // Bold diagonal ribbons for unmistakable refraction & lens distortion
                    val stripeCount = 7
                    for (i in 0 until stripeCount) {
                        val shift = ((phase / (2f * PI.toFloat())) * w * 0.4f)
                        val x = ((i * w / stripeCount) + shift) % (w + 120f) - 60f
                        val c = when (i % 4) {
                            0 -> Color(0xFFFF5E7E)
                            1 -> Color(0xFFFFC145)
                            2 -> Color(0xFF39E5B6)
                            else -> Color(0xFF7B61FF)
                        }
                        drawLine(
                            color = c.copy(alpha = 0.78f),
                            start = Offset(x, 0f),
                            end = Offset(x - h * 0.45f, h),
                            strokeWidth = 26f
                        )
                    }
                    // Moving vivid orbs
                    drawCircle(
                        color = Color(0xFFFF4D6D).copy(alpha = 0.90f),
                        radius = h * 0.42f,
                        center = Offset(
                            x = w * (0.28f + 0.14f * cos(phase)),
                            y = h * (0.42f + 0.22f * sin(phase))
                        )
                    )
                    drawCircle(
                        color = Color(0xFF00E5FF).copy(alpha = 0.85f),
                        radius = h * 0.36f,
                        center = Offset(
                            x = w * (0.72f + 0.12f * sin(phase * 1.15f)),
                            y = h * (0.56f + 0.20f * cos(phase * 0.9f))
                        )
                    )
                    drawCircle(
                        color = Color(0xFFFFD166).copy(alpha = 0.85f),
                        radius = h * 0.26f,
                        center = Offset(
                            x = w * (0.52f + 0.20f * sin(phase * 0.8f)),
                            y = h * (0.26f + 0.18f * cos(phase * 1.3f))
                        )
                    )
                }

                // Foreground glass cards sample the dedicated background layer above.
                CompositionLocalProvider(
                    LocalSonoraHazeState provides previewHaze,
                    LocalSonoraBackdrop provides previewBackdrop,
                    LocalSonoraSky provides previewSky
                ) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        pageSpacing = 14.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .align(Alignment.Center)
                    ) { page ->
                        val style = styles[page]
                        val isSelected = current.style == style
                        GlassSurface(
                            shape = RoundedCornerShape(28.dp),
                            config = current.copy(style = style),
                            tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            allowLens = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                                .clickable { onUpdate(current.copy(style = style)) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = if (isSelected) "Active" else "Tap to use",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pager dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                styles.forEachIndexed { idx, style ->
                    val isPage = idx == pagerState.currentPage
                    val isSel = style == current.style
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(7.dp)
                            .width(if (isPage) 22.dp else 7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSel -> MaterialTheme.colorScheme.primary
                                    isPage -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                                onUpdate(current.copy(style = style))
                            }
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (fallbackNote != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            fallbackNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (activeStyle != current.style) {
                    Button(
                        onClick = { onUpdate(current.copy(style = activeStyle)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Apply ${activeStyle.label}")
                    }
                }

                if (current.style != GlassStyle.SOLID_TONAL) {
                    Text("Blur radius: ${current.radiusDp.toInt()} dp", style = MaterialTheme.typography.labelLarge)
                    Slider(current.radiusDp, { onUpdate(current.copy(radiusDp = it)) }, valueRange = 4f..40f)
                    Text("Tint opacity: ${(current.tintAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(current.tintAlpha, { onUpdate(current.copy(tintAlpha = it)) }, valueRange = 0.12f..0.95f)
                }
                if (current.style.supportsNoise) {
                    Text("Grain / noise: ${(current.noiseAmount * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(current.noiseAmount, { onUpdate(current.copy(noiseAmount = it)) }, valueRange = 0f..0.22f)
                }

                Spacer(modifier = Modifier.height(4.dp))
                styles.forEachIndexed { idx, style ->
                    val selected = current.style == style
                    Surface(
                        shape = segmentedCardShape(idx, styles.size, 20.dp, 6.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        onClick = {
                            onUpdate(current.copy(style = style))
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(style.label, style = MaterialTheme.typography.titleSmall)
                                Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ColorsAndMotionStudioSheet(
    config: ThemeConfig,
    onUpdate: ((ThemeConfig) -> ThemeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)
        val cs = MaterialTheme.colorScheme
        Scaffold(
            containerColor = cs.background,
            topBar = {
                TopAppBar(
                    title = { Text("Colors, backgrounds & motion", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background)
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Section 1: Colors
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Colors", style = MaterialTheme.typography.titleMedium)
                        Text("Theme mode", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = config.themeMode == mode,
                                    onClick = { onUpdate { it.copy(themeMode = mode) } },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                    label = { Text(mode.label, maxLines = 1) }
                                )
                            }
                        }

                        Text("Color palette energy", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            VibrantPaletteChoice.entries.forEachIndexed { idx, choice ->
                                SegmentedButton(
                                    selected = config.paletteChoice == choice,
                                    onClick = { onUpdate { it.copy(paletteChoice = choice) } },
                                    shape = SegmentedButtonDefaults.itemShape(idx, VibrantPaletteChoice.entries.size),
                                    label = { Text(choice.label, maxLines = 1) }
                                )
                            }
                        }

                        Text("Expressive Now Playing tint", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        Text("Saturation: ${(config.expressiveBgSaturation * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = config.expressiveBgSaturation,
                            onValueChange = { v -> onUpdate { it.copy(expressiveBgSaturation = v) } },
                            valueRange = 0.2f..1f
                        )
                        Text("Brightness: ${(config.expressiveBgBrightness * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = config.expressiveBgBrightness,
                            onValueChange = { v -> onUpdate { it.copy(expressiveBgBrightness = v) } },
                            valueRange = 0.25f..0.95f
                        )
                        Text("Color strength: ${(config.expressiveBgStrength * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = config.expressiveBgStrength,
                            onValueChange = { v -> onUpdate { it.copy(expressiveBgStrength = v) } },
                            valueRange = 0.2f..1f
                        )
                    }
                }

                // Section 2: Now Playing background (ONE live animated preview; all thumbnails static)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Now Playing background (${BackgroundStyleId.entries.size} styles)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(22.dp))
                        ) {
                            SonoraAnimatedBackground(
                                style = config.backgroundStyle,
                                intensity = config.backgroundIntensity,
                                speed = config.backgroundSpeed,
                                active = true
                            )
                            Surface(
                                shape = CircleShape,
                                color = cs.surface.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "${config.backgroundStyle.label} • ${config.backgroundStyle.subtitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BackgroundStyleId.entries.forEach { bg ->
                                val selected = config.backgroundStyle == bg
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .width(90.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onUpdate { it.copy(backgroundStyle = bg) } }
                                        .padding(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) cs.primary else cs.outlineVariant,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        // All thumbnails stay static so only the main preview animates.
                                        SonoraAnimatedBackground(
                                            style = bg,
                                            intensity = config.backgroundIntensity,
                                            speed = config.backgroundSpeed,
                                            active = false
                                        )
                                        if (selected) {
                                            Surface(
                                                shape = CircleShape,
                                                color = cs.primary,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(18.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = cs.onPrimary,
                                                    modifier = Modifier.padding(2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = bg.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) cs.primary else cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Text(
                            "Intensity: ${(config.backgroundIntensity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = config.backgroundIntensity,
                            onValueChange = { v -> onUpdate { it.copy(backgroundIntensity = v) } },
                            valueRange = 0f..1f
                        )
                        Text(
                            "Speed: ${String.format("%.2f", config.backgroundSpeed)}×",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = config.backgroundSpeed,
                            onValueChange = { v -> onUpdate { it.copy(backgroundSpeed = v) } },
                            valueRange = 0.2f..2f
                        )
                    }
                }

                // Section 3: Track transition
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Track transition", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TrackTransitionId.entries.forEach { tr ->
                                FilterChip(
                                    selected = config.trackTransition == tr,
                                    onClick = { onUpdate { it.copy(trackTransition = tr) } },
                                    label = { Text(tr.label) }
                                )
                            }
                        }
                        TrackTransitionLivePreview(transition = config.trackTransition, reduceMotion = config.reduceMotion)
                    }
                }

                // Section 4: Motion & Audio-reactive artwork
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Motion & audio-reactive art", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Reduce motion", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Minimizes transitions, spinning visuals, and animated backgrounds.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.reduceMotion,
                                onCheckedChange = { enabled -> onUpdate { it.copy(reduceMotion = enabled) } }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Audio-reactive album art", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Pulses cover art softly from playback audio. Automatically off when paused, bypassed, or reduce motion is on.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.artReactiveEnabled,
                                onCheckedChange = { enabled -> onUpdate { it.copy(artReactiveEnabled = enabled) } }
                            )
                        }
                        if (config.artReactiveEnabled) {
                            Text(
                                "Pulse intensity: ${(config.artReactiveIntensity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = config.artReactiveIntensity,
                                onValueChange = { v -> onUpdate { it.copy(artReactiveIntensity = v) } },
                                valueRange = 0f..1f
                            )
                            Text(
                                "Response: ${if (config.artReactiveBassBalance >= 0.65f) "Bass focus" else if (config.artReactiveBassBalance <= 0.35f) "Loudness focus" else "Balanced"} (${(config.artReactiveBassBalance * 100).toInt()}% bass)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = config.artReactiveBassBalance,
                                onValueChange = { v -> onUpdate { it.copy(artReactiveBassBalance = v) } },
                                valueRange = 0f..1f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackTransitionLivePreview(
    transition: TrackTransitionId,
    reduceMotion: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    var replayKey by remember { mutableStateOf(0) }
    var lastRandom by remember { mutableStateOf<TrackTransitionId?>(null) }
    val resolved = remember(transition, replayKey) {
        if (transition == TrackTransitionId.RANDOM) {
            com.example.feature.player.pickNextRandomTransition(lastRandom).also { lastRandom = it }
        } else {
            transition
        }
    }
    LaunchedEffect(transition, replayKey, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween<Float>(520, easing = FastOutSlowInEasing))
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainer,
        onClick = { replayKey++ },
        modifier = Modifier.fillMaxWidth().height(92.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(60.dp),
                contentAlignment = Alignment.Center
            ) {
                val p = progress.value
                val outgoingZ = if (resolved == TrackTransitionId.CARD_TOSS) 1f else 0f
                val incomingZ = if (resolved == TrackTransitionId.CARD_TOSS) 0f else 1f
                // Outgoing cover
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .zIndex(outgoingZ)
                        .graphicsLayer {
                            applyTrackTransition(
                                style = resolved,
                                offset = p,
                                isIncoming = false,
                                stageWidth = 58.dp.toPx()
                            )
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(cs.secondary, cs.tertiary)))
                )
                // Incoming cover
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .zIndex(incomingZ)
                        .graphicsLayer {
                            applyTrackTransition(
                                style = resolved,
                                offset = p - 1f,
                                isIncoming = true,
                                stageWidth = 58.dp.toPx()
                            )
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(cs.primary, cs.primaryContainer))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = cs.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${transition.label} preview",
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface
                )
                Text(
                    text = if (reduceMotion) "Reduce motion is enabled" else "Tap to replay animation",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Replay transition preview",
                tint = cs.primary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontsStudioSheet(
    current: FontPresetId,
    onSelect: (FontPresetId) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Typography (${FontPresetId.entries.size} collections)", style = MaterialTheme.typography.headlineSmall)
            Text("Pick your preferred display and body font pairing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            FontPresetId.entries.forEachIndexed { idx, preset ->
                val selected = preset == current
                val disp = remember(preset) { sonoraPreviewDisplayFont(preset) }
                val body = remember(preset) { sonoraPreviewBodyFont(preset) }
                Surface(
                    shape = segmentedCardShape(idx, FontPresetId.entries.size, 22.dp, 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onSelect(preset) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(preset.label, style = MaterialTheme.typography.titleLarge.copy(fontFamily = disp))
                            Text("${preset.displayLabel} · ${preset.bodyLabel} · 03:45", style = MaterialTheme.typography.bodySmall.copy(fontFamily = body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShapesStudioSheet(
    current: ElementShapeConfig,
    onUpdate: (ElementShapeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resolved = current.resolved()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Element shapes (24 shapes · 10 mixed presets)", style = MaterialTheme.typography.headlineSmall)

            // Live preview strip showing all 7 element roles
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    ShapePreviewBadge("List", resolved.listArt)
                    ShapePreviewBadge("NP Art", resolved.nowPlayingArt)
                    ShapePreviewBadge("Play", resolved.playButton, icon = Icons.Rounded.PlayArrow)
                    ShapePreviewBadge("Skip", resolved.skipButtons)
                    ShapePreviewBadge("Search", resolved.searchButton, icon = Icons.Rounded.Search)
                }
            }

            Text("Presets", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShapePresetId.entries.forEach { preset ->
                    FilterChip(
                        selected = current.preset == preset,
                        onClick = { onUpdate(current.copy(preset = preset).resolved()) },
                        label = { Text(preset.label) }
                    )
                }
            }
            Text(
                text = current.preset.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (current.preset == ShapePresetId.CUSTOM) {
                ShapeTargetPicker("List artwork", resolved.listArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, listArt = it)) }
                ShapeTargetPicker("Grid artwork", resolved.gridArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, gridArt = it)) }
                ShapeTargetPicker("Now Playing art", resolved.nowPlayingArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, nowPlayingArt = it)) }
                ShapeTargetPicker("Play button", resolved.playButton) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, playButton = it)) }
                ShapeTargetPicker("Skip buttons", resolved.skipButtons) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, skipButtons = it)) }
                ShapeTargetPicker("Mini player art", resolved.miniPlayerArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, miniPlayerArt = it)) }
                ShapeTargetPicker("Search button", resolved.searchButton) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, searchButton = it)) }
            }
        }
    }
}

@Composable
private fun ShapePreviewBadge(label: String, choice: ShapeChoice, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    val shape = remember(choice) { SonoraExpressiveShapes.shapeFor(choice) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier.size(46.dp).clip(shape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            else Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ShapeTargetPicker(title: String, selected: ShapeChoice, onPick: (ShapeChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$title · ${selected.label}", style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShapeChoice.entries.forEach { choice ->
                val shape = remember(choice) { SonoraExpressiveShapes.shapeFor(choice) }
                val isSel = choice == selected
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(shape)
                            .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(if (isSel) 2.dp else 0.dp, if (isSel) MaterialTheme.colorScheme.onPrimary else Color.Transparent, shape)
                            .clickable { onPick(choice) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSel) Icon(Icons.Rounded.Check, contentDescription = choice.label, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        choice.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingDesignsSheet(
    current: NowPlayingDesignId,
    onSelect: (NowPlayingDesignId) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Now Playing designs (${NowPlayingDesignId.entries.size})", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Each design uses its own dedicated layout. Tap to apply live.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NowPlayingDesignId.entries.forEachIndexed { idx, design ->
                val selected = design == current
                Surface(
                    shape = segmentedCardShape(idx, NowPlayingDesignId.entries.size, 22.dp, 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onSelect(design) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NowPlayingMiniPreview(design = design, selected = selected)
                        Column(Modifier.weight(1f)) {
                            Text(design.label, style = MaterialTheme.typography.titleMedium)
                            Text(design.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingMiniPreview(design: NowPlayingDesignId, selected: Boolean) {
    val bg = if (design == NowPlayingDesignId.EXPRESSIVE) Color(0xFF0D595C)
    else if (selected) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = if (design == NowPlayingDesignId.EXPRESSIVE) Color.White else MaterialTheme.colorScheme.primary
    val muted = if (design == NowPlayingDesignId.EXPRESSIVE) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)

    Box(
        modifier = Modifier
            .width(56.dp)
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(14.dp))
            .padding(6.dp)
    ) {
        when (design) {
            NowPlayingDesignId.EXPRESSIVE -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(34.dp).clip(SonoraExpressiveShapes.ExpressiveWaistShape).background(Color(0xFF28A49E)))
                    Box(Modifier.fillMaxWidth(0.7f).height(4.dp).clip(CircleShape).background(fg))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).height(11.dp).clip(CircleShape).background(fg))
                        Box(Modifier.size(11.dp).clip(SonoraExpressiveShapes.Cookie9Shape).background(muted))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(SonoraExpressiveShapes.Cookie9Shape).background(muted))
                        Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(muted))
                    }
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(muted))
                }
            }
            NowPlayingDesignId.MINIMAL -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(fg.copy(alpha = 0.5f)))
                    Box(Modifier.fillMaxWidth(0.6f).height(3.dp).background(muted))
                    Box(Modifier.size(14.dp).clip(CircleShape).background(fg))
                }
            }
            NowPlayingDesignId.FULL_COVER -> {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.45f))) {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(4.dp)) {
                        Box(Modifier.align(Alignment.Center).fillMaxWidth(0.7f).height(8.dp).clip(CircleShape).background(Color.White))
                    }
                }
            }
            NowPlayingDesignId.VINYL_TURNTABLE -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF1A1A1F)), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(fg))
                    }
                    Box(Modifier.fillMaxWidth(0.7f).height(3.dp).background(muted))
                    Box(Modifier.size(14.dp).clip(CircleShape).background(fg))
                }
            }
            NowPlayingDesignId.CASSETTE -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF1E1E24)).padding(4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(fg))
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(muted))
                        Box(Modifier.size(10.dp).clip(CircleShape).background(fg))
                    }
                    Box(Modifier.fillMaxWidth(0.8f).height(8.dp).clip(CircleShape).background(fg))
                }
            }
            NowPlayingDesignId.CARD_STACK -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(muted))
                        Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.7f)))
                    }
                    Box(Modifier.fillMaxWidth(0.7f).height(8.dp).clip(CircleShape).background(fg))
                }
            }
            NowPlayingDesignId.BIG_TYPOGRAPHY -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(fg))
                        Box(Modifier.width(18.dp).height(4.dp).background(muted))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.fillMaxWidth().height(6.dp).background(fg))
                        Box(Modifier.fillMaxWidth(0.75f).height(6.dp).background(fg))
                    }
                    Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(muted))
                }
            }
            NowPlayingDesignId.GESTURE_ONLY -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(34.dp).clip(SonoraExpressiveShapes.Cookie9Shape).background(fg.copy(alpha = 0.75f)))
                    Box(Modifier.fillMaxWidth(0.7f).height(3.dp).background(muted))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(muted))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AmbientEffectsStudioSheet(
    enabled: Boolean,
    config: ThemeConfig,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdate: ((ThemeConfig) -> ThemeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeEffects = config.effectiveAmbientEffects
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ambient effects (up to 3)", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Stack up to 3 effects across Home, Library & Now Playing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = enabled, onCheckedChange = onToggleEnabled)
            }

            // Live preview box showing all active stacked effects with live density & speed
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth().height(156.dp)
            ) {
                Box(Modifier.fillMaxSize()) {
                    SonoraAmbientParticles(
                        enabled = true,
                        isPreview = true,
                        effectsOverride = activeEffects,
                        densityOverride = config.ambientDensity,
                        speedOverride = config.ambientSpeed,
                        edgeFractions = floatArrayOf(0.86f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                    ) {
                        Text(
                            "${activeEffects.size}/3 active · ${activeEffects.joinToString(" + ") { it.label }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text("Density: ${(config.ambientDensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(config.ambientDensity, { v -> onUpdate { it.copy(ambientDensity = v) } }, valueRange = 0.2f..2.0f)
            Text("Speed: ${String.format("%.2f", config.ambientSpeed)}×", style = MaterialTheme.typography.labelLarge)
            Slider(config.ambientSpeed, { v -> onUpdate { it.copy(ambientSpeed = v) } }, valueRange = 0.2f..2.0f)

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Select up to 3 effects", style = MaterialTheme.typography.titleSmall)
                Text("${activeEffects.size} / 3", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AmbientEffectId.entries.forEach { eff ->
                    val isSelected = eff in activeEffects
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onUpdate { cur ->
                                val currentList = cur.effectiveAmbientEffects.toMutableList()
                                if (eff in currentList) {
                                    if (currentList.size > 1) currentList.remove(eff)
                                } else {
                                    if (currentList.size >= 3) currentList.removeAt(0)
                                    currentList.add(eff)
                                }
                                cur.copy(
                                    ambientEffect = currentList.first(),
                                    activeAmbientEffects = currentList
                                )
                            }
                        },
                        label = { Text(eff.label) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MultiValueSplittingSheet(
    config: MultiValueConfig,
    onUpdate: (MultiValueConfig) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newSep by remember { mutableStateOf("") }
    var newExc by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Multi-value splitting", style = MaterialTheme.typography.headlineSmall)
                Switch(checked = config.enabled, onCheckedChange = { onUpdate(config.copy(enabled = it)) })
            }
            Text("Splits artists & genres safely while ignoring dots inside initials (e.g. R.E.M., J. D., Dr.).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text("Separators", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                config.separators.forEach { sep ->
                    InputChip(
                        selected = true,
                        onClick = { onUpdate(config.copy(separators = config.separators - sep)) },
                        label = { Text(if (sep == " and ") "and" else sep) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newSep, onValueChange = { newSep = it }, placeholder = { Text("Custom separator") }, singleLine = true, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = {
                    if (newSep.isNotEmpty() && newSep !in config.separators) {
                        onUpdate(config.copy(separators = config.separators + newSep))
                        newSep = ""
                    }
                }) { Icon(Icons.Rounded.Add, contentDescription = "Add separator") }
            }

            Text("Exceptions (never split)", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                config.exceptions.forEach { exc ->
                    InputChip(
                        selected = false,
                        onClick = { onUpdate(config.copy(exceptions = config.exceptions - exc)) },
                        label = { Text(exc) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newExc, onValueChange = { newExc = it }, placeholder = { Text("Band name e.g. Simon & Garfunkel") }, singleLine = true, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = {
                    val trimmed = newExc.trim()
                    if (trimmed.isNotEmpty() && trimmed !in config.exceptions) {
                        onUpdate(config.copy(exceptions = config.exceptions + trimmed))
                        newExc = ""
                    }
                }) { Icon(Icons.Rounded.Add, contentDescription = "Add exception") }
            }

            Button(onClick = { onRescan(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Re-index & rescan library")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressBarStylesSheet(
    current: ProgressBarStyleId,
    onSelect: (ProgressBarStyleId) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Progress bar styles (${ProgressBarStyleId.entries.size})",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                "Applies across all 10 Now Playing designs including Expressive.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ProgressBarStyleId.entries.forEachIndexed { idx, style ->
                val selected = style == current
                Surface(
                    shape = segmentedCardShape(idx, ProgressBarStyleId.entries.size, 22.dp, 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onSelect(style) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    style.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    style.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        SonoraProgressBar(
                            value = 0.56f,
                            onValueChange = {},
                            style = style,
                            activeColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f),
                            isPlaying = selected,
                            interactive = false,
                            height = 36.dp,
                            bookmarkFractions = listOf(0.24f, 0.78f),
                            loopStartFraction = 0.35f,
                            loopEndFraction = 0.68f,
                            testTag = "preview_pb_${style.id}"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GesturesSettingsSheet(
    current: GestureConfig,
    onUpdate: (GestureConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Album art gestures", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Pick what tap, double tap, and long press do on the Now Playing cover. Swipes always change tracks, open queue, or close.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { onUpdate(GestureConfig()) }) {
                    Text("Reset")
                }
            }

            GestureSlotPicker(
                title = "Single tap",
                selected = current.singleTap,
                defaultAction = AlbumArtGestureAction.PLAY_PAUSE,
                onSelect = { onUpdate(current.copy(singleTap = it)) }
            )
            GestureSlotPicker(
                title = "Double tap",
                selected = current.doubleTap,
                defaultAction = AlbumArtGestureAction.FAVORITE,
                onSelect = { onUpdate(current.copy(doubleTap = it)) }
            )
            GestureSlotPicker(
                title = "Long press",
                selected = current.longPress,
                defaultAction = AlbumArtGestureAction.OPTIONS_MENU,
                onSelect = { onUpdate(current.copy(longPress = it)) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GestureSlotPicker(
    title: String,
    selected: AlbumArtGestureAction,
    defaultAction: AlbumArtGestureAction,
    onSelect: (AlbumArtGestureAction) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = if (selected == defaultAction) "${selected.label} (default)" else selected.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                selected.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AlbumArtGestureAction.entries.forEach { action ->
                    FilterChip(
                        selected = action == selected,
                        onClick = { onSelect(action) },
                        label = { Text(action.label) }
                    )
                }
            }
        }
    }
}
