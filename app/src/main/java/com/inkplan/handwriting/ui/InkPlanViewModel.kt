package com.inkplan.handwriting.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inkplan.handwriting.data.AppDatabase
import com.inkplan.handwriting.data.BackupCodec
import com.inkplan.handwriting.data.DateUtils
import com.inkplan.handwriting.data.OcrEngineMode
import com.inkplan.handwriting.data.PaperEnhanceMode
import com.inkplan.handwriting.data.PreferencesStore
import com.inkplan.handwriting.data.ScanBatchEntity
import com.inkplan.handwriting.data.TaskPriority
import com.inkplan.handwriting.data.TodoTaskEntity
import com.inkplan.handwriting.i18n.AppLanguage
import com.inkplan.handwriting.i18n.AppStrings
import com.inkplan.handwriting.i18n.stringsFor
import com.inkplan.handwriting.ocr.HandwrittenPlanParser
import com.inkplan.handwriting.ocr.ImagePreprocessor
import com.inkplan.handwriting.ocr.MissingPpOcrModelException
import com.inkplan.handwriting.ocr.MlKitChineseOcrEngine
import com.inkplan.handwriting.ocr.OcrEngineRouter
import com.inkplan.handwriting.ocr.OcrEngineUsed
import com.inkplan.handwriting.ocr.OcrFallbackReason
import com.inkplan.handwriting.ocr.ParsedDraftItem
import com.inkplan.handwriting.ocr.PpOcrModelManager
import com.inkplan.handwriting.ocr.PpOcrModelStatus
import com.inkplan.handwriting.ocr.PpOcrOnnxEngine
import com.inkplan.handwriting.reminder.TaskReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

enum class MainTab {
    TODAY,
    CALENDAR,
    SETTINGS
}

sealed interface ScanUiState {
    data object Idle : ScanUiState

    data class CropAndEnhance(
        val sourceBitmap: Bitmap,
        val previewBitmap: Bitmap,
        val cropLeft: Float = 0.04f,
        val cropTop: Float = 0.04f,
        val cropRight: Float = 0.96f,
        val cropBottom: Float = 0.96f,
        val enhanceMode: PaperEnhanceMode = PaperEnhanceMode.PAPER_ENHANCE,
        val isProcessing: Boolean = false
    ) : ScanUiState

    data class Recognizing(
        val previewBitmap: Bitmap,
        val engineHint: String
    ) : ScanUiState

    data class ReviewDraft(
        val croppedBitmap: Bitmap,
        val engineUsed: OcrEngineUsed,
        val elapsedMs: Long,
        val fallbackReason: OcrFallbackReason? = null,
        val fallbackDetail: String? = null,
        val targetDate: String,
        val drafts: List<ParsedDraftItem>,
        val rawText: String
    ) : ScanUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class InkPlanViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dao = AppDatabase.getInstance(appContext).inkPlanDao()
    private val prefs = PreferencesStore(appContext)
    private val modelManager = PpOcrModelManager(appContext)
    private val ppOcrEngine = PpOcrOnnxEngine(modelManager)
    private val mlKitEngine = MlKitChineseOcrEngine()
    private val ocrRouter = OcrEngineRouter(modelManager, ppOcrEngine, mlKitEngine)

    private var enhanceJob: Job? = null
    private var lastCropStage: ScanUiState.CropAndEnhance? = null

    private val _activeTab = MutableStateFlow(MainTab.TODAY)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _darkTheme = MutableStateFlow(prefs.darkTheme)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _appLanguage = MutableStateFlow(prefs.appLanguage)
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _ocrEngineMode = MutableStateFlow(prefs.ocrEngineMode)
    val ocrEngineMode: StateFlow<OcrEngineMode> = _ocrEngineMode.asStateFlow()

    private val _defaultEnhanceMode = MutableStateFlow(prefs.defaultEnhanceMode)
    val defaultEnhanceMode: StateFlow<PaperEnhanceMode> = _defaultEnhanceMode.asStateFlow()

    private val _ppOcrStatus = MutableStateFlow(modelManager.getStatus())
    val ppOcrStatus: StateFlow<PpOcrModelStatus> = _ppOcrStatus.asStateFlow()

