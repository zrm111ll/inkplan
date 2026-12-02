package com.inkplan.handwriting.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.inkplan.handwriting.data.DateUtils
import com.inkplan.handwriting.data.PaperEnhanceMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object ImagePreprocessor {

    fun decodeBitmapWithExif(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? {
        val resolver = context.contentResolver
        val orientation = resolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / (sampleSize * 2) >= maxDim && origH / (sampleSize * 2) >= maxDim) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val oriented = applyExifOrientation(decoded, orientation)
        val longest = max(oriented.width, oriented.height)
        return if (longest > maxDim) {
            val scale = maxDim.toFloat() / longest.toFloat()
            val targetW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
        } else {
            oriented
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun rotateBitmap90(source: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun cropNormalized(
        source: Bitmap,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Bitmap {
        val w = source.width
        val h = source.height
        val lNorm = min(left, right).coerceIn(0f, 1f)
        val rNorm = max(left, right).coerceIn(0f, 1f)
        val tNorm = min(top, bottom).coerceIn(0f, 1f)
        val bNorm = max(top, bottom).coerceIn(0f, 1f)

        val x = (lNorm * w).roundToInt().coerceIn(0, (w - 16).coerceAtLeast(0))
        val y = (tNorm * h).roundToInt().coerceIn(0, (h - 16).coerceAtLeast(0))
        val cropW = ((rNorm - lNorm) * w).roundToInt().coerceIn(16.coerceAtMost(w), w - x)
        val cropH = ((bNorm - tNorm) * h).roundToInt().coerceIn(16.coerceAtMost(h), h - y)

        if (x == 0 && y == 0 && cropW == w && cropH == h) {
            return source
        }
        return Bitmap.createBitmap(source, x, y, cropW, cropH)
    }

    fun applyEnhancement(source: Bitmap, mode: PaperEnhanceMode): Bitmap {
        if (mode == PaperEnhanceMode.ORIGINAL) return source

        val w = source.width
        val h = source.height
        val total = w * h
        val pixels = IntArray(total)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = IntArray(total)
        val sat = LongArray((w + 1) * (h + 1))
        val stride = w + 1

        for (y in 0 until h) {
            var rowSum = 0L
            val rowOffset = y * w
            val satRow = (y + 1) * stride
            val satPrevRow = y * stride
            for (x in 0 until w) {
                val c = pixels[rowOffset + x]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val yLum = (77 * r + 150 * g + 29 * b) ushr 8
                lum[rowOffset + x] = yLum
                rowSum += yLum
                sat[satRow + x + 1] = sat[satPrevRow + x + 1] + rowSum
            }
        }

        val radius = max(16, min(w, h) / 28)
        val out = IntArray(total)

        for (y in 0 until h) {
            val y1 = max(0, y - radius)
            val y2 = min(h - 1, y + radius)
            val topSat = y1 * stride
            val botSat = (y2 + 1) * stride
            val rowOffset = y * w
            for (x in 0 until w) {
                val x1 = max(0, x - radius)
                val x2 = min(w - 1, x + radius)
                val area = (x2 - x1 + 1) * (y2 - y1 + 1)
                val sum = sat[botSat + x2 + 1] - sat[topSat + x2 + 1] - sat[botSat + x1] + sat[topSat + x1]
                val localMean = max(24f, sum.toFloat() / area.toFloat())
                val raw = lum[rowOffset + x].toFloat()
                // Normalize shadow & uneven paper illumination
                val norm = (raw * 245f / localMean).coerceIn(0f, 255f)

                val mapped = when (mode) {
                    PaperEnhanceMode.PAPER_ENHANCE -> {
                        val stretched = ((norm - 24f) / 206f).coerceIn(0f, 1f)
                        (stretched.pow(1.20f) * 255f).roundToInt().coerceIn(0, 255)
                    }
                    PaperEnhanceMode.INK_SCAN -> {
                        // Suppress faint ruled lines & paper grain while keeping ink strokes crisp
                        if (norm >= 210f) {
                            255
                        } else {
                            val stretched = ((norm - 72f) / 138f).coerceIn(0f, 1f)
                            (stretched.pow(1.38f) * 255f).roundToInt().coerceIn(0, 255)
                        }
                    }
                    PaperEnhanceMode.ORIGINAL -> norm.roundToInt()
                }

                out[rowOffset + x] = (0xFF shl 24) or (mapped shl 16) or (mapped shl 8) or mapped
            }
        }

        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    fun saveScanImage(context: Context, bitmap: Bitmap): String? {
        return runCatching {
            val dir = File(context.filesDir, "scans").apply { mkdirs() }
            val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
            val maxSide = 720
            val longest = max(bitmap.width, bitmap.height)
            val thumb = if (longest > maxSide) {
                val scale = maxSide.toFloat() / longest.toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                    (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            FileOutputStream(file).use { out ->
                thumb.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            file.absolutePath
        }.getOrNull()
    }

    fun createDemoHandwrittenPlanBitmap(): Bitmap {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm ruled paper sheet
        canvas.drawColor(Color.rgb(249, 245, 236))

        val marginPaint = Paint().apply {
            color = Color.rgb(225, 198, 190)
            strokeWidth = 3f
        }
        canvas.drawLine(108f, 0f, 108f, height.toFloat(), marginPaint)

        val rulePaint = Paint().apply {
            color = Color.rgb(224, 228, 234)
            strokeWidth = 2f
        }
        var ruleY = 230f
        while (ruleY < height - 100f) {
            canvas.drawLine(72f, ruleY, width - 72f, ruleY, rulePaint)
            ruleY += 130f
        }

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 30, 38)
            textSize = 52f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 36, 54)
            textSize = 46f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }

        val todayStr = DateUtils.todayStr()
        canvas.drawText("$todayStr 今日计划", 136f, 208f, headerPaint)

        val sampleLines = listOf(
            "1. 09:00-10:30 产品需求评审会 ★" to -0.8f,
            "2. 11:00 整理接口文档并发送" to 0.5f,
            "3. 下午2点半 牙医复诊" to -0.4f,
            "□ 买牛奶、鸡蛋和全麦面包" to 0.7f,
            "□ 晚上8点 跑步 5 公里" to -0.6f,
            "□ 睡前阅读 30 分钟" to 0.3f
        )

        var y = 342f
        for ((line, angle) in sampleLines) {
            canvas.save()
            canvas.rotate(angle, 140f, y)
            canvas.drawText(line, 136f, y, inkPaint)
            canvas.restore()
            y += 130f
        }

        return bitmap
    }
}
