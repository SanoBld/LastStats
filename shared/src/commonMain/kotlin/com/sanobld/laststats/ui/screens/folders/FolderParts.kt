package com.sanobld.laststats.ui.screens.folders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.data.local.FavoritesFoldersStore
import com.sanobld.laststats.data.model.FavFolder
import com.sanobld.laststats.data.model.FolderItem
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.navigation.FolderAssignLauncher
import com.sanobld.laststats.ui.navigation.FoldersLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import androidx.compose.runtime.collectAsState as collectFlowAsState

/** A request to open the "add to folder" sheet for one track. */
class AssignRequest(val name: String, val artist: String, val image: String)

/** A request to open the folder editor. [folderId] is null to create a folder. */
class EditorRequest(val folderId: String?)

/** What the sheet host shows. Any code can set these, so sheets open from anywhere. */
object FolderSheets {
    var assign by mutableStateOf<AssignRequest?>(null)
    var editor by mutableStateOf<EditorRequest?>(null)
}

/** Sets the folder openers and draws the folder sheets. Put it once inside the main host. */
@Composable
fun FolderSheetHost(nav: NavController) {
    DisposableEffect(nav) {
        FolderAssignLauncher.opener = { name, artist, image -> FolderSheets.assign = AssignRequest(name, artist, image) }
        FoldersLauncher.opener = { nav.push("folders") { FoldersGridPage(it) } }
        onDispose {
            FolderAssignLauncher.opener = null
            FoldersLauncher.opener = null
        }
    }
    FolderSheets.assign?.let { AssignSheet(it) { FolderSheets.assign = null } }
    FolderSheets.editor?.let { EditorSheet(it) { FolderSheets.editor = null } }
}

