package com.inkplan.handwriting.ocr

import com.inkplan.handwriting.data.TaskPriority
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

object HandwrittenPlanParser {

    private data class VisualRow(
        val text: String,
        val left: Float,
        val top: Float,
        val bottom: Float,
        val height: Float
    )

    private data class LogicalLine(
        val text: String,
        val left: Float,
        val top: Float,
        val bottom: Float,
        val hadStarter: Boolean
    )

    private val isoDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private val fullDateRegex = Regex("(\\d{4})[-./年](\\d{1,2})[-./月](\\d{1,2})日?")
    private val monthDayZhRegex = Regex("(\\d{1,2})月(\\d{1,2})日?")
    private val monthDaySlashRegex = Regex("^\\s*(\\d{1,2})/(\\d{1,2})(?=\\s|$|[周週星(（])")
    private val enMonthPattern =
        "(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t|tember)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)"
    private val enMonthFirstDateRegex = Regex(
        "\\b$enMonthPattern\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:\\s*,?\\s*(\\d{4}))?\\b",
        RegexOption.IGNORE_CASE
    )
    private val enDayFirstDateRegex = Regex(
        "\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+$enMonthPattern(?:\\s*,?\\s*(\\d{4}))?\\b",
        RegexOption.IGNORE_CASE
    )

    // Longer tokens first so substring matches don't leave fragments
    private val headerTitleTokens = listOf(
        "今日计划", "每日计划", "日常计划", "待办事项", "待办清单", "今日日程", "今日待办", "计划表", "日程表",
        "今日計畫", "每日計畫", "日常計畫", "待辦事項", "待辦清單", "今日待辦", "計畫表", "待辦", "計畫", "清單",
        "本日の予定", "今日の予定", "今日のタスク", "やることリスト", "やること", "スケジュール", "予定表", "予定", "タスク",
        "TODAY'S PLAN", "TODAY PLAN", "TO-DO LIST", "TO DO LIST", "TODO LIST", "DAILY PLAN", "CHECKLIST", "SCHEDULE", "TASKS", "TO DO", "TODO", "PLAN",
        "清单", "日程", "计划"
    )

    private val weekdayTokenRegex = Regex(
        "(?:星期|周|週)[一二三四五六日天]|(?:月|火|水|木|金|土|日)曜日|[\\(（][月火水木金土日][\\)）]|\\b(?:Mon(?:day)?|Tue(?:sday)?|Wed(?:nesday)?|Thu(?:rsday)?|Fri(?:day)?|Sat(?:urday)?|Sun(?:day)?)\\b",
        RegexOption.IGNORE_CASE
    )

    // Bullet / numbering prefixes (never treats HH:mm as a numbered prefix)
    private val listStarterRegex = Regex(
        """^\s*(?:\[\s*[xX✓√]?\s*\]|【\s*[xX✓√]?\s*】|[□☐☑✓√○●◉•·*\-—–]+|\(\d{1,2}\)|（\d{1,2}）|[①②③④⑤⑥⑦⑧⑨⑩]|\d{1,2}[.、)）]|[一二三四五六七八九十]+[、.．)）])\s*"""
    )

    private val periodTokenPattern =
        "(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|今晚|午前|午後|朝|昼|夕方|夜|今夜|AM|PM)"

    private val leadingTimeHintRegex = Regex(
        """^\s*(?:凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|今晚|午前|午後|朝|昼|夕方|夜|今夜)?\s*(?:\d{1,2}\s*[:：]\s*\d{2}|\d{1,2}\s*[点點时時]|\d{1,2}\s*(?:am|pm)\b)""",
        RegexOption.IGNORE_CASE
    )

    // 1. Range like 09:00-10:30 or 9:00 AM - 10:30 AM
    private val colonTimeRangeRegex = Regex(
        """(?:$periodTokenPattern\s*)?(\d{1,2})\s*[:：]\s*(\d{2})\s*(AM|PM)?\s*(?:[-~〜～—–至到]|\s+to\s+)\s*(?:$periodTokenPattern\s*)?(\d{1,2})\s*[:：]\s*(\d{2})\s*(AM|PM)?""",
        RegexOption.IGNORE_CASE
    )

