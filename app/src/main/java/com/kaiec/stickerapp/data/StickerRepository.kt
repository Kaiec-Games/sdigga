package com.kaiec.stickerapp.data

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Sticker(
    val id: String,
    val packId: String?,
    val emojis: String,
    val createdAt: Long,
    val favorite: Boolean = false,
    val lastUsedAt: Long = 0L,
    val useCount: Int = 0,
)

data class Pack(
    val id: String,
    val name: String,
    val emoji: String,
    val createdAt: Long,
)

data class Library(
    val packs: List<Pack> = emptyList(),
    val stickers: List<Sticker> = emptyList(),
    val loaded: Boolean = false,
)

/**
 * Stores stickers as 512×512 transparent PNGs in app storage plus one small JSON index.
 * Everything stays on the device.
 */
object StickerRepository {
    private lateinit var dir: File
    private lateinit var indexFile: File
    private val mutex = Mutex()
    private val _library = MutableStateFlow(Library())
    val library: StateFlow<Library> = _library.asStateFlow()

    fun init(context: Context) {
        dir = File(context.filesDir, "stickers").apply { mkdirs() }
        indexFile = File(context.filesDir, "library.json")
        _library.value = load()
    }

    fun fileFor(sticker: Sticker) = File(dir, "${sticker.id}.png")

    suspend fun addSticker(bitmap: Bitmap, packId: String?, emojis: String): Sticker =
        withContext(Dispatchers.IO) {
            val sticker = Sticker(
                id = UUID.randomUUID().toString(),
                packId = packId,
                emojis = emojis,
                createdAt = System.currentTimeMillis(),
            )
            fileFor(sticker).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            mutate { it.copy(stickers = listOf(sticker) + it.stickers) }
            sticker
        }

    suspend fun createPack(name: String, emoji: String): Pack {
        val pack = Pack(UUID.randomUUID().toString(), name.trim().ifEmpty { "My pack" }, emoji, System.currentTimeMillis())
        mutate { it.copy(packs = it.packs + pack) }
        return pack
    }

    suspend fun updatePack(id: String, name: String, emoji: String) = mutate { lib ->
        lib.copy(packs = lib.packs.map { if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }, emoji = emoji) else it })
    }

    /** Deletes the pack; its stickers stay in the library (unsorted) unless [withStickers]. */
    suspend fun deletePack(id: String, withStickers: Boolean) {
        val doomed = if (withStickers) _library.value.stickers.filter { it.packId == id }.map { it.id }.toSet() else emptySet()
        mutate { lib ->
            lib.copy(
                packs = lib.packs.filterNot { it.id == id },
                stickers = lib.stickers.filterNot { it.id in doomed }.map { if (it.packId == id) it.copy(packId = null) else it },
            )
        }
        deleteFiles(doomed)
    }

    suspend fun setFavorite(ids: Set<String>, favorite: Boolean) = mutate { lib ->
        lib.copy(stickers = lib.stickers.map { if (it.id in ids) it.copy(favorite = favorite) else it })
    }

    suspend fun moveToPack(ids: Set<String>, packId: String?) = mutate { lib ->
        lib.copy(stickers = lib.stickers.map { if (it.id in ids) it.copy(packId = packId) else it })
    }

    suspend fun setEmojis(id: String, emojis: String) = mutate { lib ->
        lib.copy(stickers = lib.stickers.map { if (it.id == id) it.copy(emojis = emojis) else it })
    }

    suspend fun markUsed(ids: Collection<String>) {
        val now = System.currentTimeMillis()
        mutate { lib ->
            lib.copy(stickers = lib.stickers.map { if (it.id in ids) it.copy(lastUsedAt = now, useCount = it.useCount + 1) else it })
        }
    }

    suspend fun delete(ids: Set<String>) {
        mutate { lib -> lib.copy(stickers = lib.stickers.filterNot { it.id in ids }) }
        deleteFiles(ids)
    }

    private suspend fun deleteFiles(ids: Set<String>) = withContext(Dispatchers.IO) {
        ids.forEach { File(dir, "$it.png").delete() }
    }

    private suspend fun mutate(block: (Library) -> Library) = withContext(Dispatchers.IO) {
        mutex.withLock {
            _library.update(block)
            save(_library.value)
        }
    }

    // ---- persistence -------------------------------------------------------------------------

    private fun load(): Library {
        if (!indexFile.exists()) return Library(loaded = true)
        return try {
            val root = JSONObject(indexFile.readText())
            val packs = root.optJSONArray("packs").objects().map {
                Pack(it.getString("id"), it.getString("name"), it.optString("emoji", "✨"), it.optLong("createdAt"))
            }
            val stickers = root.optJSONArray("stickers").objects().map {
                Sticker(
                    id = it.getString("id"),
                    packId = it.optString("packId").takeIf { p -> p.isNotEmpty() },
                    emojis = it.optString("emojis", ""),
                    createdAt = it.optLong("createdAt"),
                    favorite = it.optBoolean("favorite"),
                    lastUsedAt = it.optLong("lastUsedAt"),
                    useCount = it.optInt("useCount"),
                )
            }.filter { File(dir, "${it.id}.png").exists() }
            Library(packs, stickers, loaded = true)
        } catch (e: Exception) {
            Library(loaded = true)
        }
    }

    private fun save(lib: Library) {
        val root = JSONObject()
        root.put("version", 1)
        root.put("packs", JSONArray().apply {
            lib.packs.forEach { p ->
                put(JSONObject().put("id", p.id).put("name", p.name).put("emoji", p.emoji).put("createdAt", p.createdAt))
            }
        })
        root.put("stickers", JSONArray().apply {
            lib.stickers.forEach { s ->
                put(
                    JSONObject().put("id", s.id).put("packId", s.packId ?: "").put("emojis", s.emojis)
                        .put("createdAt", s.createdAt).put("favorite", s.favorite)
                        .put("lastUsedAt", s.lastUsedAt).put("useCount", s.useCount)
                )
            }
        })
        val tmp = File(indexFile.parentFile, "library.json.tmp")
        tmp.writeText(root.toString())
        tmp.renameTo(indexFile)
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
}
