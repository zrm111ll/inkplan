package com.inkplan.handwriting.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.inkplan.handwriting.data.DateUtils
import com.inkplan.handwriting.data.OcrEngineMode
import com.inkplan.handwriting.data.PaperEnhanceMode
import com.inkplan.handwriting.data.TaskCategories
import com.inkplan.handwriting.data.TaskPriority
import com.inkplan.handwriting.ocr.ParsedDraftItem
import com.inkplan.handwriting.ocr.PpOcrModelStatus
import com.inkplan.handwriting.ui.ScanUiState
import com.inkplan.handwriting.ui.components.InkButton
import com.inkplan.handwriting.ui.components.InkCard
import com.inkplan.handwriting.ui.components.InkCheckbox
import com.inkplan.handwriting.ui.components.InkChip
import com.inkplan.handwriting.ui.components.InkOutlineButton
import com.inkplan.handwriting.ui.components.inkTextFieldColors
import com.inkplan.handwriting.ui.theme.LocalInkColors
import java.io.File
import kotlin.math.abs
import kotlin.math.min

private enum class CropDragHandle {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, INSIDE
}

@Composable
fun ScanFlowScreen(
    scanState: ScanUiState,
    ocrEngineMode: OcrEngineMode,
    ppOcrStatus: PpOcrModelStatus,
    onClose: () -> Unit,
    onLoadUri: (Uri) -> Unit,
    onLoadDemo: () -> Unit,
    onResetToPicker: () -> Unit,
    onRotate90: () -> Unit,
    onUpdateCrop: (Float, Float, Float, Float) -> Unit,
    onResetCropFull: () -> Unit,
    onUpdateEnhance: (PaperEnhanceMode) -> Unit,
    onRunOcr: () -> Unit,
    onBackToCrop: () -> Unit,
    onUpdateTargetDate: (String) -> Unit,
    onToggleDraftSelected: (Long) -> Unit,
    onUpdateDraft: (ParsedDraftItem) -> Unit,
    onMergeWithPrevious: (Long) -> Unit,
    onSplitDraft: (Long) -> Unit,
    onDeleteDraft: (Long) -> Unit,
    onAddEmptyDraft: () -> Unit,
    onReparseRawText: (String) -> Unit,
    onCommitDrafts: () -> Unit
) {
    val colors = LocalInkColors.current
    val context = LocalContext.current

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        if (success && uri != null) {
            onLoadUri(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempCameraUri(context)
            pendingPhotoUri = uri
            takePictureLauncher.launch(uri)
        } else {
            Toast.makeText(context, "需要相机权限才能拍照，也可直接从相册选图", Toast.LENGTH_SHORT).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onLoadUri(uri)
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = createTempCameraUri(context)
            pendingPhotoUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Modal Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = when (scanState) {
                        ScanUiState.Idle -> "手写计划识别"
                        is ScanUiState.CropAndEnhance -> "框选与纸面增强"
                        is ScanUiState.Recognizing -> "正在离线识别"
                        is ScanUiState.ReviewDraft -> "校对并拆分待办"
                    },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Text(
                    text = "纯本地端侧 OCR · 不上传图片",
                    fontSize = 11.sp,
                    color = colors.fgMuted
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = colors.fg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(color = colors.border)

        when (scanState) {
            ScanUiState.Idle -> {
                SourcePickerContent(
                    ocrEngineMode = ocrEngineMode,
                    ppOcrStatus = ppOcrStatus,
                    onCameraClick = { launchCamera() },
                    onGalleryClick = { galleryLauncher.launch("image/*") },
                    onDemoClick = onLoadDemo
                )
            }

            is ScanUiState.CropAndEnhance -> {
                CropAndEnhanceContent(
                    state = scanState,
                    ocrEngineMode = ocrEngineMode,
                    ppOcrStatus = ppOcrStatus,
                    onRotate90 = onRotate90,
                    onUpdateCrop = onUpdateCrop,
                    onResetCropFull = onResetCropFull,
                    onUpdateEnhance = onUpdateEnhance,
                    onPickAnother = onResetToPicker,
                    onRunOcr = onRunOcr
                )
            }

            is ScanUiState.Recognizing -> {
                RecognizingContent(state = scanState)
            }

            is ScanUiState.ReviewDraft -> {
                ReviewDraftContent(
                    state = scanState,
                    onBackToCrop = onBackToCrop,
                    onUpdateTargetDate = onUpdateTargetDate,
                    onToggleDraftSelected = onToggleDraftSelected,
                    onUpdateDraft = onUpdateDraft,
                    onMergeWithPrevious = onMergeWithPrevious,
                    onSplitDraft = onSplitDraft,
                    onDeleteDraft = onDeleteDraft,
                    onAddEmptyDraft = onAddEmptyDraft,
                    onReparseRawText = onReparseRawText,
                    onCommitDrafts = onCommitDrafts
                )
            }
        }
    }
}

private fun createTempCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
private fun SourcePickerContent(
    ocrEngineMode: OcrEngineMode,
    ppOcrStatus: PpOcrModelStatus,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onDemoClick: () -> Unit
) {
    val colors = LocalInkColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        InkCard {
            Text(
                text = "选择手写每日计划照片",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colors.fg
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "支持横线本、方格纸、便签或白纸上的手写计划。识别前可手动框选区域并开启纸面增强去阴影，识别后支持逐条核对、合并、拆分并直接导入为可打勾日程。",
                fontSize = 13.sp,
                color = colors.fgSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SourceActionCard(
                title = "相机拍照",
                subtitle = "直接拍摄纸质计划",
                icon = {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = colors.fg,
                        modifier = Modifier.size(28.dp)
                    )
                },
                onClick = onCameraClick,
                modifier = Modifier.weight(1f)
            )
            SourceActionCard(
                title = "从相册选图",
                subtitle = "导入已拍手写笔记",
                icon = {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = colors.fg,
                        modifier = Modifier.size(28.dp)
                    )
                },
                onClick = onGalleryClick,
                modifier = Modifier.weight(1f)
            )
        }

        InkOutlineButton(
            text = "使用内置示例手写计划测试流程",
            onClick = onDemoClick,
            modifier = Modifier.fillMaxWidth()
        )

        InkCard(backgroundColor = colors.surfaceAlt) {
            Text(
                text = "当前识别引擎状态",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = colors.fg
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "模式：${ocrEngineMode.label}",
                fontSize = 12.sp,
                color = colors.fgSecondary
            )
            Text(
                text = "PP-OCR ONNX：${ppOcrStatus.sourceLabel}",
                fontSize = 12.sp,
                color = colors.fgSecondary
            )
            Text(
                text = "ML Kit 中文：已内置于应用（100% 离线可用）",
                fontSize = 12.sp,
                color = colors.fgSecondary
            )
        }

        InkCard {
            Text(
                text = "提升手写识别率小技巧",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = colors.fg
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "• 每条计划尽量独立成行，可用 1. / □ / - 或 09:00 开头\n• 拍照尽量正对纸面，避免严重倾斜或反光\n• 框选时只框住需要导入的计划列表区域\n• 有阴影或横线干扰时，试试「纸面增强」或「高对比黑白」",
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = colors.fgSecondary
            )
        }
    }
}

