package com.inkplan.handwriting.ocr

import com.inkplan.handwriting.data.TaskPriority
import com.inkplan.handwriting.data.TaskSource

data class OcrBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float = 0.9f
) {
    val centerY: Float get() = (top + bottom) * 0.5f
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val width: Float get() = (right - left).coerceAtLeast(1f)
}

enum class OcrEngineUsed(val displayName: String, val taskSource: String) {
    PPOCR_ONNX("PP-OCR ONNX 离线引擎", TaskSource.OCR_PPOCR),
    MLKIT_CHINESE("Google ML Kit 中文离线引擎", TaskSource.OCR_MLKIT)
}

enum class OcrFallbackReason {
    MISSING_PPOCR_MODELS,
    PPOCR_RUNTIME_ERROR
}

enum class PpOcrModelSource {
    IMPORTED,
    BUNDLED,
    INCOMPLETE,
    MISSING
}

data class OcrRecognitionResult(
    val boxes: List<OcrBox>,
    val engineUsed: OcrEngineUsed,
    val elapsedMs: Long,
    val fallbackNotice: String? = null,
    val fallbackReason: OcrFallbackReason? = null,
    val fallbackDetail: String? = null
)

data class PpOcrModelStatus(
    val isReady: Boolean,
    val sourceLabel: String,
    val source: PpOcrModelSource,
    val hasDet: Boolean,
    val hasRec: Boolean,
    val hasKeys: Boolean,
    val totalBytes: Long
)

data class ParsedDraftItem(
    val localId: Long,
    val title: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val category: String = "日程",
    val isSelected: Boolean = true,
    val reminderEnabled: Boolean = false
)

data class ParsedPlanResult(
    val detectedDate: String?,
    val items: List<ParsedDraftItem>,
    val rawText: String
)
