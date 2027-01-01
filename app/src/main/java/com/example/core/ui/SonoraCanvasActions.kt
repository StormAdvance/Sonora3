package com.example.core.ui

import androidx.compose.runtime.compositionLocalOf
import com.example.core.library.data.db.CanvasItemType

data class CanvasAddRequest(
    val type: CanvasItemType,
    val stableRef: String,
    val title: String,
    val subtitle: String = "",
    val artUri: String? = null,
    val artFilePath: String? = null,
    val artAlbumId: Long? = null,
    val noteText: String = ""
)

data class SonoraCanvasActions(
    val addItems: (List<CanvasAddRequest>) -> Unit = {},
    val openCanvas: () -> Unit = {}
) {
    fun addItem(req: CanvasAddRequest) = addItems(listOf(req))
}

val LocalSonoraCanvasActions = compositionLocalOf { SonoraCanvasActions() }
