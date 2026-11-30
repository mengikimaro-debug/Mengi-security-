package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DownloadTaskEntity
import com.example.system.TurboDownloadEngine
import com.example.system.formatBytes
import com.example.system.formatSpeed
import com.example.ui.NgaoUiState
import com.example.ui.components.NgaoCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNgaoColors

@Composable
fun DownloadManagerScreen(
    state: NgaoUiState,
    onStartDownload: (String) -> Unit,
    onPauseDownload: (Long) -> Unit,
    onResumeDownload: (Long) -> Unit,
    onDeleteDownload: (Long) -> Unit,
    onSetThreads: (Int) -> Unit,
    onClearIncomingUrl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNgaoStrings.current
    val ngaoColors = LocalNgaoColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var urlInput by remember { mutableStateOf("") }

    LaunchedEffect(state.incomingBrowserUrl) {
        val incoming = state.incomingBrowserUrl
        if (!incoming.isNullOrBlank()) {
            urlInput = incoming
            onClearIncomingUrl()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Android 16 Turbo Download Input Card
        item {
            NgaoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ngaoColors.infoContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = strings.dlTitle,
                                tint = ngaoColors.info,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.dlTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = strings.dlSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text(strings.dlUrlPlaceholder) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val clipText = clipboard.getText()?.text
                                    val extracted = TurboDownloadEngine.extractFirstUrl(clipText)
                                    if (extracted != null) {
                                        urlInput = extracted
                                    } else if (!clipText.isNullOrBlank()) {
                                        urlInput = clipText.trim()
                                    }
                                },
                                modifier = Modifier.testTag("paste_download_url_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = strings.dlPasteBtn,
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_url_input"),
                    )

                    // Multi-Connection Server Thread Selector (4 / 8 / 12 parallel streams)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${strings.dlThreadsLabel}: ${state.settings.downloadThreads}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            listOf(4, 8, 12).forEach { count ->
                                FilterChip(
                                    selected = state.settings.downloadThreads == count,
                                    onClick = { onSetThreads(count) },
                                    label = { Text("${count}x Turbo") },
                                    modifier = Modifier.testTag("threads_${count}"),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (urlInput.isNotBlank()) {
                                    onStartDownload(urlInput)
                                    urlInput = ""
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_turbo_download_btn"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.dlStartBtn, fontWeight = FontWeight.SemiBold)
                        }

                        FilledTonalButton(
                            onClick = { TurboDownloadEngine.openSystemBrowser(context) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_browser_btn"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.dlOpenBrowserBtn, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Browser Integration Info Card
        item {
            NgaoCard(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = ngaoColors.safe,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.dlBrowserGuideTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = strings.dlBrowserGuideBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Downloads Queue Section
        item {
            SectionHeader(
                title = "${strings.dlActiveSection} (${state.downloads.size})",
            )
        }

        if (state.downloads.isEmpty()) {
            item {
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = strings.dlEmptyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = strings.dlEmptyBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(state.downloads, key = { it.id }) { task ->
                DownloadTaskCard(
                    task = task,
                    onPause = { onPauseDownload(task.id) },
                    onResume = { onResumeDownload(task.id) },
                    onOpen = {
                        TurboDownloadEngine.openDownloadedFile(context, task.localPath, task.mimeType)
                    },
                    onDelete = { onDeleteDownload(task.id) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTaskEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalNgaoStrings.current
    val ngaoColors = LocalNgaoColors.current

    val progress = if (task.totalBytes > 0L) {
        (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else if (task.status == "COMPLETED") {
        1f
    } else {
        0f
    }

    val (statusLabel, statusColor, statusBg) = when (task.status) {
        "DOWNLOADING" -> Triple(strings.dlStatusDownloading, ngaoColors.info, ngaoColors.infoContainer)
        "COMPLETED" -> Triple(strings.dlStatusCompleted, ngaoColors.safe, ngaoColors.safeContainer)
        "PAUSED" -> Triple(strings.dlStatusPaused, ngaoColors.warning, ngaoColors.warningContainer)
        "FAILED" -> Triple(strings.dlStatusFailed, ngaoColors.danger, ngaoColors.dangerContainer)
        else -> Triple(strings.dlStatusQueued, ngaoColors.info, ngaoColors.infoContainer)
    }

    NgaoCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(statusBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when (task.status) {
                            "COMPLETED" -> Icons.Filled.CheckCircle
                            "FAILED" -> Icons.Filled.ErrorOutline
                            else -> Icons.Filled.Download
                        },
                        contentDescription = statusLabel,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (task.totalBytes > 0L) {
                            "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)} • ${task.threadCount}x"
                        } else {
                            "${formatBytes(task.downloadedBytes)} • ${task.threadCount}x"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(
                    label = statusLabel,
                    color = statusColor,
                    containerColor = statusBg,
                )
            }

            if (task.status == "DOWNLOADING" && task.totalBytes <= 0L) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = statusColor,
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        task.status == "DOWNLOADING" -> "${formatSpeed(task.speedBytesPerSec)} • ${(progress * 100).toInt()}%"
                        task.status == "COMPLETED" -> strings.dlSavedInDownloads
                        task.status == "FAILED" -> task.errorMessage ?: strings.dlStatusFailed
                        else -> "${(progress * 100).toInt()}%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (task.status == "FAILED") ngaoColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (task.status) {
                        "DOWNLOADING", "QUEUED" -> {
                            IconButton(onClick = onPause) {
                                Icon(Icons.Filled.Pause, contentDescription = strings.dlPause)
                            }
                        }
                        "PAUSED" -> {
                            IconButton(onClick = onResume) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = strings.dlResume)
                            }
                        }
                        "FAILED" -> {
                            IconButton(onClick = onResume) {
                                Icon(Icons.Filled.Refresh, contentDescription = strings.dlRetry)
                            }
                        }
                        "COMPLETED" -> {
                            OutlinedButton(
                                onClick = onOpen,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.dlOpen)
                            }
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = strings.dlDelete,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
