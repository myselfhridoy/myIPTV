package com.streambd.iptv.ui.screens.playlists

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import com.streambd.iptv.data.models.Playlist
import com.streambd.iptv.ui.components.AppButton
import com.streambd.iptv.ui.components.AppButtonSize
import com.streambd.iptv.ui.components.AppButtonStyle
import com.streambd.iptv.ui.components.AppIconButton
import com.streambd.iptv.ui.components.AppTextField
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.CollapsibleSection
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.HeaderEditor
import com.streambd.iptv.ui.components.PremiumButton
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.entriesToHeaders
import com.streambd.iptv.ui.components.headersToEntries
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.components.rememberIsTv
import com.streambd.iptv.ui.screens.stream.readClipboardText
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.viewmodels.PlaylistViewModel
import com.streambd.iptv.utils.PlaylistSpec

/**
 * Exact PlayZ TV Playlists Screen (Screenshots 18 & 19):
 *  • Flat `#1E2638` top toolbar (`← Playlists`)
 *  • Clean `#121A27` rounded pill cards (`14dp` corners, `1dp` `#33FFFFFF` border):
 *    left playlist icon, centered title, right pencil Edit button
 *  • Bottom-right Royal Blue `#3A5BFE` circular `+` Floating Action Button
 *  • Screenshot 19 `"Edit Playlist Details"` dialog with Paste buttons & `DELETE / CANCEL / UPDATE`
 */
@Composable
fun PlaylistsScreen(
    playlistViewModel: PlaylistViewModel,
    navController: NavController
) {
    val playlists by playlistViewModel.playlists.collectAsState()
    val isTv = rememberIsTv()
    var showDialog by remember { mutableStateOf(false) }
    var playlistToEdit by remember { mutableStateOf<Playlist?>(null) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }

    val openAddDialog = {
        playlistToEdit = null
        showDialog = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppTopBar(
                title = "Your Library",
                onBack = { navController.popBackStack() }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isTv) 30.dp else 16.dp, vertical = 14.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = PlayzSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, PlayzCardStroke)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = if (isTv) 22.dp else 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(if (isTv) 58.dp else 48.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = PlayzPrimary.copy(alpha = 0.16f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlaylistPlay,
                                    contentDescription = null,
                                    tint = PlayzPrimary,
                                    modifier = Modifier.size(if (isTv) 34.dp else 28.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "STREAMPLAY LIBRARY",
                                color = PlayzPrimary,
                                fontSize = if (isTv) 12.sp else 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.8.sp
                            )
                            Text(
                                text = "Your channels, all in one place",
                                color = PlayzTextPrimary,
                                fontSize = if (isTv) 22.sp else 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Manage M3U sources and local playlist files.",
                                color = PlayzTextSecondary,
                                fontSize = if (isTv) 13.sp else 11.sp,
                                maxLines = 2
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PlayzTabActiveGlow,
                            border = androidx.compose.foundation.BorderStroke(1.dp, PlayzCardStroke)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = playlists.size.toString(),
                                    color = PlayzTextPrimary,
                                    fontSize = if (isTv) 22.sp else 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "SOURCES",
                                    color = PlayzTextSecondary,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PLAYLIST SOURCES",
                            color = PlayzTextPrimary,
                            fontSize = if (isTv) 16.sp else 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (playlists.isEmpty()) "Add your first source to get started"
                            else "Select a source to browse its channels",
                            color = PlayzTextSecondary,
                            fontSize = if (isTv) 12.sp else 10.sp
                        )
                    }
                    FocusSurface(
                        onClick = openAddDialog,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = PlayzPrimary,
                        focusedContainerColor = Color(0xFFFF315E),
                        ringColor = Color.White,
                        focusScale = 1.04f
                    ) { _ ->
                        Row(
                            modifier = Modifier.padding(horizontal = if (isTv) 20.dp else 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "ADD SOURCE",
                                color = Color.White,
                                fontSize = if (isTv) 12.sp else 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            )
                        }
                    }
                }
            }

            if (playlists.isEmpty()) {
                EmptyState(
                    title = "Your library is waiting",
                    message = "Add an M3U playlist URL or choose a local playlist file to bring your channels into StreamPlay.",
                    icon = Icons.Filled.PlaylistPlay,
                    actionLabel = "Add first source",
                    onAction = openAddDialog
                )
            } else {
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = if (isTv) androidx.compose.foundation.lazy.grid.GridCells.Fixed(2)
                    else androidx.compose.foundation.lazy.grid.GridCells.Fixed(1),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isTv) 22.dp else 8.dp)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = 4.dp,
                        end = 4.dp,
                        top = 8.dp,
                        bottom = 28.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItemsIndexed(
                        items = playlists,
                        key = { index, playlist -> "library_${playlist.id}_$index" }
                    ) { index, playlist ->
                        PlaylistCard(
                            playlist = playlist,
                            modifier = if (index == 0) Modifier.initialFocus() else Modifier,
                            onClick = {
                                val target = playlist.url ?: playlist.filePath ?: ""
                                navController.navigate(
                                    "playlist_channels/${Uri.encode(playlist.title)}/${Uri.encode(target)}"
                                )
                            },
                            onEdit = {
                                playlistToEdit = playlist
                                showDialog = true
                            },
                            onDelete = { playlistToDelete = playlist }
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        PlaylistDialog(
            playlist = playlistToEdit,
            onDismiss = { showDialog = false },
            onDelete = playlistToEdit?.let { editing ->
                {
                    showDialog = false
                    playlistToDelete = editing
                }
            },
            onSave = { title, url ->
                val editing = playlistToEdit
                if (editing != null) {
                    playlistViewModel.updatePlaylist(editing.copy(title = title, url = url))
                } else {
                    playlistViewModel.addPlaylist(title, url)
                }
                showDialog = false
            }
        )
    }

    playlistToDelete?.let { target ->
        PremiumDialogScaffold(
            title = "Delete Playlist",
            subtitle = "“${target.title}” will be removed from this device.",
            icon = Icons.Filled.Delete,
            iconBgColor = PlayzLiveRed,
            outlined = true,
            onDismiss = { playlistToDelete = null },
            hasBody = false,
            actions = {
                PremiumButton("CANCEL", { playlistToDelete = null })
                PremiumButton(
                    text = "DELETE",
                    onClick = {
                        playlistViewModel.deletePlaylist(target)
                        playlistToDelete = null
                    },
                    primary = true
                )
            }
        )
    }
}

