package com.example.core.companion

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Size
import androidx.core.content.FileProvider
import com.example.core.library.data.db.TrackPersonalStateEntity
import java.io.File
import java.io.FileOutputStream

/**
 * Offline bitmap renderer and zero-permission FileProvider sharer for:
 * - Now Playing Quote Cards
 * - Listening Recap Cards
 * - Copying PickVisualMedia note photos into app-private storage
 */
object ShareCardRenderer {

    fun savePickedPhotoToInternal(context: Context, sourceUri: Uri): String? = runCatching {
        val dir = File(context.filesDir, "note_photos").apply { mkdirs() }
        val dest = File(dir, "memory_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: return null
        dest.absolutePath
    }.getOrNull()

    fun shareBitmapAsPng(context: Context, bitmap: Bitmap, fileName: String, chooserTitle: String): Boolean =
        runCatching {
            val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, chooserTitle))
            true
        }.getOrDefault(false)

    fun renderQuoteCard(
        title: String,
        artist: String,
        quote: String,
        coverBitmap: Bitmap?,
        accentColorInt: Int
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgTop = darken(accentColorInt, 0.24f)
        val bgBottom = 0xFF0E0D10.toInt()
        canvas.drawRect(
            0f, 0f, w.toFloat(), h.toFloat(),
            Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, h.toFloat(), bgTop, bgBottom, Shader.TileMode.CLAMP)
            }
        )

        // Subtle radial corner glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColorInt
            alpha = 90
        }
        canvas.drawCircle(120f, 120f, 440f, glowPaint)

        // Cover art card
        val artRect = RectF(96f, 110f, 416f, 430f)
        val artPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (coverBitmap != null && coverBitmap.width > 0 && coverBitmap.height > 0) {
            val path = android.graphics.Path().apply { addRoundRect(artRect, 42f, 42f, android.graphics.Path.Direction.CW) }
            val (left, top, right, bottom) = computeCenterCropBounds(coverBitmap.width, coverBitmap.height)
            val srcRect = Rect(left, top, right, bottom)
            canvas.save()
            canvas.clipPath(path)
            canvas.drawBitmap(coverBitmap, srcRect, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            artPaint.color = accentColorInt
            artPaint.alpha = 180
            canvas.drawRoundRect(artRect, 42f, 42f, artPaint)
        }

        // Title & artist beside cover
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 36f
        }
        canvas.save()
        canvas.translate(456f, 170f)
        StaticLayout.Builder.obtain(title.ifBlank { "sonata" }, 0, title.ifBlank { "sonata" }.length, titlePaint, 528)
            .setMaxLines(2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
            .draw(canvas)
        canvas.restore()

        canvas.save()
        canvas.translate(456f, 320f)
        StaticLayout.Builder.obtain(artist.ifBlank { "Offline Library" }, 0, artist.ifBlank { "Offline Library" }.length, artistPaint, 528)
            .setMaxLines(2)
            .build()
            .draw(canvas)
        canvas.restore()

        // Quote block
        val quoteText = "“${quote.trim().ifBlank { title }}”"
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF7F2EE.toInt()
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val qLayout = StaticLayout.Builder.obtain(quoteText, 0, quoteText.length, quotePaint, w - 192)
            .setLineSpacing(12f, 1.1f)
            .setMaxLines(9)
            .build()
        canvas.save()
        canvas.translate(96f, 540f)
        qLayout.draw(canvas)
        canvas.restore()

        // Footer watermark
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xAAFFFFFF.toInt()
            textSize = 30f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("SONORA", 96f, h - 92f, brandPaint)
        return bmp
    }

    fun renderRecapCard(
        periodLabel: String,
        report: ListeningStatsReport,
        accentColorInt: Int
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgTop = darken(accentColorInt, 0.30f)
        val bgBottom = 0xFF0E0D10.toInt()
        canvas.drawRect(
            0f, 0f, w.toFloat(), h.toFloat(),
            Paint().apply {
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgTop, bgBottom, Shader.TileMode.CLAMP)
            }
        )

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 86f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 38f
        }
        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4EFEA.toInt()
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText("SONORA RECAP · ${periodLabel.uppercase()}", 88f, 130f, labelPaint)
        val mins = report.totalListeningMs / 60_000L
        canvas.drawText("${report.totalPlays} plays", 88f, 260f, heroPaint)
        canvas.drawText("$mins minutes listened · ${report.currentStreakDays} day streak", 88f, 330f, subPaint)

        // Divider pill
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26FFFFFF
        }
        canvas.drawRoundRect(RectF(80f, 410f, w - 80f, 830f), 44f, 44f, cardPaint)
        canvas.drawText("TOP ARTISTS", 120f, 480f, labelPaint)
        report.topArtists.take(5).forEachIndexed { idx, stat ->
            val y = 550f + idx * 58f
            canvas.drawText("${idx + 1}. ${stat.label.take(26)}", 120f, y, itemPaint)
            val cStr = "${stat.count}"
            canvas.drawText(cStr, w - 120f - itemPaint.measureText(cStr), y, itemPaint)
        }

        canvas.drawRoundRect(RectF(80f, 870f, w - 80f, 1210f), 44f, 44f, cardPaint)
        canvas.drawText("TOP TRACKS", 120f, 940f, labelPaint)
        report.topTracks.take(4).forEachIndexed { idx, stat ->
            val y = 1010f + idx * 58f
            canvas.drawText("${idx + 1}. ${stat.label.take(26)}", 120f, y, itemPaint)
            val cStr = "${stat.count}"
            canvas.drawText(cStr, w - 120f - itemPaint.measureText(cStr), y, itemPaint)
        }

        return bmp
    }

    fun decodeSampledBitmap(path: String?, maxDim: Int = 512): Bitmap? {
        if (path.isNullOrBlank()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    /**
     * Loads a track's album cover from disk cache first, then MediaStore thumbnail (API 29+),
     * then embedded audio metadata picture, sampled to [maxDim].
     */
    fun loadTrackCoverBitmap(
        context: Context,
        coverPath: String?,
        thumbPath: String?,
        contentUri: String?,
        filePath: String?,
        maxDim: Int = 640
    ): Bitmap? {
        decodeSampledBitmap(coverPath, maxDim)?.let { return it }
        decodeSampledBitmap(thumbPath, maxDim)?.let { return it }

        if (!contentUri.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val thumb = runCatching {
                context.contentResolver.loadThumbnail(Uri.parse(contentUri), Size(maxDim, maxDim), null)
            }.getOrNull()
            if (thumb != null) return thumb
        }

        val mmr = MediaMetadataRetriever()
        return try {
            val setOk = when {
                !contentUri.isNullOrBlank() -> runCatching {
                    mmr.setDataSource(context, Uri.parse(contentUri))
                }.isSuccess
                !filePath.isNullOrBlank() -> runCatching {
                    mmr.setDataSource(filePath)
                }.isSuccess
                else -> false
            }
            if (!setOk) return null
            val bytes = mmr.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    /**
     * Returns centered square crop bounds (left, top, right, bottom) so non-square covers
     * never stretch inside the Quote Card's square artwork slot.
     */
    internal fun computeCenterCropBounds(width: Int, height: Int): List<Int> {
        val side = minOf(width, height).coerceAtLeast(1)
        val left = ((width - side) / 2).coerceAtLeast(0)
        val top = ((height - side) / 2).coerceAtLeast(0)
        return listOf(left, top, left + side, top + side)
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = ((color shr 16 and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = ((color shr 8 and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((color and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
