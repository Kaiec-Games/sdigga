package com.kaiec.stickerapp.editor

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FlipToFront
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BorderStyle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kaiec.stickerapp.R
import com.kaiec.stickerapp.data.Sticker
import com.kaiec.stickerapp.ui.barsPadding
import com.kaiec.stickerapp.ui.lowWindow
import com.kaiec.stickerapp.ui.GradientButton
import com.kaiec.stickerapp.ui.Pill
import com.kaiec.stickerapp.ui.Snipp
import com.kaiec.stickerapp.ui.SwatchDot
import com.kaiec.stickerapp.ui.blobBackground
import com.kaiec.stickerapp.ui.bouncyClick
import com.kaiec.stickerapp.ui.checkerboard
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun EditorScreen(vm: EditorViewModel, picking: Boolean = false, onClose: () -> Unit, onSaved: (Sticker, share: Boolean) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<TextLayer?>(null) }
    var addingText by remember { mutableStateOf(vm.askForTextOnStart) }
    var showSave by remember { mutableStateOf(false) }

    var confirmDiscard by remember { mutableStateOf(false) }
    val close = { if (ui.canUndo) confirmDiscard = true else onClose() }
    BackHandler(enabled = !showSave && editing == null && !addingText) { close() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(context.getString(it)) } }

    Box(Modifier.fillMaxSize().blobBackground()) {
        val window = LocalConfiguration.current
        val topBar = @Composable {
            // ---- top bar
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = close) { Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = Color.White) }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = vm::undo, enabled = ui.canUndo) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), tint = if (ui.canUndo) Color.White else Snipp.Faint)
                }
                IconButton(onClick = vm::redo, enabled = ui.canRedo) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo), tint = if (ui.canRedo) Color.White else Snipp.Faint)
                }
                Spacer(Modifier.width(6.dp))
                GradientButton(
                    stringResource(R.string.done), onClick = { vm.deselect(); showSave = true }, icon = Icons.Rounded.Check,
                    enabled = !ui.isEmpty && ui.busy == null, height = 42.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
        }
        val canvas = @Composable { it: Modifier ->
            // ---- canvas
            StickerCanvas(
                ui = ui, vm = vm, onEditText = { editing = it },
                modifier = it.padding(horizontal = 18.dp, vertical = 6.dp).aspectRatio(1f),
            )
        }
        val tools: @Composable ColumnScope.() -> Unit = {
            Text(
                hint(ui)?.let { stringResource(it) } ?: " ", color = Snipp.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp),
            )

            // ---- tool panel
            Box(Modifier.fillMaxWidth().weight(1f)) {
                AnimatedContent(ui.tool, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "tool") { tool ->
                    Column(Modifier.fillMaxSize().padding(top = 6.dp)) {
                        when (tool) {
                            Tool.CUT -> CutPanel(ui, vm)
                            Tool.FILTER -> FilterPanel(ui, vm)
                            Tool.OUTLINE -> OutlinePanel(ui, vm)
                            Tool.TEXT -> TextPanel(ui, vm, onAdd = { addingText = true }, onEdit = { editing = it })
                            Tool.EMOJI -> EmojiPanel(ui, vm)
                        }
                    }
                }
            }
            ToolBar(ui, vm)
        }
        // side by side where there is more width than height, or the canvas would leave no room for the tools
        if (window.screenWidthDp > window.screenHeightDp) Row(Modifier.fillMaxSize().barsPadding()) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { canvas(Modifier) }
            Column(Modifier.weight(1f).fillMaxHeight()) { topBar(); tools() }
        } else Column(Modifier.fillMaxSize().barsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            topBar()
            canvas(if (window.screenWidthDp >= 600) Modifier.widthIn(max = (window.screenHeightDp - 400).dp) else Modifier)
            tools()
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }

    if (addingText || editing != null) {
        TextDialog(
            initial = editing?.text ?: "",
            onDismiss = { addingText = false; editing = null },
            onDone = { text ->
                if (editing != null) vm.updateSelected { it.copy(text = text) } else vm.addText(text)
                addingText = false; editing = null
            },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false }, containerColor = Snipp.Surface, shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_text), color = Snipp.Muted) },
            confirmButton = { GradientButton(stringResource(R.string.discard), onClick = { confirmDiscard = false; onClose() }, height = 42.dp, brush = androidx.compose.ui.graphics.SolidColor(Color(0xFFFF4D6D))) },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.keep_editing), color = Snipp.Muted) } },
        )
    }
    if (showSave) {
        SaveSheet(ui = ui, picking = picking, onDismiss = { showSave = false }, onSave = { packId, emojis, share ->
            vm.save(packId, emojis) { sticker -> showSave = false; onSaved(sticker, share) }
        })
    }
}

