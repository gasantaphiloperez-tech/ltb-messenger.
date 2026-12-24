package com.example.tools

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object AiImageStorage {
    private const val DIR_NAME = "ai_images"
    private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,80}$")

    private fun resolveImageFile(context: Context, messageId: String): File? {
        val cleanId = messageId.trim()
        if (!SAFE_ID_REGEX.matches(cleanId)) return null
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val target = File(dir, "$cleanId.jpg")
        val basePath = dir.canonicalPath + File.separator
        return target.takeIf { it.canonicalPath.startsWith(basePath) }
    }

    suspend fun saveBitmap(context: Context, messageId: String, bitmap: Bitmap): File? =
        withContext(Dispatchers.IO) {
            val file = resolveImageFile(context, messageId) ?: return@withContext null
            runCatching {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                file
            }.getOrNull()
        }

    suspend fun loadBitmap(context: Context, messageId: String): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = resolveImageFile(context, messageId) ?: return@withContext null
            if (!file.exists()) return@withContext null
            runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }

    suspend fun deleteBitmap(context: Context, messageId: String) = withContext(Dispatchers.IO) {
        resolveImageFile(context, messageId)?.takeIf { it.exists() }?.delete()
    }

    suspend fun loadAllBitmapsForMessages(
        context: Context,
        messageIds: List<String>
    ): Map<String, Bitmap> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, Bitmap>()
        for (id in messageIds) {
            val file = resolveImageFile(context, id) ?: continue
            if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()?.let { bmp ->
                    result[id] = bmp
                }
            }
        }
        result
    }

    fun shareImage(context: Context, messageId: String, bitmap: Bitmap, title: String = "LTB AI Image"): Boolean {
        return runCatching {
            val file = resolveImageFile(context, messageId) ?: return false
            if (!file.exists()) {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, title))
            true
        }.getOrDefault(false)
    }
}
