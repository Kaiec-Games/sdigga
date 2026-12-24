package com.kaiec.stickerapp.editor

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.kaiec.stickerapp.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device subject cut-out via ML Kit Subject Segmentation (model delivered by Google Play services).
 * Returns an ALPHA_8 mask the size of the photo.
 */
object Segmenter {
    private val client by lazy {
        SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build()
        )
    }

    suspend fun cutout(context: Context, bitmap: Bitmap, onStatus: (Int) -> Unit): Bitmap {
        var requestedInstall = false
        var attempt = 0
        while (true) {
            try {
                val result = client.process(InputImage.fromBitmap(bitmap, 0)).await()
                val buf = result.foregroundConfidenceMask ?: error("No mask returned")
                return ImageOps.maskFromConfidence(buf, bitmap.width, bitmap.height)
            } catch (e: Exception) {
                val downloading = (e as? MlKitException)?.errorCode == MlKitException.UNAVAILABLE ||
                    e.message?.contains("download", ignoreCase = true) == true
                if (!downloading || attempt >= 20) throw e
                if (!requestedInstall) {
                    requestedInstall = true
                    runCatching {
                        ModuleInstall.getClient(context)
                            .installModules(ModuleInstallRequest.newBuilder().addApi(client).build())
                            .await()
                    }
                }
                onStatus(R.string.downloading_model)
                attempt++
                delay(1500)
            }
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}
