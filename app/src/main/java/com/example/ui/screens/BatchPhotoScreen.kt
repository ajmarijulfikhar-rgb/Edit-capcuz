package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchResizeMode
import com.example.data.model.ExportPresets
import com.example.data.model.ImageOutputFormat
import com.example.media.MediaUtils
import com.example.ui.components.EditorTopBar
import com.example.ui.components.PillTag
import com.example.ui.components.SectionLabel
import com.example.ui.components.StatusBanner
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.BatchPhotoViewModel
import androidx.compose.runtime.getValue
import kotlin.math.roundToInt

@Composable
fun BatchPhotoScreen(
    viewModel: BatchPhotoViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler {
        if (uiState.isProcessing) viewModel.cancelBatch() else onBack()
    }

    val multiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addPhotos(uris)
    }

    Scaffold(
        containerColor = StudioBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            EditorTopBar(
                title = "Batch Photo Processing",
                subtitle = "${uiState.items.size} image(s) queued • Local only",
                onBack = {
                    if (uiState.isProcessing) viewModel.cancelBatch() else onBack()
                },
                actions = {
                    if (uiState.items.isNotEmpty() && !uiState.isProcessing) {
                        IconButton(
                            onClick = viewModel::clearAll,
                            modifier = Modifier.testTag("batch_clear_all_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear all selected photos",
                                tint = ErrorRed,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                uiState.errorMessage?.let { err ->
                    StatusBanner(message = err, isError = true, onDismiss = viewModel::clearError)
                }

                // Live Progress Card
                if (uiState.isProcessing) {
                    val total = uiState.items.size.coerceAtLeast(1)
                    val fraction = uiState.processedCount.toFloat() / total.toFloat()
                    Surface(
                        color = ElectricBlueContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, ElectricBlue),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Processing ${uiState.processedCount} / $total photos",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DeepNavy,
                                )
                                Text(
                                    "${(fraction * 100).roundToInt()}%",
                                    style = MonoTimecodeStyle,
                                    color = ElectricBlue,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = uiState.currentFileLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { fraction.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                                color = ElectricBlue,
                                trackColor = PureWhite,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = viewModel::cancelBatch,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("batch_cancel_button"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel Batch")
                            }
                        }
                    }
                }

                // Batch Completion Report
                uiState.summary?.let { summary ->
                    Surface(
                        color = SuccessContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, SuccessGreen),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Batch Complete",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DeepNavy,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Saved ${summary.succeededCount} of ${summary.totalCount} photos to Pictures/AjmeriEditor (${MediaUtils.formatBytes(summary.totalOutputBytes)} total).",
                                style = MaterialTheme.typography.bodySmall,
                                color = DeepNavy,
                            )
                            if (summary.failedCount > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "${summary.failedCount} failed:\n" + summary.failedDetails.take(4).joinToString("\n"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = viewModel::dismissSummary,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Close") }
                                Button(
                                    onClick = viewModel::clearAll,
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("New Batch") }
                            }
                        }
                    }
                }

                // Live Preview & Image Selection
                Button(
                    onClick = {
                        multiPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !uiState.isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("batch_select_photos_button"),
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (uiState.items.isEmpty()) "Select Multiple Photos (up to 30)" else "Add More Photos",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                if (uiState.items.isEmpty()) {
                    EditorCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 26.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Batch Edit Multiple Photos at Once",
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepNavy,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Select photos from your gallery to apply brightness, contrast, rotation, and resize presets across the whole batch locally.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    // Selected Preview Window
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(DeepNavy),
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = uiState.previewBitmap
                        if (bmp != null && !bmp.isRecycled) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Batch preview of selected photo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                            )
                            PillTag(
                                text = "Preview #${uiState.selectedPreviewIndex + 1} (${bmp.width}×${bmp.height})",
                                containerColor = DeepNavy.copy(alpha = 0.85f),
                                contentColor = PureWhite,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp),
                            )
                        } else if (uiState.isLoadingSelection || uiState.isRenderingPreview) {
                            CircularProgressIndicator(color = PureWhite)
                        }
                    }

                    // Selected Queue Strip
                    SectionLabel("Selected Queue (${uiState.items.size} photos)")
                    LazyRow(
                        contentPadding = PaddingValues(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(uiState.items, key = { _, item -> item.id }) { idx, item ->
                            val selected = idx == uiState.selectedPreviewIndex
                            Surface(
                                color = if (selected) ElectricBlueContainer else PureWhite,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ElectricBlue else StudioOutline),
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.selectPreviewItem(idx) }
                                    .testTag("batch_item_$idx"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DeepNavy,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${item.originalWidth}×${item.originalHeight}",
                                            style = MonoTimecodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        when (item.status) {
                                            BatchItemStatus.DONE -> Text("Saved", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                                            BatchItemStatus.FAILED -> Text("Failed", style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                                            BatchItemStatus.PROCESSING -> Text("Working…", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                            BatchItemStatus.PENDING -> Text("Queued", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (!uiState.isProcessing) {
                                        IconButton(
                                            onClick = { viewModel.removeItem(idx) },
                                            modifier = Modifier.testTag("batch_remove_$idx"),
                                        ) {
                                            Icon(
                                                imageVector = if (item.status == BatchItemStatus.FAILED) Icons.Filled.Error else Icons.Filled.Close,
                                                contentDescription = "Remove ${item.displayName}",
                                                tint = if (item.status == BatchItemStatus.FAILED) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Shared Adjustments Card
                    val settings = uiState.settings
                    EditorCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionLabel("Shared Adjustments")
                            TextButton(onClick = viewModel::resetAdjustments) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Brightness", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                            Text(
                                "${if (settings.brightness > 0) "+" else ""}${settings.brightness.roundToInt()}",
                                style = MonoTimecodeStyle,
                                color = ElectricBlue,
                            )
                        }
                        Slider(
                            value = settings.brightness,
                            onValueChange = viewModel::setBrightness,
                            valueRange = -100f..100f,
                            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
                            modifier = Modifier.testTag("batch_brightness_slider"),
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Contrast", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                            Text(
                                "${if (settings.contrast > 0) "+" else ""}${settings.contrast.roundToInt()}",
                                style = MonoTimecodeStyle,
                                color = ElectricBlue,
                            )
                        }
                        Slider(
                            value = settings.contrast,
                            onValueChange = viewModel::setContrast,
                            valueRange = -100f..100f,
                            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
                            modifier = Modifier.testTag("batch_contrast_slider"),
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.rotateBatchBy(90) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rot ${settings.rotationDegrees}°")
                            }
                            OutlinedButton(
                                onClick = viewModel::toggleFlipHorizontal,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (settings.flipHorizontal) "Flipped" else "Flip H")
                            }
                        }
                    }

                    // Shared Resize & Export Card
                    EditorCard {
                        SectionLabel("Batch Resize Mode")
                        BatchResizeMode.entries.chunked(2).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                row.forEach { mode ->
                                    FilterChip(
                                        selected = settings.resizeMode == mode,
                                        onClick = { viewModel.setResizeMode(mode) },
                                        label = { Text(mode.label, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricBlue,
                                            selectedLabelColor = PureWhite,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        when (settings.resizeMode) {
                            BatchResizeMode.MAX_EDGE -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Max Edge", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                                    Text("${settings.maxEdgePx} px", style = MonoTimecodeStyle, color = ElectricBlue)
                                }
                                Slider(
                                    value = settings.maxEdgePx.toFloat(),
                                    onValueChange = { viewModel.setMaxEdgePx(it.roundToInt()) },
                                    valueRange = 480f..2560f,
                                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(720, 1080, 1280, 1920).forEach { px ->
                                        OutlinedButton(
                                            onClick = { viewModel.setMaxEdgePx(px) },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) { Text("$px", style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                            }
                            BatchResizeMode.SCALE_PERCENT -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Scale Percentage", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                                    Text("${settings.scalePercent}%", style = MonoTimecodeStyle, color = ElectricBlue)
                                }
                                Slider(
                                    value = settings.scalePercent.toFloat(),
                                    onValueChange = { viewModel.setScalePercent(it.roundToInt()) },
                                    valueRange = 25f..100f,
                                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
                                )
                            }
                            BatchResizeMode.PRESET -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                ExportPresets.photoPresets.filter { !it.isOriginal }.chunked(2).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEach { preset ->
                                            FilterChip(
                                                selected = settings.presetId == preset.id,
                                                onClick = { viewModel.setPresetId(preset.id) },
                                                label = { Text("${preset.name} (${preset.aspectLabel})", maxLines = 1) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = DeepNavy,
                                                    selectedLabelColor = PureWhite,
                                                ),
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            BatchResizeMode.ORIGINAL -> Unit
                        }

                        HorizontalDivider(color = StudioOutlineSubtle, modifier = Modifier.padding(vertical = 10.dp))
                        SectionLabel("Output Format & Naming")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ImageOutputFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = settings.outputFormat == fmt,
                                    onClick = { viewModel.setOutputFormat(fmt) },
                                    label = { Text(fmt.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue,
                                        selectedLabelColor = PureWhite,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (settings.outputFormat == ImageOutputFormat.JPG) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("JPG Quality", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                                Text("${settings.jpgQuality}%", style = MonoTimecodeStyle, color = ElectricBlue)
                            }
                            Slider(
                                value = settings.jpgQuality.toFloat(),
                                onValueChange = { viewModel.setJpgQuality(it.roundToInt()) },
                                valueRange = 50f..100f,
                            )
                        }
                        OutlinedTextField(
                            value = settings.filePrefix,
                            onValueChange = viewModel::setFilePrefix,
                            label = { Text("Output Filename Prefix") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("batch_prefix_input"),
                        )
                    }

                    Button(
                        onClick = viewModel::startBatchProcessing,
                        enabled = !uiState.isProcessing && uiState.items.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("batch_process_all_button"),
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Process & Save All (${uiState.items.size} Photos)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