@StringRes
private fun hint(ui: EditorUi): Int? = when {
    ui.busy != null -> null
    ui.brush == BrushMode.ERASE -> R.string.hint_erase
    ui.brush == BrushMode.RESTORE -> R.string.hint_restore
    ui.selectedLayer?.isEmoji == false -> R.string.hint_text
    ui.selected != null -> R.string.hint_selected
    else -> R.string.hint_default
}

// ================================================================================================
// Canvas
// ================================================================================================

@Composable
private fun StickerCanvas(ui: EditorUi, vm: EditorViewModel, onEditText: (TextLayer) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val current by rememberUpdatedState(ui)
    val editText by rememberUpdatedState(onEditText)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var viewZoom by remember { mutableFloatStateOf(1f) }
    var viewPan by remember { mutableStateOf(Offset.Zero) }
    var cursor by remember { mutableStateOf<Offset?>(null) }
    val brushing = ui.brush != BrushMode.OFF && ui.source != null
    val maskedPaint = remember(ui.source) { ui.source?.let { ImageOps.maskedPaint(it) } ?: Paint() }

    // Source-photo → screen mapping while brushing
    fun brushScale(): Float {
        val src = current.source ?: return 1f
        return size.width / max(src.width, src.height).toFloat() * viewZoom
    }
    fun brushOrigin(): Offset {
        val src = current.source ?: return Offset.Zero
        val s = brushScale()
        return Offset(size.width / 2f, size.height / 2f) + viewPan - Offset(src.width / 2f * s, src.height / 2f * s)
    }

    Box(modifier.clip(RoundedCornerShape(28.dp)).checkerboard().onSizeChanged { size = it }) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(brushing) {
                if (brushing) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val brushPx = current.brushSize * density.density
                        fun toSrc(p: Offset): Offset = (p - brushOrigin()) / brushScale()
                        val start = toSrc(down.position)
                        vm.strokeStart(start.x, start.y, brushPx / brushScale())
                        cursor = down.position
                        var multi = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2) {
                                if (!multi) { multi = true; vm.strokeCancel(); cursor = null }
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val c = event.calculateCentroid(useCurrent = false)
                                val oldScale = brushScale()
                                val srcPt = (c - brushOrigin()) / oldScale
                                viewZoom = (viewZoom * zoom).coerceIn(1f, 8f)
                                val newScale = brushScale()
                                val src = current.source!!
                                // keep the point under the fingers fixed, then follow the pan
                                val newOrigin = c + pan - srcPt * newScale
                                viewPan = newOrigin - Offset(size.width / 2f, size.height / 2f) + Offset(src.width / 2f * newScale, src.height / 2f * newScale)
                            } else if (!multi) {
                                val p = pressed[0].position
                                val sp = toSrc(p)
                                vm.strokeTo(sp.x, sp.y)
                                cursor = p
                            }
                            event.changes.forEach { it.consume() }
                        }
                        if (!multi) vm.strokeEnd()
                        cursor = null
                    }
                } else {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val u = size.width / STICKER_SIZE
                        val start = down.position / u
                        val target = vm.gestureTarget(start.x, start.y)
                        vm.gestureStart()
                        var pastSlop = false
                        var accPan = Offset.Zero
                        var accZoom = 1f
                        var accRot = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            val zoom = event.calculateZoom()
                            val rot = event.calculateRotation()
                            val pan = event.calculatePan()
                            if (!pastSlop) {
                                accPan += pan; accZoom *= zoom; accRot += rot
                                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                if (accPan.getDistance() > viewConfiguration.touchSlop ||
                                    abs(1 - accZoom) * centroidSize > viewConfiguration.touchSlop ||
                                    abs(accRot) > 4f
                                ) pastSlop = true
                            }
                            if (pastSlop && target != null) {
                                val c = event.calculateCentroid(useCurrent = false) / u
                                vm.transform(target, c.x, c.y, pan.x / u, pan.y / u, zoom, rot)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                        if (!pastSlop) vm.tap(start.x, start.y)?.let(editText)
                    }
                }
            },
        ) {
            if (brushing) {
                val src = ui.source!!
                val mask = ui.doc.mask
                @Suppress("UNUSED_EXPRESSION") ui.strokeTick // redraw on every brush move
                val origin = brushOrigin()
                val s = brushScale()
                drawIntoCanvas { c ->
                    val nc = c.nativeCanvas
                    nc.save()
                    nc.translate(origin.x, origin.y)
                    nc.scale(s, s)
                    nc.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 70 })
                    if (mask != null) nc.drawBitmap(mask, 0f, 0f, maskedPaint)
                    nc.restore()
                }
                cursor?.let {
                    val r = ui.brushSize * density.density / 2
                    drawCircle(Color.Black.copy(alpha = 0.4f), r, it, style = Stroke(4.dp.toPx()))
                    drawCircle(if (ui.brush == BrushMode.ERASE) Snipp.Pink else Snipp.Lime, r, it, style = Stroke(2.dp.toPx()))
                }
            } else {
                val u = size.width / STICKER_SIZE
                drawIntoCanvas { SceneRenderer.draw(it.nativeCanvas, context, ui.doc, ui.subject, u) }
                drawSelection(ui, context, u)
            }
        }
        if (ui.rendering && ui.subject == null && ui.busy == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(36.dp), color = Snipp.Pink, strokeWidth = 3.dp)
        }
        if (ui.busy != null) BusyOverlay(stringResource(ui.busy))
        if (brushing && viewZoom > 1.01f) {
            Pill(false, onClick = { viewZoom = 1f; viewPan = Offset.Zero }, Modifier.align(Alignment.TopEnd).padding(10.dp)) {
                Text(stringResource(R.string.fit), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun DrawScope.drawSelection(ui: EditorUi, context: android.content.Context, u: Float) {
    val sel = ui.selected ?: return
    val (rect, cx, cy, scale, rotation) = if (sel == SUBJECT_ID) {
        val subject = ui.subject ?: return
        val pad = ImageOps.PAD_UNITS * ImageOps.PX_PER_UNIT
        val w = (subject.width - 2 * pad) / ImageOps.PX_PER_UNIT
        val h = (subject.height - 2 * pad) / ImageOps.PX_PER_UNIT
        Sel(android.graphics.RectF(-w / 2, -h / 2, w / 2, h / 2), ui.doc.subjectX, ui.doc.subjectY, ui.doc.subjectScale, ui.doc.subjectRotation)
    } else {
        val l = ui.selectedLayer ?: return
        Sel(SceneRenderer.localBounds(context, l), l.x, l.y, l.scale, l.rotation)
    }
    val inset = 8f / scale
    val corners = listOf(
        rect.left - inset to rect.top - inset, rect.right + inset to rect.top - inset,
        rect.right + inset to rect.bottom + inset, rect.left - inset to rect.bottom + inset,
    ).map { (x, y) ->
        val a = Math.toRadians(rotation.toDouble())
        val rx = (x * scale * cos(a) - y * scale * sin(a)).toFloat() + cx
        val ry = (x * scale * sin(a) + y * scale * cos(a)).toFloat() + cy
        Offset(rx * u, ry * u)
    }
    val path = Path().apply {
        moveTo(corners[0].x, corners[0].y)
        corners.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    drawPath(path, Color.Black.copy(alpha = 0.35f), style = Stroke(4.dp.toPx()))
    drawPath(path, Color.White, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))))
    corners.forEach { drawCircle(Snipp.Pink, 5.dp.toPx(), it); drawCircle(Color.White, 2.5.dp.toPx(), it) }
}

private data class Sel(val r: android.graphics.RectF, val x: Float, val y: Float, val s: Float, val rot: Float)

@Composable
private fun BusyOverlay(text: String) {
    val t = rememberInfiniteTransition(label = "busy")
    val angle by t.animateFloat(-18f, 18f, infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse), label = "snip")
    Box(Modifier.fillMaxSize().background(Snipp.Bg.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("✂️", fontSize = 56.sp, modifier = Modifier.rotate(angle))
            Spacer(Modifier.height(12.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
    }
}

// ================================================================================================
// Tool panels
// ================================================================================================

@Composable
private fun ToolBar(ui: EditorUi, vm: EditorViewModel) {
    val tools = if (ui.hasPhoto) Tool.entries else listOf(Tool.TEXT, Tool.EMOJI)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(26.dp)).background(Snipp.Surface).padding(6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        tools.forEach { tool ->
            val selected = ui.tool == tool
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(if (selected) Snipp.Surface3 else Color.Transparent)
                    .bouncyClick { vm.selectTool(tool) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(if (selected) Snipp.brand else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))),
                    contentAlignment = Alignment.Center,
                ) { Icon(tool.icon(), null, tint = if (selected) Color.White else Snipp.Muted, modifier = Modifier.size(18.dp)) }
                Text(stringResource(tool.label), style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White else Snipp.Muted)
            }
        }
    }
}

