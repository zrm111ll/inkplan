package com.inkplan.handwriting.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PpOcrOnnxEngine(
    private val modelManager: PpOcrModelManager
) {
    private val lock = Any()
    private var env: OrtEnvironment? = null
    private var detSession: OrtSession? = null
    private var recSession: OrtSession? = null
    private var keys: List<String> = emptyList()
    private var loadedSignature: String? = null

    fun resetSessions() {
        synchronized(lock) {
            runCatching { detSession?.close() }
            runCatching { recSession?.close() }
            detSession = null
            recSession = null
            keys = emptyList()
            loadedSignature = null
        }
    }

    private fun ensureLoaded() {
        synchronized(lock) {
            val resolved = modelManager.resolveModels()
                ?: throw IllegalStateException("尚未配置 PP-OCR 模型（det.onnx / rec.onnx / keys.txt）")
            val signature = "${resolved.detFile.absolutePath}:${resolved.detFile.length()}:" +
                "${resolved.recFile.absolutePath}:${resolved.recFile.length()}:" +
                "${resolved.keysFile.absolutePath}:${resolved.keysFile.length()}"
            if (signature == loadedSignature && detSession != null && recSession != null && keys.isNotEmpty()) {
                return
            }

            runCatching { detSession?.close() }
            runCatching { recSession?.close() }

            val ortEnv = env ?: OrtEnvironment.getEnvironment().also { env = it }
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(4)
            }
            detSession = ortEnv.createSession(resolved.detFile.absolutePath, opts)
            recSession = ortEnv.createSession(resolved.recFile.absolutePath, opts)
            keys = loadKeys(resolved.keysFile)
            loadedSignature = signature
        }
    }

    private fun loadKeys(file: File): List<String> {
        val raw = file.readText(Charsets.UTF_8)
        val lines = raw.split('\n').map { it.trimEnd('\r') }
        return if (lines.isNotEmpty() && lines.last().isEmpty()) {
            lines.dropLast(1)
        } else {
            lines
        }
    }

    suspend fun recognize(bitmap: Bitmap): List<OcrBox> = withContext(Dispatchers.Default) {
        ensureLoaded()
        val ortEnv = env!!
        val det = detSession!!
        val rec = recSession!!
        val dict = keys

        val detectedRects = detectTextRegions(ortEnv, det, bitmap)
        if (detectedRects.isEmpty()) return@withContext emptyList()

        val sortedRects = detectedRects.sortedWith(
            compareBy<FloatArray> { (it[1] + it[3]) * 0.5f }.thenBy { it[0] }
        )

        val recImgHeight = detectRecInputHeight(rec)
        val boxes = mutableListOf<OcrBox>()
        for (rect in sortedRects) {
            val l = rect[0].roundToInt().coerceIn(0, (bitmap.width - 2).coerceAtLeast(0))
            val t = rect[1].roundToInt().coerceIn(0, (bitmap.height - 2).coerceAtLeast(0))
            val r = rect[2].roundToInt().coerceIn(l + 2, bitmap.width)
            val b = rect[3].roundToInt().coerceIn(t + 2, bitmap.height)
            val cropW = r - l
            val cropH = b - t
            if (cropW < 4 || cropH < 4) continue

            val crop = Bitmap.createBitmap(bitmap, l, t, cropW, cropH)
            val (text, confidence) = recognizeLine(ortEnv, rec, dict, crop, recImgHeight)
            if (text.isNotBlank() && confidence >= 0.15f) {
                boxes.add(
                    OcrBox(
                        text = text.trim(),
                        left = l.toFloat(),
                        top = t.toFloat(),
                        right = r.toFloat(),
                        bottom = b.toFloat(),
                        confidence = confidence
                    )
                )
            }
        }
        boxes
    }

    private fun detectRecInputHeight(rec: OrtSession): Int {
        val info = rec.inputInfo.values.firstOrNull()?.info as? TensorInfo ?: return 48
        val h = info.shape.getOrNull(2)?.toInt() ?: 48
        return if (h in 16..128) h else 48
    }

    private fun detectTextRegions(
        ortEnv: OrtEnvironment,
        det: OrtSession,
        bitmap: Bitmap
    ): List<FloatArray> {
        val origW = bitmap.width
        val origH = bitmap.height
        val maxSide = 960f
        val ratio = if (max(origW, origH) > maxSide) {
            maxSide / max(origW, origH).toFloat()
        } else {
            1f
        }

        val resizeW = (((origW * ratio).roundToInt() / 32) * 32).coerceAtLeast(32)
        val resizeH = (((origH * ratio).roundToInt() / 32) * 32).coerceAtLeast(32)
        val resized = if (resizeW == origW && resizeH == origH) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, resizeW, resizeH, true)
        }

        val planeSize = resizeW * resizeH
        val pixels = IntArray(planeSize)
        resized.getPixels(pixels, 0, resizeW, 0, 0, resizeW, resizeH)

        val buffer = FloatBuffer.allocate(3 * planeSize)
        val meanB = 0.406f
        val meanG = 0.456f
        val meanR = 0.485f
        val stdB = 0.225f
        val stdG = 0.224f
        val stdR = 0.229f

        for (i in 0 until planeSize) {
            val b = (pixels[i] and 0xFF) / 255f
            buffer.put(i, (b - meanB) / stdB)
        }
        for (i in 0 until planeSize) {
            val g = ((pixels[i] ushr 8) and 0xFF) / 255f
            buffer.put(planeSize + i, (g - meanG) / stdG)
        }
        for (i in 0 until planeSize) {
            val r = ((pixels[i] ushr 16) and 0xFF) / 255f
            buffer.put(2 * planeSize + i, (r - meanR) / stdR)
        }
        buffer.rewind()

        val inputName = det.inputNames.first()
        val probMap = FloatArray(planeSize)

        OnnxTensor.createTensor(
            ortEnv,
            buffer,
            longArrayOf(1L, 3L, resizeH.toLong(), resizeW.toLong())
        ).use { tensor ->
            det.run(mapOf(inputName to tensor)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val outBuf = outTensor.floatBuffer.duplicate()
                outBuf.rewind()
                val copyLen = min(planeSize, outBuf.remaining())
                outBuf.get(probMap, 0, copyLen)
            }
        }

        val scaleX = origW.toFloat() / resizeW.toFloat()
        val scaleY = origH.toFloat() / resizeH.toFloat()
        return extractBoxesFromProbMap(probMap, resizeW, resizeH, scaleX, scaleY)
    }

    private fun extractBoxesFromProbMap(
        probMap: FloatArray,
        width: Int,
        height: Int,
        scaleX: Float,
        scaleY: Float
    ): List<FloatArray> {
        val total = width * height
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        val results = mutableListOf<FloatArray>()
        val threshold = 0.30f

        for (start in 0 until total) {
            if (visited[start] || probMap[start] <= threshold) continue

            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = true

            var minX = width
            var minY = height
            var maxX = 0
            var maxY = 0
            var count = 0
            var probSum = 0f

            while (head < tail) {
                val idx = queue[head++]
                val x = idx % width
                val y = idx / width
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                count++
                probSum += probMap[idx]

                if (x > 0) {
                    val left = idx - 1
                    if (!visited[left] && probMap[left] > threshold) {
                        visited[left] = true
                        queue[tail++] = left
                    }
                }
                if (x + 1 < width) {
                    val right = idx + 1
                    if (!visited[right] && probMap[right] > threshold) {
                        visited[right] = true
                        queue[tail++] = right
                    }
                }
                if (y > 0) {
                    val up = idx - width
                    if (!visited[up] && probMap[up] > threshold) {
                        visited[up] = true
                        queue[tail++] = up
                    }
                }
                if (y + 1 < height) {
                    val down = idx + width
                    if (!visited[down] && probMap[down] > threshold) {
                        visited[down] = true
                        queue[tail++] = down
                    }
                }
            }

            if (count < 10) continue
            val avgScore = probSum / count.toFloat()
            if (avgScore < 0.45f) continue

            val bw = (maxX - minX + 1).toFloat()
            val bh = (maxY - minY + 1).toFloat()
            if (bw < 3f || bh < 3f) continue

            val unclipDist = ((bw * bh * 1.5f) / (2f * (bw + bh))).coerceIn(2f, bh * 0.85f)
            val expL = (minX - unclipDist).coerceAtLeast(0f) * scaleX
            val expR = (maxX + 1 + unclipDist).coerceAtMost(width.toFloat()) * scaleX
            val expT = (minY - unclipDist * 0.72f).coerceAtLeast(0f) * scaleY
            val expB = (maxY + 1 + unclipDist * 0.72f).coerceAtMost(height.toFloat()) * scaleY

            if (expR - expL >= 8f && expB - expT >= 6f) {
                results.add(floatArrayOf(expL, expT, expR, expB))
            }
        }

        return results
    }

    private fun recognizeLine(
        ortEnv: OrtEnvironment,
        rec: OrtSession,
        dict: List<String>,
        crop: Bitmap,
        targetHeight: Int
    ): Pair<String, Float> {
        val targetWidth = ceil(crop.width.toFloat() * targetHeight.toFloat() / crop.height.toFloat())
            .toInt()
            .coerceIn(8, 1280)
        val scaled = if (crop.width == targetWidth && crop.height == targetHeight) {
            crop
        } else {
            Bitmap.createScaledBitmap(crop, targetWidth, targetHeight, true)
        }

        val planeSize = targetWidth * targetHeight
        val pixels = IntArray(planeSize)
        scaled.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)

        val buffer = FloatBuffer.allocate(3 * planeSize)
        for (i in 0 until planeSize) {
            val b = (pixels[i] and 0xFF) / 255f
            buffer.put(i, (b - 0.5f) / 0.5f)
        }
        for (i in 0 until planeSize) {
            val g = ((pixels[i] ushr 8) and 0xFF) / 255f
            buffer.put(planeSize + i, (g - 0.5f) / 0.5f)
        }
        for (i in 0 until planeSize) {
            val r = ((pixels[i] ushr 16) and 0xFF) / 255f
            buffer.put(2 * planeSize + i, (r - 0.5f) / 0.5f)
        }
        buffer.rewind()

        val inputName = rec.inputNames.first()
        OnnxTensor.createTensor(
            ortEnv,
            buffer,
            longArrayOf(1L, 3L, targetHeight.toLong(), targetWidth.toLong())
        ).use { tensor ->
            rec.run(mapOf(inputName to tensor)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val shape = outTensor.info.shape
                val timeSteps = shape.getOrNull(1)?.toInt() ?: return "" to 0f
                val numClasses = shape.getOrNull(2)?.toInt() ?: return "" to 0f
                val outBuf = outTensor.floatBuffer.duplicate()
                outBuf.rewind()
                return ctcGreedyDecode(outBuf, timeSteps, numClasses, dict)
            }
        }
    }

    private fun ctcGreedyDecode(
        logits: FloatBuffer,
        timeSteps: Int,
        numClasses: Int,
        dict: List<String>
    ): Pair<String, Float> {
        val sb = StringBuilder()
        var prevIdx = 0
        var probSum = 0f
        var charCount = 0

        for (t in 0 until timeSteps) {
            val rowOffset = t * numClasses
            var bestIdx = 0
            var bestVal = Float.NEGATIVE_INFINITY
            var rowSum = 0f
            for (c in 0 until numClasses) {
                val v = logits.get(rowOffset + c)
                rowSum += v
                if (v > bestVal) {
                    bestVal = v
                    bestIdx = c
                }
            }

            if (bestIdx != 0 && bestIdx != prevIdx) {
                val token = when {
                    bestIdx in 1..dict.size -> dict[bestIdx - 1]
                    bestIdx == dict.size + 1 -> " "
                    else -> ""
                }
                if (token.isNotEmpty()) {
                    sb.append(token)
                    val prob = if (abs(rowSum - 1f) < 0.05f && bestVal in 0f..1f) {
                        bestVal
                    } else {
                        var expSum = 0f
                        for (c in 0 until numClasses) {
                            expSum += exp((logits.get(rowOffset + c) - bestVal).coerceAtLeast(-20f))
                        }
                        if (expSum > 0f) 1f / expSum else 0.5f
                    }
                    probSum += prob
                    charCount++
                }
            }
            prevIdx = bestIdx
        }

        val avgConf = if (charCount > 0) probSum / charCount else 0f
        return sb.toString() to avgConf
    }
}
