package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.model.ExportPresets
import com.example.media.MediaUtils
import com.example.ui.components.EditorTopBar
import com.example.ui.components.StatusBanner
import com.example.ui.components.ToolTabButton
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.viewmodel.VideoEditorViewModel
import com.example.ui.viewmodel.VideoExportStatus
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class VideoToolTab(val label: String, val icon: ImageVector) {
    CLIPS("Clips", Icons.Filled.VideoLibrary),
    TRIM("Trim", Icons.Filled.ContentCut),
    AUDIO("Audio", Icons.Filled.Audiotrack),
    TEXT("Text", Icons.Filled.TextFields),
    EXPORT("Export", Icons.Filled.FileDownload),
}

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    viewModel: VideoEditorViewModel,
    projectId: Long,
    initialPresetId: String?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(VideoToolTab.CLIPS) }
    var relinkTargetIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(projectId, initialPresetId) {
        viewModel.initialize(projectId, initialPresetId)
    }

    // Cancel any active export safely before exiting
    BackHandler {
        if (uiState.exportStatus is VideoExportStatus.Exporting) {
            viewModel.cancelExport()
        } else {
            onBack()
        }
    }

    // Zero-permission Android Photo Pickers & Document Picker for Audio
    val addVideosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importVideos(uris)
    }

    val relinkVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        val idx = relinkTargetIndex
        relinkTargetIndex = null
        if (uri != null && idx != null) {
            viewModel.relinkClipAt(idx, uri)
        }
    }

    val pickAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.importAudio(uri)
    }

    // Real ExoPlayer instance for preview
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var previewingTrimOnly by remember { mutableStateOf(false) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val activeClip = uiState.activeClip
    LaunchedEffect(activeClip?.uriString, activeClip?.isAccessible) {
        if (activeClip != null && activeClip.isAccessible) {
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(activeClip.uriString)))
            exoPlayer.prepare()
            exoPlayer.seekTo(activeClip.trimStartMs)
            currentPosMs = activeClip.trimStartMs
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            currentPosMs = 0L
        }
    }

    // Reflect mute/volume changes immediately in preview
    LaunchedEffect(uiState.payload.removeOriginalAudio, uiState.payload.originalAudioVolume) {
        exoPlayer.volume = if (uiState.payload.removeOriginalAudio) 0f else uiState.payload.originalAudioVolume.coerceIn(0f, 1f)
    }

    // Poll real player position while playing
    LaunchedEffect(isPlaying, previewingTrimOnly, activeClip?.trimEndMs) {
        while (isPlaying) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPosMs = pos
            val clip = activeClip
            if (previewingTrimOnly && clip != null && pos >= clip.trimEndMs) {
                exoPlayer.pause()
                exoPlayer.seekTo(clip.trimStartMs)
                currentPosMs = clip.trimStartMs
                previewingTrimOnly = false
            }
            delay(80L)
        }
    }

    val currentPreset = ExportPresets.findVideoPreset(uiState.payload.selectedPresetId)

    Scaffold(
        containerColor = StudioBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            EditorTopBar(
                title = uiState.projectName,
                subtitle = "${uiState.payload.clips.size} clip(s) • ${currentPreset.name} (${currentPreset.aspectLabel})",
                onBack = {
                    if (uiState.exportStatus is VideoExportStatus.Exporting) {
                        viewModel.cancelExport()
                    } else {
                        onBack()
                    }
                },
                actions = {
                    IconButton(
                        onClick = viewModel::saveProject,
                        enabled = !uiState.isSavingProject,
                        modifier = Modifier.testTag("video_save_project_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = "Save project locally",
                            tint = ElectricBlue,
                        )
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
                    .widthIn(max = 720.dp),
            ) {
                // Video Preview Surface
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .background(DeepNavy),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeClip != null && activeClip.isAccessible) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val boxW = constraints.maxWidth.toFloat()
                            val boxH = constraints.maxHeight.toFloat()

                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        player = exoPlayer
                                        useController = false
                                        layoutParams = FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )

                            // Live Text Overlays Preview
                            uiState.payload.textOverlays.forEach { overlay ->
                                val showOverlay = activeTab == VideoToolTab.TEXT ||
                                    currentPosMs in overlay.startMs..overlay.endMs
                                if (showOverlay && overlay.text.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    x = (overlay.normalizedX * boxW - 120f).roundToInt().coerceIn(0, (boxW - 40f).toInt().coerceAtLeast(0)),
                                                    y = (overlay.normalizedY * boxH - 28f).roundToInt().coerceIn(0, (boxH - 36f).toInt().coerceAtLeast(0)),
                                                )
                                            }
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (overlay.hasBackgroundPill) DeepNavy.copy(alpha = 0.72f) else Color.Transparent)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = overlay.text,
                                            color = Color(overlay.colorArgb),
                                            fontSize = (overlay.fontSizeSp * 0.55f).coerceIn(11f, 28f).sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = null,
                                tint = PureWhite.copy(alpha = 0.55f),
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (activeClip != null && !activeClip.isAccessible) {
                                    "Selected video file is missing"
                                } else {
                                    "Import a video to start editing"
                                },
                                color = PureWhite,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    addVideosLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("video_preview_import_button"),
                            ) {
                                Text("Select Video(s)")
                            }
                        }
                    }

                    if (uiState.isImporting) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(DeepNavy.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PureWhite)
                        }
                    }
                }

                // Transport Bar
                if (activeClip != null && activeClip.isAccessible) {
                    Surface(color = PureWhite, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    previewingTrimOnly = false
                                    if (isPlaying) exoPlayer.pause() else {
                                        if (exoPlayer.currentPosition >= activeClip.durationMs - 100L) {
                                            exoPlayer.seekTo(0L)
                                        }
                                        exoPlayer.play()
                                    }
                                },
                                modifier = Modifier.testTag("video_play_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Text(
                                text = MediaUtils.formatDurationMs(currentPosMs),
                                style = MonoTimecodeStyle,
                                color = DeepNavy,
                            )
                            Slider(
                                value = currentPosMs.toFloat().coerceIn(0f, activeClip.durationMs.coerceAtLeast(100L).toFloat()),
                                onValueChange = { pos ->
                                    previewingTrimOnly = false
                                    currentPosMs = pos.toLong()
                                    exoPlayer.seekTo(pos.toLong())
                                },
                                valueRange = 0f..activeClip.durationMs.coerceAtLeast(100L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricBlue,
                                    activeTrackColor = ElectricBlue,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                            )
                            Text(
                                text = MediaUtils.formatDurationMs(activeClip.durationMs),
                                style = MonoTimecodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                    }
                }

                // Tool Tabs Strip
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioBackground),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VideoToolTab.entries.forEach { tab ->
                        item(key = tab.name) {
                            ToolTabButton(
                                label = tab.label,
                                icon = tab.icon,
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                testTag = "video_tab_${tab.name.lowercase()}",
                            )
                        }
                    }
                }

                // Feedback Banners
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.errorMessage?.let { err ->
                        StatusBanner(message = err, isError = true, onDismiss = viewModel::clearMessages)
                    }
                    uiState.infoMessage?.let { info ->
                        StatusBanner(message = info, isWarning = uiState.missingMediaDetected, onDismiss = viewModel::clearMessages)
                    }
                }

                // Scrollable Tool Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (activeTab) {
                        VideoToolTab.CLIPS -> VideoClipsTab(
                            clips = uiState.payload.clips,
                            selectedIndex = uiState.selectedClipIndex,
                            onSelect = viewModel::selectClip,
                            onMoveUp = viewModel::moveClipUp,
                            onMoveDown = viewModel::moveClipDown,
                            onRemove = viewModel::removeClip,
                            onAddVideos = {
                                addVideosLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onRelink = { idx ->
                                relinkTargetIndex = idx
                                relinkVideoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                        )

                        VideoToolTab.TRIM -> VideoTrimTab(
                            activeClip = activeClip,
                            onTrimChange = viewModel::updateActiveClipTrim,
                            onResetTrim = viewModel::resetActiveClipTrim,
                            onPreviewSelection = {
                                val clip = activeClip ?: return@VideoTrimTab
                                if (clip.isAccessible) {
                                    exoPlayer.seekTo(clip.trimStartMs)
                                    currentPosMs = clip.trimStartMs
                                    previewingTrimOnly = true
                                    exoPlayer.play()
                                }
                            },
                        )

                        VideoToolTab.AUDIO -> VideoAudioTab(
                            removeOriginalAudio = uiState.payload.removeOriginalAudio,
                            originalVolume = uiState.payload.originalAudioVolume,
                            addedAudio = uiState.payload.addedAudio,
                            onToggleRemoveOriginal = viewModel::setRemoveOriginalAudio,
                            onOriginalVolumeChange = viewModel::setOriginalAudioVolume,
                            onPickAudio = { pickAudioLauncher.launch(arrayOf("audio/*")) },
                            onRemoveAddedAudio = viewModel::removeAddedAudio,
                            onAddedVolumeChange = viewModel::setAddedAudioVolume,
                            onToggleLoop = viewModel::setAddedAudioLoop,
                        )

                        VideoToolTab.TEXT -> VideoTextTab(
                            overlays = uiState.payload.textOverlays,
                            activeOverlay = uiState.activeOverlay,
                            totalDurationMs = uiState.totalDurationMs.coerceAtLeast(3000L),
                            onAddOverlay = viewModel::addTextOverlay,
                            onSelectOverlay = viewModel::selectOverlay,
                            onRemoveOverlay = viewModel::removeOverlay,
                            onUpdateOverlay = viewModel::updateSelectedOverlay,
                        )

                        VideoToolTab.EXPORT -> VideoExportTab(
                            uiState = uiState,
                            onNameChange = viewModel::updateProjectName,
                            onSelectPreset = viewModel::selectPreset,
                            onUpdateCustom = viewModel::updateCustomExportSettings,
                            onSaveProject = viewModel::saveProject,
                            onStartExport = viewModel::startExport,
                            onCancelExport = viewModel::cancelExport,
                            onDismissExportStatus = viewModel::clearExportStatus,
                            onShareVideo = { uriString, name ->
                                MediaUtils.shareMedia(context, uriString, "video/mp4", "Share $name")
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
