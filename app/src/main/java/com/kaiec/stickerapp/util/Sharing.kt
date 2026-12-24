package com.kaiec.stickerapp.util

import android.content.ClipData
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.kaiec.stickerapp.MainActivity
import com.kaiec.stickerapp.R
import com.kaiec.stickerapp.data.Sticker
import com.kaiec.stickerapp.data.StickerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class Messenger(val label: String, val pkg: String)

object Sharing {
    /** Messengers shown as one-tap buttons when installed (Signal first – it's the main target). */
    val knownMessengers = listOf(
        Messenger("Signal", "org.thoughtcrime.securesms"),
        Messenger("WhatsApp", "com.whatsapp"),
        Messenger("Telegram", "org.telegram.messenger"),
        Messenger("Instagram", "com.instagram.android"),
    )

    fun installedMessengers(context: Context): List<Pair<Messenger, Drawable>> =
        knownMessengers.mapNotNull { m ->
            runCatching {
                context.packageManager.getLaunchIntentForPackage(m.pkg) ?: return@mapNotNull null
                m to context.packageManager.getApplicationIcon(m.pkg)
            }.getOrNull()
        }

    private fun chooser(context: Context, intent: Intent) = Intent.createChooser(intent, context.getString(R.string.send_sticker)).apply {
        // Don't offer Sdigga itself as a target for its own stickers
        putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java)))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun uriFor(context: Context, sticker: Sticker): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", StickerRepository.fileFor(sticker))

    /** Shares stickers as transparent PNGs. With [pkg] the target app opens directly. */
    fun share(context: Context, stickers: List<Sticker>, pkg: String? = null) {
        if (stickers.isEmpty()) return
        val uris = stickers.map { uriFor(context, it) }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }.apply {
            type = "image/png"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("sticker", uris[0]).also { clip ->
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            }
        }
        if (pkg != null) {
            intent.setPackage(pkg)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }.onFailure {
                context.startActivity(chooser(context, intent.setPackage(null)))
            }
        } else {
            context.startActivity(chooser(context, intent))
        }
    }

    /** Saves PNGs into Pictures/Sdigga so they show up in the gallery. */
    suspend fun saveToGallery(context: Context, stickers: List<Sticker>): Int = withContext(Dispatchers.IO) {
        var saved = 0
        stickers.forEach { s ->
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "sdigga_${s.id.take(8)}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Sdigga")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@forEach
            context.contentResolver.openOutputStream(uri)?.use { out ->
                StickerRepository.fileFor(s).inputStream().use { it.copyTo(out) }
                saved++
            }
        }
        saved
    }

    /**
     * Exports a pack to Download/Sdigga/<pack>/ as WebP files that satisfy both WhatsApp (≤100 KB)
     * and Signal (≤300 KB) limits – ready for Signal Desktop's "Create/Upload Sticker Pack".
     */
    suspend fun exportPack(context: Context, packName: String, stickers: List<Sticker>): String = withContext(Dispatchers.IO) {
        val folder = packName.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { context.getString(R.string.pack) }
        val relPath = "${Environment.DIRECTORY_DOWNLOADS}/Sdigga/$folder"
        stickers.forEachIndexed { i, s ->
            val bmp = BitmapFactory.decodeFile(StickerRepository.fileFor(s).path) ?: return@forEachIndexed
            val bytes = compressWebp(bmp, maxBytes = 100 * 1024)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, "sticker_%02d.webp".format(i + 1))
                put(MediaStore.Downloads.MIME_TYPE, "image/webp")
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@forEachIndexed
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        }
        relPath
    }

    private fun compressWebp(bmp: Bitmap, maxBytes: Int): ByteArray {
        // Android 10 only knows WEBP, which is lossy for any quality below 100
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        var quality = 92
        while (true) {
            val out = ByteArrayOutputStream()
            bmp.compress(format, quality, out)
            if (out.size() <= maxBytes || quality <= 30) return out.toByteArray()
            quality -= 8
        }
    }
}
