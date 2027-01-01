package com.example

import com.example.core.audio.dsp.BuiltInEqPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInEqPresetsTest {

    @Test
    fun containsAllFourteenBuiltInPresets() {
        assertEquals(14, BuiltInEqPresets.ALL.size)
        assertTrue(BuiltInEqPresets.ALL.all { it.gains10Db.size == 10 })
        assertEquals(BuiltInEqPresets.ALL.size, BuiltInEqPresets.ALL.map { it.id }.toSet().size)
    }

    @Test
    fun resamplesTo10_15_and_31Bands() {
        val rock = BuiltInEqPresets.byIdOrFlat("rock")
        assertEquals(10, rock.gainsForBandCount(10).size)
        assertEquals(15, rock.gainsForBandCount(15).size)
        assertEquals(31, rock.gainsForBandCount(31).size)
        assertEquals(rock.gains10Db.first(), rock.gainsForBandCount(31).first(), 0.001f)
        assertEquals(rock.gains10Db.last(), rock.gainsForBandCount(31).last(), 0.001f)
    }

    @Test
    fun matchGenre_handlesCaseMultiGenreAliasesAndFallback() {
        assertEquals("rock", BuiltInEqPresets.matchGenre("Alt Rock; Indie").id)
        assertEquals("hip_hop", BuiltInEqPresets.matchGenre("RAP").id)
        assertEquals("electronic", BuiltInEqPresets.matchGenre("edm / ambient").id)
        assertEquals("classical", BuiltInEqPresets.matchGenre("Film Score").id)
        assertEquals("bass_boost", BuiltInEqPresets.matchGenre("UnknownExperimental", fallbackPresetId = "bass_boost").id)
        assertEquals("flat", BuiltInEqPresets.matchGenre("", fallbackPresetId = "flat").id)
    }
}
