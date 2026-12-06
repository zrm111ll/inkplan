package com.inkplan.handwriting.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkplan.handwriting.data.DateUtils
import com.inkplan.handwriting.data.TaskCategories
import com.inkplan.handwriting.data.TaskPriority
import com.inkplan.handwriting.data.TaskSource
import com.inkplan.handwriting.data.TodoTaskEntity
import com.inkplan.handwriting.i18n.LocalAppStrings
import com.inkplan.handwriting.ui.components.InkButton
import com.inkplan.handwriting.ui.components.InkCard
import com.inkplan.handwriting.ui.components.InkCheckbox
import com.inkplan.handwriting.ui.components.InkChip
import com.inkplan.handwriting.ui.components.InkOutlineButton
import com.inkplan.handwriting.ui.components.TaskEditorSheet
import com.inkplan.handwriting.ui.components.inkTextFieldColors
import com.inkplan.handwriting.ui.theme.LocalInkColors

@Composable
fun TodayScreen(
    selectedDate: String,
    tasks: List<TodoTaskEntity>,
    weekTasks: List<TodoTaskEntity>,
    overdueTasks: List<TodoTaskEntity>,
    searchQuery: String,
    searchVisible: Boolean,
    selectedCategory: String?,
    hideCompleted: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectDate: (String) -> Unit,
    onShiftDate: (Long) -> Unit,
    onGoToday: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onToggleHideCompleted: () -> Unit,
    onToggleDone: (TodoTaskEntity) -> Unit,
    onPostponeTomorrow: (TodoTaskEntity) -> Unit,
    onCarryOverOverdue: () -> Unit,
    onSaveTask: (
        existing: TodoTaskEntity?,
        date: String,
        title: String,
        note: String,
        startTime: String?,
        endTime: String?,
        priority: TaskPriority,
        category: String,
        reminderEnabled: Boolean
    ) -> Unit,
    onDeleteTask: (TodoTaskEntity) -> Unit,
    onOpenScan: () -> Unit
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    var editorTask by remember { mutableStateOf<TodoTaskEntity?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }

    val todayStr = DateUtils.todayStr()
    val scheduledTasks = remember(tasks) { tasks.filter { !it.startTime.isNullOrBlank() } }
    val checklistTasks = remember(tasks) { tasks.filter { it.startTime.isNullOrBlank() } }
    val doneCount = remember(tasks) { tasks.count { it.isDone } }
    val totalCount = tasks.size

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 86.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (searchVisible) {
                item(key = "search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(strings.searchPlaceholder) },
                        singleLine = true,
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.cdClear,
                                    tint = colors.fgMuted,
                                    modifier = Modifier
                                        .clickable { onSearchQueryChange("") }
                                        .padding(6.dp)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = inkTextFieldColors()
                    )
                }
            }

            // Date navigator & 7-day week strip
            item(key = "date_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateUtils.displayDateTitle(selectedDate, strings),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.fg
                            )
                            Text(
                                text = selectedDate,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = colors.fgMuted
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedDate != todayStr) {
                                InkChip(
                                    text = strings.backToToday,
                                    selected = false,
                                    onClick = onGoToday
                                )
                            }
                            SmallIconSquareButton(onClick = { onShiftDate(-1) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = strings.cdPrevDay,
                                    tint = colors.fg,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            SmallIconSquareButton(onClick = { onShiftDate(1) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = strings.cdNextDay,
                                    tint = colors.fg,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    WeekStrip(
                        selectedDate = selectedDate,
                        todayStr = todayStr,
                        weekTasks = weekTasks,
                        onSelectDate = onSelectDate
                    )
                }
            }

            // Overdue banner
            if (overdueTasks.isNotEmpty() && selectedDate == todayStr) {
                item(key = "overdue") {
                    InkCard(
                        backgroundColor = colors.surfaceAlt,
                        borderColor = colors.borderStrong
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.overdueCountTitle(overdueTasks.size),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.fg
                                )
                                Text(
                                    text = strings.overdueSubtitle,
                                    fontSize = 11.sp,
                                    color = colors.fgSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            InkButton(
                                text = strings.carryOverTodayBtn,
                                onClick = onCarryOverOverdue
                            )
                        }
                    }
                }
            }

            // Progress summary & filters
            item(key = "progress_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InkCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (totalCount == 0) strings.noTasksToday else strings.todayProgressLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.fgSecondary
                            )
                            Text(
                                text = "$doneCount / $totalCount",
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = colors.fg
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val ratio = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount.toFloat()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.surfaceAlt)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .background(colors.invertedBg)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InkChip(
                            text = strings.filterAll,
                            selected = selectedCategory == null,
                            onClick = { onSelectCategory(null) }
                        )
                        TaskCategories.ALL.forEach { cat ->
                            InkChip(
                                text = strings.categoryLabel(cat),
                                selected = selectedCategory == cat,
                                onClick = {
                                    onSelectCategory(if (selectedCategory == cat) null else cat)
                                }
                            )
                        }
                        InkChip(
                            text = if (hideCompleted) strings.showCompleted else strings.hideCompleted,
                            selected = hideCompleted,
                            onClick = onToggleHideCompleted
                        )
                    }
                }
            }

            // Empty state
            if (tasks.isEmpty()) {
                item(key = "empty") {
                    InkCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = strings.emptyTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.fg
                            )
                            Text(
                                text = strings.emptySubtitle,
                                fontSize = 12.sp,
                                color = colors.fgSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                InkButton(
                                    text = strings.scanPlanBtn,
                                    onClick = onOpenScan
                                )
                                InkOutlineButton(
                                    text = strings.manualAddBtn,
                                    onClick = {
                                        editorTask = null
                                        isEditorOpen = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Scheduled Timeline Section
            if (scheduledTasks.isNotEmpty()) {
                item(key = "header_scheduled") {
                    SectionTitle(
                        title = strings.sectionScheduled,
                        countLabel = strings.itemCountFormat(scheduledTasks.size)
                    )
                }
                items(scheduledTasks, key = { "sch_${it.id}" }) { task ->
                    TaskRowCard(
                        task = task,
                        isScheduled = true,
                        onToggleDone = { onToggleDone(task) },
                        onClick = {
                            editorTask = task
                            isEditorOpen = true
                        },
                        onPostponeTomorrow = { onPostponeTomorrow(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }

            // Untimed Checklist Section
            if (checklistTasks.isNotEmpty()) {
                item(key = "header_checklist") {
                    SectionTitle(
                        title = strings.sectionChecklist,
                        countLabel = strings.itemCountFormat(checklistTasks.size)
                    )
                }
                items(checklistTasks, key = { "chk_${it.id}" }) { task ->
                    TaskRowCard(
                        task = task,
                        isScheduled = false,
                        onToggleDone = { onToggleDone(task) },
                        onClick = {
                            editorTask = task
                            isEditorOpen = true
                        },
                        onPostponeTomorrow = { onPostponeTomorrow(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }
        }

        // Bottom dual action bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InkOutlineButton(
                text = strings.addTodoBtn,
                onClick = {
                    editorTask = null
                    isEditorOpen = true
                },
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .weight(1.35f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.invertedBg)
                    .clickable(onClick = onOpenScan)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = colors.invertedFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.scanToTodoBtn,
                        color = colors.invertedFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (isEditorOpen) {
        TaskEditorSheet(
            initialTask = editorTask,
            defaultDate = selectedDate,
            onDismiss = { isEditorOpen = false },
            onSave = { date, title, note, startTime, endTime, priority, category, reminderEnabled ->
                onSaveTask(
                    editorTask,
                    date,
                    title,
                    note,
                    startTime,
                    endTime,
                    priority,
                    category,
                    reminderEnabled
                )
                isEditorOpen = false
            },
            onDelete = editorTask?.let { existing ->
                {
                    onDeleteTask(existing)
                    isEditorOpen = false
                }
            }
        )
    }
}

@Composable
private fun WeekStrip(
    selectedDate: String,
    todayStr: String,
    weekTasks: List<TodoTaskEntity>,
    onSelectDate: (String) -> Unit
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    val base = DateUtils.parseDate(selectedDate) ?: DateUtils.today()
    val weekStart = base.minusDays((base.dayOfWeek.value - 1).toLong())
    val byDate = remember(weekTasks) { weekTasks.groupBy { it.date } }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (i in 0 until 7) {
            val d = weekStart.plusDays(i.toLong())
            val dStr = DateUtils.formatDate(d)
            val isSelected = dStr == selectedDate
            val isToday = dStr == todayStr
            val dayTasks = byDate[dStr].orEmpty()
            val allDone = dayTasks.isNotEmpty() && dayTasks.all { it.isDone }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) colors.invertedBg else colors.surface)
                    .border(
                        width = if (isToday && !isSelected) 1.5.dp else 1.dp,
                        color = when {
                            isSelected -> colors.invertedBg
                            isToday -> colors.borderStrong
                            else -> colors.border
                        },
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectDate(dStr) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = strings.weekdayShort(d.dayOfWeek.value),
                    fontSize = 10.sp,
                    color = if (isSelected) colors.invertedFg else colors.fgMuted
                )
                Text(
                    text = d.dayOfMonth.toString(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (isSelected) colors.invertedFg else colors.fg
                )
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

@Composable
private fun SectionTitle(title: String, countLabel: String) {
    val colors = LocalInkColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = colors.fgSecondary
        )
        Text(
            text = countLabel,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = colors.fgMuted
        )
    }
}

@Composable
private fun TaskRowCard(
    task: TodoTaskEntity,
    isScheduled: Boolean,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    onPostponeTomorrow: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    val priority = TaskPriority.fromLevel(task.priority)
    val timeRange = DateUtils.formatTimeRange(task.startTime, task.endTime)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (task.isDone) colors.surfaceAlt else colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (isScheduled && timeRange != null) {
            Column(
                modifier = Modifier
                    .width(68.dp)
                    .padding(end = 8.dp, top = 2.dp)
            ) {
                Text(
                    text = task.startTime.orEmpty(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (task.isDone) colors.fgMuted else colors.fg
                )
                if (!task.endTime.isNullOrBlank()) {
                    Text(
                        text = task.endTime,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.fgMuted
                    )
                }
            }
        }

        InkCheckbox(
            checked = task.isDone,
            onToggle = onToggleDone,
            isHighPriority = priority == TaskPriority.HIGH,
            modifier = Modifier.padding(top = 1.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = task.title,
                fontSize = 14.sp,
                fontWeight = if (task.isDone) FontWeight.Normal else FontWeight.Medium,
                color = if (task.isDone) colors.fgMuted else colors.fg,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (task.note.isNotBlank()) {
                Text(
                    text = task.note,
                    fontSize = 12.sp,
                    color = colors.fgSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniTag(text = strings.categoryLabel(task.category))
                if (priority == TaskPriority.HIGH) {
                    MiniTag(text = strings.badgeHighPriority, emphasized = true)
                }
                if (TaskSource.isOcr(task.source)) {
                    MiniTag(text = strings.badgeOcrImported)
                }
                if (task.reminderEnabled && !task.isDone) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = strings.cdReminderActive,
                        tint = colors.fgSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!task.isDone) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = strings.cdPostponeTomorrow,
                    tint = colors.fgMuted,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(onClick = onPostponeTomorrow)
                        .padding(5.dp)
                )
            }
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = strings.cdDelete,
                tint = colors.fgMuted,
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onDelete)
                    .padding(5.dp)
            )
        }
    }
}

@Composable
private fun MiniTag(text: String, emphasized: Boolean = false) {
    val colors = LocalInkColors.current
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
        color = if (emphasized) colors.invertedFg else colors.fgSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (emphasized) colors.invertedBg else colors.surfaceAlt)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

@Composable
private fun SmallIconSquareButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = LocalInkColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
