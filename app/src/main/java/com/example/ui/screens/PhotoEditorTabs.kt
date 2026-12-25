package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ExportPresets
import com.example.data.model.ImageOutputFormat
import com.example.data.model.PhotoEditState
import com.example.data.model.PhotoTextOverlay
import com.example.media.MediaUtils
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.SectionLabel
import com.example.ui.components.StatusBanner
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.PhotoEditorUiState
import com.example.ui.viewmodel.PhotoExportStatus
import kotlin.math.roundToInt

@Composable
fun PhotoCropTab(
    state: PhotoEditState,
    onSelectAspect: (label: String, ratio: Float?) -> Unit,
    onCropBoundsChange: (Float, Float, Float, Float) -> Unit,
) {
    EditorCard {
        SectionLabel("Crop Aspect Ratio")
        val aspects = listOf(
            "Free" to null,
            "1:1" to 1f,
            "4:5" to 0.8f,
            "4:3" to (4f / 3f),
            "16:9" to (16f / 9f),
            "9:16" to (9f / 16f),
        )
        aspects.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { (label, ratio) ->
                    FilterChip(
                        selected = state.cropAspectLabel == label,
                        onClick = { onSelectAspect(label, ratio) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = PureWhite,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Horizontal Crop (${(state.cropLeft * 100).roundToInt()}% – ${(state.cropRight * 100).roundToInt()}%)", style = MonoTimecodeStyle, color = DeepNavy)
        RangeSlider(
            value = state.cropLeft..state.cropRight,
            onValueChange = { r -> onCropBoundsChange(r.start, state.cropTop, r.endInclusive, state.cropBottom) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
        )
        Text("Vertical Crop (${(state.cropTop * 100).roundToInt()}% – ${(state.cropBottom * 100).roundToInt()}%)", style = MonoTimecodeStyle, color = DeepNavy)
        RangeSlider(
            value = state.cropTop..state.cropBottom,
            onValueChange = { r -> onCropBoundsChange(state.cropLeft, r.start, state.cropRight, r.endInclusive) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
        )
    }
}

@Composable
fun PhotoTransformTab(
    state: PhotoEditState,
    onRotate: (Int) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onReset: () -> Unit,
) {
    EditorCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Rotate & Flip")
            TextButton(onClick = onReset, modifier = Modifier.testTag("photo_transform_reset")) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset")
            }
        }
        Text(
            "Rotation: ${state.rotationDegrees}° • Flip H: ${if (state.flipHorizontal) "On" else "Off"} • Flip V: ${if (state.flipVertical) "On" else "Off"}",
            style = MonoTimecodeStyle,
            color = ElectricBlue,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onRotate(-90) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("photo_rotate_left"),
            ) {
                Icon(Icons.Filled.RotateLeft, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Left 90°")
            }
            OutlinedButton(
                onClick = { onRotate(90) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("photo_rotate_right"),
            ) {
                Icon(Icons.Filled.RotateRight, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Right 90°")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onFlipH,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.flipHorizontal) ElectricBlue else DeepNavy,
                    contentColor = PureWhite,
                ),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("photo_flip_h"),
            ) {
                Icon(Icons.Filled.Flip, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Flip Horizontal")
            }
            Button(
                onClick = onFlipV,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.flipVertical) ElectricBlue else DeepNavy,
                    contentColor = PureWhite,
                ),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("photo_flip_v"),
            ) {
                Text("Flip Vertical")
            }
        }
    }
}

@Composable
fun PhotoAdjustTab(
    state: PhotoEditState,
    onBrightnessChange: (Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    EditorCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Light & Contrast")
            TextButton(onClick = onReset, modifier = Modifier.testTag("photo_adjust_reset")) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Brightness", style = MaterialTheme.typography.titleSmall, color = DeepNavy)
            Text(
                text = "${if (state.brightness > 0) "+" else ""}${state.brightness.roundToInt()}",
                style = MonoTimecodeStyle,
                color = ElectricBlue,
            )
        }
        Slider(
            value = state.brightness,
            onValueChange = onBrightnessChange,
            valueRange = -100f..100f,
            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
            modifier = Modifier.testTag("photo_brightness_slider"),
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Contrast", style = MaterialTheme.typography.titleSmall, color = DeepNavy)
            Text(
                text = "${if (state.contrast > 0) "+" else ""}${state.contrast.roundToInt()}",
                style = MonoTimecodeStyle,
                color = ElectricBlue,
            )
        }
        Slider(
            value = state.contrast,
            onValueChange = onContrastChange,
            valueRange = -100f..100f,
            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
            modifier = Modifier.testTag("photo_contrast_slider"),
        )
    }
}

@Composable
fun PhotoResizeTab(
    state: PhotoEditState,
    onApplyPreset: (String) -> Unit,
    onToggleLock: (Boolean) -> Unit,
    onWidthChange: (Int) -> Unit,
    onHeightChange: (Int) -> Unit,
) {
    var widthText by remember(state.targetWidth) { mutableStateOf(state.targetWidth.takeIf { it > 0 }?.toString() ?: "") }
    var heightText by remember(state.targetHeight) { mutableStateOf(state.targetHeight.takeIf { it > 0 }?.toString() ?: "") }

    EditorCard {
        SectionLabel("Platform Size Presets")
        ExportPresets.photoPresets.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { preset ->
                    FilterChip(
                        selected = state.selectedPresetId == preset.id,
                        onClick = { onApplyPreset(preset.id) },
                        label = {
                            Text(
                                text = if (preset.isOriginal) "Original" else "${preset.name} (${preset.aspectLabel})",
                                maxLines = 1,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = PureWhite,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        HorizontalDivider(color = StudioOutlineSubtle, modifier = Modifier.padding(vertical = 10.dp))
        SectionLabel("Custom Dimensions (px)")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Lock Aspect Ratio", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
            Switch(checked = state.lockAspectRatio, onCheckedChange = onToggleLock)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = widthText,
                onValueChange = { txt ->
                    val filtered = txt.filter { it.isDigit() }.take(4)
                    widthText = filtered
                    filtered.toIntOrNull()?.takeIf { it >= 64 }?.let(onWidthChange)
                },
                label = { Text("Width (px)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("photo_resize_width_input"),
            )
            OutlinedTextField(
                value = heightText,
                onValueChange = { txt ->
                    val filtered = txt.filter { it.isDigit() }.take(4)
                    heightText = filtered
                    filtered.toIntOrNull()?.takeIf { it >= 64 }?.let(onHeightChange)
                },
                label = { Text("Height (px)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("photo_resize_height_input"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(720, 1080, 1280, 1920).forEach { w ->
                OutlinedButton(
                    onClick = { onWidthChange(w) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("${w}w", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
fun PhotoTextTab(
    state: PhotoEditState,
    onUpdateText: ((PhotoTextOverlay) -> PhotoTextOverlay) -> Unit,
) {
    val overlay = state.textOverlay
    EditorCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("Enable Text Overlay")
            Switch(
                checked = overlay.enabled,
                onCheckedChange = { enabled ->
                    onUpdateText {
                        it.copy(
                            enabled = enabled,
                            text = if (enabled && it.text.isBlank()) "AJMERI EDITOR" else it.text,
                        )
                    }
                },
                modifier = Modifier.testTag("photo_text_enable_switch"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = overlay.text,
            onValueChange = { txt -> onUpdateText { it.copy(text = txt, enabled = true) } },
            label = { Text("Text Content") },
            modifier = Modifier.fillMaxWidth().testTag("photo_text_input"),
            maxLines = 3,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Text Size", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
            Text("${overlay.fontSizeSp.roundToInt()} pt", style = MonoTimecodeStyle, color = ElectricBlue)
        }
        Slider(
            value = overlay.fontSizeSp,
            onValueChange = { s -> onUpdateText { it.copy(fontSizeSp = s, enabled = true) } },
            valueRange = 18f..88f,
            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
        )
        ColorSwatchRow(
            colors = ExportPresets.overlayColorPalette,
            selectedColor = overlay.colorArgb,
            onSelect = { c -> onUpdateText { it.copy(colorArgb = c, enabled = true) } },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Background Pill", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
            Switch(
                checked = overlay.hasBackgroundPill,
                onCheckedChange = { p -> onUpdateText { it.copy(hasBackgroundPill = p) } },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onUpdateText { it.copy(normalizedX = 0.5f, normalizedY = 0.16f, enabled = true) } },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Top") }
            OutlinedButton(
                onClick = { onUpdateText { it.copy(normalizedX = 0.5f, normalizedY = 0.5f, enabled = true) } },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Center") }
            OutlinedButton(
                onClick = { onUpdateText { it.copy(normalizedX = 0.5f, normalizedY = 0.84f, enabled = true) } },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Bottom") }
        }
    }
}

@Composable
fun PhotoSaveTab(
    uiState: PhotoEditorUiState,
    onNameChange: (String) -> Unit,
    onFormatChange: (ImageOutputFormat) -> Unit,
    onQualityChange: (Int) -> Unit,
    onSaveProject: () -> Unit,
    onExportPhoto: () -> Unit,
    onDismissExport: () -> Unit,
    onShare: (uri: String, mime: String, title: String) -> Unit,
) {
    when (val status = uiState.exportStatus) {
        PhotoExportStatus.Saving -> {
            EditorCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = ElectricBlue)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Saving ${uiState.editState.outputFormat.label} to gallery…", color = DeepNavy)
                }
            }
        }
        is PhotoExportStatus.Success -> {
            val res = status.result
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
                        Text("Photo Saved Successfully", style = MaterialTheme.typography.titleMedium, color = DeepNavy, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Location: ${res.savedLocation}", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                    Text(
                        "${res.width}×${res.height} • ${res.format.label} • ${MediaUtils.formatBytes(res.sizeBytes)}",
                        style = MonoTimecodeStyle,
                        color = SuccessGreen,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onShare(res.shareUriString, res.format.mimeType, res.displayName) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                        OutlinedButton(
                            onClick = onDismissExport,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Done") }
                    }
                }
            }
        }
        is PhotoExportStatus.Error -> {
            StatusBanner(message = status.message, isError = true, onDismiss = onDismissExport)
        }
        PhotoExportStatus.Idle -> Unit
    }

    EditorCard {
        SectionLabel("Save Format & Name")
        OutlinedTextField(
            value = uiState.projectName,
            onValueChange = onNameChange,
            label = { Text("Project / File Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("photo_project_name_input"),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ImageOutputFormat.entries.forEach { fmt ->
                FilterChip(
                    selected = uiState.editState.outputFormat == fmt,
                    onClick = { onFormatChange(fmt) },
                    label = { Text("Save as ${fmt.label}") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = PureWhite,
                    ),
                    modifier = Modifier.weight(1f).testTag("photo_format_${fmt.name.lowercase()}"),
                )
            }
        }
        if (uiState.editState.outputFormat == ImageOutputFormat.JPG) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("JPG Quality", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Text("${uiState.editState.jpgQuality}%", style = MonoTimecodeStyle, color = ElectricBlue)
            }
            Slider(
                value = uiState.editState.jpgQuality.toFloat(),
                onValueChange = { onQualityChange(it.roundToInt()) },
                valueRange = 50f..100f,
                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSaveProject,
            enabled = uiState.editState.sourceUriString != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("photo_save_draft_button"),
        ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Project Locally")
        }
    }

    Button(
        onClick = onExportPhoto,
        enabled = uiState.editState.sourceUriString != null && uiState.exportStatus !is PhotoExportStatus.Saving,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("photo_export_gallery_button"),
    ) {
        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Save ${uiState.editState.outputFormat.label} (${uiState.estimatedOutputWidth}×${uiState.estimatedOutputHeight})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}
