package com.kaiec.stickerapp.editor

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kaiec.stickerapp.R
import com.kaiec.stickerapp.data.StickerRepository
import com.kaiec.stickerapp.ui.EMOJI_QUICK
import com.kaiec.stickerapp.ui.GradientButton
import com.kaiec.stickerapp.ui.Pill
import com.kaiec.stickerapp.ui.Snipp
import com.kaiec.stickerapp.ui.checkerboard
import kotlinx.coroutines.launch

/** Last pack used, so a series of stickers lands in the same pack without extra taps. */
private var lastPackId: String? = null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveSheet(ui: EditorUi, picking: Boolean, onDismiss: () -> Unit, onSave: (packId: String?, emojis: String, share: Boolean) -> Unit) {
    val context = LocalContext.current
    val library by StickerRepository.library.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var packId by remember { mutableStateOf(lastPackId?.takeIf { id -> library.packs.any { it.id == id } }) }
    val emojis = remember { mutableStateListOf<String>() }
    var newPackName by remember { mutableStateOf<String?>(null) }
    val preview = remember(ui.doc, ui.subject) { SceneRenderer.export(context, ui.doc, ui.subject) }

    fun save(share: Boolean) {
        lastPackId = packId
        onSave(packId, emojis.joinToString(""), share)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Snipp.Surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(150.dp).clip(RoundedCornerShape(28.dp)).checkerboard(10.dp)) {
                    Image(preview.asImageBitmap(), stringResource(R.string.preview), Modifier.padding(6.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.pack), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Pill(packId == null, onClick = { packId = null }) { Text(stringResource(R.string.no_pack), style = MaterialTheme.typography.labelLarge) } }
                items(library.packs, key = { it.id }) { p ->
                    Pill(packId == p.id, onClick = { packId = p.id }) {
                        Text(p.emoji, fontSize = 16.sp)
                        Text(p.name, style = MaterialTheme.typography.labelLarge)
                    }
                }
                item {
                    Pill(false, onClick = { newPackName = "" }) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.new_pack), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            newPackName?.let { name ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        name, { newPackName = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text(stringResource(R.string.pack_name)) },
                        shape = RoundedCornerShape(18.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Snipp.Pink, cursorColor = Snipp.Pink),
                    )
                    Spacer(Modifier.size(8.dp))
                    GradientButton(stringResource(R.string.create), enabled = name.isNotBlank(), height = 44.dp, onClick = {
                        scope.launch {
                            val p = StickerRepository.createPack(name, emojis.firstOrNull() ?: "✨")
                            packId = p.id
                            newPackName = null
                        }
                    })
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.emoji_tags), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp))
            Text(stringResource(R.string.emoji_tags_hint), style = MaterialTheme.typography.bodySmall, color = Snipp.Muted, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EMOJI_QUICK) { e ->
                    val on = e in emojis
                    Pill(on, onClick = { if (on) emojis.remove(e) else if (emojis.size < 3) emojis.add(e) }, contentPadding = PaddingValues(10.dp)) {
                        Text(e, fontSize = 20.sp)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (picking) GradientButton(stringResource(R.string.save_use), onClick = { save(false) }, icon = Icons.Rounded.Download, enabled = !ui.saving, modifier = Modifier.weight(1f), height = 54.dp)
                else GradientButton(
                    stringResource(R.string.save), onClick = { save(false) }, icon = Icons.Rounded.Download, enabled = !ui.saving,
                    brush = androidx.compose.ui.graphics.SolidColor(Snipp.Surface3), modifier = Modifier.weight(1f), height = 54.dp,
                )
                if (!picking) GradientButton(stringResource(R.string.save_send), onClick = { save(true) }, icon = Icons.AutoMirrored.Rounded.Send, enabled = !ui.saving, modifier = Modifier.weight(1.3f), height = 54.dp)
            }
        }
    }
}
