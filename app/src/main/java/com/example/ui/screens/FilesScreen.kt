package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.files.WorkspaceFileItem
import com.example.core.kernel.formatBytes
import com.example.data.local.DistroEntity
import com.example.ui.desktop.desktopPointerGestures
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.FileBrowserUiState
import java.io.File

@Composable
fun FilesScreen(
    state: FileBrowserUiState,
    homeDir: File,
    installedDistros: List<DistroEntity>,
    onSwitchRoot: (String, File) -> Unit,
    onOpenDirectory: (File) -> Unit,
    onNavigateUp: () -> Boolean,
    onRefresh: () -> Unit,
    onOpenFile: (File) -> Unit,
    onUpdateEditorContent: (String) -> Unit,
    onSaveFile: () -> Unit,
    onCloseEditor: () -> Unit,
    onRunScript: (File) -> Unit,
    onCreateFile: (name: String, isScript: Boolean) -> Unit,
    onCreateFolder: (name: String) -> Unit,
    onRenameItem: (File, String) -> Unit,
    onDeleteItem: (File) -> Unit,
    onFileRightClick: ((WorkspaceFileItem, androidx.compose.ui.geometry.Offset) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (state.openFile != null) {
        BackHandler { onCloseEditor() }
        FileEditorView(
            file = state.openFile,
            content = state.editorContent,
            isDirty = state.isEditorDirty,
            isLoading = state.isEditorLoading,
            error = state.editorError,
            onContentChange = onUpdateEditorContent,
            onSave = onSaveFile,
            onRun = { onRunScript(state.openFile) },
            onBack = onCloseEditor,
            modifier = modifier,
        )
        return
    }

    val atRoot = state.currentDir?.absolutePath == state.rootDir?.absolutePath
    BackHandler(enabled = !atRoot) {
        onNavigateUp()
    }

    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var createAsScript by remember { mutableStateOf(true) }
    var renameTarget by remember { mutableStateOf<WorkspaceFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<WorkspaceFileItem?>(null) }
    var showEmptySpaceMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!atRoot) {
                        IconButton(
                            onClick = { onNavigateUp() },
                            modifier = Modifier.testTag("files_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = if (atRoot) 4.dp else 0.dp)) {
                        Text(
                            text = "Workspace",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        val rel = remember(state.currentDir, state.rootDir) {
                            val cur = state.currentDir?.absolutePath.orEmpty()
                            val root = state.rootDir?.absolutePath.orEmpty()
                            if (cur == root) "/" else cur.removePrefix(root).ifBlank { "/" }
                        }
                        Text(
                            text = "${state.rootLabel} · $rel",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { createAsScript = true; showCreateFileDialog = true }, modifier = Modifier.testTag("files_new_file")) {
                        Icon(Icons.Outlined.NoteAdd, contentDescription = "New file or script")
                    }
                    IconButton(onClick = { showCreateFolderDialog = true }, modifier = Modifier.testTag("files_new_folder")) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder")
                    }
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("files_refresh")) {
                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                }

                // Root Switcher Chips (~ Home vs Installed Rootfs)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.rootDir?.absolutePath == homeDir.absolutePath,
                        onClick = { onSwitchRoot("~ (Home)", homeDir) },
                        label = { Text("~ (Home)") },
                    )
                    installedDistros.forEach { distro ->
                        val rf = File(distro.rootfsPath)
                        FilterChip(
                            selected = state.rootDir?.absolutePath == rf.absolutePath,
                            onClick = { onSwitchRoot(distro.name, rf) },
                            label = { Text(distro.name) },
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .desktopPointerGestures(
                    key = "files_empty_space_${state.currentDir?.absolutePath.orEmpty()}",
                    onLeftClick = null,
                    onRightClick = { showEmptySpaceMenu = true },
                    allowLongPress = false,
                    allowTwoFingerTap = true,
                ),
        ) {
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.items.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("Directory is empty", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Two-finger tap empty space or use the + icons above to create files and folders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(state.items, key = { it.file.absolutePath }) { item ->
                            FileRowCard(
                                item = item,
                                onClick = {
                                    if (item.isDirectory) onOpenDirectory(item.file)
                                    else if (!item.isSymlink) onOpenFile(item.file)
                                },
                                onRightClick = onFileRightClick?.let { cb -> { pos -> cb(item, pos) } },
                                onRun = if (item.name.endsWith(".sh") && !item.isDirectory) {
                                    { onRunScript(item.file) }
                                } else null,
                                onRename = { renameTarget = item },
                                onDelete = { deleteTarget = item },
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = showEmptySpaceMenu,
                onDismissRequest = { showEmptySpaceMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text("New File…") },
                    leadingIcon = { Icon(Icons.Outlined.NoteAdd, contentDescription = null) },
                    onClick = {
                        showEmptySpaceMenu = false
                        createAsScript = false
                        showCreateFileDialog = true
                    },
                )
                DropdownMenuItem(
                    text = { Text("New Script (.sh)…") },
                    leadingIcon = { Icon(Icons.Outlined.Code, contentDescription = null) },
                    onClick = {
                        showEmptySpaceMenu = false
                        createAsScript = true
                        showCreateFileDialog = true
                    },
                )
                DropdownMenuItem(
                    text = { Text("New Folder…") },
                    leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
                    onClick = {
                        showEmptySpaceMenu = false
                        showCreateFolderDialog = true
                    },
                )
                DropdownMenuItem(
                    text = { Text("Refresh") },
                    leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                    onClick = {
                        showEmptySpaceMenu = false
                        onRefresh()
                    },
                )
            }
        }
    }

    if (showCreateFileDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            title = { Text("New File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = createAsScript,
                            onClick = { createAsScript = true },
                            label = { Text("Shell script (.sh)") },
                        )
                        FilterChip(
                            selected = !createAsScript,
                            onClick = { createAsScript = false },
                            label = { Text("Text / config") },
                        )
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text(if (createAsScript) "Script name (e.g. check.sh)" else "File name") },
                        modifier = Modifier.fillMaxWidth().testTag("create_file_name_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateFile(name, createAsScript)
                            showCreateFileDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFileDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showCreateFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Folder name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateFolder(name)
                            showCreateFolderDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    renameTarget?.let { item ->
        var newName by remember(item) { mutableStateOf(item.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("New name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) onRenameItem(item.file, newName)
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${item.name}?") },
            text = { Text(if (item.isDirectory) "This permanently removes the folder and everything inside it." else "This permanently deletes the file.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(item.file)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun FileRowCard(
    item: WorkspaceFileItem,
    onClick: () -> Unit,
    onRightClick: ((androidx.compose.ui.geometry.Offset) -> Unit)? = null,
    onRun: (() -> Unit)?,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val icon = when {
        item.isDirectory -> Icons.Outlined.Folder
        item.isSymlink -> Icons.Outlined.Link
        item.name.endsWith(".sh") -> Icons.Outlined.Code
        else -> Icons.Outlined.Description
    }
    val tint = when {
        item.isDirectory -> MaterialTheme.colorScheme.secondary
        item.isSymlink -> MaterialTheme.colorScheme.tertiary
        item.isExecutable || item.name.endsWith(".sh") -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val interactionMod = if (onRightClick != null) {
        Modifier.desktopPointerGestures(
            key = item.file.absolutePath,
            onLeftClick = onClick,
            onRightClick = onRightClick,
            allowLongPress = true,
            allowTwoFingerTap = false,
        )
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .then(interactionMod)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildString {
                append(item.permissions)
                if (!item.isDirectory && !item.isSymlink) {
                    append(" · ")
                    append(formatBytes(item.sizeBytes))
                }
                if (item.symlinkTarget != null) {
                    append(" → ")
                    append(item.symlinkTarget)
                }
            }
            Text(
                text = meta,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onRun != null) {
            IconButton(onClick = onRun) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = "Run ${item.name}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        IconButton(onClick = onRename) {
            Icon(
                imageVector = Icons.Outlined.DriveFileRenameOutline,
                contentDescription = "Rename ${item.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete ${item.name}",
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FileEditorView(
    file: File,
    content: String,
    isDirty: Boolean,
    isLoading: Boolean,
    error: String?,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
    onRun: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isScript = file.name.endsWith(".sh")
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isDirty) "${file.name} *" else file.name,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = file.parentFile?.name.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isScript) {
                    IconButton(onClick = onRun, modifier = Modifier.testTag("editor_run_button")) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Run script", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = onSave, modifier = Modifier.testTag("editor_save_button")) {
                    Icon(
                        Icons.Outlined.Save,
                        contentDescription = stringResource(R.string.action_save),
                        tint = if (isDirty) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            error != null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            else -> {
                val lines = remember(content) { content.count { it == '\n' } + 1 }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .width(42.dp)
                            .padding(end = 8.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        for (i in 1..lines) {
                            Text(
                                text = i.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                    BasicTextField(
                        value = content,
                        onValueChange = onContentChange,
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                            .testTag("file_editor_field"),
                    )
                }
            }
        }
    }
}
