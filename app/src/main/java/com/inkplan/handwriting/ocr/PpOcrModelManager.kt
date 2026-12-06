package com.inkplan.handwriting.ocr

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

class PpOcrModelManager(context: Context) {

    enum class ModelSlot(val fileName: String, val displayName: String, val hint: String) {
        DET("det.onnx", "文本检测模型 (det.onnx)", "例如 ch_PP-OCRv4_det_infer.onnx"),
        REC("rec.onnx", "手写/文字识别模型 (rec.onnx)", "例如 ch_PP-OCRv4_rec_infer.onnx"),
        KEYS("keys.txt", "字符字典 (keys.txt)", "例如 ppocr_keys_v1.txt")
    }

    data class ResolvedModels(
        val detFile: File,
        val recFile: File,
        val keysFile: File,
        val sourceLabel: String
    )

    private val appContext = context.applicationContext
    private val importedDir = File(appContext.filesDir, "ocr_models").apply { mkdirs() }
    private val bundledCacheDir = File(appContext.filesDir, "ocr_models_bundled").apply { mkdirs() }

    fun getStatus(): PpOcrModelStatus {
        val impDet = File(importedDir, ModelSlot.DET.fileName)
        val impRec = File(importedDir, ModelSlot.REC.fileName)
        val impKeys = File(importedDir, ModelSlot.KEYS.fileName)

        val hasImpDet = impDet.exists() && impDet.length() > 0L
        val hasImpRec = impRec.exists() && impRec.length() > 0L
        val hasImpKeys = impKeys.exists() && impKeys.length() > 0L

        if (hasImpDet && hasImpRec && hasImpKeys) {
            return PpOcrModelStatus(
                isReady = true,
                sourceLabel = "已加载本地导入模型",
                source = PpOcrModelSource.IMPORTED,
                hasDet = true,
                hasRec = true,
                hasKeys = true,
                totalBytes = impDet.length() + impRec.length() + impKeys.length()
            )
        }

        val assetNames = runCatching { appContext.assets.list("ocr")?.toSet().orEmpty() }
            .getOrDefault(emptySet())
        val hasAssetDet = ModelSlot.DET.fileName in assetNames
        val hasAssetRec = ModelSlot.REC.fileName in assetNames
        val hasAssetKeys = ModelSlot.KEYS.fileName in assetNames

        if (hasAssetDet && hasAssetRec && hasAssetKeys) {
            val bundledBytes = ModelSlot.entries.sumOf { slot ->
                runCatching {
                    appContext.assets.openFd("ocr/${slot.fileName}").length
                }.getOrElse {
                    runCatching {
                        appContext.assets.open("ocr/${slot.fileName}").use { it.available().toLong() }
                    }.getOrDefault(0L)
                }
            }
            return PpOcrModelStatus(
                isReady = true,
                sourceLabel = "已就绪（APK 内置模型）",
                source = PpOcrModelSource.BUNDLED,
                hasDet = true,
                hasRec = true,
                hasKeys = true,
                totalBytes = bundledBytes
            )
        }

        val isIncomplete = hasImpDet || hasImpRec || hasImpKeys
        return PpOcrModelStatus(
            isReady = false,
            sourceLabel = if (isIncomplete) {
                "本地模型不完整（还需补齐缺失文件）"
            } else {
                "未安装 PP-OCR 模型（当前由内置 ML Kit 离线兜底）"
            },
            source = if (isIncomplete) PpOcrModelSource.INCOMPLETE else PpOcrModelSource.MISSING,
            hasDet = hasImpDet || hasAssetDet,
            hasRec = hasImpRec || hasAssetRec,
            hasKeys = hasImpKeys || hasAssetKeys,
            totalBytes = listOf(impDet, impRec, impKeys)
                .filter { it.exists() }
                .sumOf { it.length() }
        )
    }

    @Synchronized
    fun resolveModels(): ResolvedModels? {
        val impDet = File(importedDir, ModelSlot.DET.fileName)
        val impRec = File(importedDir, ModelSlot.REC.fileName)
        val impKeys = File(importedDir, ModelSlot.KEYS.fileName)
        if (impDet.exists() && impDet.length() > 0L &&
            impRec.exists() && impRec.length() > 0L &&
            impKeys.exists() && impKeys.length() > 0L
        ) {
            return ResolvedModels(impDet, impRec, impKeys, "本地导入模型")
        }

        val assetNames = runCatching { appContext.assets.list("ocr")?.toSet().orEmpty() }
            .getOrDefault(emptySet())
        if (ModelSlot.entries.all { it.fileName in assetNames }) {
            val det = ensureAssetCopied(ModelSlot.DET.fileName)
            val rec = ensureAssetCopied(ModelSlot.REC.fileName)
            val keys = ensureAssetCopied(ModelSlot.KEYS.fileName)
            if (det != null && rec != null && keys != null) {
                return ResolvedModels(det, rec, keys, "APK 内置模型")
            }
        }
        return null
    }

    private fun ensureAssetCopied(fileName: String): File? {
        val dest = File(bundledCacheDir, fileName)
        if (dest.exists() && dest.length() > 0L) return dest
        return runCatching {
            val tmp = File(bundledCacheDir, "$fileName.tmp")
            appContext.assets.open("ocr/$fileName").use { input ->
                FileOutputStream(tmp).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            if (dest.exists()) dest.delete()
            tmp.renameTo(dest)
            dest
        }.getOrNull()
    }

    fun importModelFile(uri: Uri, slot: ModelSlot): Result<Long> {
        return runCatching {
            val tmp = File(importedDir, "${slot.fileName}.tmp")
            val dest = File(importedDir, slot.fileName)
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: error("无法读取所选文件")

            val size = tmp.length()
            if (size <= 0L) {
                tmp.delete()
                error("文件为空，导入失败")
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            size
        }
    }

    fun clearImportedModels() {
        ModelSlot.entries.forEach { slot ->
            File(importedDir, slot.fileName).delete()
        }
    }
}
