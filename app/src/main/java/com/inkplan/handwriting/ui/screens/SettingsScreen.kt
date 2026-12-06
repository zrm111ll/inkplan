package com.inkplan.handwriting.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkplan.handwriting.data.OcrEngineMode
import com.inkplan.handwriting.data.PaperEnhanceMode
import com.inkplan.handwriting.i18n.AppLanguage
import com.inkplan.handwriting.i18n.LocalAppStrings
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
    appLanguage: AppLanguage,
    ocrEngineMode: OcrEngineMode,
    defaultEnhanceMode: PaperEnhanceMode,
    ppOcrStatus: PpOcrModelStatus,
    onToggleTheme: () -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectOcrEngineMode: (OcrEngineMode) -> Unit,
    onSelectDefaultEnhanceMode: (PaperEnhanceMode) -> Unit,
    onImportModelFile: (Uri, PpOcrModelManager.ModelSlot) -> Unit,
    onClearImportedModels: () -> Unit,
    onExportBackupJson: (onReady: (String) -> Unit) -> Unit,
    onImportBackupJson: (jsonText: String, replaceExisting: Boolean) -> Unit
) {
    val colors = LocalInkColors.current
    val strings = LocalAppStrings.current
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
        // Language Selector
        item(key = "language") {
            InkCard {
                Text(
                    text = strings.languageSectionTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.languageSectionDesc,
                    fontSize = 12.sp,
                    color = colors.fgSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        InkChip(
                            text = lang.nativeLabel,
                            selected = appLanguage == lang,
                            onClick = { onSelectAppLanguage(lang) }
                        )
                    }
                }
                if (appLanguage == AppLanguage.SYSTEM) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.languageSystemSubtitle(appLanguage.resolve().nativeLabel),
                        fontSize = 11.sp,
                        color = colors.fgMuted
                    )
                }
            }
        }

        // Dual OCR Engine Selection
        item(key = "ocr_mode") {
            InkCard {
                Text(
                    text = strings.ocrModeSectionTitle,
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
                                    text = strings.engineModeLabel(mode),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.fg
                                )
                                Text(
                                    text = if (selected) strings.currentSelectionTag else "○",
                                    fontSize = 12.sp,
                                    color = if (selected) colors.fg else colors.fgMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.engineModeDesc(mode),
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
                    text = strings.dualEngineModelsTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(8.dp))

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
                            text = strings.mlkitCardTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.fg
                        )
                        Text(
                            text = strings.mlkitCardDesc,
                            fontSize = 11.sp,
                            color = colors.fgSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.readyBadge,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.fg
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val sizeMb = String.format("%.1f MB", ppOcrStatus.totalBytes / (1024f * 1024f))
                Text(
                    text = strings.ppocrCardTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Text(
                    text = "${strings.ppOcrStatusLabel(ppOcrStatus.source)}${if (ppOcrStatus.totalBytes > 0) " · $sizeMb" else ""}",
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
                                    text = "${if (ready) "✓ " else "○ "}${strings.modelSlotName(slot)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.fg
                                )
                                Text(
                                    text = strings.modelSlotHint(slot),
                                    fontSize = 11.sp,
                                    color = colors.fgMuted
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            InkOutlineButton(
                                text = if (ready) strings.replaceBtn else strings.importBtn,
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
                        text = strings.clearImportedModelsBtn,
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
                    text = strings.preprocessAndThemeTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text(strings.defaultEnhanceLabel, fontSize = 12.sp, color = colors.fgSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaperEnhanceMode.entries.forEach { mode ->
                        InkChip(
                            text = strings.enhanceModeLabel(mode),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.darkThemeTitle, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.fg)
                        Text(strings.darkThemeSubtitle, fontSize = 11.sp, color = colors.fgMuted)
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
                    text = strings.backupTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.backupDesc,
                    fontSize = 12.sp,
                    color = colors.fgSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InkOutlineButton(
                        text = strings.exportCopyJsonBtn,
                        onClick = {
                            onExportBackupJson { json ->
                                clipboard.setText(AnnotatedString(json))
                                exportedJsonPreview = json
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    InkButton(
                        text = strings.pasteImportJsonBtn,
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
                    text = strings.privacyTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.privacyBody,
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
            title = { Text(strings.jsonCopiedTitle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.fg) },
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
                InkButton(text = strings.doneBtn, onClick = { exportedJsonPreview = null })
            }
        )
    }

    if (showImportJsonDialog) {
        var jsonInput by remember { mutableStateOf("") }
        var replaceExisting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            containerColor = colors.bg,
            title = { Text(strings.importJsonTitle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.fg) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text(strings.importJsonLabel) },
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
                        Text(strings.clearBeforeImportLabel, fontSize = 12.sp, color = colors.fgSecondary)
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
                    text = strings.confirmImportBtn,
                    enabled = jsonInput.trim().isNotEmpty(),
                    onClick = {
                        onImportBackupJson(jsonInput, replaceExisting)
                        showImportJsonDialog = false
                    }
                )
            },
            dismissButton = {
                InkOutlineButton(text = strings.cancelBtn, onClick = { showImportJsonDialog = false })
            }
        )
    }
}
