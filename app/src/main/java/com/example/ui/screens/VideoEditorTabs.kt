package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AspectFitMode
import com.example.data.model.AudioTrackConfig
import com.example.data.model.ExportPresets
import com.example.data.model.TextOverlayConfig
import com.example.data.model.VideoClip
import com.example.data.model.VideoExportPreset
import com.example.media.MediaUtils
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.PillTag
import com.example.ui.components.SectionLabel
import com.example.ui.components.StatusBanner
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.VideoEditorUiState
import com.example.ui.viewmodel.VideoExportStatus
import kotlin.math.roundToInt

@Composable
fun VideoClipsTab(
    clips: List<VideoClip>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onAddVideos: () -> Unit,
    onRelink: (Int) -> Unit,
) {
    Button(
        onClick = onAddVideos,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("video_add_clips_button"),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (clips.isEmpty()) "Import Video(s) from Device" else "Add More Clips to Merge",
            style = MaterialTheme.typography.labelLarge,
        )
    }

    if (clips.isEmpty()) {
        EditorCard {
            Text(
                text = "Import one or more videos from your Android device. Multiple clips are automatically merged in the order shown below when you export.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val totalMs = clips.sumOf { it.trimmedDurationMs }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel("Timeline Order (${clips.size} clip${if (clips.size == 1) "" else "s"})")
        Text(
            text = "Total: ${MediaUtils.formatDurationMs(totalMs)}",
            style = MonoTimecodeStyle,
            color = ElectricBlue,
        )
    }

    clips.forEachIndexed { index, clip ->
        val isSelected = index == selectedIndex
        Surface(
            color = if (isSelected) ElectricBlueContainer else PureWhite,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) ElectricBlue else StudioOutline),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelect(index) }
                .testTag("video_clip_item_$index"),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) ElectricBlue else DeepNavy),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = clip.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = DeepNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${MediaUtils.formatDurationMs(clip.trimmedDurationMs)} • ${clip.width}×${clip.height} • ${MediaUtils.formatBytes(clip.sizeBytes)}",
                            style = MonoTimecodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { onMoveUp(index) },
                        enabled = index > 0,
                        modifier = Modifier.testTag("clip_move_up_$index"),
                    ) {
                        Icon(
                            Icons.Filled.ArrowUpward,
                            contentDescription = "Move clip up",
                            tint = if (index > 0) DeepNavy else StudioOutline,
                        )
                    }
                    IconButton(
                        onClick = { onMoveDown(index) },
                        enabled = index < clips.lastIndex,
                        modifier = Modifier.testTag("clip_move_down_$index"),
                    ) {
                        Icon(
                            Icons.Filled.ArrowDownward,
                            contentDescription = "Move clip down",
                            tint = if (index < clips.lastIndex) DeepNavy else StudioOutline,
                        )
                    }
                    IconButton(
                        onClick = { onRemove(index) },
                        modifier = Modifier.testTag("clip_remove_$index"),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove clip", tint = ErrorRed)
                    }
                }
                if (!clip.isAccessible) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(color = WarningContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "File missing or inaccessible",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningAmber,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onRelink(index) }) {
                                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Relink")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoTrimTab(
    activeClip: VideoClip?,
    onTrimChange: (startMs: Long, endMs: Long) -> Unit,
    onResetTrim: () -> Unit,
    onPreviewSelection: () -> Unit,
) {
    if (activeClip == null) {
        EditorCard {
            Text(
                "Import a video in the Clips tab first to trim its start and end times.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    EditorCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeClip.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = DeepNavy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Trimmed length: ${MediaUtils.formatDurationMs(activeClip.trimmedDurationMs)}",
                    style = MonoTimecodeStyle,
                    color = ElectricBlue,
                )
            }
            TextButton(
                onClick = onResetTrim,
                modifier = Modifier.testTag("trim_reset_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        val dur = activeClip.durationMs.coerceAtLeast(200L).toFloat()
        RangeSlider(
            value = activeClip.trimStartMs.toFloat()..activeClip.trimEndMs.toFloat(),
            onValueChange = { range ->
                onTrimChange(range.start.toLong(), range.endInclusive.toLong())
            },
            valueRange = 0f..dur,
            colors = SliderDefaults.colors(
                thumbColor = ElectricBlue,
                activeTrackColor = ElectricBlue,
            ),
            modifier = Modifier.testTag("trim_range_slider"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Start Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(MediaUtils.formatDurationMs(activeClip.trimStartMs), style = MonoTimecodeStyle, color = DeepNavy)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { onTrimChange(activeClip.trimStartMs - 500L, activeClip.trimEndMs) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("-0.5s") }
                    OutlinedButton(
                        onClick = { onTrimChange(activeClip.trimStartMs + 500L, activeClip.trimEndMs) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("+0.5s") }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("End Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(MediaUtils.formatDurationMs(activeClip.trimEndMs), style = MonoTimecodeStyle, color = DeepNavy)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { onTrimChange(activeClip.trimStartMs, activeClip.trimEndMs - 500L) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("-0.5s") }
                    OutlinedButton(
                        onClick = { onTrimChange(activeClip.trimStartMs, activeClip.trimEndMs + 500L) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("+0.5s") }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onPreviewSelection,
            enabled = activeClip.isAccessible,
            colors = ButtonDefaults.buttonColors(containerColor = DeepNavy, contentColor = PureWhite),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("trim_preview_button"),
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Preview Trimmed Portion")
        }
    }
}

@Composable
fun VideoAudioTab(
    removeOriginalAudio: Boolean,
    originalVolume: Float,
    addedAudio: AudioTrackConfig,
    onToggleRemoveOriginal: (Boolean) -> Unit,
    onOriginalVolumeChange: (Float) -> Unit,
    onPickAudio: () -> Unit,
    onRemoveAddedAudio: () -> Unit,
    onAddedVolumeChange: (Float) -> Unit,
    onToggleLoop: (Boolean) -> Unit,
) {
    EditorCard {
        SectionLabel("Original Video Audio")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Remove Original Audio", style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                Text("Mute audio from source video clips on export", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = removeOriginalAudio,
                onCheckedChange = onToggleRemoveOriginal,
                modifier = Modifier.testTag("audio_remove_original_switch"),
            )
        }
        if (!removeOriginalAudio) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Original Volume", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Text("${(originalVolume * 100).roundToInt()}%", style = MonoTimecodeStyle, color = ElectricBlue)
            }
            Slider(
                value = originalVolume,
                onValueChange = onOriginalVolumeChange,
                valueRange = 0f..2f,
                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
                modifier = Modifier.testTag("audio_original_volume_slider"),
            )
        }
    }

    EditorCard {
        SectionLabel("Added Audio Track")
        if (addedAudio.uriString.isNullOrBlank()) {
            Text(
                "Import an MP3, M4A, WAV, or AAC audio file from your device to layer over your video.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onPickAudio,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("audio_import_button"),
            ) {
                Icon(Icons.Filled.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import Audio from Device")
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Audiotrack, contentDescription = null, tint = ElectricBlue)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        addedAudio.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = DeepNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Duration: ${MediaUtils.formatShortDurationMs(addedAudio.durationMs)}",
                        style = MonoTimecodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRemoveAddedAudio,
                    modifier = Modifier.testTag("audio_remove_added_button"),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove added audio", tint = ErrorRed)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Music / Audio Volume", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Text("${(addedAudio.volume * 100).roundToInt()}%", style = MonoTimecodeStyle, color = ElectricBlue)
            }
            Slider(
                value = addedAudio.volume,
                onValueChange = onAddedVolumeChange,
                valueRange = 0f..2f,
                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
                modifier = Modifier.testTag("audio_added_volume_slider"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Loop audio to match video length", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Switch(checked = addedAudio.loopToMatchVideo, onCheckedChange = onToggleLoop)
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onPickAudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Replace Audio Track")
            }
        }
    }
}

@Composable
fun VideoTextTab(
    overlays: List<TextOverlayConfig>,
    activeOverlay: TextOverlayConfig?,
    totalDurationMs: Long,
    onAddOverlay: () -> Unit,
    onSelectOverlay: (String) -> Unit,
    onRemoveOverlay: (String) -> Unit,
    onUpdateOverlay: ((TextOverlayConfig) -> TextOverlayConfig) -> Unit,
) {
    Button(
        onClick = onAddOverlay,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("text_add_overlay_button"),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add Text Overlay")
    }

    if (overlays.isEmpty()) {
        EditorCard {
            Text(
                "Add titles, captions, or labels over your video with custom size, color, position, and duration.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    // List chips for switching overlays
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        overlays.forEachIndexed { idx, overlay ->
            val selected = overlay.id == activeOverlay?.id
            FilterChip(
                selected = selected,
                onClick = { onSelectOverlay(overlay.id) },
                label = {
                    Text(
                        text = overlay.text.ifBlank { "Text ${idx + 1}" }.take(12),
                        maxLines = 1,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ElectricBlue,
                    selectedLabelColor = PureWhite,
                ),
            )
        }
    }

    activeOverlay?.let { overlay ->
        EditorCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Edit Text Overlay")
                IconButton(
                    onClick = { onRemoveOverlay(overlay.id) },
                    modifier = Modifier.testTag("text_remove_overlay_button"),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete text overlay", tint = ErrorRed)
                }
            }

            OutlinedTextField(
                value = overlay.text,
                onValueChange = { txt -> onUpdateOverlay { it.copy(text = txt) } },
                label = { Text("Overlay Text") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_overlay_input"),
                maxLines = 3,
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Text Size", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Text("${overlay.fontSizeSp.roundToInt()} pt", style = MonoTimecodeStyle, color = ElectricBlue)
            }
            Slider(
                value = overlay.fontSizeSp,
                onValueChange = { size -> onUpdateOverlay { it.copy(fontSizeSp = size) } },
                valueRange = 16f..68f,
                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
            )

            Text("Color", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
            Spacer(modifier = Modifier.height(4.dp))
            ColorSwatchRow(
                colors = ExportPresets.overlayColorPalette,
                selectedColor = overlay.colorArgb,
                onSelect = { color -> onUpdateOverlay { it.copy(colorArgb = color) } },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Dark background pill", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Switch(
                    checked = overlay.hasBackgroundPill,
                    onCheckedChange = { pill -> onUpdateOverlay { it.copy(hasBackgroundPill = pill) } },
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Position", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onUpdateOverlay { it.copy(normalizedX = 0.5f, normalizedY = 0.16f) } },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Top") }
                OutlinedButton(
                    onClick = { onUpdateOverlay { it.copy(normalizedX = 0.5f, normalizedY = 0.5f) } },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Center") }
                OutlinedButton(
                    onClick = { onUpdateOverlay { it.copy(normalizedX = 0.5f, normalizedY = 0.84f) } },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Bottom") }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Horizontal (X)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${(overlay.normalizedX * 100).roundToInt()}%", style = MonoTimecodeStyle)
            }
            Slider(
                value = overlay.normalizedX,
                onValueChange = { x -> onUpdateOverlay { it.copy(normalizedX = x) } },
                valueRange = 0.1f..0.9f,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Vertical (Y)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${(overlay.normalizedY * 100).roundToInt()}%", style = MonoTimecodeStyle)
            }
            Slider(
                value = overlay.normalizedY,
                onValueChange = { y -> onUpdateOverlay { it.copy(normalizedY = y) } },
                valueRange = 0.1f..0.92f,
            )

            HorizontalDivider(color = StudioOutlineSubtle, modifier = Modifier.padding(vertical = 8.dp))
            Text(
                "Display Duration: ${MediaUtils.formatDurationMs(overlay.startMs)} → ${MediaUtils.formatDurationMs(overlay.endMs)}",
                style = MonoTimecodeStyle,
                color = ElectricBlue,
            )
            val safeMax = totalDurationMs.coerceAtLeast(1000L).toFloat()
            RangeSlider(
                value = overlay.startMs.toFloat().coerceIn(0f, safeMax)..overlay.endMs.toFloat().coerceIn(0f, safeMax),
                onValueChange = { range ->
                    val s = range.start.toLong()
                    val e = range.endInclusive.toLong().coerceAtLeast(s + 200L)
                    onUpdateOverlay { it.copy(startMs = s, endMs = e) }
                },
                valueRange = 0f..safeMax,
                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
            )
        }
    }
}

@Composable
fun VideoExportTab(
    uiState: VideoEditorUiState,
    onNameChange: (String) -> Unit,
    onSelectPreset: (String) -> Unit,
    onUpdateCustom: (width: Int?, height: Int?, bitrateMbps: Float?, fitMode: AspectFitMode?) -> Unit,
    onSaveProject: () -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onDismissExportStatus: () -> Unit,
    onShareVideo: (uriString: String, name: String) -> Unit,
) {
    val payload = uiState.payload
    val selectedPreset = ExportPresets.findVideoPreset(payload.selectedPresetId)
    val effectiveBitrate = if (selectedPreset.isCustom) payload.customBitrateMbps else selectedPreset.bitrateMbps
    val effectiveRes = when {
        selectedPreset.isCustom -> "${payload.customWidth}×${payload.customHeight}"
        selectedPreset.isOriginal -> uiState.activeClip?.let { "${it.width}×${it.height}" } ?: "Source"
        else -> "${selectedPreset.width}×${selectedPreset.height}"
    }
    val hasAudioOut = !payload.removeOriginalAudio || !payload.addedAudio.uriString.isNullOrBlank()
    val estimatedBytes = ExportPresets.estimateVideoSizeBytes(uiState.totalDurationMs, effectiveBitrate, hasAudioOut)

    // Export status card (live progress / honest success / honest error)
    when (val status = uiState.exportStatus) {
        is VideoExportStatus.Exporting -> {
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
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(status.stageLabel, style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                        Text("${status.progressPercent}%", style = MonoTimecodeStyle, color = ElectricBlue, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (status.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                        color = ElectricBlue,
                        trackColor = PureWhite,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onCancelExport,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("video_cancel_export_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancel Export")
                    }
                }
            }
        }

        is VideoExportStatus.Success -> {
            val out = status.output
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
                        Text("MP4 Export Complete", style = MaterialTheme.typography.titleMedium, color = DeepNavy, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Saved to: ${out.savedLocation}", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                    Text(
                        "${out.resolutionLabel} • ${"%.1f".format(out.bitrateMbps)} Mbps • ${MediaUtils.formatBytes(out.fileSizeBytes)} • ${MediaUtils.formatDurationMs(out.durationMs)}",
                        style = MonoTimecodeStyle,
                        color = SuccessGreen,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onShareVideo(out.shareUriString, out.displayName) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("video_share_output_button"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share / Open")
                        }
                        OutlinedButton(
                            onClick = onDismissExportStatus,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }

        is VideoExportStatus.Error -> {
            StatusBanner(
                message = status.message,
                isError = true,
                onDismiss = onDismissExportStatus,
            )
        }

        VideoExportStatus.Idle -> Unit
    }

    EditorCard {
        SectionLabel("Project Details")
        OutlinedTextField(
            value = uiState.projectName,
            onValueChange = onNameChange,
            label = { Text("Project Name") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("video_project_name_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSaveProject,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("video_save_draft_button"),
        ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Project Locally")
        }
    }

    // Platform Export Presets
    EditorCard {
        SectionLabel("Project Export Presets (Local MP4)")
        Text(
            "Preconfigure resolution, aspect ratio, and bitrate for popular mobile platforms.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))

        val chunked = ExportPresets.videoPresets.chunked(2)
        chunked.forEach { rowPresets ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowPresets.forEach { preset ->
                    PresetOptionCard(
                        preset = preset,
                        selected = preset.id == selectedPreset.id,
                        onClick = { onSelectPreset(preset.id) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowPresets.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        if (selectedPreset.isCustom) {
            HorizontalDivider(color = StudioOutlineSubtle, modifier = Modifier.padding(vertical = 10.dp))
            SectionLabel("Custom Resolution & Bitrate")
            val customOptions = listOf(
                Triple("9:16 1080p", 1080, 1920),
                Triple("16:9 1080p", 1920, 1080),
                Triple("1:1 1080p", 1080, 1080),
                Triple("4:5 1080p", 1080, 1350),
                Triple("9:16 720p", 720, 1280),
                Triple("16:9 720p", 1280, 720),
            )
            customOptions.chunked(3).forEach { rowOpts ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowOpts.forEach { (label, w, h) ->
                        val active = payload.customWidth == w && payload.customHeight == h
                        FilterChip(
                            selected = active,
                            onClick = { onUpdateCustom(w, h, null, null) },
                            label = { Text(label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepNavy,
                                selectedLabelColor = PureWhite,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Target Video Bitrate", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Text("${"%.1f".format(payload.customBitrateMbps)} Mbps", style = MonoTimecodeStyle, color = ElectricBlue)
            }
            Slider(
                value = payload.customBitrateMbps,
                onValueChange = { onUpdateCustom(null, null, it, null) },
                valueRange = 1f..25f,
                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectFitMode.entries.forEach { mode ->
                    FilterChip(
                        selected = payload.customFitMode == mode,
                        onClick = { onUpdateCustom(null, null, null, mode) },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = PureWhite,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        HorizontalDivider(color = StudioOutlineSubtle, modifier = Modifier.padding(vertical = 10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Output Summary", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "$effectiveRes • ${"%.1f".format(effectiveBitrate)} Mbps",
                style = MonoTimecodeStyle,
                color = DeepNavy,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Est. File Size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                MediaUtils.formatBytes(estimatedBytes),
                style = MonoTimecodeStyle,
                color = ElectricBlue,
            )
        }
    }

    Button(
        onClick = onStartExport,
        enabled = uiState.payload.clips.isNotEmpty() && uiState.exportStatus !is VideoExportStatus.Exporting,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("video_export_mp4_button"),
    ) {
        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Export MP4 (${selectedPreset.name})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PresetOptionCard(
    preset: VideoExportPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) ElectricBlueContainer else PureWhite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ElectricBlue else StudioOutline),
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("export_preset_${preset.id}"),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillTag(
                    text = preset.aspectLabel,
                    containerColor = if (selected) ElectricBlue else DeepNavy,
                    contentColor = PureWhite,
                )
                Text(
                    text = "${"%.1f".format(preset.bitrateMbps)}M",
                    style = MonoTimecodeStyle,
                    color = if (selected) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = preset.name,
                style = MaterialTheme.typography.labelLarge,
                color = DeepNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (preset.isCustom) "Manual settings" else preset.resolutionSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun EditorCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioOutline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}