private fun Tool.icon(): ImageVector = when (this) {
    Tool.CUT -> Icons.Rounded.ContentCut
    Tool.FILTER -> Icons.Rounded.AutoAwesome
    Tool.OUTLINE -> Icons.Rounded.BorderStyle
    Tool.TEXT -> Icons.Rounded.TextFields
    Tool.EMOJI -> Icons.Rounded.EmojiEmotions
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = Snipp.Muted, modifier = Modifier.padding(start = 20.dp, bottom = 6.dp, top = 4.dp))
}

@Composable
private fun CutPanel(ui: EditorUi, vm: EditorViewModel) {
    SectionLabel(stringResource(R.string.cut_shape))
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(CutMode.entries) { mode ->
            Pill(
                selected = ui.doc.cutMode == mode, onClick = { vm.setCutMode(mode) },
                enabled = mode != CutMode.AUTO || ui.aiAvailable, filled = mode == CutMode.AUTO && ui.doc.cutMode == mode,
            ) {
                Text(mode.emoji, fontSize = 16.sp)
                Text(stringResource(mode.label), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    SectionLabel(stringResource(R.string.touch_up))
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(ui.brush == BrushMode.ERASE, onClick = { vm.setBrush(BrushMode.ERASE) }) {
            Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(18.dp), tint = Snipp.Pink)
            Text(stringResource(R.string.erase), style = MaterialTheme.typography.labelLarge)
        }
        Pill(ui.brush == BrushMode.RESTORE, onClick = { vm.setBrush(BrushMode.RESTORE) }) {
            Icon(Icons.Rounded.Healing, null, Modifier.size(18.dp), tint = Snipp.Lime)
            Text(stringResource(R.string.restore), style = MaterialTheme.typography.labelLarge)
        }
        if (ui.brush == BrushMode.OFF) {
            Pill(false, onClick = vm::resetSubjectPosition) {
                Icon(Icons.Rounded.CenterFocusStrong, null, Modifier.size(18.dp), tint = Snipp.Cyan)
                Text(stringResource(R.string.center), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (ui.brush != BrushMode.OFF) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.brush), style = MaterialTheme.typography.labelMedium, color = Snipp.Muted)
            Slider(
                ui.brushSize, vm::setBrushSize, valueRange = 10f..90f, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Snipp.Pink, inactiveTrackColor = Snipp.Surface3),
            )
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size((ui.brushSize / 3).dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}

@Composable
private fun FilterPanel(ui: EditorUi, vm: EditorViewModel) {
    SectionLabel(stringResource(R.string.tool_filters))
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(FilterType.entries) { f ->
            val selected = ui.doc.filter == f
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bouncyClick { vm.setFilter(f) }) {
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(20.dp))
                        .border(if (selected) 3.dp else 0.dp, if (selected) Snipp.brand else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)), RoundedCornerShape(20.dp))
                        .checkerboard(8.dp).padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val thumb = ui.filterThumbs[f]
                    if (thumb != null) Image(thumb.asImageBitmap(), stringResource(f.label), Modifier.fillMaxSize())
                    else CircularProgressIndicator(Modifier.size(20.dp), color = Snipp.Muted, strokeWidth = 2.dp)
                }
                Text(stringResource(f.label), style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else Snipp.Muted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun OutlinePanel(ui: EditorUi, vm: EditorViewModel) {
    val d = ui.doc
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlineStyle.entries.forEach { s ->
            Pill(d.outline == s, onClick = { vm.setOutline(s) }) { Text(stringResource(s.label), style = MaterialTheme.typography.labelLarge) }
        }
        Pill(d.shadow, onClick = { vm.setShadow(!d.shadow) }, filled = d.shadow) { Text(stringResource(R.string.shadow), style = MaterialTheme.typography.labelLarge) }
    }
    Spacer(Modifier.height(6.dp))
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp)) {
        items(Swatch.palette) { s -> SwatchDot(s, d.outlineColor == s && d.outline != OutlineStyle.NONE, onClick = { vm.setOutlineColor(s) }) }
    }
    Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.thickness), style = MaterialTheme.typography.labelMedium, color = Snipp.Muted)
        Slider(
            d.outlineWidth, vm::slideOutlineWidth, onValueChangeFinished = vm::slideEnd, valueRange = 3f..ImageOps.MAX_OUTLINE,
            enabled = d.outline != OutlineStyle.NONE, modifier = Modifier.weight(1f).padding(start = 12.dp),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Snipp.Pink, inactiveTrackColor = Snipp.Surface3),
        )
    }
}

