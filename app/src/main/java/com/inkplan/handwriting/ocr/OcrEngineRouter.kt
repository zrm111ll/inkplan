package com.inkplan.handwriting.ocr

import android.graphics.Bitmap
import com.inkplan.handwriting.data.OcrEngineMode

class MissingPpOcrModelException : IllegalStateException("PP-OCR models missing")

class OcrEngineRouter(
    val modelManager: PpOcrModelManager,
    val ppOcrEngine: PpOcrOnnxEngine,
    private val mlKitEngine: MlKitChineseOcrEngine
) {
    suspend fun recognize(bitmap: Bitmap, mode: OcrEngineMode): OcrRecognitionResult {
        val start = System.currentTimeMillis()
        val ppStatus = modelManager.getStatus()

        return when (mode) {
            OcrEngineMode.PPOCR_ONLY -> {
                if (!ppStatus.isReady) {
                    throw MissingPpOcrModelException()
                }
                val boxes = ppOcrEngine.recognize(bitmap)
                OcrRecognitionResult(
                    boxes = boxes,
                    engineUsed = OcrEngineUsed.PPOCR_ONNX,
                    elapsedMs = System.currentTimeMillis() - start
                )
            }
            OcrEngineMode.MLKIT_ONLY -> {
                val boxes = mlKitEngine.recognize(bitmap)
                OcrRecognitionResult(
                    boxes = boxes,
                    engineUsed = OcrEngineUsed.MLKIT_CHINESE,
                    elapsedMs = System.currentTimeMillis() - start
                )
            }
            OcrEngineMode.AUTO_PPOCR_FIRST -> {
                if (ppStatus.isReady) {
                    runCatching {
                        val boxes = ppOcrEngine.recognize(bitmap)
                        OcrRecognitionResult(
                            boxes = boxes,
                            engineUsed = OcrEngineUsed.PPOCR_ONNX,
                            elapsedMs = System.currentTimeMillis() - start
                        )
                    }.getOrElse { err ->
                        val boxes = mlKitEngine.recognize(bitmap)
                        OcrRecognitionResult(
                            boxes = boxes,
                            engineUsed = OcrEngineUsed.MLKIT_CHINESE,
                            elapsedMs = System.currentTimeMillis() - start,
                            fallbackReason = OcrFallbackReason.PPOCR_RUNTIME_ERROR,
                            fallbackDetail = err.message
                        )
                    }
                } else {
                    val boxes = mlKitEngine.recognize(bitmap)
                    OcrRecognitionResult(
                        boxes = boxes,
                        engineUsed = OcrEngineUsed.MLKIT_CHINESE,
                        elapsedMs = System.currentTimeMillis() - start,
                        fallbackReason = OcrFallbackReason.MISSING_PPOCR_MODELS
                    )
                }
            }
        }
    }
}
