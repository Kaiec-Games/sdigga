package com.kaiec.stickerapp.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.CornerPathEffect
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object ImageOps {
    /** Subject bitmaps are rendered at 1.6 px per sticker unit so zooming in stays sharp. */
    const val PX_PER_UNIT = 1.6f
    /** Longest side of the cut-out at scale 1, leaving room for the outline inside 512. */
    const val CONTENT_UNITS = 400f
    /** Transparent padding around the cut-out that the outline / glow / shadow can grow into. */
    const val PAD_UNITS = 40f
    const val MAX_OUTLINE = 28f

    // ---- decoding ----------------------------------------------------------------------------

    fun decode(context: Context, uri: Uri, maxSide: Int = 1280): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val s = min(1f, maxSide.toFloat() / max(w, h))
            if (s < 1f) decoder.setTargetSize((w * s).roundToInt().coerceAtLeast(1), (h * s).roundToInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return (if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, false))
            .apply { density = Bitmap.DENSITY_NONE }
    }

    // ---- masks (ALPHA_8 bitmaps, same size as the source photo) -------------------------------

    /**
     * Photo and masks outlive a change of the screen density (folding, display size setting). Canvas scales bitmaps
     * of another density, which would cut the subject off, so they have none.
     */
    fun newMask(w: Int, h: Int): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8).apply { density = Bitmap.DENSITY_NONE }

    fun maskFromConfidence(buf: FloatBuffer, w: Int, h: Int): Bitmap {
        val mask = newMask(w, h)
        val stride = mask.rowBytes
        val bytes = ByteArray(stride * h)
        buf.rewind()
        for (y in 0 until h) {
            val row = y * stride
            for (x in 0 until w) {
                val c = buf.get()
                // Smoothstep sharpens the soft ML edge a little for crisper cut-outs.
                val t = ((c - 0.3f) / 0.4f).coerceIn(0f, 1f)
                bytes[row + x] = (t * t * (3 - 2 * t) * 255f).roundToInt().toByte()
            }
        }
        mask.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        return mask
    }

    fun shapeMask(w: Int, h: Int, mode: CutMode): Bitmap {
        val mask = newMask(w, h)
        val c = Canvas(mask)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        if (mode == CutMode.FULL || mode == CutMode.AUTO) {
            c.drawColor(Color.BLACK)
            return mask
        }
        val s = min(w, h) * 0.94f
        val l = (w - s) / 2f
        val t = (h - s) / 2f
        when (mode) {
            CutMode.CIRCLE -> c.drawOval(RectF(l, t, l + s, t + s), p)
            CutMode.ROUNDED -> c.drawRoundRect(RectF(l, t, l + s, t + s), s * 0.2f, s * 0.2f, p)
            CutMode.HEART -> c.drawPath(heart(l, t, s), p)
            CutMode.STAR -> {
                p.pathEffect = CornerPathEffect(s * 0.05f)
                c.drawPath(star(l + s / 2, t + s * 0.53f, s * 0.52f), p)
            }
            else -> Unit
        }
        return mask
    }

    private fun heart(l: Float, t: Float, s: Float) = Path().apply {
        fun X(v: Float) = l + v * s
        fun Y(v: Float) = t + v * s
        moveTo(X(0.5f), Y(0.95f))
        cubicTo(X(0.2f), Y(0.72f), X(0f), Y(0.52f), X(0f), Y(0.3f))
        cubicTo(X(0f), Y(0.12f), X(0.14f), Y(0.02f), X(0.28f), Y(0.02f))
        cubicTo(X(0.39f), Y(0.02f), X(0.47f), Y(0.09f), X(0.5f), Y(0.18f))
        cubicTo(X(0.53f), Y(0.09f), X(0.61f), Y(0.02f), X(0.72f), Y(0.02f))
        cubicTo(X(0.86f), Y(0.02f), X(1f), Y(0.12f), X(1f), Y(0.3f))
        cubicTo(X(1f), Y(0.52f), X(0.8f), Y(0.72f), X(0.5f), Y(0.95f))
        close()
    }

    private fun star(cx: Float, cy: Float, r: Float) = Path().apply {
        for (i in 0 until 10) {
            val rr = if (i % 2 == 0) r else r * 0.5f
            val a = -PI / 2 + i * PI / 5
            val x = cx + (rr * cos(a)).toFloat()
            val y = cy + (rr * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun alphaBytes(mask: Bitmap): Pair<ByteArray, Int> {
        val bytes = ByteArray(mask.rowBytes * mask.height)
        mask.copyPixelsToBuffer(ByteBuffer.wrap(bytes))
        return bytes to mask.rowBytes
    }

    fun maskBounds(mask: Bitmap): Rect? {
        val (bytes, stride) = alphaBytes(mask)
        var minX = Int.MAX_VALUE; var minY = Int.MAX_VALUE; var maxX = -1; var maxY = -1
        for (y in 0 until mask.height) {
            val row = y * stride
            for (x in 0 until mask.width) {
                if ((bytes[row + x].toInt() and 0xFF) > 12) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return if (maxX < 0) null else Rect(minX, minY, maxX + 1, maxY + 1)
    }

    /** Fraction of the photo covered by the mask – used to detect "no subject found". */
    fun maskCoverage(mask: Bitmap): Float {
        val (bytes, stride) = alphaBytes(mask)
        var n = 0
        for (y in 0 until mask.height) for (x in 0 until mask.width) if ((bytes[y * stride + x].toInt() and 0xFF) > 127) n++
        return n.toFloat() / (mask.width * mask.height)
    }

    // ---- subject rendering ---------------------------------------------------------------------

    /**
     * Cut the subject out of [source] with [mask], scale it to [CONTENT_UNITS], apply the filter,
     * then add outline + shadow. Result has [PAD_UNITS] of padding on each side.
     */
    fun renderSubject(source: Bitmap, mask: Bitmap?, key: SubjectKey): Bitmap? {
        mask ?: return null
        val b = maskBounds(mask) ?: return null
        val cut = Bitmap.createBitmap(b.width(), b.height(), Bitmap.Config.ARGB_8888)
        Canvas(cut).apply {
            translate(-b.left.toFloat(), -b.top.toFloat())
            drawBitmap(mask, 0f, 0f, maskedPaint(source))
        }
        val k = PX_PER_UNIT
        val f = CONTENT_UNITS * k / max(b.width(), b.height())
        val sw = (b.width() * f).roundToInt().coerceAtLeast(1)
        val sh = (b.height() * f).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(cut, sw, sh, true)
        val filtered = applyFilter(scaled, key.filter)

        val pad = (PAD_UNITS * k).roundToInt()
        val w = sw + 2 * pad
        val h = sh + 2 * pad
        val content = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(content).drawBitmap(filtered, pad.toFloat(), pad.toFloat(), null)

        val body: Bitmap = if (key.outline == OutlineStyle.NONE || key.outlineWidth <= 0.5f) content else {
            val px = IntArray(w * h)
            content.getPixels(px, 0, w, 0, 0, w, h)
            val dist = distanceField(px, w, h)
            val r = key.outlineWidth.coerceAtMost(MAX_OUTLINE) * k
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            when (key.outline) {
                OutlineStyle.SOLID -> fillAlpha(c, ring(dist, w, h, r), key.outlineColor)
                OutlineStyle.DOUBLE -> {
                    val extra = max(3f, key.outlineWidth * 0.35f) * k
                    fillAlpha(c, ring(dist, w, h, r + extra), Swatch.of(if (isLight(key.outlineColor)) 0xFF000000 else 0xFFFFFFFF))
                    fillAlpha(c, ring(dist, w, h, r), key.outlineColor)
                }
                OutlineStyle.GLOW -> {
                    val core = ring(dist, w, h, r * 0.55f)
                    val off = IntArray(2)
                    val glow = core.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(max(4f, r * 0.9f), BlurMaskFilter.Blur.NORMAL) }, off)
                    repeat(2) { fillAlpha(c, glow, key.outlineColor, off[0].toFloat(), off[1].toFloat()) }
                    fillAlpha(c, ring(dist, w, h, max(2f * k, r * 0.18f)), Swatch.White)
                }
                OutlineStyle.NONE -> Unit
            }
            c.drawBitmap(content, 0f, 0f, null)
            out
        }

        if (!key.shadow) return body
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val off = IntArray(2)
        val blur = body.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(7f * k, BlurMaskFilter.Blur.NORMAL) }, off)
        Canvas(result).apply {
            drawBitmap(blur, off[0].toFloat(), off[1] + 5f * k, Paint().apply { color = 0x73000000 })
            drawBitmap(body, 0f, 0f, null)
        }
        return result
    }

    private fun isLight(s: Swatch): Boolean {
        val c = s.first
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) > 150
    }

    /** Draws an ALPHA_8 bitmap filled with a solid colour or gradient. */
    private fun fillAlpha(c: Canvas, alpha: Bitmap, swatch: Swatch, x: Float = 0f, y: Float = 0f) {
        if (!swatch.isGradient) {
            c.drawBitmap(alpha, x, y, Paint(Paint.FILTER_BITMAP_FLAG).apply { color = swatch.first })
            return
        }
        // ALPHA_8 bitmaps act as coverage masks: drawing one with a shader paints the shader through it.
        c.drawBitmap(alpha, x, y, Paint(Paint.FILTER_BITMAP_FLAG).apply {
            shader = LinearGradient(-x, -y, c.width - x, c.height - y, swatch.colors.toIntArray(), null, Shader.TileMode.CLAMP)
        })
    }

    /**
     * Paint that, used to draw an ALPHA_8 [mask], paints [source] through it (the mask acts as coverage).
     * Note: DST_IN with an ALPHA_8 bitmap does NOT work – pixels outside the mask are left untouched.
     */
    fun maskedPaint(source: Bitmap) = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    /** Anti-aliased dilation of the subject by [r] px – the round "die-cut" sticker border. */
    private fun ring(dist: FloatArray, w: Int, h: Int, r: Float): Bitmap {
        val bmp = newMask(w, h)
        val stride = bmp.rowBytes
        val bytes = ByteArray(stride * h)
        for (y in 0 until h) {
            val row = y * w
            val brow = y * stride
            for (x in 0 until w) {
                val a = (r - dist[row + x] + 0.5f).coerceIn(0f, 1f)
                bytes[brow + x] = (a * 255f).roundToInt().toByte()
            }
        }
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        return bmp
    }

    /** Exact Euclidean distance (px) of every pixel to the nearest opaque subject pixel (Felzenszwalb). */
    private fun distanceField(px: IntArray, w: Int, h: Int): FloatArray {
        val inf = 1e12
        val grid = DoubleArray(w * h) { if ((px[it] ushr 24) >= 128) 0.0 else inf }
        val n = max(w, h)
        val f = DoubleArray(n)
        val d = DoubleArray(n)
        val v = IntArray(n)
        val z = DoubleArray(n + 1)
        for (x in 0 until w) {
            for (y in 0 until h) f[y] = grid[y * w + x]
            edt1d(f, h, d, v, z)
            for (y in 0 until h) grid[y * w + x] = d[y]
        }
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) f[x] = grid[row + x]
            edt1d(f, w, d, v, z)
            for (x in 0 until w) grid[row + x] = d[x]
        }
        return FloatArray(w * h) { sqrt(grid[it]).toFloat() }
    }

    private fun edt1d(f: DoubleArray, n: Int, d: DoubleArray, v: IntArray, z: DoubleArray) {
        var k = 0
        v[0] = 0
        z[0] = Double.NEGATIVE_INFINITY
        z[1] = Double.POSITIVE_INFINITY
        for (q in 1 until n) {
            var s: Double
            while (true) {
                val p = v[k]
                s = ((f[q] + q.toDouble() * q) - (f[p] + p.toDouble() * p)) / (2.0 * q - 2.0 * p)
                if (s <= z[k] && k > 0) k-- else break
            }
            if (s <= z[k]) { // k == 0 and still dominated: replace
                v[0] = q; z[0] = Double.NEGATIVE_INFINITY; z[1] = Double.POSITIVE_INFINITY
                continue
            }
            k++
            v[k] = q
            z[k] = s
            z[k + 1] = Double.POSITIVE_INFINITY
        }
        k = 0
        for (q in 0 until n) {
            while (z[k + 1] < q) k++
            val dq = (q - v[k]).toDouble()
            d[q] = dq * dq + f[v[k]]
        }
    }

    // ---- filters -------------------------------------------------------------------------------

    fun applyFilter(src: Bitmap, filter: FilterType): Bitmap {
        colorMatrix(filter)?.let { cm ->
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
            return out
        }
        return when (filter) {
            FilterType.COMIC -> comic(src)
            FilterType.PIXEL -> pixelate(src)
            FilterType.GLITCH -> glitch(src)
            else -> src
        }
    }

    private fun sat(s: Float) = ColorMatrix().apply { setSaturation(s) }
    private fun contrast(c: Float, brightness: Float = 0f): ColorMatrix {
        val t = (1 - c) * 128f + brightness
        return ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f))
    }
    private fun channels(r: Float, g: Float, b: Float, or: Float = 0f, og: Float = 0f, ob: Float = 0f) =
        ColorMatrix(floatArrayOf(r, 0f, 0f, 0f, or, 0f, g, 0f, 0f, og, 0f, 0f, b, 0f, ob, 0f, 0f, 0f, 1f, 0f))
    private fun ColorMatrix.then(next: ColorMatrix) = apply { postConcat(next) }

    /** Maps luminance onto a gradient from [dark] to [light]. */
    private fun duotone(dark: Int, light: Int): ColorMatrix {
        fun row(c1: Int, c2: Int): FloatArray {
            val k = (c2 - c1) / 255f
            return floatArrayOf(0.299f * k, 0.587f * k, 0.114f * k, 0f, c1.toFloat())
        }
        return ColorMatrix(
            row(Color.red(dark), Color.red(light)) + row(Color.green(dark), Color.green(light)) +
                row(Color.blue(dark), Color.blue(light)) + floatArrayOf(0f, 0f, 0f, 1f, 0f)
        )
    }

    private fun colorMatrix(f: FilterType): ColorMatrix? = when (f) {
        FilterType.VIVID -> sat(1.45f).then(contrast(1.08f))
        FilterType.POP -> sat(1.3f).then(contrast(1.35f))
        FilterType.WARM -> channels(1.12f, 1.0f, 0.82f, 12f, 4f, 0f)
        FilterType.COOL -> channels(0.88f, 1.0f, 1.15f, 0f, 4f, 12f)
        FilterType.FADE -> sat(0.65f).then(contrast(0.78f, 18f))
        FilterType.MONO -> sat(0f)
        FilterType.NOIR -> sat(0f).then(contrast(1.6f))
        FilterType.SEPIA -> ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        FilterType.CYBER -> duotone(0xFF2A0A8C.toInt(), 0xFF5CF7FF.toInt())
        FilterType.SUNSET -> duotone(0xFF5B0E91.toInt(), 0xFFFFC15E.toInt())
        FilterType.BUBBLEGUM -> duotone(0xFFD6176E.toInt(), 0xFFFFF0F8.toInt())
        FilterType.INVERT -> ColorMatrix(
            floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)
        )
        else -> null
    }

    /** Posterised colours + dark ink lines, like a comic panel. */
    private fun comic(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h) { val c = px[it]; 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c) }
        val out = IntArray(w * h)
        val levels = 4f
        val hsv = FloatArray(3)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val c = px[i]
            val a = c ushr 24
            if (a == 0) continue
            var edge = 0f
            if (x in 1 until w - 1 && y in 1 until h - 1) {
                val gx = -lum[i - w - 1] - 2 * lum[i - 1] - lum[i + w - 1] + lum[i - w + 1] + 2 * lum[i + 1] + lum[i + w + 1]
                val gy = -lum[i - w - 1] - 2 * lum[i - w] - lum[i - w + 1] + lum[i + w - 1] + 2 * lum[i + w] + lum[i + w + 1]
                edge = sqrt(gx * gx + gy * gy)
            }
            Color.colorToHSV(c, hsv)
            hsv[1] = (hsv[1] * 1.35f).coerceAtMost(1f)
            hsv[2] = ((hsv[2] * levels).roundToInt() / levels).coerceIn(0.12f, 1f)
            var rgb = Color.HSVToColor(hsv)
            if (edge > 140f) rgb = 0xFF141018.toInt()
            out[i] = (a shl 24) or (rgb and 0x00FFFFFF)
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun pixelate(src: Bitmap): Bitmap {
        val block = max(4, max(src.width, src.height) / 36)
        val small = Bitmap.createScaledBitmap(src, max(1, src.width / block), max(1, src.height / block), true)
        val w = small.width
        val h = small.height
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) px[i] = if ((px[i] ushr 24) >= 110) px[i] or (0xFF shl 24) else 0
        val crisp = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        return Bitmap.createScaledBitmap(crisp, src.width, src.height, false)
    }

    /** RGB split. */
    private fun glitch(src: Bitmap): Bitmap {
        val d = max(3f, src.width * 0.025f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
        Canvas(out).apply {
            drawBitmap(src, -d, 0f, Paint().apply { xfermode = add; colorFilter = ColorMatrixColorFilter(channels(1f, 0f, 0f)) })
            drawBitmap(src, d, 0f, Paint().apply { xfermode = add; colorFilter = ColorMatrixColorFilter(channels(0f, 1f, 1f)) })
        }
        return out
    }

    fun filterThumb(source: Bitmap, mask: Bitmap?, size: Int = 160): Bitmap {
        val b = mask?.let { maskBounds(it) } ?: Rect(0, 0, source.width, source.height)
        val f = size.toFloat() / max(b.width(), b.height())
        val w = max(1, (b.width() * f).roundToInt())
        val h = max(1, (b.height() * f).roundToInt())
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            scale(f, f)
            translate(-b.left.toFloat(), -b.top.toFloat())
            if (mask != null) drawBitmap(mask, 0f, 0f, maskedPaint(source))
            else drawBitmap(source, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return out
    }
}