@Composable
private fun TextPanel(ui: EditorUi, vm: EditorViewModel, onAdd: () -> Unit, onEdit: (TextLayer) -> Unit) {
    val layer = ui.selectedLayer?.takeIf { !it.isEmoji }
    if (layer == null) {
        Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GradientButton(stringResource(R.string.add_text), onClick = onAdd, icon = Icons.Rounded.Add, height = 52.dp)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.text_teaser), color = Snipp.Muted, style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(StickerFont.entries) { f ->
            val family = remember(f) { f.res?.let { FontFamily(Font(it)) } ?: FontFamily.Default }
            Pill(layer.font == f, onClick = { vm.updateSelected { it.copy(font = f) } }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                Text(stringResource(f.label), fontFamily = family, fontWeight = if (f == StickerFont.BOLD) FontWeight.Bold else null, fontSize = if (f == StickerFont.PIXEL) 10.sp else 16.sp)
            }
        }
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        item { Text(stringResource(R.string.fill), style = MaterialTheme.typography.labelMedium, color = Snipp.Muted, modifier = Modifier.padding(horizontal = 6.dp)) }
        items(Swatch.palette) { s -> SwatchDot(s, layer.fill == s, onClick = { vm.updateSelected { it.copy(fill = s) } }, size = 28.dp) }
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        item { Text(stringResource(R.string.edge), style = MaterialTheme.typography.labelMedium, color = Snipp.Muted, modifier = Modifier.padding(horizontal = 6.dp)) }
        item { SwatchDot(null, layer.stroke == null, onClick = { vm.updateSelected { it.copy(stroke = null) } }, size = 28.dp) }
        items(Swatch.palette) { s -> SwatchDot(s, layer.stroke == s, onClick = { vm.updateSelected { it.copy(stroke = s) } }, size = 28.dp) }
    }
    LayerActions(vm, onEdit = { onEdit(layer) }, onAdd = onAdd)
}

