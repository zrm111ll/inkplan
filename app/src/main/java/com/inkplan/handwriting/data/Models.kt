package com.inkplan.handwriting.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.inkplan.handwriting.i18n.AppStrings
import com.inkplan.handwriting.i18n.ZhCnStrings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class TaskPriority(val level: Int, val label: String, val badge: String) {
    LOW(0, "低", "·"),
    MEDIUM(1, "中", "○"),
    HIGH(2, "高", "!");

    companion object {
        fun fromLevel(level: Int): TaskPriority =
            entries.firstOrNull { it.level == level } ?: MEDIUM
    }
}

object TaskCategories {
    val ALL = listOf("日程", "工作", "学习", "生活", "健康")

    fun normalizeCanonical(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        return when (cleaned.lowercase()) {
            "日程", "schedule", "予定" -> "日程"
            "工作", "work", "仕事" -> "工作"
            "学习", "學習", "study", "学習" -> "学习"
            "生活", "life" -> "生活"
            "健康", "health" -> "健康"
            else -> if (cleaned in ALL) cleaned else "日程"
        }
    }
}

object TaskSource {
    const val MANUAL = "MANUAL"
    const val OCR_PPOCR = "OCR_PPOCR"
    const val OCR_MLKIT = "OCR_MLKIT"

    fun isOcr(source: String): Boolean = source == OCR_PPOCR || source == OCR_MLKIT
}

enum class OcrEngineMode(val label: String, val description: String) {
    AUTO_PPOCR_FIRST(
        label = "自动（优先 PP-OCR）",
        description = "检测到 PP-OCR 模型时优先用于手写识别；未安装模型时自动使用内置 ML Kit 中文离线引擎"
    ),
    PPOCR_ONLY(
        label = "仅 PP-OCR ONNX",
        description = "开源端侧模型，中文手写与横线本场景更稳；需先内置或导入 det/rec/keys 模型文件"
    ),
    MLKIT_ONLY(
        label = "仅 ML Kit 中文",
        description = "安装包自带离线中文与数字识别模型，开箱即用，无需额外模型文件"
    );

    companion object {
        fun fromName(name: String?): OcrEngineMode =
            entries.firstOrNull { it.name == name } ?: AUTO_PPOCR_FIRST
    }
}

enum class PaperEnhanceMode(val label: String) {
    ORIGINAL("原图"),
    PAPER_ENHANCE("纸面增强"),
    INK_SCAN("高对比黑白");

    companion object {
        fun fromName(name: String?): PaperEnhanceMode =
            entries.firstOrNull { it.name == name } ?: PAPER_ENHANCE
    }
}

@Entity(
    tableName = "tasks",
    indices = [Index(value = ["date"]), Index(value = ["isDone"])]
)
data class TodoTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val title: String,
    val note: String = "",
    val startTime: String? = null,
    val endTime: String? = null,
    val isDone: Boolean = false,
    val completedAt: Long? = null,
    val priority: Int = TaskPriority.MEDIUM.level,
    val category: String = "日程",
    val reminderEnabled: Boolean = false,
    val sortOrder: Int = 0,
    val source: String = TaskSource.MANUAL,
    val scanBatchId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_batches")
data class ScanBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetDate: String,
    val engineUsed: String,
    val imagePath: String? = null,
    val rawText: String,
    val itemCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)

object DateUtils {
    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun today(): LocalDate = LocalDate.now()

    fun todayStr(): String = formatDate(today())

    fun formatDate(date: LocalDate): String = date.format(isoDateFormatter)

    fun parseDate(dateStr: String): LocalDate? =
        runCatching { LocalDate.parse(dateStr.trim(), isoDateFormatter) }.getOrNull()

    fun weekdayShortZh(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "一"
        DayOfWeek.TUESDAY -> "二"
        DayOfWeek.WEDNESDAY -> "三"
        DayOfWeek.THURSDAY -> "四"
        DayOfWeek.FRIDAY -> "五"
        DayOfWeek.SATURDAY -> "六"
        DayOfWeek.SUNDAY -> "日"
    }

    fun weekdayFullZh(date: LocalDate): String = "周${weekdayShortZh(date)}"

    fun displayDateTitle(dateStr: String, strings: AppStrings = ZhCnStrings): String {
        val date = parseDate(dateStr) ?: return dateStr
        val today = today()
        val tag = when (date) {
            today -> strings.todayTag
            today.plusDays(1) -> strings.tomorrowTag
            today.minusDays(1) -> strings.yesterdayTag
            else -> null
        }
        return strings.dateHeaderFormatter(date, tag)
    }

    fun isValidTimeHHmm(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return runCatching { LocalTime.parse(value.trim(), timeFormatter) }.isSuccess
    }

    fun normalizeTimeHHmm(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val trimmed = value.trim().replace("：", ":")
        val match = Regex("^(\\d{1,2}):(\\d{1,2})$").matchEntire(trimmed) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return String.format("%02d:%02d", h, m)
    }

    fun formatTimeRange(startTime: String?, endTime: String?): String? {
        val s = startTime?.takeIf { it.isNotBlank() }
        val e = endTime?.takeIf { it.isNotBlank() }
        return when {
            s != null && e != null -> "$s - $e"
            s != null -> s
            else -> null
        }
    }

    fun toEpochMillis(dateStr: String, timeStr: String): Long? {
        val d = parseDate(dateStr) ?: return null
        val t = runCatching { LocalTime.parse(timeStr.trim(), timeFormatter) }.getOrNull() ?: return null
        return LocalDateTime.of(d, t)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}