@Composable
private fun SourceActionCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalInkColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.surface)
            .border(1.5.dp, colors.borderStrong, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 24.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        icon()
        Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.fg)
        Text(text = subtitle, fontSize = 11.sp, color = colors.fgMuted)
    }
}

@Composable
private fun CropAndEnhanceContent(
    state: ScanUiState.CropAndEnhance,
    ocrEngineMode: OcrEngineMode,
    ppOcrStatus: PpOcrModelStatus,
    onRotate90: () -> Unit,
    onUpdateCrop: (Float, Float, Float, Float) -> Unit,
    onResetCropFull: () -> Unit,
    onUpdateEnhance: (PaperEnhanceMode) -> Unit,
    onPickAnother: () -> Unit,
    onRunOcr: () -> Unit
) {
    val colors = LocalInkColors.current
    val imageBitmap = remember(state.previewBitmap) { state.previewBitmap.asImageBitmap() }
    val density = LocalDensity.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Interactive crop canvas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF1A1A1A))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val bmpW = state.previewBitmap.width.toFloat().coerceAtLeast(1f)
            val bmpH = state.previewBitmap.height.toFloat().coerceAtLeast(1f)
            val scale = min(containerW / bmpW, containerH / bmpH)
            val drawW = bmpW * scale
            val drawH = bmpH * scale
            val offsetX = (containerW - drawW) * 0.5f
            val offsetY = (containerH - drawH) * 0.5f

            val latestCropLeft by rememberUpdatedState(state.cropLeft)
            val latestCropTop by rememberUpdatedState(state.cropTop)
            val latestCropRight by rememberUpdatedState(state.cropRight)
            val latestCropBottom by rememberUpdatedState(state.cropBottom)
            val latestOnUpdateCrop by rememberUpdatedState(onUpdateCrop)
            val touchRadiusPx = with(density) { 28.dp.toPx() }
            var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }

            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "待识别图片",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(drawW, drawH, offsetX, offsetY) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val l = offsetX + latestCropLeft * drawW
                                    val t = offsetY + latestCropTop * drawH
                                    val r = offsetX + latestCropRight * drawW
                                    val b = offsetY + latestCropBottom * drawH
                                    activeHandle = when {
                                        abs(pos.x - l) <= touchRadiusPx && abs(pos.y - t) <= touchRadiusPx ->
                                            CropDragHandle.TOP_LEFT
                                        abs(pos.x - r) <= touchRadiusPx && abs(pos.y - t) <= touchRadiusPx ->
                                            CropDragHandle.TOP_RIGHT
                                        abs(pos.x - l) <= touchRadiusPx && abs(pos.y - b) <= touchRadiusPx ->
                                            CropDragHandle.BOTTOM_LEFT
                                        abs(pos.x - r) <= touchRadiusPx && abs(pos.y - b) <= touchRadiusPx ->
                                            CropDragHandle.BOTTOM_RIGHT
                                        pos.x in l..r && pos.y in t..b ->
                                            CropDragHandle.INSIDE
                                        else -> CropDragHandle.NONE
                                    }
                                },
                                onDragEnd = { activeHandle = CropDragHandle.NONE },
                                onDragCancel = { activeHandle = CropDragHandle.NONE },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                                    val dx = dragAmount.x / drawW
                                    val dy = dragAmount.y / drawH
                                    val minSpan = 0.10f
                                    var l = latestCropLeft
                                    var t = latestCropTop
                                    var r = latestCropRight
                                    var b = latestCropBottom

                                    when (activeHandle) {
                                        CropDragHandle.TOP_LEFT -> {
                                            l = (l + dx).coerceIn(0f, r - minSpan)
                                            t = (t + dy).coerceIn(0f, b - minSpan)
                                        }
                                        CropDragHandle.TOP_RIGHT -> {
                                            r = (r + dx).coerceIn(l + minSpan, 1f)
                                            t = (t + dy).coerceIn(0f, b - minSpan)
                                        }
                                        CropDragHandle.BOTTOM_LEFT -> {
                                            l = (l + dx).coerceIn(0f, r - minSpan)
                                            b = (b + dy).coerceIn(t + minSpan, 1f)
                                        }
                                        CropDragHandle.BOTTOM_RIGHT -> {
                                            r = (r + dx).coerceIn(l + minSpan, 1f)
                                            b = (b + dy).coerceIn(t + minSpan, 1f)
                                        }
                                        CropDragHandle.INSIDE -> {
                                            val w = r - l
                                            val h = b - t
                                            val nextL = (l + dx).coerceIn(0f, 1f - w)
                                            val nextT = (t + dy).coerceIn(0f, 1f - h)
                                            l = nextL
                                            t = nextT
                                            r = nextL + w
                                            b = nextT + h
                                        }
                                        CropDragHandle.NONE -> Unit
                                    }
                                    latestOnUpdateCrop(l, t, r, b)
                                }
                            )
                        }
                ) {
                    val leftPx = offsetX + state.cropLeft * drawW
                    val topPx = offsetY + state.cropTop * drawH
                    val rightPx = offsetX + state.cropRight * drawW
                    val bottomPx = offsetY + state.cropBottom * drawH
                    val cropW = (rightPx - leftPx).coerceAtLeast(1f)
                    val cropH = (bottomPx - topPx).coerceAtLeast(1f)

                    val dim = Color.Black.copy(alpha = 0.48f)
                    // Top mask
                    drawRect(dim, Offset(offsetX, offsetY), Size(drawW, (topPx - offsetY).coerceAtLeast(0f)))
                    // Bottom mask
                    drawRect(dim, Offset(offsetX, bottomPx), Size(drawW, (offsetY + drawH - bottomPx).coerceAtLeast(0f)))
                    // Left mask
                    drawRect(dim, Offset(offsetX, topPx), Size((leftPx - offsetX).coerceAtLeast(0f), cropH))
                    // Right mask
                    drawRect(dim, Offset(rightPx, topPx), Size((offsetX + drawW - rightPx).coerceAtLeast(0f), cropH))

                    // Crop rectangle
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(leftPx, topPx),
                        size = Size(cropW, cropH),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Subtle guide grid
                    val guideColor = Color.White.copy(alpha = 0.35f)
                    drawLine(guideColor, Offset(leftPx, topPx + cropH / 3f), Offset(rightPx, topPx + cropH / 3f), 1f)
                    drawLine(guideColor, Offset(leftPx, topPx + cropH * 2f / 3f), Offset(rightPx, topPx + cropH * 2f / 3f), 1f)

                    // Corner handles
                    val handleSize = 10.dp.toPx()
                    listOf(
                        Offset(leftPx, topPx),
                        Offset(rightPx, topPx),
                        Offset(leftPx, bottomPx),
                        Offset(rightPx, bottomPx)
                    ).forEach { corner ->
                        drawCircle(color = Color.White, radius = handleSize * 0.65f, center = corner)
                        drawCircle(color = Color.Black, radius = handleSize * 0.32f, center = corner)
                    }
                }

                if (state.isProcessing) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("纸面增强处理中...", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }

        // Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(1.dp, colors.border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallToolButton(
                    icon = { Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = colors.fg, modifier = Modifier.size(16.dp)) },
                    label = "旋转90°",
                    onClick = onRotate90,
                    modifier = Modifier.weight(1f)
                )
                SmallToolButton(
                    icon = { Icon(Icons.Default.CropFree, contentDescription = null, tint = colors.fg, modifier = Modifier.size(16.dp)) },
                    label = "全图框选",
                    onClick = onResetCropFull,
                    modifier = Modifier.weight(1f)
                )
                SmallToolButton(
                    icon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = colors.fg, modifier = Modifier.size(16.dp)) },
                    label = "重选图片",
                    onClick = onPickAnother,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("纸面处理：", fontSize = 12.sp, color = colors.fgSecondary)
                PaperEnhanceMode.entries.forEach { mode ->
                    InkChip(
                        text = mode.label,
                        selected = state.enhanceMode == mode,
                        onClick = { onUpdateEnhance(mode) }
                    )
                }
            }

            val engineLabel = when (ocrEngineMode) {
                OcrEngineMode.PPOCR_ONLY -> "PP-OCR ONNX"
                OcrEngineMode.MLKIT_ONLY -> "ML Kit 中文离线"
                OcrEngineMode.AUTO_PPOCR_FIRST ->
                    if (ppOcrStatus.isReady) "PP-OCR ONNX（自动）" else "ML Kit 中文离线（兜底）"
            }

            InkButton(
                text = "识别并智能分条（$engineLabel）",
                enabled = !state.isProcessing,
                onClick = onRunOcr,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SmallToolButton(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalInkColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.surfaceAlt)
            .border(1.dp, colors.border, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 12.sp, color = colors.fg)
    }
}

