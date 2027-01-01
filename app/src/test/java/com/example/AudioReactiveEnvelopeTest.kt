package com.example

import com.example.core.audio.dsp.AudioReactiveEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioReactiveEnvelopeTest {

    private fun generateStereoSine(
        sampleRate: Double,
        freqHz: Double,
        amplitude: Float,
        frames: Int
    ): FloatArray {
        val out = FloatArray(frames * 2)
        for (i in 0 until frames) {
            val s = (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
            out[i * 2] = s
            out[i * 2 + 1] = s
        }
        return out
    }

    @Test
    fun `silence gate keeps delayed rms and bass at zero`() {
        val env = AudioReactiveEnvelope(sampleRateHz = 48_000.0, delayLatencyMs = 40)
        val quietNoise = FloatArray(48_000 * 2) { 0.0005f } // below SILENCE_GATE
        env.processBuffer(quietNoise, 48_000)
        assertEquals(0f, env.delayedRms, 0.001f)
        assertEquals(0f, env.delayedBass, 0.001f)
    }

    @Test
    fun `low band 80Hz produces significantly stronger bass energy than 4000Hz`() {
        val sampleRate = 48_000.0
        val bassEnv = AudioReactiveEnvelope(sampleRateHz = sampleRate, delayLatencyMs = 0)
        val trebleEnv = AudioReactiveEnvelope(sampleRateHz = sampleRate, delayLatencyMs = 0)

        val bassBuf = generateStereoSine(sampleRate, freqHz = 80.0, amplitude = 0.6f, frames = 24_000)
        val trebleBuf = generateStereoSine(sampleRate, freqHz = 4_000.0, amplitude = 0.6f, frames = 24_000)

        bassEnv.processBuffer(bassBuf, 24_000)
        trebleEnv.processBuffer(trebleBuf, 24_000)

        assertTrue("80Hz should register strong bass (${bassEnv.delayedBass})", bassEnv.delayedBass > 0.35f)
        assertTrue(
            "80Hz bass (${bassEnv.delayedBass}) should exceed 4kHz bass (${trebleEnv.delayedBass})",
            bassEnv.delayedBass > trebleEnv.delayedBass * 3f
        )
        assertTrue("4kHz should still register RMS (${trebleEnv.delayedRms})", trebleEnv.delayedRms > 0.4f)
    }

    @Test
    fun `auto normalization handles both quiet and loud masters cleanly`() {
        val sampleRate = 48_000.0
        val quietEnv = AudioReactiveEnvelope(sampleRateHz = sampleRate, delayLatencyMs = 0)
        val loudEnv = AudioReactiveEnvelope(sampleRateHz = sampleRate, delayLatencyMs = 0)

        val quietTrack = generateStereoSine(sampleRate, freqHz = 100.0, amplitude = 0.08f, frames = 48_000)
        val loudTrack = generateStereoSine(sampleRate, freqHz = 100.0, amplitude = 0.90f, frames = 48_000)

        quietEnv.processBuffer(quietTrack, 48_000)
        loudEnv.processBuffer(loudTrack, 48_000)

        assertTrue("Quiet track should still produce visible RMS (${quietEnv.delayedRms})", quietEnv.delayedRms > 0.5f)
        assertTrue("Loud track RMS should stay bounded <= 1f (${loudEnv.delayedRms})", loudEnv.delayedRms in 0.5f..1.0f)
    }

    @Test
    fun `latency ring buffer delays output until configured delay passes`() {
        val sampleRate = 48_000.0
        // 100ms delay = 5 buckets of 20ms (960 frames each)
        val env = AudioReactiveEnvelope(sampleRateHz = sampleRate, delayLatencyMs = 100)
        val hit = generateStereoSine(sampleRate, freqHz = 90.0, amplitude = 0.8f, frames = 960)

        // After 1 bucket (20ms), delayed output should still be silent
        env.processBuffer(hit, 960)
        assertEquals(0f, env.delayedRms, 0.001f)

        // Feed 6 more buckets (total 140ms > 100ms delay) -> signal emerges
        repeat(6) { env.processBuffer(hit, 960) }
        assertTrue("Signal should emerge after latency delay (${env.delayedRms})", env.delayedRms > 0.3f)
    }
}
