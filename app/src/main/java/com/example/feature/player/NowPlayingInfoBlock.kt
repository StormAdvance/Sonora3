package com.example.feature.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.sorting.InfoAlignment
import com.example.core.library.sorting.InfoTextSize
import com.example.core.library.sorting.LocalNowPlayingInfoConfig
import com.example.core.library.sorting.NowPlayingInfoConfig
import com.example.core.library.sorting.RatingDisplayStyle
import com.example.core.library.sorting.SongMetadataDisplayConfig
import com.example.core.library.sorting.SongMetadataField

/**
 * Unified fixed-height, single-line Now Playing information block (Parts 4 & 5).
 *
 * Guarantees:
 * - Every enabled field renders in EXACTLY 1 line (maxLines = 1, softWrap = false,
 *   marquee when overflowing, ellipsis when Reduce Motion is enabled).
 * - Tight 4dp spacing between rows.
 * - Fixed row heights depend ONLY on enabled rows and configured text size — never on text
 *   length or missing values — so album art never jumps vertically between songs.
 * - Missing values preserve row height and show nothing.
 * - Tapping Artist, Album, or Genre opens the corresponding library page.
 * - Tapping Rating opens an inline rating editor respecting the user's chosen style.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingInfoBlock(
    item: QueueItem,
    meta: NowPlayingMetaPreview,
    cb: NowPlayingCallbacks,
    modifier: Modifier = Modifier,
    designId: String = SonoraTheme.tokens.themeConfig.nowPlayingDesign.id,
    config: NowPlayingInfoConfig = LocalNowPlayingInfoConfig.current,
    personalState: TrackPersonalStateEntity? = null,
    genre: String = LocalNowPlayingStageContext.current.genre,
    composer: String = "",
    albumArtist: String = "",
    trackNumber: Int? = null,
    discNumber: Int? = null,
    ratingHalfStars: Int = personalState?.ratingHalfStars ?: 0,
    onSetRatingHalfStars: ((Int) -> Unit)? = null,
    onOpenGenre: ((String) -> Unit)? = null,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    mutedColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    overrideAlignment: InfoAlignment? = null,
    titleScaleFactor: Float = 1f,
    artistScaleFactor: Float = 1f,
    heavyWeightOverride: FontWeight? = null,
    titleMaxLines: Int = 1,
    suppressTitleAndArtist: Boolean = false
) {
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val controlsEnabled = LocalNowPlayingStageContext.current.controlsEnabled
    val rows = remember(config, designId, suppressTitleAndArtist) {
        val base = config.visibleRowsFor(designId)
        if (suppressTitleAndArtist) {
            base.filter { it.field != SongMetadataField.TITLE && it.field != SongMetadataField.ARTIST }
        } else base
    }
    val alignment = overrideAlignment ?: config.alignment
    val horizontalAlign = if (alignment == InfoAlignment.START) Alignment.Start else Alignment.CenterHorizontally
    val textAlign = if (alignment == InfoAlignment.START) TextAlign.Start else TextAlign.Center
    var showRatingDialog by remember { mutableStateOf(false) }

    val tagsText = remember(meta.tags) { meta.tags.joinToString(" · ") { it.name } }
    val moodsText = remember(meta.moods) { meta.moods.joinToString(" · ") { it.name } }
    val noteText = remember(meta.notes) { meta.notes.firstOrNull()?.body.orEmpty() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("np_info_block"),
        horizontalAlignment = horizontalAlign,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        rows.forEach { row ->
            val rowHeight = row.textSize.rowHeightDp.dp
            val isTitle = row.field == SongMetadataField.TITLE
            val isArtist = row.field == SongMetadataField.ARTIST

            if (row.field == SongMetadataField.RATING) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = rowHeight)
                        .clickable(enabled = controlsEnabled && onSetRatingHalfStars != null) {
                            showRatingDialog = true
                        },
                    contentAlignment = if (alignment == InfoAlignment.START) Alignment.CenterStart else Alignment.Center
                ) {
                    InlineRatingDisplay(
                        halfStars = ratingHalfStars,
                        style = config.ratingStyle,
                        tint = textColor,
                        mutedTint = mutedColor
                    )
                }
            } else {
                val value = SongMetadataDisplayConfig.formatQueueField(
                    field = row.field,
                    item = item,
                    personalState = personalState,
                    genre = genre,
                    composer = composer,
                    albumArtist = albumArtist,
                    trackNumber = trackNumber,
                    discNumber = discNumber,
                    tagsText = tagsText,
                    moodsText = moodsText,
                    noteText = noteText
                ).orEmpty()

                val clickAction: (() -> Unit)? = when (row.field) {
                    SongMetadataField.ARTIST -> if (item.artist.isNotBlank()) ({ cb.onOpenArtist(item.artist) }) else null
                    SongMetadataField.ALBUM -> if (item.album.isNotBlank()) ({ cb.onOpenAlbum(item.album) }) else null
                    SongMetadataField.GENRE -> if (genre.isNotBlank() && onOpenGenre != null) ({ onOpenGenre(genre) }) else null
                    SongMetadataField.TAGS, SongMetadataField.MOODS, SongMetadataField.PERSONAL_NOTE -> cb.onOpenOrganize
                    else -> null
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = rowHeight)
                        .then(
                            if (clickAction != null && value.isNotBlank()) {
                                Modifier.clickable(enabled = controlsEnabled, onClick = clickAction)
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = if (alignment == InfoAlignment.START) Alignment.CenterStart else Alignment.Center
                ) {
                    if (value.isNotBlank()) {
                        val effectiveFontSp = when {
                            isTitle -> row.textSize.fontSizeSp * titleScaleFactor
                            isArtist -> row.textSize.fontSizeSp * artistScaleFactor
                            else -> row.textSize.fontSizeSp
                        }
                        val fontWeight = when {
                            isTitle -> heavyWeightOverride ?: FontWeight.Black
                            isArtist -> FontWeight.Bold
                            row.textSize == InfoTextSize.LARGE -> FontWeight.Bold
                            row.textSize == InfoTextSize.MEDIUM -> FontWeight.SemiBold
                            else -> FontWeight.Medium
                        }
                        val col = when {
                            isTitle -> textColor
                            isArtist -> mutedColor
                            row.textSize == InfoTextSize.MEDIUM -> mutedColor
                            else -> mutedColor.copy(alpha = 0.88f)
                        }
                        val maxLinesForRow = if (isTitle) titleMaxLines else 1
                        val useMarquee = maxLinesForRow == 1 && !reduceMotion
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = effectiveFontSp.sp,
                                lineHeight = (effectiveFontSp * 1.15f).sp,
                                fontWeight = fontWeight,
                                letterSpacing = if (isTitle) (-0.4).sp else 0.sp
                            ),
                            color = col,
                            textAlign = textAlign,
                            maxLines = maxLinesForRow,
                            softWrap = maxLinesForRow > 1,
                            overflow = if (useMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                            modifier = if (useMarquee) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier
                        )
                    }
                }
            }
        }
    }

    if (showRatingDialog && onSetRatingHalfStars != null) {
        RatingEditDialog(
            currentHalfStars = ratingHalfStars,
            style = config.ratingStyle,
            onSave = {
                onSetRatingHalfStars(it)
                showRatingDialog = false
            },
            onDismiss = { showRatingDialog = false }
        )
    }
}

@Composable
private fun InlineRatingDisplay(
    halfStars: Int,
    style: RatingDisplayStyle,
    tint: Color,
    mutedTint: Color
) {
    when (style) {
        RatingDisplayStyle.STARS -> {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 1..5) {
                    val icon = when {
                        halfStars >= i * 2 -> Icons.Rounded.Star
                        halfStars == i * 2 - 1 -> Icons.Rounded.StarHalf
                        else -> Icons.Outlined.StarOutline
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (halfStars >= i * 2 - 1) tint else mutedTint.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        RatingDisplayStyle.HEARTS -> {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 1..5) {
                    val filled = halfStars >= i * 2
                    Icon(
                        imageVector = if (filled) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = if (filled) tint else mutedTint.copy(alpha = 0.45f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        RatingDisplayStyle.NUMBER_10 -> {
            Text(
                text = if (halfStars > 0) "$halfStars / 10" else "Tap to rate",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (halfStars > 0) tint else mutedTint.copy(alpha = 0.65f),
                maxLines = 1
            )
        }
        RatingDisplayStyle.EMOJI -> {
            val emoji = when (halfStars) {
                0 -> "Tap to rate"
                in 1..2 -> "😞 $halfStars/10"
                in 3..4 -> "😕 $halfStars/10"
                in 5..6 -> "😐 $halfStars/10"
                in 7..8 -> "🙂 $halfStars/10"
                else -> "🤩 $halfStars/10"
            }
            Text(
                text = emoji,
                style = MaterialTheme.typography.labelMedium,
                color = if (halfStars > 0) tint else mutedTint.copy(alpha = 0.65f),
                maxLines = 1
            )
        }
        RatingDisplayStyle.SLIDER -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = mutedTint.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(6.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tint,
                        modifier = Modifier
                            .fillMaxWidth((halfStars / 10f).coerceIn(0f, 1f))
                            .height(6.dp)
                    ) {}
                }
            }
        }
        RatingDisplayStyle.HIDDEN -> Spacer(Modifier.size(0.dp))
    }
}

@Composable
fun RatingEditDialog(
    currentHalfStars: Int,
    style: RatingDisplayStyle,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableFloatStateOf(currentHalfStars.coerceIn(0, 10).toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate song") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                InlineRatingDisplay(
                    halfStars = draft.toInt(),
                    style = if (style == RatingDisplayStyle.HIDDEN) RatingDisplayStyle.STARS else style,
                    tint = MaterialTheme.colorScheme.primary,
                    mutedTint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${draft.toInt()} / 10",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Slider(
                    value = draft,
                    onValueChange = { draft = it },
                    valueRange = 0f..10f,
                    steps = 9
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft.toInt()) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
