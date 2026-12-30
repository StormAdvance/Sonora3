package com.example.core.debug

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.core.designsystem.TrackTransitionId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Temporary frame-stall and recomposition diagnostics for Next/Previous album art transitions.
 *
 * Read logs on a connected device with:
 *   adb logcat -c && adb logcat -s SonoraTransitionDiag:D
 *
 * Set [ENABLED] to false (or delete this file and its call sites) once profiling is complete.
 */
object SonoraTransitionProbe {
    const val ENABLED: Boolean = false
    const val TAG: String = "SonoraTransitionDiag"
    const val WINDOW_MS: Long = 1_000L

    private val skipSeq = AtomicInteger(0)
    private val activeSkipStartNanos = AtomicLong(0L)
    private val scrollEffectStarts = AtomicInteger(0)
    private val scrollEffectCancels = AtomicInteger(0)
    private val recompCounts = ConcurrentHashMap<String, AtomicInteger>()

    @Volatile
    private var loggedBuildType = false

    @Volatile
    private var lastLoggedStyleId: String? = null

    fun logBuildType(context: Context) {
        if (!ENABLED || loggedBuildType) return
        loggedBuildType = true
        val flags = context.applicationInfo.flags
        val isDebuggable = (flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        Log.d(
            TAG,
            "BUILD_INFO debuggable=$isDebuggable package=${context.packageName} " +
                "sdk=${android.os.Build.VERSION.SDK_INT} model=${android.os.Build.MODEL}"
        )
    }

    fun logStyleLoaded(
        trackTransition: TrackTransitionId,
        appReduceMotion: Boolean,
        source: String
    ) {
        if (!ENABLED) return
        val key = "${trackTransition.id}|$appReduceMotion|$source"
        if (lastLoggedStyleId == key) return
        lastLoggedStyleId = key
        Log.d(
            TAG,
            "STYLE_CONFIG source=$source trackTransition=${trackTransition.name} " +
                "appReduceMotion=$appReduceMotion"
        )
    }

    fun onSkipStart(
        reason: String,
        fromIndex: Int,
        toIndex: Int,
        configured: TrackTransitionId,
        resolved: TrackTransitionId,
        appReduceMotion: Boolean,
        systemReduceMotion: Boolean,
        effectiveReduceMotion: Boolean
    ): Int {
        if (!ENABLED) return 0
        val seq = skipSeq.incrementAndGet()
        activeSkipStartNanos.set(SystemClock.elapsedRealtimeNanos())
        scrollEffectStarts.set(0)
        scrollEffectCancels.set(0)
        recompCounts.clear()
        Log.d(
            TAG,
            "SKIP_START seq=$seq reason=$reason from=$fromIndex to=$toIndex " +
                "configured=${configured.name} resolved=${resolved.name} " +
                "appReduceMotion=$appReduceMotion systemReduceMotion=$systemReduceMotion " +
                "effectiveReduceMotion=$effectiveReduceMotion"
        )
        return seq
    }

    fun activeSeq(): Int = skipSeq.get()

    fun isWindowActive(nowNanos: Long = SystemClock.elapsedRealtimeNanos()): Boolean {
        if (!ENABLED) return false
        val start = activeSkipStartNanos.get()
        if (start == 0L) return false
        return (nowNanos - start) <= WINDOW_MS * 1_000_000L
    }

    fun recordRecomposition(scopeName: String) {
        if (!ENABLED) return
        val now = SystemClock.elapsedRealtimeNanos()
        if (!isWindowActive(now)) return
        val count = recompCounts.getOrPut(scopeName) { AtomicInteger(0) }.incrementAndGet()
        val elapsedMs = (now - activeSkipStartNanos.get()) / 1_000_000.0
        Log.d(
            TAG,
            "RECOMP seq=${skipSeq.get()} scope=$scopeName count=$count " +
                "t=${"%.1f".format(elapsedMs)}ms"
        )
    }

    fun onScrollEffectStart(seq: Int, fromIndex: Int, toIndex: Int, transition: TrackTransitionId) {
        if (!ENABLED) return
        val starts = scrollEffectStarts.incrementAndGet()
        val elapsedMs = elapsedSinceStartMs()
        Log.d(
            TAG,
            "SCROLL_EFFECT_START seq=$seq starts=$starts from=$fromIndex to=$toIndex " +
                "style=${transition.name} t=${"%.1f".format(elapsedMs)}ms"
        )
    }

    fun onScrollEffectCancel(seq: Int, toIndex: Int, pageOffset: Float) {
        if (!ENABLED) return
        val cancels = scrollEffectCancels.incrementAndGet()
        val elapsedMs = elapsedSinceStartMs()
        Log.d(
            TAG,
            "SCROLL_EFFECT_CANCEL seq=$seq cancels=$cancels to=$toIndex " +
                "pageOffset=${"%.4f".format(pageOffset)} t=${"%.1f".format(elapsedMs)}ms"
        )
    }

    fun onScrollEffectEnd(seq: Int, toIndex: Int, settledPage: Int, pageOffset: Float) {
        if (!ENABLED) return
        val elapsedMs = elapsedSinceStartMs()
        Log.d(
            TAG,
            "SCROLL_EFFECT_END seq=$seq to=$toIndex settled=$settledPage " +
                "pageOffset=${"%.4f".format(pageOffset)} t=${"%.1f".format(elapsedMs)}ms"
        )
    }

    fun logFrame(
        seq: Int,
        frameIndex: Int,
        dtMs: Double,
        tSinceSkipMs: Double,
        currentPage: Int,
        pageOffset: Float,
        isScrolling: Boolean
    ) {
        if (!ENABLED) return
        Log.d(
            TAG,
            "FRAME seq=$seq f=$frameIndex dt=${"%.2f".format(dtMs)}ms " +
                "t=${"%.1f".format(tSinceSkipMs)}ms page=$currentPage " +
                "pageOffset=${"%.4f".format(pageOffset)} scrolling=$isScrolling"
        )
    }

    fun logSkipSummary(
        seq: Int,
        frames: Int,
        jank16: Int,
        jank33: Int,
        maxFrameMs: Double
    ) {
        if (!ENABLED) return
        val recompSummary = recompCounts.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}=${it.value.get()}" }
        Log.d(
            TAG,
            "SKIP_SUMMARY seq=$seq frames=$frames jank16=$jank16 jank33=$jank33 " +
                "maxFrame=${"%.2f".format(maxFrameMs)}ms " +
                "scrollStarts=${scrollEffectStarts.get()} scrollCancels=${scrollEffectCancels.get()} " +
                "recomps={$recompSummary}"
        )
    }

