package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.media.MediaUtils
import com.example.ui.components.EditorTopBar
import com.example.ui.components.StatusBanner
import com.example.ui.components.ToolTabButton
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StudioBackground
import com.example.ui.viewmodel.PhotoEditorViewModel

enum class PhotoToolTab(val label: String, val icon: ImageVector) {
    CROP("Crop", Icons.Filled.Crop),
    TRANSFORM("Rotate/Flip", Icons.Filled.RotateRight),
    ADJUST("Adjust", Icons.Filled.Tune),
    RESIZE("Resize", Icons.Filled.PhotoSizeSelectLarge),
    TEXT("Text", Icons.Filled.TextFields),
    SAVE("Save", Icons.Filled.Save),
}

@Composable
fun PhotoEditorScreen(
    viewModel: PhotoEditorViewModel,
    projectId: Long,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(PhotoToolTab.CROP) }

    LaunchedEffect(projectId) {
        viewModel.initialize(projectId)
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.importPhoto(uri)
    }

    Scaffold(
        containerColor = StudioBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            EditorTopBar(
                title = uiState.projectName,
                subtitle = if (uiState.editState.sourceUriString != null) {
                    "Output: ${uiState.estimatedOutputWidth}×${uiState.estimatedOutputHeight} • ${uiState.editState.outputFormat.label}"
                } else {
                    "Photo Editor"
                },
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = {
                            pickPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("photo_import_topbar_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = "Import or change photo",
                            tint = ElectricBlue,
                        )
                    }
                    IconButton(
                        onClick = viewModel::saveProjectLocally,
                        enabled = uiState.editState.sourceUriString != null,
                        modifier = Modifier.testTag("photo_save_project_topbar"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = "Save project locally",
                            tint = DeepNavy,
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
                // Live Edited Photo Canvas Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .background(DeepNavy),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = uiState.previewBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Edited photo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = null,
                                tint = PureWhite.copy(alpha = 0.55f),
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (uiState.isMediaMissing) {
                                    "Original photo is missing"
                                } else {
                                    "Select a photo to start editing"
                                },
                                color = PureWhite,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    pickPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("photo_preview_import_button"),
                            ) {
                                Text(if (uiState.isMediaMissing) "Relink Photo" else "Import Photo")
                            }
                        }
                    }

                    if (uiState.isRenderingPreview) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(22.dp),
                            strokeWidth = 2.5.dp,
                        )
                    }
                }

                // Tool Tabs
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhotoToolTab.entries.forEach { tab ->
                        item(key = tab.name) {
                            ToolTabButton(
                                label = tab.label,
                                icon = tab.icon,
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                testTag = "photo_tab_${tab.name.lowercase()}",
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
                        StatusBanner(message = info, isWarning = uiState.isMediaMissing, onDismiss = viewModel::clearMessages)
                    }
                }

                // Active Tool Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (activeTab) {
                        PhotoToolTab.CROP -> PhotoCropTab(
                            state = uiState.editState,
                            onSelectAspect = viewModel::setCropAspect,
                            onCropBoundsChange = viewModel::updateCropBounds,
                        )
                        PhotoToolTab.TRANSFORM -> PhotoTransformTab(
                            state = uiState.editState,
                            onRotate = viewModel::rotateBy,
                            onFlipH = viewModel::toggleFlipHorizontal,
                            onFlipV = viewModel::toggleFlipVertical,
                            onReset = viewModel::resetTransform,
                        )
                        PhotoToolTab.ADJUST -> PhotoAdjustTab(
                            state = uiState.editState,
                            onBrightnessChange = viewModel::setBrightness,
                            onContrastChange = viewModel::setContrast,
                            onReset = viewModel::resetAdjustments,
                        )
                        PhotoToolTab.RESIZE -> PhotoResizeTab(
                            state = uiState.editState,
                            onApplyPreset = viewModel::applyPhotoPreset,
                            onToggleLock = viewModel::setLockAspectRatio,
                            onWidthChange = viewModel::applyResizeWidth,
                            onHeightChange = viewModel::applyResizeHeight,
                        )
                        PhotoToolTab.TEXT -> PhotoTextTab(
                            state = uiState.editState,
                            onUpdateText = viewModel::updateTextOverlay,
                        )
                        PhotoToolTab.SAVE -> PhotoSaveTab(
                            uiState = uiState,
                            onNameChange = viewModel::updateProjectName,
                            onFormatChange = viewModel::setOutputFormat,
                            onQualityChange = viewModel::setJpgQuality,
                            onSaveProject = viewModel::saveProjectLocally,
                            onExportPhoto = viewModel::exportPhoto,
                            onDismissExport = viewModel::clearExportStatus,
                            onShare = { uri, mime, title ->
                                MediaUtils.shareMedia(context, uri, mime, "Share $title")
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
