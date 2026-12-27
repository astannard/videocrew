package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.ScriptVoice
import com.uppergrades.videoprodpro.data.VideoProject
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.uppergrades.videoprodpro.ui.components.DiscardChangesDialog

internal fun parseProjectAccentColor(hex: String?, fallback: Color): Color {
    val cleaned = hex?.trim()?.removePrefix("#").orEmpty()
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> Color((0xFF000000L or parsed).toInt())
        8 -> Color(parsed.toInt())
        else -> fallback
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsBottomSheet(
    projects: List<VideoProject>,
    activeProject: VideoProject,
    allScenes: List<Scene>,
    intros: List<IntroClip>,
    outros: List<OutroClip>,
    musicTracks: List<MusicTrack>,
    scriptVoices: List<ScriptVoice>,
    hasProjectsProAccess: Boolean,
    onDismiss: () -> Unit,
    onSelectProject: (String) -> Unit,
    onCreateProject: (
        name: String,
        category: String,
        accentColorHex: String,
        driveFolderName: String?,
        defaultVoiceId: String?,
        defaultIntroId: String?,
        defaultOutroId: String?,
        defaultMusicId: String?,
    ) -> Unit,
    onUpdateProject: (VideoProject) -> Unit,
    onDeleteProject: (projectId: String, deleteScenes: Boolean) -> Unit,
    onRequestProUpgrade: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingProject by remember { mutableStateOf<VideoProject?>(null) }
    var creatingNewProject by remember { mutableStateOf(false) }
    var projectPendingDelete by remember { mutableStateOf<VideoProject?>(null) }

    val statsByProjectId = remember(allScenes) {
        allScenes.groupBy { it.resolvedProjectId }.mapValues { (_, list) ->
            list.size to list.count { it.takes.isNotEmpty() }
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
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                    Column {
                        Text(
                            text = "Projects",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Keep each brand's intros, music and voices separate",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            if (!hasProjectsProAccess) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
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
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Multiple Projects · Pro",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "Create separate workspaces (e.g. uppergrades.com & videocrew.app) with per-project intros, outros, music, and Script Voices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onRequestProUpgrade()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Unlock Projects with Pro")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(projects, key = { it.id }) { project ->
                    val (totalScenes, filmedScenes) = statsByProjectId[project.id] ?: (0 to 0)
                    val isSelected = project.id == activeProject.id
                    val accent = parseProjectAccentColor(
                        project.accentColorHex,
                        MaterialTheme.colorScheme.primary,
                    )
                    val locked = !hasProjectsProAccess && !project.isDefaultProject

                    ProjectCardRow(
                        project = project,
                        accentColor = accent,
                        isSelected = isSelected,
                        isLocked = locked,
                        sceneCount = totalScenes,
                        filmedCount = filmedScenes,
                        voiceName = project.defaultVoiceId?.let { id ->
                            scriptVoices.firstOrNull { it.id == id }?.name
                        },
                        introName = project.defaultIntroId?.let { id ->
                            intros.firstOrNull { it.id == id }?.name
                        },
                        outroName = project.defaultOutroId?.let { id ->
                            outros.firstOrNull { it.id == id }?.name
                        },
                        musicName = project.defaultMusicId?.let { id ->
                            musicTracks.firstOrNull { it.id == id }?.name
                        },
                        onSelect = {
                            if (locked) {
                                onDismiss()
                                onRequestProUpgrade()
                            } else {
                                onSelectProject(project.id)
                                onDismiss()
                            }
                        },
                        onEdit = {
                            if (!hasProjectsProAccess) {
                                onDismiss()
                                onRequestProUpgrade()
                            } else {
                                editingProject = project
                            }
                        },
                        onDelete = if (!project.isDefaultProject && hasProjectsProAccess) {
                            { projectPendingDelete = project }
                        } else {
                            null
                        },
                    )
                }
            }

            Button(
                onClick = {
                    if (hasProjectsProAccess) {
                        creatingNewProject = true
                    } else {
                        onDismiss()
                        onRequestProUpgrade()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (hasProjectsProAccess) Icons.Default.Add else Icons.Default.Lock,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (hasProjectsProAccess) "New Project" else "New Project · Pro")
            }
        }
    }

    if (creatingNewProject || editingProject != null) {
        ProjectEditorDialog(
            initialProject = editingProject,
            intros = intros,
            outros = outros,
            musicTracks = musicTracks,
            scriptVoices = scriptVoices,
            onSave = { name, category, accentHex, driveFolderName, voiceId, introId, outroId, musicId ->
                val existing = editingProject
                if (existing == null) {
                    onCreateProject(
                        name,
                        category,
                        accentHex,
                        driveFolderName,
                        voiceId,
                        introId,
                        outroId,
                        musicId,
                    )
                } else {
                    onUpdateProject(
                        existing.copy(
                            name = name,
                            category = category,
                            accentColorHex = accentHex,
                            driveFolderName = driveFolderName,
                            defaultVoiceId = voiceId,
                            defaultIntroId = introId,
                            defaultOutroId = outroId,
                            defaultMusicId = musicId,
                        ),
                    )
                }
                creatingNewProject = false
                editingProject = null
            },
            onDismiss = {
                creatingNewProject = false
                editingProject = null
            },
        )
    }

    projectPendingDelete?.let { project ->
        val count = statsByProjectId[project.id]?.first ?: 0
        AlertDialog(
            onDismissRequest = { projectPendingDelete = null },
            title = { Text("Delete \"${project.name}\"?") },
            text = {
                Text(
                    if (count == 0) {
                        "This project has no scenes and will be removed."
                    } else {
                        "This project has $count ${if (count == 1) "scene" else "scenes"}. You can keep them safely in \"${VideoProject.DEFAULT_PROJECT_NAME}\" or delete them permanently."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(project.id, false)
                        projectPendingDelete = null
                    },
                ) {
                    Text(if (count == 0) "Delete" else "Move to My Videos & Delete")
                }
            },
            dismissButton = {
                Row {
                    if (count > 0) {
                        TextButton(
                            onClick = {
                                onDeleteProject(project.id, true)
                                projectPendingDelete = null
                            },
                        ) {
                            Text("Delete All", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { projectPendingDelete = null }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectCardRow(
    project: VideoProject,
    accentColor: Color,
    isSelected: Boolean,
    isLocked: Boolean,
    sceneCount: Int,
    filmedCount: Int,
    voiceName: String?,
    introName: String?,
    outroName: String?,
    musicName: String?,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    var showMenu by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                accentColor.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (project.category.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentColor.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = project.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "$sceneCount ${if (sceneCount == 1) "scene" else "scenes"} · $filmedCount filmed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Pro feature",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Active project",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Options for ${project.name}",
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit project") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onEdit()
                                },
                            )
                            if (onDelete != null) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Delete project", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        onDelete()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Show configured brand defaults compactly
            val defaults = buildList {
                voiceName?.let { add("Voice: $it") }
                introName?.let { add("Intro: $it") }
                outroName?.let { add("Outro: $it") }
                musicName?.let { add("Music: $it") }
            }
            if (defaults.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    defaults.forEach { label ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectEditorDialog(
    initialProject: VideoProject?,
    intros: List<IntroClip>,
    outros: List<OutroClip>,
    musicTracks: List<MusicTrack>,
    scriptVoices: List<ScriptVoice>,
    onSave: (
        name: String,
        category: String,
        accentColorHex: String,
        driveFolderName: String?,
        defaultVoiceId: String?,
        defaultIntroId: String?,
        defaultOutroId: String?,
        defaultMusicId: String?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialProject) {
        mutableStateOf(initialProject?.name.orEmpty())
    }
    var category by remember(initialProject) {
        mutableStateOf(initialProject?.category.orEmpty())
    }
    var accentHex by remember(initialProject) {
        mutableStateOf(initialProject?.accentColorHex ?: VideoProject.DEFAULT_ACCENT_HEX)
    }
    // Google Drive import isn't offered at the moment. Any folder saved earlier is left as it was.
    val driveFolderName = initialProject?.driveFolderName.orEmpty()
    var selectedVoiceId by remember(initialProject) {
        mutableStateOf(initialProject?.defaultVoiceId)
    }
    var selectedIntroId by remember(initialProject) {
        mutableStateOf(initialProject?.defaultIntroId)
    }
    var selectedOutroId by remember(initialProject) {
        mutableStateOf(initialProject?.defaultOutroId)
    }
    var selectedMusicId by remember(initialProject) {
        mutableStateOf(initialProject?.defaultMusicId)
    }
    val isDefault = initialProject?.isDefaultProject == true
    var showConfirmDiscard by remember { mutableStateOf(false) }

    val hasUnsavedChanges = name != initialProject?.name.orEmpty() ||
        category != initialProject?.category.orEmpty() ||
        accentHex != (initialProject?.accentColorHex ?: VideoProject.DEFAULT_ACCENT_HEX) ||
        selectedVoiceId != initialProject?.defaultVoiceId ||
        selectedIntroId != initialProject?.defaultIntroId ||
        selectedOutroId != initialProject?.defaultOutroId ||
        selectedMusicId != initialProject?.defaultMusicId

    fun requestClose() {
        if (hasUnsavedChanges) showConfirmDiscard = true else onDismiss()
    }

    AlertDialog(
        onDismissRequest = { requestClose() },
        title = {
            Text(
                text = if (initialProject == null) "New Project" else "Edit Project",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project name") },
                    placeholder = { Text("e.g. uppergrades.com or videocrew.app") },
                    singleLine = true,
                    enabled = !isDefault,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        VideoProject.PRESET_CATEGORIES.forEach { preset ->
                            FilterChip(
                                selected = category.equals(preset, ignoreCase = true),
                                onClick = {
                                    category = if (category.equals(preset, ignoreCase = true)) "" else preset
                                },
                                label = { Text(preset) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Accent color",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoProject.PRESET_ACCENT_COLORS.forEach { hex ->
                            val swatchColor = parseProjectAccentColor(hex, MaterialTheme.colorScheme.primary)
                            val isSelected = accentHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { accentHex = hex },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Text(
                    text = "Use these in every video",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Chosen for you whenever you make a video in this project.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Default Script Voice
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Default Script Voice",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = selectedVoiceId == null,
                            onClick = { selectedVoiceId = null },
                            label = { Text("Global Default") },
                        )
                        scriptVoices.forEach { voice ->
                            FilterChip(
                                selected = selectedVoiceId == voice.id,
                                onClick = { selectedVoiceId = voice.id },
                                label = { Text(voice.name) },
                            )
                        }
                    }
                }

                // Default Intro Clip
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Default Intro Clip",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (intros.isEmpty()) {
                        Text(
                            text = "No intro clips uploaded yet (add them in Assemble Video).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = selectedIntroId == null,
                                onClick = { selectedIntroId = null },
                                label = { Text("None") },
                            )
                            intros.forEach { clip ->
                                FilterChip(
                                    selected = selectedIntroId == clip.id,
                                    onClick = { selectedIntroId = clip.id },
                                    label = { Text(clip.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }

                // Default Outro Clip
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Default Outro Clip",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (outros.isEmpty()) {
                        Text(
                            text = "No outro clips uploaded yet (add them in Assemble Video).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = selectedOutroId == null,
                                onClick = { selectedOutroId = null },
                                label = { Text("None") },
                            )
                            outros.forEach { clip ->
                                FilterChip(
                                    selected = selectedOutroId == clip.id,
                                    onClick = { selectedOutroId = clip.id },
                                    label = { Text(clip.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }

                // Default Background Music
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LibraryMusic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Default Background Music",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (musicTracks.isEmpty()) {
                        Text(
                            text = "No music tracks uploaded yet (add them in Assemble Video).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = selectedMusicId == null,
                                onClick = { selectedMusicId = null },
                                label = { Text("None") },
                            )
                            musicTracks.forEach { track ->
                                FilterChip(
                                    selected = selectedMusicId == track.id,
                                    onClick = { selectedMusicId = track.id },
                                    label = { Text(track.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedName = if (isDefault) VideoProject.DEFAULT_PROJECT_NAME else name.trim()
                    if (resolvedName.isNotBlank()) {
                        onSave(
                            resolvedName,
                            category.trim(),
                            accentHex,
                            driveFolderName.trim().takeIf { it.isNotBlank() },
                            selectedVoiceId,
                            selectedIntroId,
                            selectedOutroId,
                            selectedMusicId,
                        )
                    }
                },
                enabled = isDefault || name.trim().isNotBlank(),
            ) {
                Text(if (initialProject == null) "Create" else "Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { requestClose() }) {
                Text("Cancel")
            }
        },
    )

    if (showConfirmDiscard) {
        DiscardChangesDialog(
            title = "Discard your changes?",
            message = "Your changes to this project haven't been saved.",
            discardLabel = "Discard",
            keepLabel = "Keep editing",
            onDiscard = {
                showConfirmDiscard = false
                onDismiss()
            },
            onKeep = { showConfirmDiscard = false },
        )
    }
}

@Composable
fun MoveToProjectDialog(
    itemTitle: String,
    projects: List<VideoProject>,
    currentProjectId: String,
    onSelectTarget: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Move \"$itemTitle\" to:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                projects.forEach { project ->
                    val isCurrent = project.id == currentProjectId
                    val accent = parseProjectAccentColor(
                        project.accentColorHex,
                        MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isCurrent) { onSelectTarget(project.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                Text(
                                    text = "Current",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