@Composable
private fun LayerActions(vm: EditorViewModel, onEdit: (() -> Unit)?, onAdd: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onEdit != null) SmallAction(Icons.Rounded.Edit, stringResource(R.string.edit), onEdit)
        SmallAction(Icons.Rounded.ContentCopy, stringResource(R.string.copy), vm::duplicateSelected)
        SmallAction(Icons.Rounded.FlipToFront, stringResource(R.string.to_front), vm::bringToFront)
        SmallAction(Icons.Rounded.Delete, stringResource(R.string.delete), vm::deleteSelected, tint = Color(0xFFFF5C7A))
        if (onAdd != null) SmallAction(Icons.Rounded.Add, stringResource(R.string.new_layer), onAdd)
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = Color.White) {
    Pill(false, onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = tint)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

private val EMOJIS = listOf(
    "😂", "🤣", "😭", "🥹", "😍", "🥰", "😘", "😎", "🤩", "🥳", "😜", "🤪", "😏", "🙄", "😤", "😡",
    "🤯", "😱", "🫠", "🤡", "💀", "👻", "👽", "🤖", "💩", "🔥", "✨", "💯", "💖", "💜", "💙", "💚",
    "💛", "🧡", "🖤", "🤍", "💔", "❤️‍🔥", "👑", "💅", "🙏", "👍", "👎", "👏", "🙌", "✌️", "🤞", "🫶",
    "👀", "🧠", "💪", "🎉", "🎈", "🎂", "🍕", "🍟", "🍔", "🌮", "🍩", "🍦", "🧋", "☕", "🍿", "⚽",
    "🏀", "🎮", "🎧", "🎵", "📸", "💸", "🌈", "⭐", "🌟", "💫", "☀️", "🌙", "⚡", "❄️", "🌸", "🌻",
    "🍀", "🦄", "🐶", "🐱", "🐸", "🙈", "🦋", "💬", "💤", "❗", "❓", "‼️", "🆒", "💥", "💦", "🫧",
)

@Composable
private fun EmojiPanel(ui: EditorUi, vm: EditorViewModel) {
    if (ui.selectedLayer?.isEmoji == true) LayerActions(vm, onEdit = null, onAdd = null)
    LazyVerticalGrid(
        GridCells.Adaptive(46.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(EMOJIS) { e ->
            Box(Modifier.size(46.dp).bouncyClick { vm.addEmoji(e) }, contentAlignment = Alignment.Center) {
                Text(e, fontSize = 28.sp)
            }
        }
    }
}

// ================================================================================================
// Dialogs
// ================================================================================================

@Composable
private fun TextDialog(initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // held sideways, the keyboard leaves just enough room for one line, with the button inside
    val low = lowWindow()
    val done = { if (text.isNotBlank()) onDone(text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Snipp.Surface,
        shape = RoundedCornerShape(28.dp),
        title = if (low) null else ({ Text(if (initial.isEmpty()) stringResource(R.string.add_text) else stringResource(R.string.edit_text), style = MaterialTheme.typography.titleLarge) }),
        text = {
            Column(if (low) Modifier else Modifier.imePadding()) {
                OutlinedTextField(
                    text, { text = it }, modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text(stringResource(R.string.text_placeholder)) }, maxLines = if (low) 1 else 3, singleLine = low,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (low) ImeAction.Done else ImeAction.Default),
                    keyboardActions = KeyboardActions(onDone = { done() }),
                    trailingIcon = if (low) ({ IconButton(onClick = done, enabled = text.isNotBlank()) { Icon(Icons.Rounded.Check, stringResource(R.string.done)) } }) else null,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Snipp.Pink, cursorColor = Snipp.Pink),
                )
                if (initial.isEmpty() && !low) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        stringArrayResource(R.array.captions).forEach { c -> Pill(false, onClick = { onDone(c) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) { Text(c, style = MaterialTheme.typography.labelMedium) } }
                    }
                }
            }
        },
        confirmButton = { if (!low) GradientButton(if (initial.isEmpty()) stringResource(R.string.add) else stringResource(R.string.done), onClick = { onDone(text) }, enabled = text.isNotBlank(), height = 42.dp) },
        dismissButton = if (low) null else ({ TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Snipp.Muted) } }),
    )
}
