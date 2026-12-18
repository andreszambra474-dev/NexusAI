package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class WelcomeImageStorage(private val context: Context) {

    private fun welcomeFile(uid: String, email: String): File {
        val dir = File(context.filesDir, "welcome_images").apply { mkdirs() }
        val safeEmailHash = email.lowercase().trim().hashCode().toUInt().toString(16)
        return File(dir, "welcome_${uid}_$safeEmailHash.png")
    }

    suspend fun loadWelcomeImage(uid: String, email: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = welcomeFile(uid, email)
        if (!file.exists()) return@withContext null
        BitmapFactory.decodeFile(file.absolutePath)
    }

    suspend fun saveWelcomeImage(uid: String, email: String, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        val file = welcomeFile(uid, email)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
    }

    suspend fun saveBitmapToGallery(bitmap: Bitmap, title: String): String = withContext(Dispatchers.IO) {
        val filename = "LuminAI_${title.replace(Regex("[^a-zA-Z0-9_]"), "_").take(24)}_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LuminAI")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw IllegalStateException("No se pudo crear el archivo en la galería.")
        resolver.openOutputStream(uri)?.use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)) {
                throw IllegalStateException("No se pudo comprimir la imagen.")
            }
        } ?: throw IllegalStateException("No se pudo abrir el flujo de escritura.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
        filename
    }
}