@Composable
fun PlaylistCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = playlist.url ?: playlist.filePath.orEmpty()
    val localSource = source.startsWith("content://") || source.startsWith("file://")
    val sourceDetail = if (localSource) "LOCAL PLAYLIST FILE"
    else Uri.parse(source).host?.removePrefix("www.") ?: playlist.type.uppercase()

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = PlayzPrimary,
        focusScale = 1.015f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = PlayzPrimary.copy(alpha = 0.15f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (localSource) Icons.Filled.InsertDriveFile else Icons.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = PlayzPrimary,
                        modifier = Modifier.size(27.dp)
                    )
                }
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    color = PlayzTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sourceDetail,
                    color = PlayzTextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
                Text(
                    text = "Tap to browse channels",
                    color = PlayzTextSecondary.copy(alpha = 0.78f),
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            FocusSurface(
                onClick = onEdit,
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                containerColor = Color.Transparent,
                focusedContainerColor = PlayzPrimary,
                ringColor = Color.White,
                showRing = false,
                focusScale = 1f
            ) { _ ->
                Icon(Icons.Filled.Edit, contentDescription = "Edit ${playlist.title}", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            FocusSurface(
                onClick = onDelete,
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                containerColor = Color.Transparent,
                focusedContainerColor = PlayzLiveRed,
                ringColor = Color.White,
                showRing = false,
                focusScale = 1f
            ) { _ ->
                Icon(Icons.Filled.Delete, contentDescription = "Delete ${playlist.title}", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * Exact PlayZ TV `"Edit Playlist Details"` Dialog (Screenshot 19):
 *  • `#17212B` box, outlined fields with trailing Paste clipboard buttons
 *  • Bottom clean StreamPlay Red text actions: `DELETE` on left, `CANCEL` & `UPDATE`/`SAVE` on right
 */
@Composable
fun PlaylistDialog(
    playlist: Playlist? = null,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isTv = rememberIsTv()
    val initial = remember(playlist) { PlaylistSpec.parse(playlist?.url.orEmpty()) }

    var title by remember { mutableStateOf(playlist?.title ?: "") }
    var url by remember { mutableStateOf(initial.url) }
    var entries by remember { mutableStateOf(headersToEntries(initial.headers)) }
    var headersExpanded by remember { mutableStateOf(initial.headers.isNotEmpty()) }
    var fileName by remember {
        mutableStateOf(if (initial.isLocal) context.displayNameOf(Uri.parse(initial.url)) else null)
    }
    val isLocal = url.startsWith("content://") || url.startsWith("file://")

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            url = uri.toString()
            val name = context.displayNameOf(uri)
            fileName = name
            if (title.isBlank() && !name.isNullOrBlank()) title = name.substringBeforeLast('.')
        }
    }
    val openPicker: () -> Unit = {
        try {
            picker.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No file picker available on this device", Toast.LENGTH_LONG).show()
        }
    }

    val canSave = title.isNotBlank() && url.isNotBlank()
    val save = {
        if (canSave) {
            val finalUrl = if (isLocal) url.trim()
            else PlaylistSpec.build(url, entriesToHeaders(entries))
            onSave(title.trim(), finalUrl)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(6.dp),
            color = PlayzSurface,
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (playlist == null) "Add New Playlist" else "Edit Playlist Details",
                    color = PlayzTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )

                AppTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Enter Playlist Title",
                    imeAction = ImeAction.Next,
                    trailingIcon = {
                        AppIconButton(
                            icon = Icons.Filled.ContentPaste,
                            contentDescription = "Paste title",
                            onClick = {
                                val clip = readClipboardText(context)
                                if (!clip.isNullOrBlank()) title = clip
                            },
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (playlist == null) Modifier.initialFocus(tvOnly = false)
                            else Modifier
                        )
                )

                if (isLocal) {
                    LocalFileRow(
                        name = fileName ?: "Selected file",
                        onChange = openPicker,
                        onClear = {
                            url = ""
                            fileName = null
                        },
                        showChange = !isTv
                    )
                } else {
                    AppTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = "Enter Playlist URL",
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                        trailingIcon = {
                            AppIconButton(
                                icon = Icons.Filled.ContentPaste,
                                contentDescription = "Paste URL",
                                onClick = {
                                    val clip = readClipboardText(context)
                                    if (!clip.isNullOrBlank()) url = clip
                                },
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isTv) {
                        AppButton(
                            text = "Choose a local M3U file",
                            onClick = openPicker,
                            style = AppButtonStyle.Outline,
                            size = AppButtonSize.Compact,
                            icon = Icons.Default.FolderOpen
                        )
                    }

                    CollapsibleSection(
                        title = "Headers",
                        summary = if (entries.isEmpty()) "Optional"
                        else entries.map { it.name }.filter { it.isNotBlank() }.joinToString(", "),
                        expanded = headersExpanded,
                        onToggle = { headersExpanded = !headersExpanded }
                    ) {
                        HeaderEditor(
                            entries = entries,
                            onEntriesChange = { entries = it }
                        )
                    }
                }

                // Exact PlayZ Screenshot 5 Action Row (`DELETE` left, `CANCEL` `UPDATE` right — TV D-pad focusable!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onDelete != null) {
                        PremiumButton(
                            text = "DELETE",
                            onClick = onDelete
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    PremiumButton(
                        text = "CANCEL",
                        onClick = onDismiss
                    )
                    Spacer(Modifier.width(4.dp))
                    FocusSurface(
                        onClick = { if (canSave) save() },
                        shape = RoundedCornerShape(8.dp),
                        containerColor = Color.Transparent,
                        focusedContainerColor = if (canSave) PlayzPrimary else Color.Transparent,
                        showRing = false,
                        focusScale = 1f
                    ) { focused ->
                        Text(
                            text = if (playlist == null) "SAVE" else "UPDATE",
                            color = when {
                                !canSave -> PlayzTextSecondary
                                focused -> Color.White
                                else -> PlayzPrimary
                            },
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalFileRow(
    name: String,
    onChange: () -> Unit,
    onClear: () -> Unit,
    showChange: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PlayzCardBg)
            .border(1.dp, PlayzCardStroke, RoundedCornerShape(10.dp))
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.InsertDriveFile,
            contentDescription = null,
            tint = PlayzPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = PlayzTextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Local file",
                color = PlayzTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (showChange) {
            AppButton(
                text = "Change",
                onClick = onChange,
                style = AppButtonStyle.Text,
                size = AppButtonSize.Compact
            )
        }
        AppIconButton(
            icon = Icons.Default.Close,
            contentDescription = "Remove file",
            onClick = onClear,
            tint = PlayzTextSecondary,
            modifier = Modifier.size(40.dp)
        )
    }
}

private fun Context.displayNameOf(uri: Uri): String? {
    val fromProvider = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    } catch (_: Exception) {
        null
    }
    return fromProvider ?: uri.lastPathSegment
}
