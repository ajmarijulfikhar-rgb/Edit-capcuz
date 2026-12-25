package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.media.MediaUtils
import com.example.ui.components.AjmeriBrandBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EditorTopBar
import com.example.ui.components.PillTag
import com.example.ui.components.StatusBanner
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = StudioBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            EditorTopBar(
                title = "Settings",
                subtitle = "App info, storage & privacy",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = viewModel::refreshStorage,
                        modifier = Modifier.testTag("settings_refresh_storage"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh storage information",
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                uiState.message?.let { msg ->
                    item {
                        StatusBanner(
                            message = msg,
                            isSuccess = true,
                            onDismiss = viewModel::clearMessage,
                        )
                    }
                }

                // App Information
                item {
                    SettingsSectionCard(title = "App Information", icon = Icons.Filled.Info) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AjmeriBrandBadge()
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "AJMERI EDITOR",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = DeepNavy,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    PillTag("V1.0")
                                }
                                Text(
                                    text = "On-device video, photo & batch image editor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = StudioOutlineSubtle)
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsKeyValueRow("Video Engine", "Jetpack Media3 Transformer (H.264 / AAC)")
                        SettingsKeyValueRow("Photo Engine", "Android Bitmap / ColorMatrix / EXIF")
                        SettingsKeyValueRow("Project Storage", "Local Room SQLite Database")
                        SettingsKeyValueRow("Gallery Output", "Movies/AjmeriEditor & Pictures/AjmeriEditor")
                        SettingsKeyValueRow("API Keys Required", "None (100% offline)")
                    }
                }

                // Storage Information
                item {
                    SettingsSectionCard(title = "Storage Information", icon = Icons.Filled.Storage) {
                        val stats = uiState.stats
                        if (uiState.isLoading || stats == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricBlue)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Reading local storage…", style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            val usedBytes = (stats.deviceTotalBytes - stats.deviceFreeBytes).coerceAtLeast(0L)
                            val usedFraction = if (stats.deviceTotalBytes > 0L) {
                                (usedBytes.toFloat() / stats.deviceTotalBytes.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Device Storage Available",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DeepNavy,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${MediaUtils.formatBytes(stats.deviceFreeBytes)} free",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlue,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { usedFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                color = ElectricBlue,
                                trackColor = ElectricBlueContainer,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${MediaUtils.formatBytes(usedBytes)} used of ${MediaUtils.formatBytes(stats.deviceTotalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = StudioOutlineSubtle)
                            Spacer(modifier = Modifier.height(10.dp))

                            SettingsKeyValueRow("Temporary Cache", MediaUtils.formatBytes(stats.appCacheBytes))
                            SettingsKeyValueRow("Cached Exports", MediaUtils.formatBytes(stats.tempExportsBytes))
                            SettingsKeyValueRow("App Data Files", MediaUtils.formatBytes(stats.appFilesBytes))

                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { showClearConfirm = true },
                                enabled = !uiState.isClearing && stats.appCacheBytes > 0L,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = DeepNavy,
                                    contentColor = PureWhite,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_clear_cache_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (uiState.isClearing) "Clearing…" else "Clear Temporary Files",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }

                // Privacy Information
                item {
                    SettingsSectionCard(title = "Privacy Information", icon = Icons.Filled.Lock) {
                        Text(
                            text = "Your media never leaves your device.",
                            style = MaterialTheme.typography.titleSmall,
                            color = DeepNavy,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "• All video trimming, merging, audio mixing, text rendering, photo editing, and batch processing run locally using Android hardware and software media engines.\n" +
                                "• AJMERI EDITOR does not upload photos, videos, or audio files to any external server.\n" +
                                "• No account, login, analytics, tracking, or paid API keys are required.\n" +
                                "• Media selection uses Android's zero-permission Photo Picker and Document Picker.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        ConfirmActionDialog(
            title = "Clear Temporary Files?",
            message = "This removes cached render files and temporary previews. Your saved projects and files exported to Movies/Pictures will remain safe.",
            confirmText = "Clear Now",
            onConfirm = {
                showClearConfirm = false
                viewModel.clearTempFiles()
            },
            onDismiss = { showClearConfirm = false },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricBlue,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepNavy,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = DeepNavy,
        )
    }
}
