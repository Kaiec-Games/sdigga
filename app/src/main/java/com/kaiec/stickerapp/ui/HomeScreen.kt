package com.kaiec.stickerapp.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kaiec.stickerapp.R
import com.kaiec.stickerapp.data.Library
import com.kaiec.stickerapp.data.Pack
import com.kaiec.stickerapp.data.Sticker
import com.kaiec.stickerapp.data.StickerRepository
import com.kaiec.stickerapp.util.Sharing
import kotlinx.coroutines.launch
import java.io.File

private const val ALL = "all"
private const val FAVS = "favs"
private const val RECENT = "recent"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onCreate: (Uri?) -> Unit,
    message: String?,
    onMessageShown: () -> Unit,
    openStickerId: String?,
    onOpenedSticker: () -> Unit,
    /** Set when another app asked for a sticker: tapping one hands it over instead of opening it. */
    onPick: ((Sticker) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lib by StickerRepository.library.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var filter by rememberSaveable { mutableStateOf(ALL) }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    var detail by remember { mutableStateOf<Sticker?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var packEditor by remember { mutableStateOf<PackEdit?>(null) }
    var moveIds by remember { mutableStateOf<Set<String>?>(null) }
    var confirmDelete by remember { mutableStateOf<Set<String>?>(null) }
    var showAbout by remember { mutableStateOf(false) }

    LaunchedEffect(message) { message?.let { onMessageShown(); snackbar.showSnackbar(it) } }
    LaunchedEffect(openStickerId, lib) {
        openStickerId?.let { id -> lib.stickers.firstOrNull { it.id == id }?.let { detail = it; onOpenedSticker() } }
    }
    // keep detail sheet in sync with library changes (favourite toggles etc.)
    val liveDetail = detail?.let { d -> lib.stickers.firstOrNull { it.id == d.id } }
    if (filter !in listOf(ALL, FAVS, RECENT) && lib.packs.none { it.id == filter }) filter = ALL

    val visible = remember(lib, filter) { visibleStickers(lib, filter) }
    val currentPack = lib.packs.firstOrNull { it.id == filter }

    fun toast(text: String) = scope.launch { snackbar.showSnackbar(text) }

    Box(Modifier.fillMaxSize().blobBackground()) {
        Column(Modifier.fillMaxSize().topBarPadding()) {
            if (selection.isEmpty()) {
                Header(lib.stickers.size, onAbout = { showAbout = true })
            } else {
                SelectionBar(
                    count = selection.size,
                    onClose = { selection = emptySet() },
                    onShare = {
                        val chosen = lib.stickers.filter { it.id in selection }
                        Sharing.share(context, chosen)
                        scope.launch { StickerRepository.markUsed(selection) }
                    },
                    onFavorite = {
                        val allFav = lib.stickers.filter { it.id in selection }.all { it.favorite }
                        scope.launch { StickerRepository.setFavorite(selection, !allFav) }
                    },
                    onMove = { moveIds = selection },
                    onDelete = { confirmDelete = selection },
                )
            }
            if (onPick != null) Text(
                stringResource(R.string.pick_hint), style = MaterialTheme.typography.titleMedium, color = Snipp.Lime,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            FilterRow(
                lib = lib, filter = filter, onFilter = { filter = it; selection = emptySet() },
                onNewPack = { packEditor = PackEdit(null, "", "✨") },
            )
            if (currentPack != null) {
                PackBar(
                    pack = currentPack, count = visible.size,
                    onSendAll = { if (visible.isNotEmpty()) Sharing.share(context, visible) },
                    onExport = {
                        scope.launch {
                            val path = Sharing.exportPack(context, currentPack.name, visible)
                            snackbar.showSnackbar(context.getString(R.string.pack_exported, path))
                        }
                    },
                    onEdit = { packEditor = PackEdit(currentPack.id, currentPack.name, currentPack.emoji) },
                    onDelete = { scope.launch { StickerRepository.deletePack(currentPack.id, withStickers = false); filter = ALL } },
                )
            }

            if (!lib.loaded) {
                Spacer(Modifier.weight(1f))
            } else if (lib.stickers.isEmpty()) {
                EmptyState(Modifier.weight(1f))
            } else if (visible.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        when (filter) {
                            FAVS -> stringResource(R.string.empty_favs)
                            RECENT -> stringResource(R.string.empty_recent)
                            else -> stringResource(R.string.empty_pack)
                        },
                        color = Snipp.Muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(visible, key = { it.id }) { s ->
                        StickerCell(
                            sticker = s, selected = s.id in selection, selecting = selection.isNotEmpty(),
                            modifier = Modifier.animateItem().combinedClickable(
                                onClick = {
                                    if (selection.isNotEmpty()) selection = selection.toggle(s.id) else onPick?.invoke(s) ?: run { detail = s }
                                },
                                onLongClick = { if (onPick == null) selection = selection.toggle(s.id) else detail = s },
                            ),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            selection.isEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
        ) {
            GradientButton(stringResource(R.string.new_sticker), onClick = { showCreate = true }, icon = Icons.Rounded.Add, height = 60.dp, brush = Snipp.brandWide)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 90.dp))
    }

    if (showAbout) AboutSheet { showAbout = false }

    if (showCreate) CreateSheet(onDismiss = { showCreate = false }, onPicked = { showCreate = false; onCreate(it) })

    liveDetail?.let { s ->
        StickerSheet(
            sticker = s, pack = lib.packs.firstOrNull { it.id == s.packId },
            onDismiss = { detail = null },
            onShare = { pkg ->
                Sharing.share(context, listOf(s), pkg)
                scope.launch { StickerRepository.markUsed(listOf(s.id)) }
            },
            onFavorite = { scope.launch { StickerRepository.setFavorite(setOf(s.id), !s.favorite) } },
            onMove = { moveIds = setOf(s.id) },
            onGallery = { scope.launch { Sharing.saveToGallery(context, listOf(s)); snackbar.showSnackbar(context.getString(R.string.saved_to_gallery)) } },
            onDelete = { confirmDelete = setOf(s.id) },
        )
    }

    packEditor?.let { pe ->
        PackDialog(pe, onDismiss = { packEditor = null }, onSave = { name, emoji ->
            scope.launch {
                if (pe.id == null) filter = StickerRepository.createPack(name, emoji).id
                else StickerRepository.updatePack(pe.id, name, emoji)
                packEditor = null
            }
        })
    }

    moveIds?.let { ids ->
        MoveDialog(lib.packs, onDismiss = { moveIds = null }, onPick = { packId ->
            scope.launch {
                StickerRepository.moveToPack(ids, packId)
                moveIds = null; selection = emptySet()
                toast(if (packId == null) context.getString(R.string.removed_from_pack) else context.getString(R.string.moved_to, lib.packs.first { it.id == packId }.name))
            }
        })
    }

    confirmDelete?.let { ids ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null }, containerColor = Snipp.Surface, shape = RoundedCornerShape(28.dp),
            title = { Text(pluralStringResource(R.plurals.delete_stickers, ids.size, ids.size)) },
            text = { Text(stringResource(R.string.delete_undo_hint), color = Snipp.Muted) },
            confirmButton = {
                GradientButton(stringResource(R.string.delete), height = 42.dp, brush = SolidColor(Color(0xFFFF4D6D)), onClick = {
                    scope.launch {
                        StickerRepository.delete(ids)
                        confirmDelete = null; selection = emptySet(); detail = null
                    }
                })
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.keep), color = Snipp.Muted) } },
        )
    }
}