    // 2. Chinese / Japanese spoken time range like 9点-10点半 or 午前9時〜10時半
    private val spokenTimeRangeRegex = Regex(
        """(?:(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|今晚|午前|午後|朝|昼|夕方|夜|今夜)\s*)?([0-9零一二两兩三四五六七八九十]{1,3})\s*[点點时時]\s*(半|(\d{1,2})分?)?\s*[-~〜～—–至到]\s*(?:(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|今晚|午前|午後|朝|昼|夕方|夜|今夜)\s*)?([0-9零一二两兩三四五六七八九十]{1,3})\s*[点點时時]\s*(半|(\d{1,2})分?)?"""
    )

    // 3. English am/pm range like 9am-11am or 9 AM - 10:30 AM
    private val ampmHourRangeRegex = Regex(
        """\b(\d{1,2})(?::(\d{2}))?\s*(AM|PM)\s*(?:[-~〜～—–]|\s+to\s+)\s*(\d{1,2})(?::(\d{2}))?\s*(AM|PM)\b""",
        RegexOption.IGNORE_CASE
    )

    // 4. Single HH:mm with optional prefix/suffix period
    private val colonSingleTimeRegex = Regex(
        """(?:$periodTokenPattern\s*)?(\d{1,2})\s*[:：]\s*(\d{2})\s*(AM|PM)?""",
        RegexOption.IGNORE_CASE
    )

    // 5. Spoken single time like 上午9点半 / 午後2時半 / 9点
    private val spokenSingleTimeRegex = Regex(
        """(?:(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|今晚|午前|午後|朝|昼|夕方|夜|今夜)\s*)([0-9零一二两兩三四五六七八九十]{1,3})\s*[点點时時]\s*(半|(\d{1,2})分?)?|^\s*([0-9零一二两兩三四五六七八九十]{1,3})\s*[点點时時]\s*(半|(\d{1,2})分?)?"""
    )

    // 6. Single English hour+am/pm like 2pm / 8 AM
    private val ampmHourSingleRegex = Regex(
        """\b(\d{1,2})\s*(AM|PM)\b""",
        RegexOption.IGNORE_CASE
    )

