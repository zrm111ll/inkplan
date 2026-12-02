package com.inkplan.handwriting.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MlKitChineseOcrEngine {

    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    suspend fun recognize(bitmap: Bitmap): List<OcrBox> = suspendCancellableCoroutine { cont ->
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                if (!cont.isActive) return@addOnSuccessListener
                val boxes = mutableListOf<OcrBox>()
                var fallbackTop = 0f
                for (block in visionText.textBlocks) {
                    for (line in block.lines) {
                        val content = line.text.trim()
                        if (content.isBlank()) continue
                        val rect = line.boundingBox ?: block.boundingBox
                        if (rect != null) {
                            boxes.add(
                                OcrBox(
                                    text = content,
                                    left = rect.left.toFloat(),
                                    top = rect.top.toFloat(),
                                    right = rect.right.toFloat(),
                                    bottom = rect.bottom.toFloat(),
                                    confidence = 0.90f
                                )
                            )
                        } else {
                            boxes.add(
                                OcrBox(
                                    text = content,
                                    left = 0f,
                                    top = fallbackTop,
                                    right = bitmap.width.toFloat(),
                                    bottom = fallbackTop + 32f,
                                    confidence = 0.85f
                                )
                            )
                            fallbackTop += 40f
                        }
                    }
                }
                cont.resume(boxes)
            }
            .addOnFailureListener { err ->
                if (cont.isActive) {
                    cont.resumeWithException(err)
                }
            }
    }
}
