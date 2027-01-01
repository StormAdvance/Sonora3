package com.example.core.library.scanner

import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates library scan triggers to prevent self-triggering refresh loops:
 * - Logs every scan trigger cleanly for diagnostics.
 * - Tracks paths already submitted to MediaScannerConnection by (path, size, lastModified)
 *   so each file state is submitted at most once.
 * - Tracks timestamps of the app's own MediaStore writes so ContentObserver echoes are ignored.
 */
object LibraryScanCoordinator {
    private const val TAG = "SonataScanCoord"
    private const val SELF_WRITE_IGNORE_WINDOW_MS = 6_000L

    private val lastOwnMediaStoreWriteMs = AtomicLong(0L)
    private val submittedFingerprints = ConcurrentHashMap<String, String>()

    fun logTrigger(trigger: String, detail: String = "") {
        val suffix = if (detail.isBlank()) "" else " ($detail)"
        runCatching { Log.d(TAG, "Scan trigger: $trigger$suffix") }
    }

    fun markOwnMediaStoreWrite(nowMs: Long = System.currentTimeMillis()) {
        lastOwnMediaStoreWriteMs.set(nowMs)
        runCatching { Log.d(TAG, "Marked own MediaStore write at $nowMs") }
    }

    fun shouldIgnoreObserverChange(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastOwnMediaStoreWriteMs.get()
        if (last <= 0L) return false
        val elapsed = nowMs - last
        val ignore = elapsed in 0L until SELF_WRITE_IGNORE_WINDOW_MS
        if (ignore) {
            runCatching { Log.d(TAG, "Ignored ContentObserver echo (${elapsed}ms after own write)") }
        }
        return ignore
    }

    /**
     * Returns true ONLY if this exact (path, size, lastModified) tuple has never been
     * submitted to MediaScannerConnection during this process lifetime.
     */
    fun shouldSubmitToMediaScanner(path: String, sizeBytes: Long, lastModifiedMs: Long): Boolean {
        val key = path.trim()
        if (key.isEmpty()) return false
        val sig = "$sizeBytes:$lastModifiedMs"
        val prev = submittedFingerprints.put(key, sig)
        return prev != sig
    }

    fun clearMediaScannerCache() {
        submittedFingerprints.clear()
    }
}