/** A track line used by the favourites and the folder pages. */
@Composable
fun TrackRow(
    name: String,
    artist: String,
    image: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier.padding(bottom = 8.dp).fillMaxWidth().clip(shape)
            .background(if (selected) s.primaryContainer else s.surfaceContainerHigh)
            .m3Clickable(onClick, onLongClick = onLongClick, shape = shape)
            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val pic by com.sanobld.laststats.ui.components.rememberResolvedImage("tracks", name, artist, image)
        M3NetImage(pic, 48.dp, seed = name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = s.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        trailing()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignSheet(req: AssignRequest, onClose: () -> Unit) {
    val store = AppContainer.instance.folders
    val folders by store.folders.collectFlowAsState()
    val assign by store.assignments.collectFlowAsState()
    val key = FavoritesFoldersStore.itemKey(req.name, req.artist)
    val item = remember(req) { FolderItem(key, req.name, req.artist, req.image, Clock.System.now().toEpochMilliseconds()) }
    val s = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Text(L.favFolderAssignTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(8.dp))
            if (folders.isEmpty()) {
                Text(L.searchFoldersHint, color = s.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp))
            }
            for (f in folders) {
                val checked = (assign[key] ?: emptyList()).contains(f.id)
                Row(
                    Modifier.padding(bottom = 6.dp).fillMaxWidth().m3Clickable({ store.toggleItemInFolder(key, f.id, item) }, shape = RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(s.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    M3CookieBadge(Color(f.colorValue).copy(alpha = 0.3f), size = 40.dp) { Text(f.emoji, fontSize = 18.sp) }
                    Spacer(Modifier.width(12.dp))
                    Text(f.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(
                        if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                        tint = if (checked) s.primary else s.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            M3LabelButton(
                L.favFolderNew, onClick = {
                    onClose()
                    FolderSheets.editor = EditorRequest(null)
                },
                modifier = Modifier.fillMaxWidth(), kind = M3ButtonKind.Tonal, icon = Icons.Rounded.Add, height = 52.dp,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Keeps one emoji from what was typed: the last one. */
internal fun lastEmoji(text: String): String {
    if (text.isEmpty()) return ""
    var end = text.length
    var variation = ""
    if (text[end - 1] == '\uFE0F') {
        variation = "\uFE0F"
        end--
    }
    if (end == 0) return ""
    val start = if (end >= 2 && text[end - 1].isLowSurrogate() && text[end - 2].isHighSurrogate()) end - 2 else end - 1
    return text.substring(start, end) + variation
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditorSheet(req: EditorRequest, onClose: () -> Unit) {
    val store = AppContainer.instance.folders
    val existing = remember(req) { req.folderId?.let { store.folderById(it) } }
    var name by remember(req) { mutableStateOf(existing?.name.orEmpty()) }
    var desc by remember(req) { mutableStateOf(existing?.description.orEmpty()) }
    var emoji by remember(req) { mutableStateOf(existing?.emoji ?: FavoritesFoldersStore.EMOJIS.first()) }
    var color by remember(req) { mutableStateOf(existing?.colorValue ?: FavoritesFoldersStore.COLORS.first()) }
    var customDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val s = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun close() {
        scope.launch {
            state.hide()
            onClose()
        }
    }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = state) {
        Column(Modifier.padding(horizontal = 20.dp).imePadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Text(
                if (existing == null) L.favFolderNew else L.favFolderEdit,
                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(20.dp)).background(Color(color).copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    Text(emoji, fontSize = 26.sp)
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    name, { name = it }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text(L.favFolderNamePlaceholder) }, shape = RoundedCornerShape(20.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                desc, { desc = it }, Modifier.fillMaxWidth(), maxLines = 2,
                placeholder = { Text(L.favFolderDescPlaceholder) }, shape = RoundedCornerShape(20.dp),
            )
            Spacer(Modifier.height(18.dp))
            Text(L.favFolderEmoji, style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (e in FavoritesFoldersStore.EMOJIS) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(if (e == emoji) s.primaryContainer else s.surfaceContainerHighest)
                            .then(if (e == emoji) Modifier.border(BorderStroke(2.dp, s.primary), CircleShape) else Modifier)
                            .m3Clickable({ emoji = e }, shape = CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 18.sp) }
                }
                Box(
                    Modifier.size(40.dp).m3Clickable({ customDialog = true }, shape = CircleShape).clip(CircleShape).background(s.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, null, tint = s.onSurfaceVariant) }
            }
            Spacer(Modifier.height(18.dp))
            Text(L.favFolderColor, style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in FavoritesFoldersStore.COLORS) {
                    Box(
                        Modifier.size(36.dp).m3Clickable({ color = c }, shape = CircleShape).clip(CircleShape).background(Color(c)),
                        contentAlignment = Alignment.Center,
                    ) { if (c == color) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) {
                    M3LabelButton(
                        L.favFolderDelete, onClick = { confirmDelete = true }, kind = M3ButtonKind.Text,
                        icon = Icons.Rounded.Delete, height = 52.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                M3LabelButton(
                    if (existing == null) L.favFolderCreate else L.favFolderSave,
                    onClick = {
                        if (existing == null) {
                            store.createFolder(name, emoji, color, desc)
                        } else {
                            store.updateFolder(existing.id, name = name.trim().ifEmpty { existing.name }, emoji = emoji, colorValue = color, description = desc.trim())
                        }
                        close()
                    },
                    modifier = Modifier.weight(1f), height = 52.dp,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (customDialog) {
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { customDialog = false },
            title = { Text(L.favFolderCustomEmojiTitle) },
            text = {
                OutlinedTextField(
                    typed, { typed = lastEmoji(it) }, singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 28.sp, textAlign = TextAlign.Center),
                    placeholder = { Text("🎉", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                    supportingText = { Text(L.favFolderCustomEmojiHelper) },
                )
            },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { customDialog = false },
                    confirmLabel = L.favFolderSave,
                    onConfirm = {
                        if (typed.isNotBlank()) emoji = typed.trim()
                        customDialog = false
                    },
                )
            },
        )
    }
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(L.favFolderDeleteConfirm) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { confirmDelete = false },
                    confirmLabel = L.favFolderDelete,
                    onConfirm = {
                        confirmDelete = false
                        store.deleteFolder(existing.id)
                        close()
                    },
                    destructive = true,
                )
            },
        )
    }
}