    private val _selectedDate = MutableStateFlow(DateUtils.todayStr())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _displayedMonth = MutableStateFlow(YearMonth.now())
    val displayedMonth: StateFlow<YearMonth> = _displayedMonth.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _hideCompleted = MutableStateFlow(false)
    val hideCompleted: StateFlow<Boolean> = _hideCompleted.asStateFlow()

    private val _isScanOpen = MutableStateFlow(false)
    val isScanOpen: StateFlow<Boolean> = _isScanOpen.asStateFlow()

    private val _scanUiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanUiState: StateFlow<ScanUiState> = _scanUiState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private fun currentStrings(): AppStrings = stringsFor(_appLanguage.value)

    val tasksForSelectedDate: StateFlow<List<TodoTaskEntity>> = combine(
        _selectedDate.flatMapLatest { date -> dao.observeTasksByDate(date) },
        _searchQuery,
        _selectedCategory,
        _hideCompleted
    ) { list, query, cat, hideDone ->
        val trimmed = query.trim()
        list.filter { task ->
            val matchQuery = trimmed.isEmpty() ||
                task.title.contains(trimmed, ignoreCase = true) ||
                task.note.contains(trimmed, ignoreCase = true)
            val matchCat = cat == null || task.category == cat
            val matchDone = !hideDone || !task.isDone
            matchQuery && matchCat && matchDone
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weekTasks: StateFlow<List<TodoTaskEntity>> = _selectedDate.flatMapLatest { dateStr ->
        val date = DateUtils.parseDate(dateStr) ?: DateUtils.today()
        val weekStart = date.minusDays((date.dayOfWeek.value - 1).toLong())
        val weekEnd = weekStart.plusDays(6)
        dao.observeTasksBetween(
            DateUtils.formatDate(weekStart),
            DateUtils.formatDate(weekEnd)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthTasks: StateFlow<List<TodoTaskEntity>> = _displayedMonth.flatMapLatest { ym ->
        val start = DateUtils.formatDate(ym.atDay(1))
        val end = DateUtils.formatDate(ym.atEndOfMonth())
        dao.observeTasksBetween(start, end)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overdueTasks: StateFlow<List<TodoTaskEntity>> = dao
        .observeOverdueUnfinished(DateUtils.todayStr())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanBatches: StateFlow<List<ScanBatchEntity>> = dao
        .observeScanBatches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
    }

    fun toggleTheme() {
        val next = !_darkTheme.value
        _darkTheme.value = next
        prefs.darkTheme = next
    }

    fun setAppLanguage(language: AppLanguage) {
        _appLanguage.value = language
        prefs.appLanguage = language
    }

    fun setOcrEngineMode(mode: OcrEngineMode) {
        _ocrEngineMode.value = mode
        prefs.ocrEngineMode = mode
    }

    fun setDefaultEnhanceMode(mode: PaperEnhanceMode) {
        _defaultEnhanceMode.value = mode
        prefs.defaultEnhanceMode = mode
    }

    fun setSelectedDate(dateStr: String) {
        _selectedDate.value = dateStr
        DateUtils.parseDate(dateStr)?.let {
            _displayedMonth.value = YearMonth.from(it)
        }
    }

    fun shiftSelectedDate(days: Long) {
        val current = DateUtils.parseDate(_selectedDate.value) ?: DateUtils.today()
        setSelectedDate(DateUtils.formatDate(current.plusDays(days)))
    }

    fun goToday() {
        setSelectedDate(DateUtils.todayStr())
    }

    fun shiftDisplayedMonth(months: Long) {
        _displayedMonth.value = _displayedMonth.value.plusMonths(months)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(category: String?) {
        _selectedCategory.value = category
    }

    fun toggleHideCompleted() {
        _hideCompleted.value = !_hideCompleted.value
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun saveTask(
        existing: TodoTaskEntity?,
        date: String,
        title: String,
        note: String,
        startTime: String?,
        endTime: String?,
        priority: TaskPriority,
        category: String,
        reminderEnabled: Boolean
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim()
            if (cleanTitle.isBlank()) return@launch
            val cleanStart = DateUtils.normalizeTimeHHmm(startTime)
            val cleanEnd = DateUtils.normalizeTimeHHmm(endTime)
            val entity = if (existing == null) {
                TodoTaskEntity(
                    date = date,
                    title = cleanTitle,
                    note = note.trim(),
                    startTime = cleanStart,
                    endTime = cleanEnd,
                    priority = priority.level,
                    category = category,
                    reminderEnabled = reminderEnabled && cleanStart != null
                )
            } else {
                existing.copy(
                    date = date,
                    title = cleanTitle,
                    note = note.trim(),
                    startTime = cleanStart,
                    endTime = cleanEnd,
                    priority = priority.level,
                    category = category,
                    reminderEnabled = reminderEnabled && cleanStart != null
                )
            }
            val savedId = if (existing == null) {
                dao.insertTask(entity)
            } else {
                dao.updateTask(entity)
                entity.id
            }
            TaskReminderScheduler.sync(appContext, entity.copy(id = savedId))
            val strings = currentStrings()
            showToast(if (existing == null) strings.toastAdded else strings.toastUpdated)
        }
    }

    fun toggleTaskDone(task: TodoTaskEntity) {
        viewModelScope.launch {
            val nextDone = !task.isDone
            val completedAt = if (nextDone) System.currentTimeMillis() else null
            dao.setTaskDone(task.id, nextDone, completedAt)
            TaskReminderScheduler.sync(
                appContext,
                task.copy(isDone = nextDone, completedAt = completedAt)
            )
        }
    }

    fun postponeTaskToTomorrow(task: TodoTaskEntity) {
        viewModelScope.launch {
            val base = DateUtils.parseDate(task.date) ?: DateUtils.today()
            val nextDate = DateUtils.formatDate(base.plusDays(1))
            val updated = task.copy(date = nextDate)
            dao.updateTask(updated)
            TaskReminderScheduler.sync(appContext, updated)
            showToast(currentStrings().toastPostponed(nextDate))
        }
    }

    fun carryOverAllOverdueToToday() {
        viewModelScope.launch {
            val list = overdueTasks.value
            if (list.isEmpty()) return@launch
            val today = DateUtils.todayStr()
            val ids = list.map { it.id }
            dao.carryOverTasksToDate(ids, today)
            list.forEach { task ->
                TaskReminderScheduler.sync(appContext, task.copy(date = today))
            }
            showToast(currentStrings().toastCarriedOver(list.size))
        }
    }

    fun deleteTask(task: TodoTaskEntity) {
        viewModelScope.launch {
            TaskReminderScheduler.cancel(appContext, task.id)
            dao.deleteTask(task)
            showToast(currentStrings().toastDeleted)
        }
    }

    // ---- Handwritten Scan Flow ----

    fun openScanEntry() {
        _scanUiState.value = ScanUiState.Idle
        _isScanOpen.value = true
    }

    fun closeScanFlow() {
        enhanceJob?.cancel()
        lastCropStage = null
        _isScanOpen.value = false
        _scanUiState.value = ScanUiState.Idle
    }

    fun resetScanToPicker() {
        enhanceJob?.cancel()
        lastCropStage = null
        _scanUiState.value = ScanUiState.Idle
    }

    fun loadImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                ImagePreprocessor.decodeBitmapWithExif(appContext, uri)
            }
            if (decoded == null) {
                showToast(currentStrings().toastLoadImageFailed)
                return@launch
            }
            enterCropStage(decoded, _defaultEnhanceMode.value)
        }
    }

    fun loadDemoSample() {
        viewModelScope.launch {
            val lang = _appLanguage.value.resolve()
            val demo = withContext(Dispatchers.Default) {
                ImagePreprocessor.createDemoHandwrittenPlanBitmap(lang)
            }
            enterCropStage(demo, _defaultEnhanceMode.value)
        }
    }

    private fun enterCropStage(source: Bitmap, mode: PaperEnhanceMode) {
        enhanceJob?.cancel()
        _scanUiState.value = ScanUiState.CropAndEnhance(
            sourceBitmap = source,
            previewBitmap = source,
            enhanceMode = mode,
            isProcessing = mode != PaperEnhanceMode.ORIGINAL
        )
        if (mode != PaperEnhanceMode.ORIGINAL) {
            applyEnhancePreviewAsync(source, mode)
        }
    }

    fun rotateCurrentImage() {
        val current = _scanUiState.value as? ScanUiState.CropAndEnhance ?: return
        enhanceJob?.cancel()
        viewModelScope.launch {
            val rotated = withContext(Dispatchers.Default) {
                ImagePreprocessor.rotateBitmap90(current.sourceBitmap)
            }
            enterCropStage(rotated, current.enhanceMode)
        }
    }

    fun updateCropBounds(left: Float, top: Float, right: Float, bottom: Float) {
        val current = _scanUiState.value as? ScanUiState.CropAndEnhance ?: return
        _scanUiState.value = current.copy(
            cropLeft = left.coerceIn(0f, 0.95f),
            cropTop = top.coerceIn(0f, 0.95f),
            cropRight = right.coerceIn(0.05f, 1f),
            cropBottom = bottom.coerceIn(0.05f, 1f)
        )
    }

    fun resetCropToFull() {
        updateCropBounds(0.02f, 0.02f, 0.98f, 0.98f)
    }

    fun updateEnhanceMode(mode: PaperEnhanceMode) {
        val current = _scanUiState.value as? ScanUiState.CropAndEnhance ?: return
        if (current.enhanceMode == mode && !current.isProcessing) return
        enhanceJob?.cancel()
        if (mode == PaperEnhanceMode.ORIGINAL) {
            _scanUiState.value = current.copy(
                previewBitmap = current.sourceBitmap,
                enhanceMode = mode,
                isProcessing = false
            )
            return
        }
        _scanUiState.value = current.copy(enhanceMode = mode, isProcessing = true)
        applyEnhancePreviewAsync(current.sourceBitmap, mode)
    }

    private fun applyEnhancePreviewAsync(source: Bitmap, mode: PaperEnhanceMode) {
        enhanceJob = viewModelScope.launch {
            val enhanced = withContext(Dispatchers.Default) {
                ImagePreprocessor.applyEnhancement(source, mode)
            }
            val latest = _scanUiState.value
            if (latest is ScanUiState.CropAndEnhance && latest.sourceBitmap === source && latest.enhanceMode == mode) {
                _scanUiState.value = latest.copy(
                    previewBitmap = enhanced,
                    isProcessing = false
                )
            }
        }
    }

    fun runOcrRecognition() {
        val stage = _scanUiState.value as? ScanUiState.CropAndEnhance ?: return
        lastCropStage = stage
        val strings = currentStrings()
        val engineMode = _ocrEngineMode.value
        val hint = when (engineMode) {
            OcrEngineMode.PPOCR_ONLY -> strings.recognizingPpOcr
            OcrEngineMode.MLKIT_ONLY -> strings.recognizingMlKit
            OcrEngineMode.AUTO_PPOCR_FIRST -> if (modelManager.getStatus().isReady) {
                strings.recognizingPpOcr
            } else {
                strings.recognizingMlKit
            }
        }

        _scanUiState.value = ScanUiState.Recognizing(
            previewBitmap = stage.previewBitmap,
            engineHint = hint
        )

        viewModelScope.launch {
            val result = runCatching {
                val cropped = withContext(Dispatchers.Default) {
                    val rawCrop = ImagePreprocessor.cropNormalized(
                        stage.sourceBitmap,
                        stage.cropLeft,
                        stage.cropTop,
                        stage.cropRight,
                        stage.cropBottom
                    )
                    ImagePreprocessor.applyEnhancement(rawCrop, stage.enhanceMode)
                }
                val recognition = ocrRouter.recognize(cropped, engineMode)
                val refDate = DateUtils.parseDate(_selectedDate.value) ?: DateUtils.today()
                val parsed = withContext(Dispatchers.Default) {
                    HandwrittenPlanParser.parse(recognition.boxes, refDate)
                }
                Triple(cropped, recognition, parsed)
            }

            result.onSuccess { (cropped, recognition, parsed) ->
                if (recognition.boxes.isEmpty() && parsed.items.isEmpty()) {
                    _scanUiState.value = stage.copy(isProcessing = false)
                    showToast(currentStrings().toastNoTextDetected)
                    return@onSuccess
                }

                val targetDate = parsed.detectedDate ?: _selectedDate.value
                val drafts = if (parsed.items.isNotEmpty()) {
                    parsed.items
                } else {
                    listOf(
                        ParsedDraftItem(
                            localId = 1L,
                            title = parsed.rawText.replace("\n", " ").trim()
                        )
                    )
                }

                _scanUiState.value = ScanUiState.ReviewDraft(
                    croppedBitmap = cropped,
                    engineUsed = recognition.engineUsed,
                    elapsedMs = recognition.elapsedMs,
                    fallbackReason = recognition.fallbackReason,
                    fallbackDetail = recognition.fallbackDetail,
                    targetDate = targetDate,
                    drafts = drafts,
                    rawText = parsed.rawText
                )
            }.onFailure { err ->
                _scanUiState.value = stage.copy(isProcessing = false)
                val msg = if (err is MissingPpOcrModelException) {
                    currentStrings().errorPpOcrMissing
                } else {
                    err.message ?: currentStrings().toastRecognizeFailed
                }
                showToast(msg)
            }
        }
    }

    fun backToCropStage() {
        val saved = lastCropStage
        if (saved != null) {
            _scanUiState.value = saved.copy(isProcessing = false)
            return
        }
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        enterCropStage(review.croppedBitmap, _defaultEnhanceMode.value)
    }

    fun updateReviewTargetDate(date: String) {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        _scanUiState.value = review.copy(targetDate = date)
    }

    fun toggleDraftSelected(localId: Long) {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        _scanUiState.value = review.copy(
            drafts = review.drafts.map {
                if (it.localId == localId) it.copy(isSelected = !it.isSelected) else it
            }
        )
    }

    fun updateDraft(updated: ParsedDraftItem) {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        _scanUiState.value = review.copy(
            drafts = review.drafts.map { if (it.localId == updated.localId) updated else it }
        )
    }

    fun mergeDraftWithPrevious(localId: Long) {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        val idx = review.drafts.indexOfFirst { it.localId == localId }
        if (idx <= 0) return
        val prev = review.drafts[idx - 1]
        val curr = review.drafts[idx]
        val mergedTitle = listOf(prev.title.trim(), curr.title.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        val merged = prev.copy(
            title = mergedTitle,
            startTime = prev.startTime ?: curr.startTime,
            endTime = prev.endTime ?: curr.endTime,
            priority = if (prev.priority.level >= curr.priority.level) prev.priority else curr.priority
        )
        val newList = review.drafts.toMutableList().apply {
            set(idx - 1, merged)
            removeAt(idx)
        }
        _scanUiState.value = review.copy(drafts = newList)
    }

    fun splitDraftItem(localId: Long) {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        val idx = review.drafts.indexOfFirst { it.localId == localId }
        if (idx < 0) return
        val item = review.drafts[idx]
        val text = item.title.trim()
        if (text.length < 2) return

        val splitDelimiters = Regex("[\\n;；/、]+|\\s{2,}")
        val parts = splitDelimiters.split(text).map { it.trim() }.filter { it.isNotEmpty() }
        val (firstText, secondText) = if (parts.size >= 2) {
            parts.first() to parts.drop(1).joinToString(" ")
        } else {
            val spaceIdx = text.indexOf(' ', startIndex = 1)
            if (spaceIdx in 1 until text.length - 1) {
                text.substring(0, spaceIdx).trim() to text.substring(spaceIdx + 1).trim()
            } else {
                val mid = text.length / 2
                text.substring(0, mid).trim() to text.substring(mid).trim()
            }
        }

        val nextId = (review.drafts.maxOfOrNull { it.localId } ?: 0L) + 1L
        val firstDraft = item.copy(title = firstText)
        val secondDraft = item.copy(
            localId = nextId,
            title = secondText,
            startTime = null,
            endTime = null
        )
        val newList = review.drafts.toMutableList().apply {
            set(idx, firstDraft)
            add(idx + 1, secondDraft)
        }
        _scanUiState.value = review.copy(drafts = newList)
    }

    fun deleteDraftItem(localId: Long) {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        _scanUiState.value = review.copy(
            drafts = review.drafts.filterNot { it.localId == localId }
        )
    }

    fun addEmptyDraftItem() {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        val nextId = (review.drafts.maxOfOrNull { it.localId } ?: 0L) + 1L
        _scanUiState.value = review.copy(
            drafts = review.drafts + ParsedDraftItem(
                localId = nextId,
                title = currentStrings().newDraftPlaceholder
            )
        )
    }

    fun reparseRawText(newRawText: String) {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        val refDate = DateUtils.parseDate(review.targetDate) ?: DateUtils.today()
        val parsed = HandwrittenPlanParser.parsePlainText(newRawText, refDate)
        _scanUiState.value = review.copy(
            rawText = newRawText,
            drafts = parsed.items,
            targetDate = parsed.detectedDate ?: review.targetDate
        )
        showToast(currentStrings().toastReparsed(parsed.items.size))
    }

    fun commitDraftsToTasks() {
        val review = _scanUiState.value as? ScanUiState.ReviewDraft ?: return
        val selected = review.drafts.filter { it.isSelected && it.title.trim().isNotEmpty() }
        if (selected.isEmpty()) {
            showToast(currentStrings().toastSelectAtLeastOne)
            return
        }

        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                ImagePreprocessor.saveScanImage(appContext, review.croppedBitmap)
            }
            val batchId = dao.insertScanBatch(
                ScanBatchEntity(
                    targetDate = review.targetDate,
                    engineUsed = review.engineUsed.name,
                    imagePath = savedPath,
                    rawText = review.rawText,
                    itemCount = selected.size
                )
            )

            val entities = selected.mapIndexed { idx, draft ->
                TodoTaskEntity(
                    date = review.targetDate,
                    title = draft.title.trim(),
                    startTime = DateUtils.normalizeTimeHHmm(draft.startTime),
                    endTime = DateUtils.normalizeTimeHHmm(draft.endTime),
                    priority = draft.priority.level,
                    category = draft.category,
                    reminderEnabled = draft.reminderEnabled &&
                        DateUtils.normalizeTimeHHmm(draft.startTime) != null,
                    sortOrder = idx,
                    source = review.engineUsed.taskSource,
                    scanBatchId = batchId
                )
            }
            val insertedIds = dao.insertTasks(entities)
            entities.zip(insertedIds).forEach { (task, id) ->
                TaskReminderScheduler.sync(appContext, task.copy(id = id))
            }

            setSelectedDate(review.targetDate)
            _activeTab.value = MainTab.TODAY
            closeScanFlow()
            showToast(currentStrings().toastImportedDrafts(entities.size))
        }
    }

    // ---- PP-OCR Models & Backup ----

    fun refreshPpOcrStatus() {
        _ppOcrStatus.value = modelManager.getStatus()
    }

    fun importPpOcrModel(uri: Uri, slot: PpOcrModelManager.ModelSlot) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                modelManager.importModelFile(uri, slot)
            }
            result.onSuccess { bytes ->
                ppOcrEngine.resetSessions()
                refreshPpOcrStatus()
                val mb = String.format("%.1f MB", bytes / (1024f * 1024f))
                showToast(currentStrings().toastModelImported(slot.fileName, mb))
            }.onFailure { err ->
                showToast(err.message ?: currentStrings().toastModelImportFailed)
            }
        }
    }

    fun clearImportedPpOcrModels() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                modelManager.clearImportedModels()
            }
            ppOcrEngine.resetSessions()
            refreshPpOcrStatus()
            showToast(currentStrings().toastModelsCleared)
        }
    }

    fun deleteScanBatch(batch: ScanBatchEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                batch.imagePath?.let { path ->
                    runCatching { java.io.File(path).delete() }
                }
            }
            dao.deleteScanBatch(batch)
            showToast(currentStrings().toastScanBatchDeleted)
        }
    }

    fun exportBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val tasks = dao.getAllTasksOnce()
            val json = withContext(Dispatchers.Default) {
                BackupCodec.exportTasksToJson(tasks)
            }
            onReady(json)
        }
    }

    fun importBackupJson(jsonText: String, replaceExisting: Boolean) {
        viewModelScope.launch {
            val parsed = runCatching {
                withContext(Dispatchers.Default) {
                    BackupCodec.importTasksFromJson(jsonText)
                }
            }
            parsed.onSuccess { list ->
                if (replaceExisting) {
                    val existing = dao.getAllTasksOnce()
                    existing.forEach { TaskReminderScheduler.cancel(appContext, it.id) }
                    dao.clearAllTasks()
                }
                val ids = dao.insertTasks(list)
                list.zip(ids).forEach { (task, id) ->
                    TaskReminderScheduler.sync(appContext, task.copy(id = id))
                }
                showToast(currentStrings().toastBackupImported(list.size))
            }.onFailure { err ->
                val strings = currentStrings()
                showToast(strings.toastBackupImportFailed(err.message ?: strings.errorUnknown))
            }
        }
    }
}
