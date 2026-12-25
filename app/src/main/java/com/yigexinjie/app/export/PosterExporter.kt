package com.yigexinjie.app.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class PosterExportResult(
    val success: Boolean,
    val message: String,
    val shareUri: Uri? = null
)

object PosterExporter {
    suspend fun generateAndSavePoster(
        context: Context,
        event: HeartEventEntity,
        maskPrivateContent: Boolean,
        hideScore: Boolean
    ): PosterExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val width = 1080
            val padding = 72
            val innerW = width - padding * 2

            val photoBitmap = event.imagePath?.let { path ->
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            }

            val photoHeight = if (photoBitmap != null) 780 else 0

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#24302C")
                textSize = 52f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475550")
                textSize = 34f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7D8A85")
                textSize = 26f
            }
            val accentColor = if (event.type == EventType.KNOT) {
                Color.parseColor("#9B6B62")
            } else {
                Color.parseColor("#3D7A67")
            }
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            val bodyText = when {
                maskPrivateContent -> "「这段私密心事已轻轻折叠，只留光影与心情。」"
                event.content.length > 360 -> event.content.take(360) + "……"
                else -> event.content
            }

            val titleLayout = StaticLayout.Builder.obtain(event.title, 0, event.title.length, titlePaint, innerW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(12f, 1f)
                .build()
            val bodyLayout = StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, innerW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(16f, 1f)
                .build()

            val epilogueOrQuote = when {
                event.isReleased && !event.aiReleaseEpilogue.isNullOrBlank() -> "释怀结语 · ${event.aiReleaseEpilogue}"
                !event.imageCaption.isNullOrBlank() -> event.imageCaption
                else -> "把心事交给时光，把温柔留给自己。"
            }
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6D7A75")
                textSize = 27f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }
            val quoteLayout = StaticLayout.Builder.obtain(
                epilogueOrQuote, 0, epilogueOrQuote.length, quotePaint, innerW - 36
            ).setLineSpacing(10f, 1f).build()

            val totalHeight = (padding +
                photoHeight +
                (if (photoHeight > 0) 64 else 24) +
                90 + // date + badge row
                titleLayout.height + 36 +
                bodyLayout.height + 56 +
                quoteLayout.height + 64 +
                110).coerceAtLeast(1350)

            val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#F7F5F0"))

            // Outer editorial border
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E3DFD7")
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(
                RectF(32f, 32f, width - 32f, totalHeight - 32f),
                32f, 32f, borderPaint
            )

            var y = padding.toFloat()

            // Draw photo crop-centered with rounded rect clip
            if (photoBitmap != null) {
                val destRect = RectF(padding.toFloat(), y, (width - padding).toFloat(), y + photoHeight)
                val srcRatio = photoBitmap.width.toFloat() / photoBitmap.height.toFloat()
                val dstRatio = innerW.toFloat() / photoHeight.toFloat()
                val srcRect = if (srcRatio > dstRatio) {
                    val newW = (photoBitmap.height * dstRatio).toInt()
                    val left = (photoBitmap.width - newW) / 2
                    Rect(left, 0, left + newW, photoBitmap.height)
                } else {
                    val newH = (photoBitmap.width / dstRatio).toInt()
                    val top = (photoBitmap.height - newH) / 2
                    Rect(0, top, photoBitmap.width, top + newH)
                }
                canvas.save()
                val clipPath = android.graphics.Path().apply {
                    addRoundRect(destRect, 24f, 24f, android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
                canvas.drawBitmap(photoBitmap, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
                photoBitmap.recycle()
                y += photoHeight + 60f
            }

            // Date & badge row (ONE editorial style)
            val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#24302C")
                textSize = 68f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val dayStr = Formatters.formatDayNumber(event.eventTimeMillis)
            val monYear = Formatters.formatMonthYearEn(event.eventTimeMillis)
            canvas.drawText(dayStr, padding.toFloat(), y + 54f, dayPaint)
            canvas.drawText(monYear, padding + 104f, y + 48f, metaPaint)

            val badgeLabel = buildString {
                append(if (event.type == EventType.KNOT) "心结" else "开心")
                if (event.isReleased) {
                    append(" · 已释怀")
                } else if (!hideScore) {
                    append("  ${Formatters.formatScore(event.currentScore)}")
                } else {
                    append(" · ${Formatters.poeticEventIntensity(event)}")
                }
            }
            val badgeWidth = badgePaint.measureText(badgeLabel)
            canvas.drawText(badgeLabel, width - padding - badgeWidth, y + 48f, badgePaint)
            y += 96f

            // Subtle divider
            val linePaint = Paint().apply {
                color = Color.parseColor("#DCD7CE")
                strokeWidth = 2f
            }
            canvas.drawLine(padding.toFloat(), y, (width - padding).toFloat(), y, linePaint)
            y += 42f

            // Title
            canvas.save()
            canvas.translate(padding.toFloat(), y)
            titleLayout.draw(canvas)
            canvas.restore()
            y += titleLayout.height + 32f

            // Body
            canvas.save()
            canvas.translate(padding.toFloat(), y)
            bodyLayout.draw(canvas)
            canvas.restore()
            y += bodyLayout.height + 48f

            // Quote / epilogue block with left bar
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            canvas.drawRoundRect(
                RectF(padding.toFloat(), y + 4f, padding + 8f, y + quoteLayout.height + 8f),
                4f, 4f, barPaint
            )
            canvas.save()
            canvas.translate(padding + 28f, y)
            quoteLayout.draw(canvas)
            canvas.restore()

            // Footer watermark
            val footerY = totalHeight - 72f
            canvas.drawText("一个心结 · ONE HEART KNOT", padding.toFloat(), footerY, metaPaint)

            // Save to cache for sharing
            val cacheFolder = File(context.cacheDir, "posters").apply { mkdirs() }
            val fileName = "xinjie_poster_${event.id}_${System.currentTimeMillis()}.png"
            val shareFile = File(cacheFolder, fileName)
            FileOutputStream(shareFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }

            // Save copy to Gallery (MediaStore)
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/一个心结")
                }
            }
            val galleryUri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (galleryUri != null) {
                context.contentResolver.openOutputStream(galleryUri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            }
            bitmap.recycle()

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )
            PosterExportResult(true, "杂志海报已保存到相册「Pictures/一个心结」", shareUri)
        }.getOrElse { e ->
            PosterExportResult(false, "海报生成失败：${e.message ?: "未知错误"}")
        }
    }
}