@Composable
private fun RecognizingContent(state: ScanUiState.Recognizing) {
    val colors = LocalInkColors.current
    val bmp = remember(state.previewBitmap) { state.previewBitmap.asImageBitmap() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            bitmap = bmp,
            contentDescription = "识别预览",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(6.dp))
                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
        )
        Spacer(modifier = Modifier.height(24.dp))
        CircularProgressIndicator(color = colors.fg, strokeWidth = 2.5.dp)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = state.engineHint,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.fg
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "正在本地提取文字并按行拆分时间与待办...",
            fontSize = 12.sp,
            color = colors.fgMuted
        )
    }
}

@Composable
private fun ReviewDraftContent(
    state: ScanUiState.ReviewDraft,
    onBackToCrop: () -> Unit,
    onUpdateTargetDate: (String) -> Unit,
    onToggleDraftSelected: (Long) -> Unit,
    onUpdateDraft: (ParsedDraftItem) -> Unit,
    onMergeWithPrevious: (Long) -> Unit,
    onSplitDraft: (Long) -> Unit,
    onDeleteDraft: (Long) -> Unit,
    onAddEmptyDraft: () -> Unit,
    onReparseRawText: (String) -> Unit,
    onCommitDrafts: () -> Unit
) {
    val colors = LocalInkColors.current
    val croppedImg = remember(state.croppedBitmap) { state.croppedBitmap.asImageBitmap() }
    var zoomPreview by remember { mutableStateOf(false) }
    var showRawText by remember { mutableStateOf(false) }
    var editableRaw by remember(state.rawText) { mutableStateOf(state.rawText) }
    var editingDetailItem by remember { mutableStateOf<ParsedDraftItem?>(null) }

    val selectedCount = state.drafts.count { it.isSelected && it.title.trim().isNotEmpty() }
    val todayStr = DateUtils.todayStr()
    val tomorrowStr = DateUtils.formatDate(DateUtils.today().plusDays(1))

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 86.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Side-by-side reference photo preview
            item(key = "preview_photo") {
                InkCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { zoomPreview = !zoomPreview },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "手写原图对照（点击${if (zoomPreview) "收起" else "放大"}）",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.fgSecondary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "重新框选",
                                fontSize = 12.sp,
                                color = colors.fg,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.clickable(onClick = onBackToCrop)
                            )
                            Icon(
                                imageVector = if (zoomPreview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = colors.fgMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        bitmap = croppedImg,
                        contentDescription = "裁剪后的手写笔记",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (zoomPreview) 260.dp else 118.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.surfaceAlt)
                            .clickable { zoomPreview = !zoomPreview }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${state.engineUsed.displayName} · 耗时 ${state.elapsedMs} ms",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.fgMuted
                    )
                    if (!state.fallbackNotice.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.fallbackNotice,
                            fontSize = 11.sp,
                            color = colors.fgSecondary
                        )
                    }
                }
            }

            // Target date selector
            item(key = "target_date") {
                InkCard {
                    Text(
                        text = "导入到日期：${DateUtils.displayDateTitle(state.targetDate)}（${state.targetDate}）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.fg
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        InkChip(
                            text = "今天",
                            selected = state.targetDate == todayStr,
                            onClick = { onUpdateTargetDate(todayStr) }
                        )
                        InkChip(
                            text = "明天",
                            selected = state.targetDate == tomorrowStr,
                            onClick = { onUpdateTargetDate(tomorrowStr) }
                        )
                        InkChip(
                            text = "-1天",
                            selected = false,
                            onClick = {
                                DateUtils.parseDate(state.targetDate)?.minusDays(1)?.let {
                                    onUpdateTargetDate(DateUtils.formatDate(it))
                                }
                            }
                        )
                        InkChip(
                            text = "+1天",
                            selected = false,
                            onClick = {
                                DateUtils.parseDate(state.targetDate)?.plusDays(1)?.let {
                                    onUpdateTargetDate(DateUtils.formatDate(it))
                                }
                            }
                        )
                    }
                }
            }

            // Draft items header
            item(key = "drafts_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "拆分出的待办条数（共 ${state.drafts.size} 条）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.fg
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                            .clickable(onClick = onAddEmptyDraft)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = colors.fg, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("补加一条", fontSize = 11.sp, color = colors.fg)
                    }
                }
            }

            // Draft item cards
            itemsIndexed(state.drafts, key = { _, d -> "draft_${d.localId}" }) { index, item ->
                DraftItemCard(
                    index = index,
                    item = item,
                    onToggleSelect = { onToggleDraftSelected(item.localId) },
                    onTitleChange = { newTitle -> onUpdateDraft(item.copy(title = newTitle)) },
                    onEditDetail = { editingDetailItem = item },
                    onMergeUp = { onMergeWithPrevious(item.localId) },
                    onSplit = { onSplitDraft(item.localId) },
                    onDelete = { onDeleteDraft(item.localId) }
                )
            }

            // Raw OCR text viewer + reparse
            item(key = "raw_ocr") {
                InkCard(backgroundColor = colors.surfaceAlt) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRawText = !showRawText },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "查看 / 编辑识别原文",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.fgSecondary
                        )
                        Icon(
                            imageVector = if (showRawText) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = colors.fgMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (showRawText) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = editableRaw,
                            onValueChange = { editableRaw = it },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth(),
                            colors = inkTextFieldColors()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        InkOutlineButton(
                            text = "按编辑后文本重新分条",
                            onClick = { onReparseRawText(editableRaw) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Sticky commit button
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(colors.bg)
                .border(1.dp, colors.border)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            InkButton(
                text = "导入 $selectedCount 条为可打勾日程/待办",
                enabled = selectedCount > 0,
                onClick = onCommitDrafts,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    editingDetailItem?.let { current ->
        DraftDetailDialog(
            item = current,
            onDismiss = { editingDetailItem = null },
            onConfirm = { updated ->
                onUpdateDraft(updated)
                editingDetailItem = null
            }
        )
    }
}

@Composable
private fun DraftItemCard(
    index: Int,
    item: ParsedDraftItem,
    onToggleSelect: () -> Unit,
    onTitleChange: (String) -> Unit,
    onEditDetail: () -> Unit,
    onMergeUp: () -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalInkColors.current
    val timeText = DateUtils.formatTimeRange(item.startTime, item.endTime)

    InkCard(
        borderColor = if (item.isSelected) colors.borderStrong else colors.border,
        backgroundColor = if (item.isSelected) colors.surface else colors.surfaceAlt
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            InkCheckbox(
                checked = item.isSelected,
                onToggle = onToggleSelect,
                modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedTextField(
                value = item.title,
                onValueChange = onTitleChange,
                singleLine = false,
                maxLines = 3,
                label = { Text("第 ${index + 1} 条内容") },
                modifier = Modifier.weight(1f),
                colors = inkTextFieldColors()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEditDetail)
            ) {
                DraftTag(text = timeText ?: "+ 设时间")
                DraftTag(text = item.category)
                if (item.priority == TaskPriority.HIGH) {
                    DraftTag(text = "高优")
                }
                if (item.reminderEnabled && item.startTime != null) {
                    DraftTag(text = "提醒")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (index > 0) {
                    Text(
                        text = "合并↑",
                        fontSize = 11.sp,
                        color = colors.fgSecondary,
                        modifier = Modifier.clickable(onClick = onMergeUp)
                    )
                }
                Text(
                    text = "拆分",
                    fontSize = 11.sp,
                    color = colors.fgSecondary,
                    modifier = Modifier.clickable(onClick = onSplit)
                )
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "移除",
                    tint = colors.fgMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onDelete)
                )
            }
        }
    }
}

@Composable
private fun DraftTag(text: String) {
    val colors = LocalInkColors.current
    Text(
        text = text,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        color = colors.fgSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.surfaceAlt)
            .border(1.dp, colors.border, RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

@Composable
private fun DraftDetailDialog(
    item: ParsedDraftItem,
    onDismiss: () -> Unit,
    onConfirm: (ParsedDraftItem) -> Unit
) {
    val colors = LocalInkColors.current
    var startText by remember(item) { mutableStateOf(item.startTime.orEmpty()) }
    var endText by remember(item) { mutableStateOf(item.endTime.orEmpty()) }
    var priority by remember(item) { mutableStateOf(item.priority) }
    var category by remember(item) { mutableStateOf(item.category) }
    var reminder by remember(item) { mutableStateOf(item.reminderEnabled) }

    val normStart = DateUtils.normalizeTimeHHmm(startText)
    val normEnd = DateUtils.normalizeTimeHHmm(endText)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.bg,
        title = {
            Text("设置时间、分类与提醒", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.fg)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = { Text("开始 HH:mm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = inkTextFieldColors()
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = { Text("结束 HH:mm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = inkTextFieldColors()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("到点本地提醒", fontSize = 13.sp, color = colors.fg)
                    Switch(
                        checked = reminder && normStart != null,
                        onCheckedChange = { if (normStart != null) reminder = it },
                        enabled = normStart != null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.invertedFg,
                            checkedTrackColor = colors.invertedBg
                        )
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        InkChip(
                            text = p.label,
                            selected = priority == p,
                            onClick = { priority = p }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TaskCategories.ALL.forEach { cat ->
                        InkChip(
                            text = cat,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }
            }
        },
        confirmButton = {
            InkButton(
                text = "确定",
                onClick = {
                    onConfirm(
                        item.copy(
                            startTime = normStart,
                            endTime = normEnd,
                            priority = priority,
                            category = category,
                            reminderEnabled = reminder && normStart != null
                        )
                    )
                }
            )
        },
        dismissButton = {
            InkOutlineButton(text = "取消", onClick = onDismiss)
        }
    )
}
