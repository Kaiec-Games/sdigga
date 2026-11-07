package com.kaiec.stickerapp.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Draws a sticker scene. The same code renders the live editor preview and the exported 512×512 file,
 * so what you see is exactly what you share.
 */
object SceneRenderer {
    private const val TEXT_SIZE = 64f
    private const val EMOJI_SIZE = 120f
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun draw(canvas: Canvas, context: Context, doc: EditorDoc, subject: Bitmap?, scale: Float) {
        canvas.save()
        canvas.scale(scale, scale)
        if (subject != null) canvas.drawBitmap(subject, subjectMatrix(doc, subject), bitmapPaint)
        doc.layers.forEach { drawLayer(canvas, context, it) }
        canvas.restore()
    }

    fun export(context: Context, doc: EditorDoc, subject: Bitmap?): Bitmap {
        val size = STICKER_SIZE.toInt()
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        draw(Canvas(out), context, doc, subject, 1f)
        return out
    }

    /** Maps subject bitmap pixels to sticker units. */
    fun subjectMatrix(doc: EditorDoc, subject: Bitmap) = Matrix().apply {
        postTranslate(-subject.width / 2f, -subject.height / 2f)
        val s = doc.subjectScale / ImageOps.PX_PER_UNIT
        postScale(s, s)
        postRotate(doc.subjectRotation)
        postTranslate(doc.subjectX, doc.subjectY)
    }

    // ---- text & emoji ------------------------------------------------------------------------

    private fun basePaint(context: Context, layer: TextLayer) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = if (layer.isEmoji) EMOJI_SIZE else TEXT_SIZE
        typeface = if (layer.isEmoji) null else Fonts.get(context, layer.font)
        textAlign = Paint.Align.CENTER
    }

    private fun lines(layer: TextLayer) = layer.text.split('\n').ifEmpty { listOf("") }

    /** Bounds of the layer in its own (unrotated, unscaled) space, centred on 0,0. */
    fun localBounds(context: Context, layer: TextLayer): RectF {
        val p = basePaint(context, layer)
        val fm = p.fontMetrics
        val lh = fm.descent - fm.ascent
        val ls = lines(layer)
        val w = ls.maxOf { p.measureText(it) } + if (layer.stroke != null && !layer.isEmoji) p.textSize * 0.2f else 0f
        val h = lh * ls.size
        return RectF(-w / 2, -h / 2, w / 2, h / 2)
    }

    private fun drawLayer(canvas: Canvas, context: Context, layer: TextLayer) {
        val fill = basePaint(context, layer)
        val fm = fill.fontMetrics
        val lh = fm.descent - fm.ascent
        val ls = lines(layer)
        val w = max(1f, ls.maxOf { fill.measureText(it) })
        if (!layer.isEmoji) {
            if (layer.fill.isGradient) {
                fill.shader = LinearGradient(-w / 2, 0f, w / 2, 0f, layer.fill.colors.toIntArray(), null, Shader.TileMode.CLAMP)
            } else fill.color = layer.fill.first
        }
        val stroke = if (layer.stroke == null || layer.isEmoji) null else basePaint(context, layer).apply {
            style = Paint.Style.STROKE
            strokeWidth = textSize * 0.2f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            if (layer.stroke.isGradient) {
                shader = LinearGradient(-w / 2, 0f, w / 2, 0f, layer.stroke.colors.toIntArray(), null, Shader.TileMode.CLAMP)
            } else color = layer.stroke.first
        }
        canvas.save()
        canvas.translate(layer.x, layer.y)
        canvas.rotate(layer.rotation)
        canvas.scale(layer.scale, layer.scale)
        var baseline = -lh * ls.size / 2f - fm.ascent
        for (line in ls) {
            stroke?.let { canvas.drawText(line, 0f, baseline, it) }
            canvas.drawText(line, 0f, baseline, fill)
            baseline += lh
        }
        canvas.restore()
    }

    /** True if the sticker-space point lies on the layer (with a little touch slack). */
    fun hit(context: Context, layer: TextLayer, x: Float, y: Float, slack: Float = 14f): Boolean =
        localContains(localBounds(context, layer), layer.x, layer.y, layer.scale, layer.rotation, x, y, slack)

    fun hitSubject(doc: EditorDoc, subject: Bitmap, x: Float, y: Float): Boolean {
        val pad = ImageOps.PAD_UNITS * ImageOps.PX_PER_UNIT
        val w = (subject.width - 2 * pad) / ImageOps.PX_PER_UNIT
        val h = (subject.height - 2 * pad) / ImageOps.PX_PER_UNIT
        return localContains(RectF(-w / 2, -h / 2, w / 2, h / 2), doc.subjectX, doc.subjectY, doc.subjectScale, doc.subjectRotation, x, y, 0f)
    }

    private fun localContains(r: RectF, cx: Float, cy: Float, scale: Float, rotDeg: Float, x: Float, y: Float, slack: Float): Boolean {
        val a = Math.toRadians(-rotDeg.toDouble())
        val dx = x - cx
        val dy = y - cy
        val lx = (dx * cos(a) - dy * sin(a)).toFloat() / scale
        val ly = (dx * sin(a) + dy * cos(a)).toFloat() / scale
        val s = slack / scale
        return lx >= r.left - s && lx <= r.right + s && ly >= r.top - s && ly <= r.bottom + s
    }
}
