package com.inkplan.handwriting.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkplan.handwriting.data.DateUtils
import com.inkplan.handwriting.data.ScanBatchEntity
import com.inkplan.handwriting.data.TaskSource
import com.inkplan.handwriting.data.TodoTaskEntity
import com.inkplan.handwriting.i18n.LocalAppStrings
import com.inkplan.handwriting.ocr.OcrEngineUsed
import com.inkplan.handwriting.ui.components.InkCard
import com.inkplan.handwriting.ui.components.InkCheckbox
import com.inkplan.handwriting.ui.components.InkOutlineButton
import com.inkplan.handwriting.ui.theme.LocalInkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.time.YearMonth
import java.util.Date
import java.util.Locale

@Composable
fun CalendarScreen(
    displayedMonth: YearMonth,
    selectedDate: String,
    monthTasks: List<TodoTaskEntity>,
    scanBatches: List<ScanBatchEntity>,
    onShiftMonth: (Long) -> Unit,
    onSelectDate: (String) -> Unit,
    onJumpToTodayTab: (String) -> Unit,
    onToggleTaskDone: (TodoTaskEntity) -> Unit,
    onDeleteScanBatch: (ScanBatchEntity) -> Unit
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    val tasksByDate = remember(monthTasks) { monthTasks.groupBy { it.date } }
    val selectedDayTasks = tasksByDate[selectedDate].orEmpty()

    val totalCount = monthTasks.size
    val doneCount = remember(monthTasks) { monthTasks.count { it.isDone } }
    val ocrCount = remember(monthTasks) { monthTasks.count { TaskSource.isOcr(it.source) } }
    val ratePct = if (totalCount == 0) 0 else (doneCount * 100 / totalCount)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Monthly Stats
        item(key = "stats") {
            InkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.monthYearFormatter(displayedMonth.year, displayedMonth.monthValue),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.fg
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                .clickable { onShiftMonth(-1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = strings.cdPrevMonth,
                                tint = colors.fg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                .clickable { onShiftMonth(1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = strings.cdNextMonth,
                                tint = colors.fg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCell(label = strings.statTotal, value = "$totalCount", modifier = Modifier.weight(1f))
                    StatCell(label = strings.statDone, value = "$doneCount", modifier = Modifier.weight(1f))
                    StatCell(label = strings.statRate, value = "$ratePct%", modifier = Modifier.weight(1f))
                    StatCell(label = strings.statOcr, value = "$ocrCount", modifier = Modifier.weight(1f))
                }
            }
        }

        // Month Grid
        item(key = "grid") {
            InkCard {
                MonthGrid(
                    displayedMonth = displayedMonth,
                    selectedDate = selectedDate,
                    tasksByDate = tasksByDate,
                    onSelectDate = onSelectDate
                )
            }
        }

        // Selected Day Preview
        item(key = "selected_day_preview") {
            InkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = DateUtils.displayDateTitle(selectedDate, strings),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.fg
                        )
                        Text(
                            text = strings.dayItemCountFormat(selectedDayTasks.size),
                            fontSize = 11.sp,
                            color = colors.fgMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    InkOutlineButton(
                        text = strings.enterDayBtn,
                        onClick = { onJumpToTodayTab(selectedDate) }
                    )
                }

                if (selectedDayTasks.isEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = strings.noTasksThisDay,
                        fontSize = 13.sp,
                        color = colors.fgMuted
                    )
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedDayTasks.forEach { task ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InkCheckbox(
                                    checked = task.isDone,
                                    onToggle = { onToggleTaskDone(task) }
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                if (!task.startTime.isNullOrBlank()) {
                                    Text(
                                        text = task.startTime,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = colors.fgSecondary,
                                        modifier = Modifier.width(46.dp)
                                    )
                                }
                                Text(
                                    text = task.title,
                                    fontSize = 13.sp,
                                    color = if (task.isDone) colors.fgMuted else colors.fg,
                                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Scan History
        item(key = "scan_history_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentScansTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Text(
                    text = strings.itemCountFormat(scanBatches.size),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = colors.fgMuted
                )
            }
        }

        if (scanBatches.isEmpty()) {
            item(key = "scan_history_empty") {
                InkCard {
                    Text(
                        text = strings.noScanHistory,
                        fontSize = 13.sp,
                        color = colors.fgMuted
                    )
                }
            }
        } else {
            items(scanBatches, key = { "batch_${it.id}" }) { batch ->
                ScanBatchCard(
                    batch = batch,
                    onJumpToDate = { onJumpToTodayTab(batch.targetDate) },
                    onDelete = { onDeleteScanBatch(batch) }
                )
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalInkColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.surfaceAlt)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = colors.fg
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = colors.fgMuted
        )
    }
}

@Composable
private fun MonthGrid(
    displayedMonth: YearMonth,
    selectedDate: String,
    tasksByDate: Map<String, List<TodoTaskEntity>>,
    onSelectDate: (String) -> Unit
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    val todayStr = DateUtils.todayStr()
    val firstDay = displayedMonth.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val daysInMonth = displayedMonth.lengthOfMonth()
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            strings.weekdaysShort.forEach { w ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = w, fontSize = 11.sp, color = colors.fgMuted)
                }
            }
        }

        for (rowStart in 0 until totalCells step 7) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (col in 0 until 7) {
                    val cellIdx = rowStart + col
                    val dayNum = cellIdx - leadingBlanks + 1
                    if (dayNum < 1 || dayNum > daysInMonth) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val dateObj = displayedMonth.atDay(dayNum)
                        val dateStr = DateUtils.formatDate(dateObj)
                        val dayTasks = tasksByDate[dateStr].orEmpty()
                        val isSelected = dateStr == selectedDate
                        val isToday = dateStr == todayStr
                        val allDone = dayTasks.isNotEmpty() && dayTasks.all { it.isDone }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) colors.invertedBg else colors.surfaceAlt)
                                .border(
                                    width = if (isToday && !isSelected) 1.5.dp else 0.5.dp,
                                    color = when {
                                        isSelected -> colors.invertedBg
                                        isToday -> colors.borderStrong
                                        else -> colors.border
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .clickable { onSelectDate(dateStr) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                fontSize = 12.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = FontFamily.Monospace,
                                color = if (isSelected) colors.invertedFg else colors.fg
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            dayTasks.isEmpty() -> colors.bg.copy(alpha = 0f)
                                            isSelected -> colors.invertedFg.copy(alpha = if (allDone) 1f else 0.55f)
                                            allDone -> colors.fg
                                            else -> colors.fgMuted
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanBatchCard(
    batch: ScanBatchEntity,
    onJumpToDate: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }

    val thumb by produceState<ImageBitmap?>(initialValue = null, key1 = batch.imagePath) {
        val path = batch.imagePath
        value = if (path != null && File(path).exists()) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            }
        } else {
            null
        }
    }

    val createdText = remember(batch.createdAt) {
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(batch.createdAt))
    }

    val engineDisplay = OcrEngineUsed.entries
        .firstOrNull { it.name == batch.engineUsed || it.displayName == batch.engineUsed }
        ?.let { strings.engineUsedName(it) }
        ?: batch.engineUsed

    InkCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = strings.cdThumb,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = strings.importedToDateFormat(batch.targetDate, batch.itemCount),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Text(
                    text = "$engineDisplay · $createdText",
                    fontSize = 11.sp,
                    color = colors.fgMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (expanded) strings.collapseRawText else strings.expandRawText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.fg,
                        modifier = Modifier.clickable { expanded = !expanded }
                    )
                    Text(
                        text = strings.jumpToDayBtn,
                        fontSize = 12.sp,
                        color = colors.fgSecondary,
                        modifier = Modifier.clickable(onClick = onJumpToDate)
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = strings.cdDelete,
                tint = colors.fgMuted,
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onDelete)
                    .padding(4.dp)
            )
        }

        if (expanded && batch.rawText.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = colors.border)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = batch.rawText,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = colors.fgSecondary
            )
        }
    }
}
