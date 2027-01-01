package com.example

import com.example.core.library.data.prefs.LibraryDensityStep
import com.example.core.ui.pinchZoomToDensityDelta
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PinchDensityTest {

    @Test
    fun densityStepBounds() {
        assertEquals(LibraryDensityStep.LIST_LARGE, LibraryDensityStep.LIST_LARGE.larger())
        assertEquals(LibraryDensityStep.GRID_4, LibraryDensityStep.GRID_4.smaller())
        assertEquals(LibraryDensityStep.LIST_MEDIUM, LibraryDensityStep.LIST_LARGE.smaller())
        assertEquals(LibraryDensityStep.GRID_3, LibraryDensityStep.GRID_4.larger())
    }

    @Test
    fun pinchZoomDeltaThresholds() {
        assertEquals(-1, pinchZoomToDensityDelta(1.30f))
        assertEquals(1, pinchZoomToDensityDelta(0.75f))
        assertEquals(0, pinchZoomToDensityDelta(1.05f))
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val original = mapOf(
            "SONGS" to LibraryDensityStep.LIST_SMALL,
            "ALBUMS" to LibraryDensityStep.GRID_4,
            "PLAYLISTS" to LibraryDensityStep.GRID_2
        )
        val decoded = LibraryDensityStep.decodeMap(LibraryDensityStep.encodeMap(original))
        assertEquals(original, decoded)
    }
}
