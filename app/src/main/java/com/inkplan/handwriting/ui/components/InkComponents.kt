package com.inkplan.handwriting.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkplan.handwriting.data.DateUtils
import com.inkplan.handwriting.data.TaskCategories
import com.inkplan.handwriting.data.TaskPriority
import com.inkplan.handwriting.data.TodoTaskEntity
import com.inkplan.handwriting.i18n.LocalAppStrings
import com.inkplan.handwriting.ui.theme.LocalInkColors

@Composable
fun InkCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalInkColors.current.border,
    backgroundColor: Color = LocalInkColors.current.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, borderColor, shape)
            .padding(14.dp),
        content = content
    )
}

@Composable
fun InkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalInkColors.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (enabled) colors.invertedBg else colors.border)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) colors.invertedFg else colors.fgMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun InkOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = LocalInkColors.current.borderStrong,
    textColor: Color = LocalInkColors.current.fg
) {
    val colors = LocalInkColors.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, if (enabled) borderColor else colors.border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) textColor else colors.fgMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun InkChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalInkColors.current
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.invertedBg else colors.surfaceAlt)
            .border(
                width = 1.dp,
                color = if (selected) colors.invertedBg else colors.border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) colors.invertedFg else colors.fgSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun InkCheckbox(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isHighPriority: Boolean = false
) {
    val colors = LocalInkColors.current
    val shape = RoundedCornerShape(4.dp)
    val boxBorder = when {
        checked -> colors.invertedBg
        isHighPriority -> colors.borderStrong
        else -> colors.fgMuted
    }
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(shape)
            .background(if (checked) colors.invertedBg else colors.surface)
            .border(if (isHighPriority && !checked) 2.dp else 1.5.dp, boxBorder, shape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            val strokeColor = colors.invertedFg
            Canvas(modifier = Modifier.size(14.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.14f, size.height * 0.52f)
                    lineTo(size.width * 0.42f, size.height * 0.78f)
                    lineTo(size.width * 0.88f, size.height * 0.22f)
                }
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    initialTask: TodoTaskEntity?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (
        date: String,
        title: String,
        note: String,
        startTime: String?,
        endTime: String?,
        priority: TaskPriority,
        category: String,
        reminderEnabled: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(initialTask) { mutableStateOf(initialTask?.title.orEmpty()) }
    var note by remember(initialTask) { mutableStateOf(initialTask?.note.orEmpty()) }
    var date by remember(initialTask, defaultDate) {
        mutableStateOf(initialTask?.date ?: defaultDate)
    }
    var startTimeText by remember(initialTask) {
        mutableStateOf(initialTask?.startTime.orEmpty())
    }
    var endTimeText by remember(initialTask) {
        mutableStateOf(initialTask?.endTime.orEmpty())
    }
    var priority by remember(initialTask) {
        mutableStateOf(TaskPriority.fromLevel(initialTask?.priority ?: TaskPriority.MEDIUM.level))
    }
    var category by remember(initialTask) {
        mutableStateOf(initialTask?.category ?: "日程")
    }
    var reminderEnabled by remember(initialTask) {
        mutableStateOf(initialTask?.reminderEnabled ?: false)
    }

    val normalizedStart = DateUtils.normalizeTimeHHmm(startTimeText)
    val normalizedEnd = DateUtils.normalizeTimeHHmm(endTimeText)
    val todayStr = DateUtils.todayStr()
    val tomorrowStr = DateUtils.formatDate(DateUtils.today().plusDays(1))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.bg,
        contentColor = colors.fg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialTask == null) strings.editorTitleNew else strings.editorTitleEdit,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                if (initialTask != null && onDelete != null) {
                    Text(
                        text = strings.deleteBtn,
                        color = colors.danger,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable(onClick = onDelete)
                            .padding(4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(strings.taskContentLabel) },
                placeholder = { Text(strings.taskContentPlaceholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = inkTextFieldColors()
            )

            // Date selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(strings.dateLabel, fontSize = 12.sp, color = colors.fgSecondary, fontWeight = FontWeight.Medium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    InkChip(
                        text = strings.todayBtn,
                        selected = date == todayStr,
                        onClick = { date = todayStr }
                    )
                    InkChip(
                        text = strings.tomorrowBtn,
                        selected = date == tomorrowStr,
                        onClick = { date = tomorrowStr }
                    )
                    InkChip(
                        text = strings.minusOneDay,
                        selected = false,
                        onClick = {
                            DateUtils.parseDate(date)?.minusDays(1)?.let {
                                date = DateUtils.formatDate(it)
                            }
                        }
                    )
                    InkChip(
                        text = strings.plusOneDay,
                        selected = false,
                        onClick = {
                            DateUtils.parseDate(date)?.plusDays(1)?.let {
                                date = DateUtils.formatDate(it)
                            }
                        }
                    )
                }
                Text(
                    text = "${strings.currentDatePrefix}${DateUtils.displayDateTitle(date, strings)} ($date)",
                    fontSize = 12.sp,
                    color = colors.fgMuted,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Time selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.timeRangeOptionalLabel,
                    fontSize = 12.sp,
                    color = colors.fgSecondary,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it },
                        label = { Text(strings.startTimeLabel) },
                        placeholder = { Text("09:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = inkTextFieldColors()
                    )
                    OutlinedTextField(
                        value = endTimeText,
                        onValueChange = { endTimeText = it },
                        label = { Text(strings.endTimeLabel) },
                        placeholder = { Text("10:30") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = inkTextFieldColors()
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("09:00", "10:30", "14:00", "16:00", "19:30", "21:00").forEach { preset ->
                        InkChip(
                            text = preset,
                            selected = normalizedStart == preset,
                            onClick = { startTimeText = preset }
                        )
                    }
                    if (startTimeText.isNotBlank() || endTimeText.isNotBlank()) {
                        InkChip(
                            text = strings.clearTimeBtn,
                            selected = false,
                            onClick = {
                                startTimeText = ""
                                endTimeText = ""
                                reminderEnabled = false
                            }
                        )
                    }
                }
            }

            // Local reminder switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .background(colors.surface, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.localReminderTitle, fontSize = 13.sp, color = colors.fg, fontWeight = FontWeight.Medium)
                    Text(
                        text = if (normalizedStart != null) {
                            strings.reminderHintWithTime(date, normalizedStart)
                        } else {
                            strings.reminderHintNeedTime
                        },
                        fontSize = 11.sp,
                        color = colors.fgMuted
                    )
                }
                Switch(
                    checked = reminderEnabled && normalizedStart != null,
                    onCheckedChange = { checked ->
                        if (normalizedStart != null) reminderEnabled = checked
                    },
                    enabled = normalizedStart != null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.invertedFg,
                        checkedTrackColor = colors.invertedBg
                    )
                )
            }

            // Priority & Category
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(strings.priorityLabel, fontSize = 12.sp, color = colors.fgSecondary, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        InkChip(
                            text = "${p.badge} ${strings.priorityLabel(p)}",
                            selected = priority == p,
                            onClick = { priority = p }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(strings.categoryLabelTitle, fontSize = 12.sp, color = colors.fgSecondary, fontWeight = FontWeight.Medium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TaskCategories.ALL.forEach { cat ->
                        InkChip(
                            text = strings.categoryLabel(cat),
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.noteOptionalLabel) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                colors = inkTextFieldColors()
            )

            HorizontalDivider(color = colors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InkOutlineButton(
                    text = strings.cancelBtn,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                InkButton(
                    text = strings.saveBtn,
                    enabled = title.trim().isNotEmpty(),
                    onClick = {
                        onSave(
                            date,
                            title.trim(),
                            note.trim(),
                            normalizedStart,
                            normalizedEnd,
                            priority,
                            category,
                            reminderEnabled && normalizedStart != null
                        )
                    },
                    modifier = Modifier.weight(1.6f)
                )
            }
        }
    }
}

@Composable
fun inkTextFieldColors() = LocalInkColors.current.let { colors ->
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.borderStrong,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.fg,
        unfocusedTextColor = colors.fg,
        focusedLabelColor = colors.fg,
        unfocusedLabelColor = colors.fgMuted,
        cursorColor = colors.fg
    )
}
