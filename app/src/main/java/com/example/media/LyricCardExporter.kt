package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object LyricCardExporter {
    fun shareLyricPoster(
        context: Context,
        title: String,
        artist: String,
        lyricsText: String,
        templateLabel: String,
        startColor: Int,
        endColor: Int,
        accentColor: Int
    ): Result<Unit> = runCatching {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(startColor, endColor),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle glass card container
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26FFFFFF
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 4f
            alpha = 160
        }
        val rect = RectF(72f, 120f, width - 72f, height - 120f)
        canvas.drawRoundRect(rect, 56f, 56f, cardPaint)
        canvas.drawRoundRect(rect, 56f, 56f, strokePaint)

        // Header badge
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.18f
        }
        canvas.drawText("LOWKEY • ${templateLabel.uppercase()}", 136f, 224f, badgePaint)

        // Lyrics body
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val contentWidth = width - 272
        val staticLayout = StaticLayout.Builder
            .obtain(lyricsText.trim().take(360), 0, lyricsText.trim().take(360).length, lyricPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(18f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(136f, 340f)
        staticLayout.draw(canvas)
        canvas.restore()

        // Track metadata footer
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 36f
            typeface = Typeface.DEFAULT
        }
        canvas.drawText(title.take(36), 136f, height - 245f, titlePaint)
        canvas.drawText(artist.take(44), 136f, height - 190f, artistPaint)

        val dir = File(context.cacheDir, "lyric_cards").apply { mkdirs() }
        val file = File(dir, "aura_lyric_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "\"$lyricsText\"\n— $title by $artist (via Lowkey)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Lyric Poster"))
    }
}
