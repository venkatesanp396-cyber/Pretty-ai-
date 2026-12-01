package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PhotoStorage {
    private const val PHOTO_DIR = "pretty_ai_photos"
    private const val MAX_DIMENSION = 1536

    suspend fun decodeUriToScaledBitmap(context: Context, uri: Uri): Bitmap =
        withContext(Dispatchers.IO) {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val longest = maxOf(width, height)
                    if (longest > MAX_DIMENSION) {
                        val scale = MAX_DIMENSION.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (width * scale).toInt().coerceAtLeast(1),
                            (height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: throw IllegalStateException("Unable to read selected image.")
            }

            scaleDownIfNeeded(rawBitmap)
        }

    suspend fun decodeFileToBitmap(path: String): Bitmap = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists()) {
            throw IllegalStateException("Image file no longer exists.")
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath)
            ?: throw IllegalStateException("Unable to decode image file.")
        scaleDownIfNeeded(decoded)
    }

    suspend fun saveBitmapToInternalFile(context: Context, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, PHOTO_DIR).apply { mkdirs() }
            val outFile = File(dir, "pretty_ai_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            outFile.absolutePath
        }

    suspend fun saveFileToGallery(context: Context, localPath: String): Boolean =
        withContext(Dispatchers.IO) {
            val sourceFile = File(localPath)
            if (!sourceFile.exists()) return@withContext false
            val filename = "PrettyAI_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Pretty AI"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false

            return@withContext try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                true
            } catch (_: Exception) {
                resolver.delete(uri, null, null)
                false
            }
        }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= MAX_DIMENSION) return bitmap
        val scale = MAX_DIMENSION.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
