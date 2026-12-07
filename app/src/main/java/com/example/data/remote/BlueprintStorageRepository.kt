package com.example.data.remote

import android.graphics.Bitmap
import com.google.firebase.FirebaseApp
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class UploadBlueprintResult(
    val storagePath: String,
    val downloadUrl: String,
    val fileSizeBytes: Long
)

class BlueprintStorageRepository {

    suspend fun uploadBlueprintImage(
        userId: String,
        projectId: String,
        bitmap: Bitmap,
        onProgress: (Float) -> Unit
    ): UploadBlueprintResult {
        check(runCatching { FirebaseApp.getInstance() }.isSuccess) {
            "Firebase Storage belum aktif pada APK tanpa google-services.json."
        }
        val jpegBytes = withContext(Dispatchers.IO) {
            compressBlueprintJpeg(bitmap)
        }

        val safeUserId = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "user" }
        val safeProjId = projectId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "general" }
        val fileName = "bp_${safeProjId}_${System.currentTimeMillis()}.jpg"
        val storageRef = Firebase.storage.reference
            .child("users")
            .child(safeUserId)
            .child("blueprints")
            .child(fileName)

        val metadata = StorageMetadata.Builder()
            .setContentType("image/jpeg")
            .setCustomMetadata("projectId", safeProjId)
            .setCustomMetadata("source", "camerax_blueprint_capture")
            .build()

        onProgress(0.05f)
        val uploadTask = storageRef.putBytes(jpegBytes, metadata)
        uploadTask.addOnProgressListener { snapshot ->
            val total = snapshot.totalByteCount
            if (total > 0L) {
                val fraction = (snapshot.bytesTransferred.toDouble() / total.toDouble()).toFloat()
                onProgress(fraction.coerceIn(0.05f, 0.98f))
            }
        }
        uploadTask.await()
        onProgress(1f)

        val downloadUrl = storageRef.downloadUrl.await().toString()
        return UploadBlueprintResult(
            storagePath = storageRef.path,
            downloadUrl = downloadUrl,
            fileSizeBytes = jpegBytes.size.toLong()
        )
    }

    private fun compressBlueprintJpeg(bitmap: Bitmap, maxDim: Int = 1600): ByteArray {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val scaled = if (w > maxDim || h > maxDim) {
            val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
            Bitmap.createScaledBitmap(
                bitmap,
                (w * ratio).toInt().coerceAtLeast(1),
                (h * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }

        return try {
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.toByteArray()
            }
        } finally {
            if (scaled !== bitmap) {
                scaled.recycle()
            }
        }
    }
}
