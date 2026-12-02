package com.inkplan.handwriting.ocr

import android.graphics.Bitmap
import com.inkplan.handwriting.data.OcrEngineMode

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
                    throw IllegalStateException("未检测到 PP-OCR 模型，请先在「设置」导入 det.onnx / rec.onnx / keys.txt，或切换到自动模式使用内置 ML Kit")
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
                            fallbackNotice = "PP-OCR 推理异常（${err.message ?: "未知原因"}），已自动切换至内置 ML Kit 离线识别"
                        )
                    }
                } else {
                    val boxes = mlKitEngine.recognize(bitmap)
                    OcrRecognitionResult(
                        boxes = boxes,
                        engineUsed = OcrEngineUsed.MLKIT_CHINESE,
                        elapsedMs = System.currentTimeMillis() - start,
                        fallbackNotice = "未检测到 PP-OCR 模型，已自动使用内置 ML Kit 中文离线引擎"
                    )
                }
            }
        }
    }
}