    private val priorityStripRegex = Regex(
        """([★☆‼]+|!{2,3}|\[(?:高|HIGH)\]|【(?:高|HIGH)】|\((?:高|HIGH)\))""",
        RegexOption.IGNORE_CASE
    )
    private val priorityWordPrefixRegex = Regex(
        """^\s*(?:重要|紧急|緊急|優先|URGENT|IMPORTANT)\s*[:：\-]\s*""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        boxes: List<OcrBox>,
        referenceDate: LocalDate = LocalDate.now()
    ): ParsedPlanResult {
        val validBoxes = boxes.filter { it.text.isNotBlank() }
        if (validBoxes.isEmpty()) {
            return ParsedPlanResult(detectedDate = null, items = emptyList(), rawText = "")
        }

        val heights = validBoxes.map { it.height }.filter { it >= 8f }.sorted()
        val medianHeight = if (heights.isNotEmpty()) heights[heights.size / 2] else 24f

        val visualRows = groupIntoVisualRows(validBoxes, medianHeight)
        val rawText = visualRows.joinToString("\n") { it.text }

        var detectedDate: String? = null
        val contentRows = mutableListOf<VisualRow>()

        for ((index, row) in visualRows.withIndex()) {
            val trimmed = row.text.trim()
            if (trimmed.isBlank()) continue

            if (detectedDate == null && index <= 2) {
                detectedDate = extractDateFromLine(trimmed, referenceDate, allowSlashDate = index <= 1)
            }

            if (index <= 2 && isHeaderOnlyRow(trimmed)) {
                continue
            }
            contentRows.add(row)
        }

        val logicalLines = mergeContinuationRows(contentRows, medianHeight)

        val items = mutableListOf<ParsedDraftItem>()
        var nextId = 1L
        for (line in logicalLines) {
            val draft = parseSingleItem(line.text, nextId) ?: continue
            items.add(draft)
            nextId++
        }

        return ParsedPlanResult(
            detectedDate = detectedDate,
            items = items,
            rawText = rawText
        )
    }

    fun parsePlainText(
        rawText: String,
        referenceDate: LocalDate = LocalDate.now()
    ): ParsedPlanResult {
        val lines = rawText.lines()
        val syntheticBoxes = mutableListOf<OcrBox>()
        var top = 0f
        for (line in lines) {
            if (line.isBlank()) {
                top += 40f
                continue
            }
            val leadingSpaces = line.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            val left = leadingSpaces * 18f
            val trimmed = line.trim()
            syntheticBoxes.add(
                OcrBox(
                    text = trimmed,
                    left = left,
                    top = top,
                    right = left + trimmed.length * 24f,
                    bottom = top + 30f
                )
            )
            top += 42f
        }
        return parse(syntheticBoxes, referenceDate)
    }

    private fun groupIntoVisualRows(boxes: List<OcrBox>, medianHeight: Float): List<VisualRow> {
        val sortedByY = boxes.sortedBy { it.centerY }
        val buckets = mutableListOf<MutableList<OcrBox>>()

        for (box in sortedByY) {
            val currentBucket = buckets.lastOrNull()
            if (currentBucket == null) {
                buckets.add(mutableListOf(box))
            } else {
                val bucketCenterY = currentBucket.map { it.centerY }.average().toFloat()
                val bucketHeight = currentBucket.map { it.height }.average().toFloat()
                val tolerance = max(max(bucketHeight, box.height), medianHeight) * 0.55f
                if (abs(box.centerY - bucketCenterY) <= tolerance) {
                    currentBucket.add(box)
                } else {
                    buckets.add(mutableListOf(box))
                }
            }
        }

        return buckets.map { rowBoxes ->
            val ordered = rowBoxes.sortedBy { it.left }
            val sb = StringBuilder()
            var prev: OcrBox? = null
            val rowHeight = ordered.map { it.height }.average().toFloat()

            for (box in ordered) {
                val part = box.text.trim()
                if (part.isEmpty()) continue
                if (prev != null && sb.isNotEmpty()) {
                    val gap = box.left - prev.right
                    val lastChar = sb.last()
                    val firstChar = part.first()
                    val bothAsciiWord = lastChar.isAsciiAlphaNum() && firstChar.isAsciiAlphaNum()
                    if (gap > rowHeight * 0.35f || bothAsciiWord) {
                        sb.append(' ')
                    }
                }
                sb.append(part)
                prev = box
            }

            VisualRow(
                text = sb.toString().trim(),
                left = ordered.minOf { it.left },
                top = ordered.minOf { it.top },
                bottom = ordered.maxOf { it.bottom },
                height = rowHeight
            )
        }.filter { it.text.isNotBlank() }
    }

    private fun Char.isAsciiAlphaNum(): Boolean =
        this in '0'..'9' || this in 'a'..'z' || this in 'A'..'Z' || this == ':' || this == '-'

    private fun mergeContinuationRows(
        rows: List<VisualRow>,
        medianHeight: Float
    ): List<LogicalLine> {
        val merged = mutableListOf<LogicalLine>()
        for (row in rows) {
            val hasStarter = listStarterRegex.containsMatchIn(row.text)
            val startsWithTime = leadingTimeHintRegex.containsMatchIn(row.text)
            val prev = merged.lastOrNull()

            val shouldMerge = prev != null &&
                !hasStarter &&
                !startsWithTime &&
                (row.top - prev.bottom) < medianHeight * 0.85f &&
                (
                    (prev.hadStarter && (row.left - prev.left) > medianHeight * 0.55f) ||
                        (row.left - prev.left) > medianHeight * 1.15f
                    )

            if (shouldMerge) {
                val target = prev!!
                val sep = if (target.text.lastOrNull()?.isAsciiAlphaNum() == true ||
                    row.text.firstOrNull()?.isAsciiAlphaNum() == true
                ) " " else ""
                merged[merged.lastIndex] = target.copy(
                    text = "${target.text}$sep${row.text}".trim(),
                    bottom = max(target.bottom, row.bottom)
                )
            } else {
                merged.add(
                    LogicalLine(
                        text = row.text,
                        left = row.left,
                        top = row.top,
                        bottom = row.bottom,
                        hadStarter = hasStarter
                    )
                )
            }
        }
        return merged
    }

    private fun extractDateFromLine(
        line: String,
        referenceDate: LocalDate,
        allowSlashDate: Boolean
    ): String? {
        fullDateRegex.find(line)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val d = m.groupValues[3].toIntOrNull() ?: return@let
            val parsed = runCatching { LocalDate.of(y, mo, d) }.getOrNull()
            if (parsed != null) return parsed.format(isoDateFormatter)
        }

        monthDayZhRegex.find(line)?.let { m ->
            val mo = m.groupValues[1].toIntOrNull() ?: return@let
            val d = m.groupValues[2].toIntOrNull() ?: return@let
            val parsed = runCatching { LocalDate.of(referenceDate.year, mo, d) }.getOrNull()
            if (parsed != null) return parsed.format(isoDateFormatter)
        }

        enMonthFirstDateRegex.find(line)?.let { m ->
            val mo = parseEnglishMonth(m.groupValues[1]) ?: return@let
            val d = m.groupValues[2].toIntOrNull() ?: return@let
            val y = m.groupValues[3].toIntOrNull() ?: referenceDate.year
            val parsed = runCatching { LocalDate.of(y, mo, d) }.getOrNull()
            if (parsed != null) return parsed.format(isoDateFormatter)
        }

        enDayFirstDateRegex.find(line)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = parseEnglishMonth(m.groupValues[2]) ?: return@let
            val y = m.groupValues[3].toIntOrNull() ?: referenceDate.year
            val parsed = runCatching { LocalDate.of(y, mo, d) }.getOrNull()
            if (parsed != null) return parsed.format(isoDateFormatter)
        }

        if (allowSlashDate) {
            monthDaySlashRegex.find(line)?.let { m ->
                val mo = m.groupValues[1].toIntOrNull() ?: return@let
                val d = m.groupValues[2].toIntOrNull() ?: return@let
                val parsed = runCatching { LocalDate.of(referenceDate.year, mo, d) }.getOrNull()
                if (parsed != null) return parsed.format(isoDateFormatter)
            }
        }

        return null
    }

    private fun parseEnglishMonth(token: String): Int? {
        return when (token.lowercase(Locale.ROOT).take(3)) {
            "jan" -> 1
            "feb" -> 2
            "mar" -> 3
            "apr" -> 4
            "may" -> 5
            "jun" -> 6
            "jul" -> 7
            "aug" -> 8
            "sep" -> 9
            "oct" -> 10
            "nov" -> 11
            "dec" -> 12
            else -> null
        }
    }

    private fun isHeaderOnlyRow(line: String): Boolean {
        var remaining = line
        remaining = fullDateRegex.replace(remaining, " ")
        remaining = monthDayZhRegex.replace(remaining, " ")
        remaining = enMonthFirstDateRegex.replace(remaining, " ")
        remaining = enDayFirstDateRegex.replace(remaining, " ")
        remaining = monthDaySlashRegex.replace(remaining, " ")
        remaining = weekdayTokenRegex.replace(remaining, " ")
        for (token in headerTitleTokens) {
            remaining = remaining.replace(token, " ", ignoreCase = true)
        }
        remaining = remaining.replace(Regex("""[\s\-—–·•.:：/\\|()（）\[\]【】,'’]+"""), "")
        return remaining.isEmpty()
    }

    private fun parseSingleItem(rawLine: String, localId: Long): ParsedDraftItem? {
        var text = rawLine.trim()
        if (text.isBlank()) return null

        val lower = text.lowercase(Locale.ROOT)
        val hasHighMarker = priorityStripRegex.containsMatchIn(text) ||
            text.contains("重要") ||
            text.contains("紧急") ||
            text.contains("緊急") ||
            lower.contains("urgent") ||
            lower.contains("important")
        val priority = if (hasHighMarker) TaskPriority.HIGH else TaskPriority.MEDIUM

        text = priorityStripRegex.replace(text, " ").trim()
        text = listStarterRegex.replaceFirst(text, "").trim()
        text = priorityWordPrefixRegex.replaceFirst(text, "").trim()

        if (text.isBlank()) return null

        val (startTime, endTime, textWithoutTime) = extractTimeAndStrip(text)
        val cleanedTitle = cleanupTitle(textWithoutTime).ifBlank { cleanupTitle(text) }
        if (cleanedTitle.isBlank()) return null

        val category = inferCategory(cleanedTitle)
        return ParsedDraftItem(
            localId = localId,
            title = cleanedTitle,
            startTime = startTime,
            endTime = endTime,
            priority = priority,
            category = category,
            isSelected = true,
            reminderEnabled = false
        )
    }

    private data class TimeExtractResult(
        val startTime: String?,
        val endTime: String?,
        val remainingText: String
    )

    private fun extractTimeAndStrip(text: String): TimeExtractResult {
        // Case 1: HH:mm - HH:mm (with optional prefix/suffix period)
        colonTimeRangeRegex.find(text)?.let { m ->
            val p1 = m.groupValues[1].ifBlank { m.groupValues[4] }
            val h1 = m.groupValues[2].toIntOrNull()
            val m1 = m.groupValues[3].toIntOrNull()
            val p2 = m.groupValues[5].ifBlank { m.groupValues[8] }.ifBlank { p1 }
            val h2 = m.groupValues[6].toIntOrNull()
            val m2 = m.groupValues[7].toIntOrNull()
            val s = formatNormalizedTime(p1, h1, m1)
            val e = formatNormalizedTime(p2, h2, m2)
            if (s != null && e != null) {
                return TimeExtractResult(s, e, text.removeRange(m.range))
            }
        }

        // Case 2: Spoken range like 9点-10点半 or 午前9時〜10時半
        spokenTimeRangeRegex.find(text)?.let { m ->
            val p1 = m.groupValues[1]
            val h1 = parseChineseOrDigitHour(m.groupValues[2])
            val min1 = parseMinuteSuffix(m.groupValues[3], m.groupValues[4])
            val p2 = m.groupValues[5].ifBlank { p1 }
            val h2 = parseChineseOrDigitHour(m.groupValues[6])
            val min2 = parseMinuteSuffix(m.groupValues[7], m.groupValues[8])
            val s = formatNormalizedTime(p1, h1, min1)
            val e = formatNormalizedTime(p2, h2, min2)
            if (s != null && e != null) {
                return TimeExtractResult(s, e, text.removeRange(m.range))
            }
        }

        // Case 3: English AM/PM range like 9am-11am or 9 AM - 10:30 AM
        ampmHourRangeRegex.find(text)?.let { m ->
            val h1 = m.groupValues[1].toIntOrNull()
            val min1 = m.groupValues[2].toIntOrNull() ?: 0
            val p1 = m.groupValues[3]
            val h2 = m.groupValues[4].toIntOrNull()
            val min2 = m.groupValues[5].toIntOrNull() ?: 0
            val p2 = m.groupValues[6]
            val s = formatNormalizedTime(p1, h1, min1)
            val e = formatNormalizedTime(p2, h2, min2)
            if (s != null && e != null) {
                return TimeExtractResult(s, e, text.removeRange(m.range))
            }
        }

        // Case 4: Single HH:mm
        colonSingleTimeRegex.find(text)?.let { m ->
            val period = m.groupValues[1].ifBlank { m.groupValues[4] }
            val h = m.groupValues[2].toIntOrNull()
            val min = m.groupValues[3].toIntOrNull()
            val s = formatNormalizedTime(period, h, min)
            if (s != null) {
                return TimeExtractResult(s, null, text.removeRange(m.range))
            }
        }

        // Case 5: Spoken single time like 上午9点半 / 午後2時半 / 夜8時 / 9点
        spokenSingleTimeRegex.find(text)?.let { m ->
            val period = m.groupValues[1]
            val rawHour = m.groupValues[2].ifBlank { m.groupValues[5] }
            val rawHalfOrMin = m.groupValues[3].ifBlank { m.groupValues[6] }
            val rawMinDigits = m.groupValues[4].ifBlank { m.groupValues[7] }
            val h = parseChineseOrDigitHour(rawHour)
            val min = parseMinuteSuffix(rawHalfOrMin, rawMinDigits)
            val s = formatNormalizedTime(period, h, min)
            if (s != null) {
                return TimeExtractResult(s, null, text.removeRange(m.range))
            }
        }

        // Case 6: Single English hour with AM/PM like 2pm / 8 AM
        ampmHourSingleRegex.find(text)?.let { m ->
            val h = m.groupValues[1].toIntOrNull()
            val p = m.groupValues[2]
            val s = formatNormalizedTime(p, h, 0)
            if (s != null) {
                return TimeExtractResult(s, null, text.removeRange(m.range))
            }
        }

        return TimeExtractResult(null, null, text)
    }

    private fun parseMinuteSuffix(fullSuffix: String, digitsGroup: String): Int? {
        if (fullSuffix.isBlank()) return 0
        if (fullSuffix == "半") return 30
        val mins = digitsGroup.toIntOrNull() ?: return 0
        return if (mins in 0..59) mins else null
    }

    private fun parseChineseOrDigitHour(token: String): Int? {
        token.toIntOrNull()?.let { return it }
        return when (token) {
            "零", "〇" -> 0
            "一" -> 1
            "二", "两", "兩" -> 2
            "三" -> 3
            "四" -> 4
            "五" -> 5
            "六" -> 6
            "七" -> 7
            "八" -> 8
            "九" -> 9
            "十" -> 10
            "十一" -> 11
            "十二" -> 12
            else -> null
        }
    }

    private fun formatNormalizedTime(period: String, rawHour: Int?, rawMinute: Int?): String? {
        if (rawHour == null || rawMinute == null) return null
        if (rawMinute !in 0..59) return null
        var h = rawHour
        val p = period.trim().uppercase(Locale.ROOT)
        when {
            p in listOf("下午", "傍晚", "晚上", "今晚", "午後", "夕方", "夜", "今夜", "PM") -> {
                if (h in 1..11) h += 12
            }
            p in listOf("中午", "昼") -> {
                if (h in 1..10) h += 12
            }
            p in listOf("凌晨", "早上", "早晨", "上午", "午前", "朝", "AM") -> {
                if (h == 12) h = 0
            }
        }
        if (h !in 0..23) return null
        return String.format("%02d:%02d", h, rawMinute)
    }

    private fun cleanupTitle(text: String): String {
        return text
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimStart('-', '—', '–', '~', '〜', '～', ':', '：', ',', '，', '、', '.', '。')
            .trimEnd('-', '—', '–', '~', '〜', '～', ':', '：', ',', '，')
            .trim()
    }

    private fun inferCategory(title: String): String {
        val lower = title.lowercase(Locale.ROOT)
        return when {
            listOf(
                "会议", "會議", "评审", "評審", "汇报", "匯報", "周报", "週報", "日报", "日報",
                "文档", "文件", "需求", "客户", "客戶", "邮件", "郵件", "加班", "项目", "專案",
                "接口", "介面", "沟通", "溝通", "对齐", "對齊", "ppt",
                "meeting", "sync", "review", "standup", "report", "email", "client", "project", "design", "api", "doc",
                "会議", "定例", "打ち合わせ", "打合せ", "資料", "仕様", "メール", "仕事", "報告", "送信"
            ).any { lower.contains(it) } -> "工作"

            listOf(
                "学习", "學習", "看书", "看書", "阅读", "閱讀", "背单词", "背單字", "英语", "英語",
                "课程", "課程", "复习", "複習", "练习", "練習", "论文", "論文", "刷题", "刷題", "笔记", "筆記",
                "study", "read", "book", "english", "course", "lecture", "homework", "practice",
                "読書", "勉強", "復習", "単語", "ノート"
            ).any { lower.contains(it) } -> "学习"

            listOf(
                "跑步", "健身", "运动", "運動", "锻炼", "鍛鍊", "复诊", "複診", "牙医", "牙醫",
                "医院", "醫院", "体检", "體檢", "吃药", "吃藥", "睡觉", "睡覺", "散步", "瑜伽", "游泳",
                "run", "running", "gym", "workout", "exercise", "dentist", "doctor", "hospital", "checkup", "yoga", "swim", "walk",
                "ランニング", "ジム", "歯医者", "病院", "健康", "散歩"
            ).any { lower.contains(it) } -> "健康"

            listOf(
                "买", "買", "快递", "快遞", "打扫", "打掃", "洗", "整理", "做饭", "做飯",
                "超市", "菜", "缴费", "繳費", "理发", "理髮", "修", "家务", "家務",
                "buy", "shop", "grocery", "groceries", "milk", "bread", "clean", "laundry", "cook", "package", "delivery",
                "買う", "買い物", "牛乳", "パン", "掃除", "洗濯", "宅配", "荷物"
            ).any { lower.contains(it) } -> "生活"

            else -> "日程"
        }
    }
}