private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id

private fun visibleStickers(lib: Library, filter: String): List<Sticker> = when (filter) {
    ALL -> lib.stickers
    FAVS -> lib.stickers.filter { it.favorite }
    RECENT -> lib.stickers.filter { it.lastUsedAt > 0 }.sortedByDescending { it.lastUsedAt }.take(60)
    else -> lib.stickers.filter { it.packId == filter }
}

@Composable
private fun Header(count: Int, onAbout: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("sdigga", style = TextStyle(fontFamily = Display, fontSize = 40.sp, brush = Snipp.brandWide))
                Text(" ✂️", fontSize = 26.sp)
            }
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = Snipp.Muted)
        }
        if (count > 0) {
            Column(
                Modifier.clip(RoundedCornerShape(18.dp)).background(Snipp.Surface2).padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$count", style = MaterialTheme.typography.titleLarge, color = Snipp.Lime)
                Text(pluralStringResource(R.plurals.stickers_label, count), style = MaterialTheme.typography.labelSmall, color = Snipp.Muted)
            }
        }
        IconButton(onClick = onAbout) { Icon(Icons.Rounded.Info, stringResource(R.string.about), tint = Snipp.Muted) }
    }
}

@Composable
private fun SelectionBar(count: Int, onClose: () -> Unit, onShare: () -> Unit, onFavorite: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(24.dp)).background(Snipp.Surface2).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
        Text(stringResource(R.string.selected_count, count), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = onFavorite) { Icon(Icons.Rounded.Star, stringResource(R.string.favourite), tint = Snipp.Yellow) }
        IconButton(onClick = onMove) { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, stringResource(R.string.move), tint = Snipp.Cyan) }
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = Color(0xFFFF5C7A)) }
        IconButton(onClick = onShare) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Snipp.brand), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.send), tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun FilterRow(lib: Library, filter: String, onFilter: (String) -> Unit, onNewPack: () -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Pill(filter == ALL, { onFilter(ALL) }, filled = true) { Text(stringResource(R.string.filter_all), style = MaterialTheme.typography.labelLarge) } }
        item { Pill(filter == FAVS, { onFilter(FAVS) }, filled = true) { Text("⭐", fontSize = 15.sp); Text(stringResource(R.string.filter_favs), style = MaterialTheme.typography.labelLarge) } }
        item { Pill(filter == RECENT, { onFilter(RECENT) }, filled = true) { Text("🕘", fontSize = 15.sp); Text(stringResource(R.string.filter_recent), style = MaterialTheme.typography.labelLarge) } }
        items(lib.packs, key = { it.id }) { p ->
            Pill(filter == p.id, { onFilter(p.id) }, filled = true) {
                Text(p.emoji, fontSize = 15.sp)
                Text(p.name, style = MaterialTheme.typography.labelLarge)
            }
        }
        item {
            Pill(false, onNewPack) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp), tint = Snipp.Lime)
                Text(stringResource(R.string.pack), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PackBar(pack: Pack, count: Int, onSendAll: () -> Unit, onExport: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 8.dp)
            .clip(RoundedCornerShape(20.dp)).background(Snipp.Surface).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(pack.emoji, fontSize = 22.sp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(pack.name, style = MaterialTheme.typography.titleSmall)
            Text(pluralStringResource(R.plurals.stickers_count, count, count), style = MaterialTheme.typography.labelSmall, color = Snipp.Muted)
        }
        IconButton(onClick = onSendAll) { Icon(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.send_all), tint = Snipp.Pink) }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreHoriz, stringResource(R.string.more)) }
            DropdownMenu(menu, { menu = false }, containerColor = Snipp.Surface2, shape = RoundedCornerShape(18.dp)) {
                DropdownMenuItem({ Text(stringResource(R.string.rename)) }, { menu = false; onEdit() }, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                DropdownMenuItem({ Text(stringResource(R.string.export_signal)) }, { menu = false; onExport() }, leadingIcon = { Icon(Icons.Rounded.FolderZip, null) })
                DropdownMenuItem({ Text(stringResource(R.string.delete_pack), color = Color(0xFFFF5C7A)) }, { menu = false; onDelete() }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF5C7A)) })
            }
        }
    }
}

