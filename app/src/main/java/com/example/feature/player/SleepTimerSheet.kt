package com.example.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audio.playback.SleepTimerState
import com.example.core.designsystem.SonoraMonoFont

/**
 * Sleep timer control sheet supporting 5/15/30/45/60/90-min presets,
 * finish-current-track mode, smooth fade-out, +5 min extend, and cancel.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    sleepTimer: SleepTimerState,
    onStartTimer: (
        minutes: Int,
        finishCurrentTrack: Boolean,
        finishCurrentAlbum: Boolean,
        fadeOutEnabled: Boolean,
        shakeToExtend: Boolean
    ) -> Unit,
    onExtendTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var finishTrack by remember(sleepTimer.finishCurrentTrack) {
        mutableStateOf(sleepTimer.finishCurrentTrack)
    }
    var fadeOutEnabled by remember(sleepTimer.fadeOutEnabled) {
        mutableStateOf(sleepTimer.fadeOutEnabled)
    }
    var shakeToExtend by remember(sleepTimer.shakeToExtend) {
        mutableStateOf(sleepTimer.shakeToExtend)
    }
    val presets = listOf(5, 15, 30, 45, 60, 90)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.np_sleep_timer), style = MaterialTheme.typography.titleLarge)
            }

            if (sleepTimer.isActive) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (sleepTimer.finishCurrentAlbum) {
                                "Pausing at end of album"
                            } else if (sleepTimer.waitingForTrackEnd) {
                                stringResource(R.string.np_sleep_waiting)
                            } else {
                                sleepTimer.formattedRemaining()
                            },
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = SonoraMonoFont,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (sleepTimer.totalDurationMs > 0L && !sleepTimer.waitingForTrackEnd && !sleepTimer.finishCurrentAlbum) {
                            LinearProgressIndicator(
                                progress = {
                                    (sleepTimer.remainingMs.toFloat() / sleepTimer.totalDurationMs.toFloat()).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilledTonalButton(
                                onClick = onExtendTimer,
                                modifier = Modifier.testTag("sleep_extend_button")
                            ) {
                                Icon(Icons.Rounded.MoreTime, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.np_sleep_extend))
                            }
                            OutlinedButton(
                                onClick = {
                                    onCancelTimer()
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("sleep_cancel_button")
                            ) {
                                Text(stringResource(R.string.np_sleep_cancel))
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.np_sleep_finish_track), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.np_sleep_finish_track_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = finishTrack, onCheckedChange = { finishTrack = it })
                    }
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Gentle fade-out", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Smoothly lowers volume before pausing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = fadeOutEnabled, onCheckedChange = { fadeOutEnabled = it })
                    }
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Shake to extend (+5 min)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Sensor only runs while the timer is active.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = shakeToExtend, onCheckedChange = { shakeToExtend = it })
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.forEach { mins ->
                    Button(
                        onClick = {
                            onStartTimer(mins, finishTrack, false, fadeOutEnabled, shakeToExtend)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("sleep_preset_$mins")
                    ) {
                        Text(stringResource(R.string.np_sleep_minutes_fmt, mins))
                    }
                }
                FilledTonalButton(
                    onClick = {
                        onStartTimer(0, false, true, fadeOutEnabled, shakeToExtend)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("sleep_preset_end_album")
                ) {
                    Text("End of album")
                }
            }
        }
    }
}
