package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.domain.DriveFolder
import com.uppergrades.videoprodpro.domain.DriveScriptCandidate
import com.uppergrades.videoprodpro.domain.DriveSyncItemStatus

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoogleDriveImportSheet(
    uiState: GoogleDriveUiState,
    isDriveConnected: Boolean,
    onDismiss: () -> Unit,
    onConnectOrScan: (folderName: String) -> Unit,
    onSelectFolder: (DriveFolder) -> Unit,
    onSelectProjectFilter: (String?) -> Unit = {},
    onToggleFile: (String) -> Unit,
    onSelectNewAndUpdated: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onImportSelected: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var folderNameDraft by remember { mutableStateOf(uiState.folderName) }

    LaunchedEffect(uiState.folderName) {
        if (folderNameDraft != uiState.folderName) {
            folderNameDraft = uiState.folderName
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (isDriveConnected) {
                            Icons.Default.CloudDone
                        } else {
                            Icons.Default.CloudDownload
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                    Column {
                        Text(
                            text = "Google Drive Scripts",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Scans \"${uiState.folderName}\" and its subfolders",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.phase == GoogleDriveSyncPhase.READY ||
                        uiState.phase == GoogleDriveSyncPhase.FOLDER_NOT_FOUND
                    ) {
                        IconButton(onClick = { onConnectOrScan(folderNameDraft) }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Rescan Google Drive folder",
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            // Folder name input + quick scan trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = folderNameDraft,
                    onValueChange = { folderNameDraft = it },
                    label = { Text("Drive folder name") },
                    placeholder = { Text("VideoCrew") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { onConnectOrScan(folderNameDraft) },
                    enabled = uiState.phase != GoogleDriveSyncPhase.AUTHORIZING &&
                        uiState.phase != GoogleDriveSyncPhase.SCANNING &&
                        uiState.phase != GoogleDriveSyncPhase.IMPORTING,
                ) {
                    Text(if (isDriveConnected) "Scan" else "Connect")
                }
            }

            // Multi-folder selector if Drive has multiple matching folders
            if (uiState.matchingFolders.size > 1 && uiState.phase == GoogleDriveSyncPhase.READY) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Multiple \"${uiState.folderName}\" folders found:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        uiState.matchingFolders.forEachIndexed { idx, folder ->
                            val locationLabel = if (folder.isInMyDriveRoot) {
                                "${folder.name} (My Drive)"
                            } else {
                                "${folder.name} #${idx + 1}"
                            }
                            FilterChip(
                                selected = uiState.activeFolder?.id == folder.id,
                                onClick = { onSelectFolder(folder) },
                                label = { Text(locationLabel) },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            when (uiState.phase) {
                GoogleDriveSyncPhase.IDLE -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Bring scripts straight from Google Drive",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "VideoCrew reads your \"${folderNameDraft.ifBlank { "VideoCrew" }}\" folder and any subfolders for .md, .txt, Google Docs, and .zip script packs. Plain scripts can then be split into shots for filming with Auto-Direct or the shot editor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = { onConnectOrScan(folderNameDraft) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Connect Google Drive")
                    }
                }

                GoogleDriveSyncPhase.AUTHORIZING,
                GoogleDriveSyncPhase.SCANNING,
                GoogleDriveSyncPhase.IMPORTING,
                -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = uiState.statusMessage ?: "Working with Google Drive…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                GoogleDriveSyncPhase.FOLDER_NOT_FOUND -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "No \"${uiState.folderName}\" folder found",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = "Create a folder named \"${uiState.folderName}\" in Google Drive and drop .md, .txt, Google Docs, or .zip scripts (or subfolders) inside it, then tap Check Again.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onConnectOrScan(folderNameDraft) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Check Again")
                        }
                        if (isDriveConnected) {
                            OutlinedButton(onClick = onDisconnect) {
                                Text("Disconnect")
                            }
                        }
                    }
                }

                GoogleDriveSyncPhase.ERROR -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = if (uiState.isConfigurationError) {
                                        "Google Cloud OAuth Setup Required"
                                    } else {
                                        "Couldn't Sync Google Drive"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = uiState.errorMessage ?: "An unexpected error occurred.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onConnectOrScan(folderNameDraft) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Try Again")
                        }
                        if (isDriveConnected) {
                            OutlinedButton(onClick = onDisconnect) {
                                Text("Disconnect")
                            }
                        }
                    }
                }

                GoogleDriveSyncPhase.READY -> {
                    val allCandidates = uiState.candidates
                    val candidates = uiState.visibleCandidates
                    if (uiState.detectedProjectFolders.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Project subfolders inside \"${uiState.folderName}\":",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilterChip(
                                    selected = uiState.projectFilterName == null,
                                    onClick = { onSelectProjectFilter(null) },
                                    label = { Text("All (${allCandidates.size})") },
                                )
                                uiState.detectedProjectFolders.forEach { projFolder ->
                                    val count = allCandidates.count {
                                        it.file.projectFolderName.equals(projFolder.name, ignoreCase = true)
                                    }
                                    FilterChip(
                                        selected = uiState.projectFilterName.equals(projFolder.name, ignoreCase = true),
                                        onClick = { onSelectProjectFilter(projFolder.name) },
                                        label = { Text("${projFolder.name} ($count)") },
                                    )
                                }
                            }
                        }
                    }

                    if (candidates.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (uiState.projectFilterName != null) {
                                        "No scripts in \"${uiState.projectFilterName}\""
                                    } else {
                                        "\"${uiState.folderName}\" is empty"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Add .md, .txt, Google Docs, or .zip script files inside \"${uiState.folderName}\" (or project subfolders like uppergrades.com / videocrew.app) and tap Refresh.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        val subfolderSuffix = if (uiState.projectFilterName != null) {
                            " in ${uiState.projectFilterName}"
                        } else if (uiState.scannedSubfolderCount > 0) {
                            " across ${uiState.scannedSubfolderCount} " +
                                if (uiState.scannedSubfolderCount == 1) "subfolder" else "subfolders"
                        } else {
                            ""
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${candidates.size} ${if (candidates.size == 1) "script" else "scripts"}$subfolderSuffix",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val hasNewOrUpdated = candidates.any { it.status != DriveSyncItemStatus.IMPORTED }
                                if (hasNewOrUpdated) {
                                    TextButton(onClick = onSelectNewAndUpdated) {
                                        Text("New")
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        if (uiState.selectedFileIds.size == candidates.size) {
                                            onClearSelection()
                                        } else {
                                            onSelectAll()
                                        }
                                    },
                                ) {
                                    Text(if (uiState.selectedFileIds.size == candidates.size) "None" else "All")
                                }
                            }
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(candidates, key = { it.file.id }) { candidate ->
                                DriveScriptCandidateRow(
                                    candidate = candidate,
                                    selected = candidate.file.id in uiState.selectedFileIds,
                                    onToggle = { onToggleFile(candidate.file.id) },
                                )
                            }
                        }

                        val selectedCount = uiState.selectedFileIds.size
                        Button(
                            onClick = onImportSelected,
                            enabled = selectedCount > 0,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (selectedCount) {
                                    0 -> "Select scripts to import"
                                    1 -> "Import 1 Script"
                                    else -> "Import $selectedCount Scripts"
                                },
                            )
                        }

                        Text(
                            text = "Multi-shot VPML scripts split into shots automatically. Plain notes can be split into shots with Auto-Direct or the shot editor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (isDriveConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDisconnect) {
                                Text("Disconnect Google Drive")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveScriptCandidateRow(
    candidate: DriveScriptCandidate,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val file = candidate.file
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggle() },
            )
            Icon(
                imageVector = if (file.isZip) Icons.Default.FolderZip else Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!file.projectFolderName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = file.projectFolderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    val nestedSubpath = file.relativeFolderPath
                        .removePrefix(file.projectFolderName.orEmpty())
                        .removePrefix("/")
                    if (nestedSubpath.isNotBlank()) {
                        Text(
                            text = nestedSubpath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Text(
                        text = file.fileTypeBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            DriveSyncStatusPill(status = candidate.status)
        }
    }
}

@Composable
private fun DriveSyncStatusPill(status: DriveSyncItemStatus) {
    val (label, bgColor, fgColor) = when (status) {
        DriveSyncItemStatus.NEW -> Triple(
            "New",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        DriveSyncItemStatus.UPDATED -> Triple(
            "Updated",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        DriveSyncItemStatus.IMPORTED -> Triple(
            "Imported",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