@Composable
private fun StickerCell(sticker: Sticker, selected: Boolean, selecting: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val file = StickerRepository.fileFor(sticker)
    Box(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(24.dp))
            .background(if (selected) Snipp.Surface3 else Snipp.Surface)
            .border(if (selected) 2.5.dp else 0.dp, if (selected) Snipp.brand else SolidColor(Color.Transparent), RoundedCornerShape(24.dp)),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(file).crossfade(true).build(),
            contentDescription = sticker.emojis.ifEmpty { stringResource(R.string.sticker) },
            modifier = Modifier.fillMaxSize().padding(if (selected) 14.dp else 8.dp),
        )
        if (sticker.favorite && !selecting) {
            Text("⭐", fontSize = 13.sp, modifier = Modifier.align(Alignment.TopEnd).padding(7.dp))
        }
        if (selecting) {
            Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).clip(CircleShape).background(if (selected) Color.White else Color.Black.copy(alpha = 0.3f)).border(2.dp, Color.White, CircleShape)) {
                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Snipp.Pink, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "float")
    val bob by t.animateFloat(-6f, 6f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "bob")
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (!lowWindow()) Box(Modifier.size(200.dp, 150.dp)) {
            FloatingEmoji("🐶", 64, Modifier.align(Alignment.CenterStart).offset(y = bob.dp).rotate(-12f))
            FloatingEmoji("😎", 76, Modifier.align(Alignment.TopCenter).offset(y = (-bob).dp))
            FloatingEmoji("🍕", 60, Modifier.align(Alignment.CenterEnd).offset(y = bob.dp).rotate(14f))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.empty_text),
            style = MaterialTheme.typography.bodyMedium, color = Snipp.Muted, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun FloatingEmoji(e: String, size: Int, modifier: Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(26.dp)).background(Color.White).padding(6.dp)
            .clip(RoundedCornerShape(22.dp)).background(Snipp.Surface2).padding(8.dp),
    ) { Text(e, fontSize = (size * 0.6f).sp) }
}

// ---- sheets & dialogs -------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateSheet(onDismiss: () -> Unit, onPicked: (Uri?) -> Unit) {
    val context = LocalContext.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onPicked(uri) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) cameraUri?.let(onPicked) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Snipp.Surface) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
            Text(stringResource(R.string.make_sticker), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CreateTile("🖼️", stringResource(R.string.photo), Brush.linearGradient(listOf(Snipp.Pink, Snipp.Purple)), Modifier.weight(1f)) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                CreateTile("📸", stringResource(R.string.camera), Brush.linearGradient(listOf(Snipp.Purple, Snipp.Cyan)), Modifier.weight(1f)) {
                    val uri = newCameraUri(context)
                    cameraUri = uri
                    camera.launch(uri)
                }
                CreateTile("💬", stringResource(R.string.text), Brush.linearGradient(listOf(Snipp.Lime, Snipp.Cyan)), Modifier.weight(1f), dark = true) { onPicked(null) }
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.gallery_tip), style = MaterialTheme.typography.bodySmall, color = Snipp.Muted, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

