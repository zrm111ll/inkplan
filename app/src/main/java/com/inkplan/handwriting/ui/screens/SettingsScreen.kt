package com.inkplan.handwriting.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkplan.handwriting.data.OcrEngineMode
import com.inkplan.handwriting.data.PaperEnhanceMode
import com.inkplan.handwriting.ocr.PpOcrModelManager
import com.inkplan.handwriting.ocr.PpOcrModelStatus
import com.inkplan.handwriting.ui.components.InkButton
import com.inkplan.handwriting.ui.components.InkCard
import com.inkplan.handwriting.ui.components.InkChip
import com.inkplan.handwriting.ui.components.InkOutlineButton
import com.inkplan.handwriting.ui.components.inkTextFieldColors
import com.inkplan.handwriting.ui.theme.LocalInkColors

@Composable
fun SettingsScreen(
    darkTheme: Boolean,
    ocrEngineMode: OcrEngineMode,
    defaultEnhanceMode: PaperEnhanceMode,
    ppOcrStatus: PpOcrModelStatus,
    onToggleTheme: () -> Unit,
    onSelectOcrEngineMode: (OcrEngineMode) -> Unit,
    onSelectDefaultEnhanceMode: (PaperEnhanceMode) -> Unit,
    onImportModelFile: (Uri, PpOcrModelManager.ModelSlot) -> Unit,
    onClearImportedModels: () -> Unit,
    onExportBackupJson: (onReady: (String) -> Unit) -> Unit,
    onImportBackupJson: (jsonText: String, replaceExisting: Boolean) -> Unit
) {
    val colors = LocalInkColors.current
    val clipboard = LocalClipboardManager.current

    var pendingSlot by remember { mutableStateOf<PpOcrModelManager.ModelSlot?>(null) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var exportedJsonPreview by remember { mutableStateOf<String?>(null) }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val slot = pendingSlot
        if (uri != null && slot != null) {
            onImportModelFile(uri, slot)
        }
        pendingSlot = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Dual OCR Engine Selection
        item(key = "ocr_mode") {
            InkCard {
                Text(
                    text = "离线 OCR 引擎模式（免费 · 零云端调用）",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OcrEngineMode.entries.forEach { mode ->
                        val selected = ocrEngineMode == mode
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) colors.surfaceAlt else colors.bg)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) colors.borderStrong else colors.border,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { onSelectOcrEngineMode(mode) }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.fg
                                )
                                Text(
                                    text = if (selected) "● 当前" else "○",
                                    fontSize = 12.sp,
                                    color = if (selected) colors.fg else colors.fgMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = mode.description,
                                fontSize = 11.sp,
                                color = colors.fgSecondary
                            )
                        }
                    }
                }
            }
        }

        // Engine Status & PP-OCR Model Manager
        item(key = "ppocr_models") {
            InkCard {
                Text(
                    text = "双引擎模型状态与本地导入",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(8.dp))

                // ML Kit status
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.surfaceAlt)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google ML Kit 中文离线模型",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.fg
                        )
                        Text(
                            text = "已内置在安装包内，无需联网与 Google Play 服务",
                            fontSize = 11.sp,
                            color = colors.fgSecondary
                        )
                    }
                    Text(
                        text = "已就绪",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.fg
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // PP-OCR status
                val sizeMb = String.format("%.1f MB", ppOcrStatus.totalBytes / (1024f * 1024f))
                Text(
                    text = "PP-OCR (v4 / v5) ONNX 模型",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Text(
                    text = "${ppOcrStatus.sourceLabel}${if (ppOcrStatus.totalBytes > 0) " · $sizeMb" else ""}",
                    fontSize = 11.sp,
                    color = colors.fgSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PpOcrModelManager.ModelSlot.entries.forEach { slot ->
                        val ready = when (slot) {
                            PpOcrModelManager.ModelSlot.DET -> ppOcrStatus.hasDet
                            PpOcrModelManager.ModelSlot.REC -> ppOcrStatus.hasRec
                            PpOcrModelManager.ModelSlot.KEYS -> ppOcrStatus.hasKeys
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (ready) "✓ " else "○ "}${slot.displayName}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.fg
                                )
                                Text(
                                    text = slot.hint,
                                    fontSize = 11.sp,
                                    color = colors.fgMuted
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            InkOutlineButton(
                                text = if (ready) "替换" else "导入",
                                onClick = {
                                    pendingSlot = slot
                                    modelPickerLauncher.launch(arrayOf("*/*"))
                                }
                            )
                        }
                    }
                }

                if (ppOcrStatus.totalBytes > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    InkOutlineButton(
                        text = "清除手机本地导入的模型",
                        onClick = onClearImportedModels,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Default enhancement & Theme
        item(key = "preferences") {
            InkCard {
                Text(
                    text = "图像预处理与界面风格",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("默认纸面增强模式", fontSize = 12.sp, color = colors.fgSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperEnhanceMode.entries.forEach { mode ->
                        InkChip(
                            text = mode.label,
                            selected = defaultEnhanceMode == mode,
                            onClick = { onSelectDefaultEnhanceMode(mode) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colors.border)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("深色水墨模式", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.fg)
                        Text("切换暖白纸感 / 夜间水墨配色", fontSize = 11.sp, color = colors.fgMuted)
                    }
                    Switch(
                        checked = darkTheme,
                        onCheckedChange = { onToggleTheme() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.invertedFg,
                            checkedTrackColor = colors.invertedBg
                        )
                    )
                }
            }
        }

        // Backup Export / Import
        item(key = "backup") {
            InkCard {
                Text(
                    text = "本地 JSON 数据备份",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "所有日程与待办均保存在本机 SQLite 数据库中，可随时导出或导入 JSON 备份。",
                    fontSize = 12.sp,
                    color = colors.fgSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InkOutlineButton(
                        text = "导出并复制 JSON",
                        onClick = {
                            onExportBackupJson { json ->
                                clipboard.setText(AnnotatedString(json))
                                exportedJsonPreview = json
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    InkButton(
                        text = "粘贴 JSON 导入",
                        onClick = { showImportJsonDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Offline Privacy Notice
        item(key = "privacy") {
            InkCard(backgroundColor = colors.surfaceAlt) {
                Text(
                    text = "离线与隐私承诺",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "INKPLAN 不申请网络权限，不接入任何付费大模型或云端 OCR 接口。手写拍照、图像处理、文字识别、智能分条与日程存储全部 100% 在手机本地完成。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.fgSecondary
                )
            }
        }
    }

    exportedJsonPreview?.let { json ->
        AlertDialog(
            onDismissRequest = { exportedJsonPreview = null },
            containerColor = colors.bg,
            title = { Text("JSON 已复制到剪贴板", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.fg) },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                    colors = inkTextFieldColors()
                )
            },
            confirmButton = {
                InkButton(text = "完成", onClick = { exportedJsonPreview = null })
            }
        )
    }

    if (showImportJsonDialog) {
        var jsonInput by remember { mutableStateOf("") }
        var replaceExisting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            containerColor = colors.bg,
            title = { Text("导入 JSON 备份", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.fg) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text("粘贴备份 JSON 内容") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        colors = inkTextFieldColors()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("导入前清空现有待办", fontSize = 12.sp, color = colors.fgSecondary)
                        Switch(
                            checked = replaceExisting,
                            onCheckedChange = { replaceExisting = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.invertedFg,
                                checkedTrackColor = colors.invertedBg
                            )
                        )
                    }
                }
            },
            confirmButton = {
                InkButton(
                    text = "确认导入",
                    enabled = jsonInput.trim().isNotEmpty(),
                    onClick = {
                        onImportBackupJson(jsonInput, replaceExisting)
                        showImportJsonDialog = false
                    }
                )
            },
            dismissButton = {
                InkOutlineButton(text = "取消", onClick = { showImportJsonDialog = false })
            }
        )
    }
}
