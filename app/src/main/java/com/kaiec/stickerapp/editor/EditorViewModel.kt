package com.kaiec.stickerapp.editor

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.kaiec.stickerapp.R
import com.kaiec.stickerapp.data.Sticker
import com.kaiec.stickerapp.data.StickerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class Tool(@param:StringRes val label: Int) {
    CUT(R.string.tool_cut), FILTER(R.string.tool_filters), OUTLINE(R.string.tool_outline), TEXT(R.string.text), EMOJI(R.string.tool_emoji)
}
enum class BrushMode { OFF, ERASE, RESTORE }

const val SUBJECT_ID = -1L

data class EditorUi(
    val hasPhoto: Boolean,
    val source: Bitmap? = null,
    /** String resource of what is going on, shown over the canvas. */
    @param:StringRes val busy: Int? = null,
    val doc: EditorDoc = EditorDoc(),
    val subject: Bitmap? = null,
    val rendering: Boolean = false,
    val aiAvailable: Boolean = false,
    val selected: Long? = null,
    val tool: Tool = Tool.CUT,
    val brush: BrushMode = BrushMode.OFF,
    val brushSize: Float = 36f,
    val strokeTick: Int = 0,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val filterThumbs: Map<FilterType, Bitmap> = emptyMap(),
    val saving: Boolean = false,
) {
    val selectedLayer get() = doc.layers.firstOrNull { it.id == selected }
    val isEmpty get() = subject == null && doc.layers.isEmpty()
}

class EditorViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val photoUri: Uri? = handle.get<String>("uri")?.takeIf { it.isNotEmpty() }?.let(Uri::parse)

    private val _ui = MutableStateFlow(EditorUi(hasPhoto = photoUri != null, tool = if (photoUri != null) Tool.CUT else Tool.TEXT))
    val ui: StateFlow<EditorUi> = _ui.asStateFlow()

    /** String resources, so the UI resolves them in the current language. */
    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Fires once for text-only stickers so the UI can open the keyboard straight away. */
    val askForTextOnStart = photoUri == null

    private var aiMask: Bitmap? = null
    private var revCounter = 0
    private val undo = ArrayDeque<EditorDoc>()
    private val redo = ArrayDeque<EditorDoc>()
    private var nextLayerId = 1L
    private var lastTextStyle = TextLayer(0, "")

    init {
        viewModelScope.launch {
            _ui.distinctUntilChangedBy { it.doc.subjectKey() to (it.source != null) }.conflate().collect { s ->
                val src = s.source ?: return@collect
                _ui.update { it.copy(rendering = true) }
                val bmp = withContext(Dispatchers.Default) { ImageOps.renderSubject(src, s.doc.mask, s.doc.subjectKey()) }
                _ui.update { it.copy(subject = bmp, rendering = false) }
            }
        }
        if (photoUri != null) loadPhoto(photoUri)
    }

    private fun loadPhoto(uri: Uri) = viewModelScope.launch {
        _ui.update { it.copy(busy = R.string.loading_photo) }
        val src = runCatching { withContext(Dispatchers.IO) { ImageOps.decode(ctx, uri) } }.getOrElse {
            _ui.update { it.copy(busy = null) }
            _messages.send(R.string.photo_failed)
            return@launch
        }
        _ui.update { it.copy(source = src, busy = R.string.cutting_out) }
        val mask = runCatching {
            Segmenter.cutout(ctx, src) { status -> _ui.update { it.copy(busy = status) } }
        }.getOrNull()
        val usable = mask != null && ImageOps.maskCoverage(mask) > 0.004f
        aiMask = if (usable) mask else null
        val doc = if (usable) {
            EditorDoc(cutMode = CutMode.AUTO, mask = mask, maskRev = ++revCounter)
        } else {
            _messages.send(if (mask == null) R.string.cut_unavailable else R.string.cut_no_subject)
            EditorDoc(cutMode = CutMode.ROUNDED, mask = ImageOps.shapeMask(src.width, src.height, CutMode.ROUNDED), maskRev = ++revCounter)
        }
        _ui.update { it.copy(doc = doc, busy = null, aiAvailable = usable) }
    }

    // ---- history -------------------------------------------------------------------------------

    private fun pushHistory() {
        undo.addLast(_ui.value.doc)
        if (undo.size > 40) undo.removeFirst()
        redo.clear()
        syncHistoryFlags()
    }

    private fun syncHistoryFlags() = _ui.update { it.copy(canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }

    private fun commit(transform: (EditorDoc) -> EditorDoc) {
        pushHistory()
        _ui.update { it.copy(doc = transform(it.doc)) }
    }

    fun undo() {
        val prev = undo.removeLastOrNull() ?: return
        redo.addLast(_ui.value.doc)
        _ui.update { s -> s.copy(doc = prev, selected = s.selected?.takeIf { id -> id == SUBJECT_ID || prev.layers.any { it.id == id } }) }
        syncHistoryFlags()
    }

    fun redo() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(_ui.value.doc)
        _ui.update { it.copy(doc = next) }
        syncHistoryFlags()
    }

    // ---- tools ---------------------------------------------------------------------------------

    fun selectTool(tool: Tool) {
        _ui.update { it.copy(tool = tool, brush = if (tool == Tool.CUT) it.brush else BrushMode.OFF) }
        if (tool == Tool.FILTER) buildFilterThumbs()
    }

    fun setBrush(mode: BrushMode) = _ui.update { it.copy(brush = if (it.brush == mode) BrushMode.OFF else mode, selected = null) }
    fun setBrushSize(size: Float) = _ui.update { it.copy(brushSize = size) }

    fun setCutMode(mode: CutMode) {
        val src = _ui.value.source ?: return
        val mask = if (mode == CutMode.AUTO) aiMask ?: run {
            viewModelScope.launch { _messages.send(R.string.cut_found_nothing) }
            return
        } else ImageOps.shapeMask(src.width, src.height, mode)
        commit { it.copy(cutMode = mode, mask = mask, maskRev = ++revCounter) }
        _ui.update { it.copy(filterThumbs = emptyMap()) }
    }

    fun resetSubjectPosition() = commit {
        it.copy(subjectX = STICKER_SIZE / 2, subjectY = STICKER_SIZE / 2, subjectScale = 1f, subjectRotation = 0f)
    }

    // ---- brush (works in source-photo pixels) -----------------------------------------------------

    private var strokeCanvas: Canvas? = null
    private var lastX = 0f
    private var lastY = 0f
    private val brushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.BLACK
    }

    fun strokeStart(x: Float, y: Float, widthPx: Float) {
        val s = _ui.value
        val mask = s.doc.mask ?: return
        if (s.brush == BrushMode.OFF) return
        pushHistory()
        val copy = mask.copy(Bitmap.Config.ALPHA_8, true)
        strokeCanvas = Canvas(copy)
        brushPaint.strokeWidth = widthPx
        brushPaint.xfermode = if (s.brush == BrushMode.ERASE) PorterDuffXfermode(PorterDuff.Mode.CLEAR) else null
        lastX = x; lastY = y
        strokeCanvas?.drawLine(x, y, x + 0.01f, y, brushPaint)
        // Keep the old maskRev while drawing so the expensive render only runs when the stroke ends.
        _ui.update { it.copy(doc = it.doc.copy(mask = copy), strokeTick = it.strokeTick + 1) }
    }

    fun strokeTo(x: Float, y: Float) {
        val c = strokeCanvas ?: return
        c.drawLine(lastX, lastY, x, y, brushPaint)
        lastX = x; lastY = y
        _ui.update { it.copy(strokeTick = it.strokeTick + 1) }
    }

    fun strokeEnd() {
        strokeCanvas ?: return
        strokeCanvas = null
        _ui.update { it.copy(doc = it.doc.copy(maskRev = ++revCounter), filterThumbs = emptyMap()) }
    }

    /** A second finger landed: this was a zoom, not a stroke. */
    fun strokeCancel() {
        strokeCanvas ?: return
        strokeCanvas = null
        undo()
        redo.clear()
        syncHistoryFlags()
    }

    // ---- selection & gestures (sticker units) ---------------------------------------------------

    /** What a finger landing at x,y should move. Falls back to the photo so it's always draggable. */
    fun gestureTarget(x: Float, y: Float): Long? {
        val s = _ui.value
        s.doc.layers.asReversed().firstOrNull { SceneRenderer.hit(ctx, it, x, y) }?.let { return it.id }
        return if (s.subject != null) SUBJECT_ID else null
    }

    private var gesturePushed = false
    fun gestureStart() { gesturePushed = false }

    fun transform(target: Long, cx: Float, cy: Float, panX: Float, panY: Float, zoom: Float, rotation: Float) {
        if (!gesturePushed) { pushHistory(); gesturePushed = true }
        if (_ui.value.selected != target) _ui.update { it.copy(selected = target) }
        fun move(px: Float, py: Float): Pair<Float, Float> {
            val a = Math.toRadians(rotation.toDouble())
            val dx = (px - cx) * zoom
            val dy = (py - cy) * zoom
            return (cx + (dx * cos(a) - dy * sin(a)).toFloat() + panX) to (cy + (dx * sin(a) + dy * cos(a)).toFloat() + panY)
        }
        _ui.update { s ->
            val d = s.doc
            val nd = if (target == SUBJECT_ID) {
                val newScale = (d.subjectScale * zoom).coerceIn(0.15f, 4f)
                val (nx, ny) = move(d.subjectX, d.subjectY)
                d.copy(subjectX = nx.coerceIn(0f, STICKER_SIZE), subjectY = ny.coerceIn(0f, STICKER_SIZE), subjectScale = newScale, subjectRotation = d.subjectRotation + rotation)
            } else {
                d.copy(layers = d.layers.map { l ->
                    if (l.id != target) l else {
                        val (nx, ny) = move(l.x, l.y)
                        l.copy(x = nx.coerceIn(0f, STICKER_SIZE), y = ny.coerceIn(0f, STICKER_SIZE), scale = (l.scale * zoom).coerceIn(0.2f, 6f), rotation = l.rotation + rotation)
                    }
                })
            }
            s.copy(doc = nd)
        }
    }

    /** Returns the layer to edit if the user tapped an already selected text. */
    fun tap(x: Float, y: Float): TextLayer? {
        val s = _ui.value
        val hit = s.doc.layers.asReversed().firstOrNull { SceneRenderer.hit(ctx, it, x, y) }
        if (hit != null) {
            if (s.selected == hit.id && !hit.isEmoji) return hit
            _ui.update { it.copy(selected = hit.id, tool = if (hit.isEmoji) Tool.EMOJI else Tool.TEXT) }
            return null
        }
        val onSubject = s.subject?.let { SceneRenderer.hitSubject(s.doc, it, x, y) } == true
        _ui.update { it.copy(selected = if (onSubject && it.selected != SUBJECT_ID) SUBJECT_ID else null) }
        return null
    }

    fun deselect() = _ui.update { it.copy(selected = null) }

    // ---- text & emoji --------------------------------------------------------------------------

    fun addText(text: String) {
        if (text.isBlank()) return
        val id = nextLayerId++
        val y = if (_ui.value.subject != null) STICKER_SIZE * 0.84f else STICKER_SIZE / 2
        val layer = lastTextStyle.copy(id = id, text = text.trim(), x = STICKER_SIZE / 2, y = y, scale = if (text.length > 14) 0.75f else 1f, rotation = 0f)
        commit { it.copy(layers = it.layers + layer) }
        _ui.update { it.copy(selected = id, tool = Tool.TEXT) }
    }

    fun addEmoji(emoji: String) {
        val id = nextLayerId++
        val r = Random(id)
        val layer = TextLayer(
            id = id, text = emoji, isEmoji = true,
            x = STICKER_SIZE * (0.3f + r.nextFloat() * 0.4f), y = STICKER_SIZE * (0.25f + r.nextFloat() * 0.3f),
            scale = 0.8f, rotation = r.nextFloat() * 30f - 15f, stroke = null,
        )
        commit { it.copy(layers = it.layers + layer) }
        _ui.update { it.copy(selected = id) }
    }

    fun updateSelected(change: (TextLayer) -> TextLayer) {
        val id = _ui.value.selected ?: return
        commit { d -> d.copy(layers = d.layers.map { if (it.id == id) change(it) else it }) }
        _ui.value.selectedLayer?.takeIf { !it.isEmoji }?.let { lastTextStyle = it }
    }

    fun deleteSelected() {
        val id = _ui.value.selected ?: return
        if (id == SUBJECT_ID) return
        commit { d -> d.copy(layers = d.layers.filterNot { it.id == id }) }
        _ui.update { it.copy(selected = null) }
    }

    fun duplicateSelected() {
        val l = _ui.value.selectedLayer ?: return
        val id = nextLayerId++
        commit { d -> d.copy(layers = d.layers + l.copy(id = id, x = (l.x + 30).coerceAtMost(STICKER_SIZE), y = (l.y + 30).coerceAtMost(STICKER_SIZE))) }
        _ui.update { it.copy(selected = id) }
    }

    fun bringToFront() {
        val l = _ui.value.selectedLayer ?: return
        commit { d -> d.copy(layers = d.layers.filterNot { it.id == l.id } + l) }
    }

    // ---- look ----------------------------------------------------------------------------------

    fun setFilter(f: FilterType) = commit { it.copy(filter = f) }
    fun setOutline(style: OutlineStyle) = commit { it.copy(outline = style) }
    fun setOutlineColor(c: Swatch) = commit { it.copy(outlineColor = c, outline = if (it.outline == OutlineStyle.NONE) OutlineStyle.SOLID else it.outline) }
    fun setShadow(on: Boolean) = commit { it.copy(shadow = on) }

    private var sliding = false
    fun slideOutlineWidth(w: Float) {
        if (!sliding) { pushHistory(); sliding = true }
        _ui.update { it.copy(doc = it.doc.copy(outlineWidth = w)) }
    }
    fun slideEnd() { sliding = false }

    private fun buildFilterThumbs() {
        val s = _ui.value
        val src = s.source ?: return
        if (s.filterThumbs.isNotEmpty()) return
        viewModelScope.launch {
            val thumbs = withContext(Dispatchers.Default) {
                val base = ImageOps.filterThumb(src, s.doc.mask)
                FilterType.entries.associateWith { ImageOps.applyFilter(base, it) }
            }
            _ui.update { it.copy(filterThumbs = thumbs) }
        }
    }

    // ---- save ----------------------------------------------------------------------------------

    fun save(packId: String?, emojis: String, onSaved: (Sticker) -> Unit) {
        val s = _ui.value
        if (s.saving || s.isEmpty) return
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.Default) {
                val subject = s.source?.let { ImageOps.renderSubject(it, s.doc.mask, s.doc.subjectKey()) }
                SceneRenderer.export(ctx, s.doc, subject)
            }
            val sticker = StickerRepository.addSticker(bmp, packId, emojis)
            _ui.update { it.copy(saving = false) }
            onSaved(sticker)
        }
    }
}
