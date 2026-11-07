package com.kaiec.stickerapp.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.kaiec.stickerapp.R

/** Sticker canvas is 512×512 units – the standard messenger sticker size. */
const val STICKER_SIZE = 512f

enum class CutMode(val label: String, val emoji: String) {
    AUTO("Magic", "🪄"),
    CIRCLE("Circle", "⚪"),
    ROUNDED("Square", "🟪"),
    HEART("Heart", "💖"),
    STAR("Star", "⭐"),
    FULL("Whole", "🖼️"),
}

enum class FilterType(val label: String) {
    NONE("Original"),
    VIVID("Vivid"),
    POP("Pop"),
    WARM("Warm"),
    COOL("Cool"),
    FADE("Fade"),
    MONO("B&W"),
    NOIR("Noir"),
    SEPIA("Retro"),
    CYBER("Cyber"),
    SUNSET("Sunset"),
    BUBBLEGUM("Candy"),
    COMIC("Comic"),
    PIXEL("Pixel"),
    GLITCH("Glitch"),
    INVERT("Invert"),
}

enum class OutlineStyle(val label: String) {
    NONE("None"),
    SOLID("Classic"),
    DOUBLE("Double"),
    GLOW("Neon"),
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

enum class StickerFont(val label: String, val res: Int?) {
    BOLD("Bold", null),
    LUCKIEST("Comic", R.font.luckiest_guy),
    BANGERS("Bang!", R.font.bangers),
    MARKER("Marker", R.font.permanent_marker),
    PACIFICO("Script", R.font.pacifico),
    LOBSTER("Retro", R.font.lobster),
    BUNGEE("Block", R.font.bungee),
    PIXEL("Pixel", R.font.press_start),
    ROUND("Round", R.font.fredoka);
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
