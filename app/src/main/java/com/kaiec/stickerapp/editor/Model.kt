package com.kaiec.stickerapp.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import com.kaiec.stickerapp.R

/** Sticker canvas is 512×512 units – the standard messenger sticker size. */
const val STICKER_SIZE = 512f

enum class CutMode(@param:StringRes val label: Int, val emoji: String) {
    AUTO(R.string.cut_auto, "🪄"),
    CIRCLE(R.string.cut_circle, "⚪"),
    ROUNDED(R.string.cut_square, "🟪"),
    HEART(R.string.cut_heart, "💖"),
    STAR(R.string.cut_star, "⭐"),
    FULL(R.string.cut_whole, "🖼️"),
}

enum class FilterType(@param:StringRes val label: Int) {
    NONE(R.string.filter_original),
    VIVID(R.string.filter_vivid),
    POP(R.string.filter_pop),
    WARM(R.string.filter_warm),
    COOL(R.string.filter_cool),
    FADE(R.string.filter_fade),
    MONO(R.string.filter_mono),
    NOIR(R.string.filter_noir),
    SEPIA(R.string.filter_retro),
    CYBER(R.string.filter_cyber),
    SUNSET(R.string.filter_sunset),
    BUBBLEGUM(R.string.filter_candy),
    COMIC(R.string.filter_comic),
    PIXEL(R.string.filter_pixel),
    GLITCH(R.string.filter_glitch),
    INVERT(R.string.filter_invert),
}

enum class OutlineStyle(@param:StringRes val label: Int) {
    NONE(R.string.outline_none),
    SOLID(R.string.outline_classic),
    DOUBLE(R.string.outline_double),
    GLOW(R.string.outline_neon),
}

/** A colour or a gradient (more than one colour). */
data class Swatch(val colors: List<Int>) {
    val isGradient get() = colors.size > 1
    val first get() = colors.first()

    companion object {
        fun of(vararg c: Long) = Swatch(c.map { it.toInt() })
        val White = of(0xFFFFFFFF)
        val Black = of(0xFF000000)
        val palette = listOf(
            White, Black,
            of(0xFFFF4FA3), of(0xFF8B5CF6), of(0xFF2EE6F5), of(0xFFC6FF4A),
            of(0xFFFFD84D), of(0xFFFF8A3D), of(0xFFFF3B5C), of(0xFF3D7BFF),
            // gradients
            of(0xFFFF3B5C, 0xFFFF8A3D, 0xFFFFD84D, 0xFF5CFF7A, 0xFF2EE6F5, 0xFF3D7BFF, 0xFF8B5CF6), // rainbow
            of(0xFF7CF7FF, 0xFFFF9BF5, 0xFFE8FF9B, 0xFF9BB4FF), // holo
            of(0xFFFF4FA3, 0xFFFF8A3D, 0xFFFFD84D), // sunset
            of(0xFF2EE6F5, 0xFF3D7BFF, 0xFF8B5CF6), // ocean
            of(0xFFC6FF4A, 0xFF2EE6F5), // acid
        )
    }
}

enum class StickerFont(@param:StringRes val label: Int, val res: Int?) {
    BOLD(R.string.font_bold, null),
    LUCKIEST(R.string.font_comic, R.font.luckiest_guy),
    BANGERS(R.string.font_bang, R.font.bangers),
    MARKER(R.string.font_marker, R.font.permanent_marker),
    PACIFICO(R.string.font_script, R.font.pacifico),
    LOBSTER(R.string.font_retro, R.font.lobster),
    BUNGEE(R.string.font_block, R.font.bungee),
    PIXEL(R.string.font_pixel, R.font.press_start),
    ROUND(R.string.font_round, R.font.fredoka);
}

object Fonts {
    private val cache = HashMap<StickerFont, Typeface>()
    fun get(context: Context, font: StickerFont): Typeface = cache.getOrPut(font) {
        font.res?.let { runCatching { ResourcesCompat.getFont(context, it) }.getOrNull() }
            ?.let { if (font == StickerFont.ROUND) Typeface.create(it, 600, false) else it }
            ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
}

/** A caption or an emoji placed on the sticker. Position is the centre in sticker units. */
data class TextLayer(
    val id: Long,
    val text: String,
    val isEmoji: Boolean = false,
    val font: StickerFont = StickerFont.LUCKIEST,
    val fill: Swatch = Swatch.White,
    val stroke: Swatch? = Swatch.Black,
    val x: Float = STICKER_SIZE / 2,
    val y: Float = STICKER_SIZE * 0.82f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
)

/** Everything the user decided about one sticker. Bitmaps are treated as immutable snapshots. */
data class EditorDoc(
    val cutMode: CutMode = CutMode.AUTO,
    val mask: Bitmap? = null,
    /** Bumped whenever [mask] is replaced; used instead of bitmap identity to trigger re-rendering. */
    val maskRev: Int = 0,
    val filter: FilterType = FilterType.NONE,
    val outline: OutlineStyle = OutlineStyle.SOLID,
    val outlineColor: Swatch = Swatch.White,
    val outlineWidth: Float = 12f,
    val shadow: Boolean = true,
    val subjectX: Float = STICKER_SIZE / 2,
    val subjectY: Float = STICKER_SIZE / 2,
    val subjectScale: Float = 1f,
    val subjectRotation: Float = 0f,
    val layers: List<TextLayer> = emptyList(),
)

/** Inputs that require re-rendering the (expensive) subject cut-out. */
data class SubjectKey(
    val maskRev: Int,
    val filter: FilterType,
    val outline: OutlineStyle,
    val outlineColor: Swatch,
    val outlineWidth: Float,
    val shadow: Boolean,
)

fun EditorDoc.subjectKey() = SubjectKey(maskRev, filter, outline, outlineColor, outlineWidth, shadow)
