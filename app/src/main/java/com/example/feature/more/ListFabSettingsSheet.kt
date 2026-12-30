package com.example.feature.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.library.sorting.FabSide
import com.example.core.library.sorting.FabSizeMode
import com.example.core.library.sorting.ListFabAction
import com.example.core.library.sorting.ListFabConfig

/**
 * Settings sheet for configuring the reusable List Action Button / FAB (Part 9).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListFabSettingsSheet(
    config: ListFabConfig,
    onUpdateConfig: (ListFabConfig) -> Unit,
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
            Text(
                text = "List action button (FAB)",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Show action button", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Floating button on song lists, albums, artists, playlists, and folders",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.visible,
                    onCheckedChange = { onUpdateConfig(config.copy(visible = it)) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hide while scrolling down", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tucks away on scroll down and returns on scroll up",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.hideOnScrollDown,
                    onCheckedChange = { onUpdateConfig(config.copy(hideOnScrollDown = it)) }
                )
            }

            Text("Default tap action", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ListFabAction.entries.forEach { action ->
                    FilterChip(
                        selected = config.defaultAction == action,
                        onClick = { onUpdateConfig(config.copy(defaultAction = action)) },
                        label = { Text(action.label) }
                    )
                }
            }

            Text("Side", style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                FabSide.entries.forEachIndexed { idx, side ->
                    SegmentedButton(
                        selected = config.side == side,
                        onClick = { onUpdateConfig(config.copy(side = side)) },
                        shape = SegmentedButtonDefaults.itemShape(idx, FabSide.entries.size),
                        label = { Text(side.label) }
                    )
                }
            }

            Text("Size", style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                FabSizeMode.entries.forEachIndexed { idx, sz ->
                    SegmentedButton(
                        selected = config.sizeMode == sz,
                        onClick = { onUpdateConfig(config.copy(sizeMode = sz)) },
                        shape = SegmentedButtonDefaults.itemShape(idx, FabSizeMode.entries.size),
                        label = { Text(sz.label) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}
