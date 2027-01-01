package com.example.core.audio.dsp

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Zero-allocation audio-reactive envelope tracker computing RMS + ~40–150 Hz low-band energy
 * with fast attack, slow release, slow peak auto-normalization (works for both quiet classical
 * and loud brick-walled masters), and a pre-allocated delay ring buffer to match AudioTrack
 * output buffer latency.
 */
class AudioReactiveEnvelope(
    sampleRateHz: Double = 48_000.0,
    delayLatencyMs: Int = 90
) {
    private var sampleRate = sampleRateHz.coerceAtLeast(8_000.0)
    private var alphaHigh = 0f // ~150 Hz low-pass
    private var alphaLow = 0f  // ~40 Hz low-pass (bandpass = lp150 - lp40)
    private var lp150 = 0f
    private var lp40 = 0f

    private var peakRmsEnv = MIN_NORM_FLOOR
    private var peakBassEnv = MIN_NORM_FLOOR
    private var smoothRms = 0f
    private var smoothBass = 0f

    // Pre-allocated delay ring buffer storing packed (rms, bass) pairs per published frame (~20ms buckets).
    private val ringCapacity = 32
    private val rmsRing = FloatArray(ringCapacity)
    private val bassRing = FloatArray(ringCapacity)
    private var writeIdx = 0
    private var delayBuckets = (delayLatencyMs / 20).coerceIn(0, ringCapacity - 1)
    private var accumulatedFrames = 0
    private var sumRmsSq = 0f
    private var sumBassSq = 0f
    private var bucketFrames = (sampleRate * 0.020).toInt().coerceAtLeast(128)

    init {
        configure(sampleRateHz, delayLatencyMs)
    }

    fun configure(sampleRateHz: Double, delayLatencyMs: Int = 90) {
        sampleRate = sampleRateHz.coerceAtLeast(8_000.0)
        alphaHigh = (1.0 - exp(-2.0 * PI * 150.0 / sampleRate)).toFloat()
        alphaLow = (1.0 - exp(-2.0 * PI * 40.0 / sampleRate)).toFloat()
        bucketFrames = (sampleRate * 0.020).toInt().coerceAtLeast(128)
        delayBuckets = (delayLatencyMs / 20).coerceIn(0, ringCapacity - 1)
        reset()
    }

    fun reset() {
        lp150 = 0f
        lp40 = 0f
        peakRmsEnv = MIN_NORM_FLOOR
        peakBassEnv = MIN_NORM_FLOOR
        smoothRms = 0f
        smoothBass = 0f
        accumulatedFrames = 0
        sumRmsSq = 0f
        sumBassSq = 0f
        writeIdx = 0
        for (i in 0 until ringCapacity) {
            rmsRing[i] = 0f
            bassRing[i] = 0f
        }
        delayedRms = 0f
        delayedBass = 0f
    }

    var delayedRms: Float = 0f
        private set

    var delayedBass: Float = 0f
        private set

    /**
     * Zero-allocation per-buffer analysis on interleaved stereo float samples.
     * Does NOT mutate [interleavedStereo].
     */
    fun processBuffer(interleavedStereo: FloatArray, frameCount: Int) {
        if (frameCount <= 0) return
        val aHigh = alphaHigh
        val aLow = alphaLow
        var h = lp150
        var l = lp40
        var rSq = sumRmsSq
        var bSq = sumBassSq
        var acc = accumulatedFrames
        val bFrames = bucketFrames

        for (f in 0 until frameCount) {
            val mono = 0.5f * (interleavedStereo[f * 2] + interleavedStereo[f * 2 + 1])
            rSq += mono * mono
            h += aHigh * (mono - h)
            l += aLow * (mono - l)
            val lowBand = h - l
            bSq += lowBand * lowBand
            acc++
            if (acc >= bFrames) {
                commitBucket(rSq, bSq, acc)
                rSq = 0f
                bSq = 0f
                acc = 0
            }
        }
        lp150 = h
        lp40 = l
        sumRmsSq = rSq
        sumBassSq = bSq
        accumulatedFrames = acc
    }

    private fun commitBucket(rSq: Float, bSq: Float, count: Int) {
        val rawRms = sqrt((rSq / count).toDouble()).toFloat()
        val rawBass = sqrt((bSq / count).toDouble()).toFloat()

        // Auto-normalize: fast rise on loud hits, slow decay (~4s) to adapt to quiet tracks.
        // Floor prevents boosting noise/silence.
        peakRmsEnv = if (rawRms > peakRmsEnv) {
            peakRmsEnv + (rawRms - peakRmsEnv) * 0.45f
        } else {
            maxOf(MIN_NORM_FLOOR, peakRmsEnv * 0.992f)
        }
        peakBassEnv = if (rawBass > peakBassEnv) {
            peakBassEnv + (rawBass - peakBassEnv) * 0.45f
        } else {
            maxOf(MIN_NORM_FLOOR, peakBassEnv * 0.992f)
        }

        val normRms = if (rawRms < SILENCE_GATE) 0f else (rawRms / peakRmsEnv).coerceIn(0f, 1f)
        val normBass = if (rawBass < SILENCE_GATE * 0.6f) 0f else (rawBass / peakBassEnv).coerceIn(0f, 1f)

        // Fast attack, slow release for tactile, calm visual pulse
        val rmsCoeff = if (normRms > smoothRms) 0.55f else 0.14f
        val bassCoeff = if (normBass > smoothBass) 0.62f else 0.12f
        smoothRms += rmsCoeff * (normRms - smoothRms)
        smoothBass += bassCoeff * (normBass - smoothBass)

        rmsRing[writeIdx] = smoothRms
        bassRing[writeIdx] = smoothBass
        val readIdx = (writeIdx - delayBuckets + ringCapacity) % ringCapacity
        delayedRms = rmsRing[readIdx]
        delayedBass = bassRing[readIdx]
        writeIdx = (writeIdx + 1) % ringCapacity
    }

    companion object {
        const val MIN_NORM_FLOOR = 0.04f
        const val SILENCE_GATE = 0.004f
    }
}
