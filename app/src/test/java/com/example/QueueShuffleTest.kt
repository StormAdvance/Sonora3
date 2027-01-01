package com.example

import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.QueueOperations
import com.example.core.audio.playback.SonoraShuffleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueShuffleTest {

    private fun item(id: Long, artist: String = "Artist $id", album: String = "Album $id") = QueueItem(
        instanceId = id,
        trackId = id,
        contentUri = "content://media/audio/$id",
        fingerprint = "fp_$id",
        title = "Track $id",
        artist = artist,
        album = album,
        albumId = id,
        filePath = "/music/$id.flac",
        formatExtension = "flac",
        durationMs = 180_000L,
        sampleRateHz = 44100,
        bitrateKbps = 900
    )

    @Test
    fun toggle_defaultsToRandomAndRemembersSmart() {
        assertEquals(SonoraShuffleMode.RANDOM, SonoraShuffleMode.OFF.toggle())
        assertEquals(SonoraShuffleMode.RANDOM, SonoraShuffleMode.OFF.toggle(SonoraShuffleMode.OFF))
        assertEquals(SonoraShuffleMode.SMART, SonoraShuffleMode.OFF.toggle(SonoraShuffleMode.SMART))
        assertEquals(SonoraShuffleMode.OFF, SonoraShuffleMode.RANDOM.toggle(SonoraShuffleMode.RANDOM))
        assertEquals(SonoraShuffleMode.OFF, SonoraShuffleMode.SMART.toggle(SonoraShuffleMode.SMART))
    }

    @Test
    fun restoreOriginalOrder_preservesAddedAndRemovedTracksAndActiveIndex() {
        val original = listOf(item(1), item(2), item(3), item(4))
        // Simulate shuffle + remove item 2 + add item 5 while shuffled; active track is item 3.
        val shuffledWithEdits = listOf(item(3), item(4), item(1), item(5))
        val snapshot = QueueOperations.restoreOriginalOrder(
            originalOrder = original,
            currentQueue = shuffledWithEdits,
            activeInstanceId = 3L
        )
        assertEquals(listOf(1L, 3L, 4L, 5L), snapshot.items.map { it.instanceId })
        assertEquals(1, snapshot.currentIndex)
        assertEquals(3L, snapshot.items[snapshot.currentIndex].instanceId)
    }

    @Test
    fun buildRandomShuffleOrder_keepsCurrentTrackFirst() {
        val list = (1L..10L).map { item(it) }
        val shuffled = QueueOperations.buildRandomShuffleOrder(list, currentIndex = 4)
        assertEquals(5L, shuffled.first().instanceId)
        assertEquals(list.map { it.instanceId }.toSet(), shuffled.map { it.instanceId }.toSet())
        assertTrue(shuffled.size == list.size)
    }
}