    fun logServiceTransition(
        reason: Int,
        trackTitle: String,
        totalMs: Double,
        commitPlayMs: Double,
        refreshFavMs: Double,
        persistSnapMs: Double,
        publishWidgetMs: Double
    ) {
        if (!ENABLED) return
        val onMain = Looper.myLooper() == Looper.getMainLooper()
        Log.d(
            TAG,
            "SERVICE_TRANSITION onMain=$onMain reason=$reason title=\"$trackTitle\" " +
                "total=${"%.2f".format(totalMs)}ms commitPlay=${"%.2f".format(commitPlayMs)}ms " +
                "refreshFav=${"%.2f".format(refreshFavMs)}ms persistSnap=${"%.2f".format(persistSnapMs)}ms " +
                "publishWidget=${"%.2f".format(publishWidgetMs)}ms"
        )
    }

    fun logWidgetUpdate(durationMs: Double, widgetCount: Int) {
        if (!ENABLED) return
        val onMain = Looper.myLooper() == Looper.getMainLooper()
        Log.d(
            TAG,
            "WIDGET_UPDATE onMain=$onMain widgets=$widgetCount dt=${"%.2f".format(durationMs)}ms " +
                "thread=${Thread.currentThread().name}"
        )
    }

    fun logSettledLoad(instanceId: Long, fingerprint: String, reason: String) {
        if (!ENABLED) return
        val elapsedMs = elapsedSinceStartMs()
        Log.d(
            TAG,
            "SETTLED_LOAD seq=${skipSeq.get()} id=$instanceId fp=${fingerprint.take(10)} " +
                "reason=$reason t=${"%.1f".format(elapsedMs)}ms"
        )
    }

    private fun elapsedSinceStartMs(): Double {
        val start = activeSkipStartNanos.get()
        if (start == 0L) return -1.0
        return (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
    }
}
