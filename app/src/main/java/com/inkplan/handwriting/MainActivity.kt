package com.inkplan.handwriting

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inkplan.handwriting.i18n.LocalAppStrings
import com.inkplan.handwriting.i18n.stringsFor
import com.inkplan.handwriting.ui.InkPlanViewModel
import com.inkplan.handwriting.ui.MainTab
import com.inkplan.handwriting.ui.screens.CalendarScreen
import com.inkplan.handwriting.ui.screens.ScanFlowScreen
import com.inkplan.handwriting.ui.screens.SettingsScreen
import com.inkplan.handwriting.ui.screens.TodayScreen
import com.inkplan.handwriting.ui.theme.InkPlanTheme
import com.inkplan.handwriting.ui.theme.LocalInkColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: InkPlanViewModel = viewModel()
            val isDark by vm.darkTheme.collectAsState()
            val appLanguage by vm.appLanguage.collectAsState()
            val strings = remember(appLanguage) { stringsFor(appLanguage) }
            InkPlanTheme(darkTheme = isDark, strings = strings) {
                InkPlanAppShell(vm = vm, isDark = isDark)
            }
        }
    }
}

@Composable
private fun InkPlanAppShell(vm: InkPlanViewModel, isDark: Boolean) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val activeTab by vm.activeTab.collectAsState()
    val appLanguage by vm.appLanguage.collectAsState()
    val selectedDate by vm.selectedDate.collectAsState()
    val displayedMonth by vm.displayedMonth.collectAsState()
    val tasksForSelectedDate by vm.tasksForSelectedDate.collectAsState()
    val weekTasks by vm.weekTasks.collectAsState()
    val monthTasks by vm.monthTasks.collectAsState()
    val overdueTasks by vm.overdueTasks.collectAsState()
    val scanBatches by vm.scanBatches.collectAsState()
    val searchQuery by vm.searchQuery.collectAsState()
    val selectedCategory by vm.selectedCategory.collectAsState()
    val hideCompleted by vm.hideCompleted.collectAsState()
    val ocrEngineMode by vm.ocrEngineMode.collectAsState()
    val defaultEnhanceMode by vm.defaultEnhanceMode.collectAsState()
    val ppOcrStatus by vm.ppOcrStatus.collectAsState()
    val isScanOpen by vm.isScanOpen.collectAsState()
    val scanState by vm.scanUiState.collectAsState()
    val toastMsg by vm.toastMessage.collectAsState()

    var searchVisible by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            vm.clearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .safeDrawingPadding()
    ) {
        if (isScanOpen) {
            ScanFlowScreen(
                scanState = scanState,
                ocrEngineMode = ocrEngineMode,
                ppOcrStatus = ppOcrStatus,
                onClose = { vm.closeScanFlow() },
                onLoadUri = { vm.loadImageFromUri(it) },
                onLoadDemo = { vm.loadDemoSample() },
                onResetToPicker = { vm.resetScanToPicker() },
                onRotate90 = { vm.rotateCurrentImage() },
                onUpdateCrop = { l, t, r, b -> vm.updateCropBounds(l, t, r, b) },
                onResetCropFull = { vm.resetCropToFull() },
                onUpdateEnhance = { vm.updateEnhanceMode(it) },
                onRunOcr = { vm.runOcrRecognition() },
                onBackToCrop = { vm.backToCropStage() },
                onUpdateTargetDate = { vm.updateReviewTargetDate(it) },
                onToggleDraftSelected = { vm.toggleDraftSelected(it) },
                onUpdateDraft = { vm.updateDraft(it) },
                onMergeWithPrevious = { vm.mergeDraftWithPrevious(it) },
                onSplitDraft = { vm.splitDraftItem(it) },
                onDeleteDraft = { vm.deleteDraftItem(it) },
                onAddEmptyDraft = { vm.addEmptyDraftItem() },
                onReparseRawText = { vm.reparseRawText(it) },
                onCommitDrafts = { vm.commitDraftsToTasks() }
            )
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = colors.bg,
                topBar = {
                    Column(modifier = Modifier.fillMaxWidth().background(colors.bg)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.invertedBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "✓",
                                        color = colors.invertedFg,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = strings.appBrand,
                                        color = colors.fg,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.6.sp
                                    )
                                    Text(
                                        text = strings.appTagline,
                                        color = colors.fgMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .border(1.dp, colors.borderStrong, RoundedCornerShape(4.dp))
                                        .background(colors.surface)
                                        .clickable { vm.openScanEntry() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DocumentScanner,
                                        contentDescription = strings.cdScan,
                                        tint = colors.fg,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = strings.scanButtonShort,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.fg
                                    )
                                }

                                if (activeTab == MainTab.TODAY) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (searchVisible) colors.invertedBg else colors.surface)
                                            .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                            .clickable {
                                                searchVisible = !searchVisible
                                                if (!searchVisible) vm.setSearchQuery("")
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = strings.cdSearch,
                                            tint = if (searchVisible) colors.invertedFg else colors.fg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.surface)
                                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                        .clickable { vm.toggleTheme() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = strings.cdToggleTheme,
                                        tint = colors.fg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = colors.border)
                    }
                },
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth().background(colors.bg)) {
                        HorizontalDivider(color = colors.border)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                val icon = when (tab) {
                                    MainTab.TODAY -> Icons.Default.CheckBox
                                    MainTab.CALENDAR -> Icons.Default.CalendarMonth
                                    MainTab.SETTINGS -> Icons.Default.Tune
                                }
                                val label = when (tab) {
                                    MainTab.TODAY -> strings.tabToday
                                    MainTab.CALENDAR -> strings.tabCalendar
                                    MainTab.SETTINGS -> strings.tabSettings
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) colors.invertedBg else colors.bg)
                                        .clickable { vm.selectTab(tab) }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (selected) colors.invertedFg else colors.fgSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) colors.invertedFg else colors.fgSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (activeTab) {
                        MainTab.TODAY -> {
                            TodayScreen(
                                selectedDate = selectedDate,
                                tasks = tasksForSelectedDate,
                                weekTasks = weekTasks,
                                overdueTasks = overdueTasks,
                                searchQuery = searchQuery,
                                searchVisible = searchVisible,
                                selectedCategory = selectedCategory,
                                hideCompleted = hideCompleted,
                                onSearchQueryChange = { vm.setSearchQuery(it) },
                                onSelectDate = { vm.setSelectedDate(it) },
                                onShiftDate = { vm.shiftSelectedDate(it) },
                                onGoToday = { vm.goToday() },
                                onSelectCategory = { vm.setCategoryFilter(it) },
                                onToggleHideCompleted = { vm.toggleHideCompleted() },
                                onToggleDone = { vm.toggleTaskDone(it) },
                                onPostponeTomorrow = { vm.postponeTaskToTomorrow(it) },
                                onCarryOverOverdue = { vm.carryOverAllOverdueToToday() },
                                onSaveTask = { existing, date, title, note, start, end, prio, cat, rem ->
                                    vm.saveTask(existing, date, title, note, start, end, prio, cat, rem)
                                },
                                onDeleteTask = { vm.deleteTask(it) },
                                onOpenScan = { vm.openScanEntry() }
                            )
                        }

                        MainTab.CALENDAR -> {
                            CalendarScreen(
                                displayedMonth = displayedMonth,
                                selectedDate = selectedDate,
                                monthTasks = monthTasks,
                                scanBatches = scanBatches,
                                onShiftMonth = { vm.shiftDisplayedMonth(it) },
                                onSelectDate = { vm.setSelectedDate(it) },
                                onJumpToTodayTab = { date ->
                                    vm.setSelectedDate(date)
                                    vm.selectTab(MainTab.TODAY)
                                },
                                onToggleTaskDone = { vm.toggleTaskDone(it) },
                                onDeleteScanBatch = { vm.deleteScanBatch(it) }
                            )
                        }

                        MainTab.SETTINGS -> {
                            SettingsScreen(
                                darkTheme = isDark,
                                appLanguage = appLanguage,
                                ocrEngineMode = ocrEngineMode,
                                defaultEnhanceMode = defaultEnhanceMode,
                                ppOcrStatus = ppOcrStatus,
                                onToggleTheme = { vm.toggleTheme() },
                                onSelectAppLanguage = { vm.setAppLanguage(it) },
                                onSelectOcrEngineMode = { vm.setOcrEngineMode(it) },
                                onSelectDefaultEnhanceMode = { vm.setDefaultEnhanceMode(it) },
                                onImportModelFile = { uri, slot -> vm.importPpOcrModel(uri, slot) },
                                onClearImportedModels = { vm.clearImportedPpOcrModels() },
                                onExportBackupJson = { cb -> vm.exportBackupJson(cb) },
                                onImportBackupJson = { json, replace -> vm.importBackupJson(json, replace) }
                            )
                        }
                    }
                }
            }
        }
    }
}