private fun newCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}

@Composable
private fun CreateTile(emoji: String, label: String, brush: Brush, modifier: Modifier, dark: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.height(130.dp).clip(RoundedCornerShape(28.dp)).background(brush).bouncyClick(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(emoji, fontSize = 38.sp)
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (dark) Snipp.Bg else Color.White)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StickerSheet(
    sticker: Sticker, pack: Pack?, onDismiss: () -> Unit, onShare: (String?) -> Unit,
    onFavorite: () -> Unit, onMove: () -> Unit, onGallery: () -> Unit, onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val messengers = remember {
        Sharing.installedMessengers(context).map { (m, icon) -> m to icon.toBitmap(96, 96).asImageBitmap() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Snipp.Surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(220.dp).clip(RoundedCornerShape(32.dp)).checkerboard(12.dp)) {
                AsyncImage(StickerRepository.fileFor(sticker), null, Modifier.fillMaxSize().padding(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                listOfNotNull(sticker.emojis.takeIf { it.isNotEmpty() }, pack?.let { "${it.emoji} ${it.name}" }).joinToString("  ·  ").ifEmpty { " " },
                color = Snipp.Muted, style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.send_to), style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                messengers.forEach { (m, icon) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bouncyClick { onShare(m.pkg) }) {
                        Image(icon, m.label, Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)))
                        Text(m.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bouncyClick { onShare(null) }) {
                    Box(Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).background(Snipp.brand), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Share, null, tint = Color.White)
                    }
                    Text(if (messengers.isEmpty()) stringResource(R.string.share) else stringResource(R.string.more), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetAction(if (sticker.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (sticker.favorite) stringResource(R.string.faved) else stringResource(R.string.fav), Snipp.Yellow, Modifier.weight(1f), onFavorite)
                SheetAction(Icons.AutoMirrored.Rounded.DriveFileMove, stringResource(R.string.pack), Snipp.Cyan, Modifier.weight(1f), onMove)
                SheetAction(Icons.Rounded.Download, stringResource(R.string.gallery), Snipp.Lime, Modifier.weight(1f), onGallery)
                SheetAction(Icons.Rounded.Delete, stringResource(R.string.delete), Color(0xFFFF5C7A), Modifier.weight(1f), onDelete)
            }
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Snipp.Surface2).bouncyClick(onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint)
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    }
}

private data class PackEdit(val id: String?, val name: String, val emoji: String)

private val PACK_EMOJIS = listOf("✨", "🐶", "🐱", "😂", "❤️", "🔥", "🎉", "🍕", "⚽", "🎮", "🌈", "👯", "🏫", "🌴", "💀", "🦄")

@Composable
private fun PackDialog(edit: PackEdit, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(edit.name) }
    var emoji by remember { mutableStateOf(edit.emoji) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Snipp.Surface, shape = RoundedCornerShape(28.dp),
        title = { Text(if (edit.id == null) stringResource(R.string.new_pack) else stringResource(R.string.edit_pack)) },
        text = {
            Column {
                OutlinedTextField(
                    name, { name = it }, singleLine = true, placeholder = { Text(stringResource(R.string.pack_name_example)) },
                    shape = RoundedCornerShape(18.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Snipp.Pink, cursorColor = Snipp.Pink),
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(PACK_EMOJIS) { e ->
                        Pill(emoji == e, { emoji = e }, contentPadding = PaddingValues(8.dp)) { Text(e, fontSize = 18.sp) }
                    }
                }
            }
        },
        confirmButton = { GradientButton(if (edit.id == null) stringResource(R.string.create) else stringResource(R.string.save), { onSave(name, emoji) }, enabled = name.isNotBlank(), height = 42.dp) },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Snipp.Muted) } },
    )
}

@Composable
private fun MoveDialog(packs: List<Pack>, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Snipp.Surface, shape = RoundedCornerShape(28.dp),
        title = { Text(stringResource(R.string.move_to_pack)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (packs.isEmpty()) Text(stringResource(R.string.no_packs), color = Snipp.Muted)
                packs.forEach { p ->
                    Pill(false, { onPick(p.id) }, Modifier.fillMaxWidth()) {
                        Text(p.emoji, fontSize = 18.sp)
                        Text(p.name, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Pill(false, { onPick(null) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.no_pack), style = MaterialTheme.typography.labelLarge, color = Snipp.Muted) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Snipp.Muted) } },
    )
}
