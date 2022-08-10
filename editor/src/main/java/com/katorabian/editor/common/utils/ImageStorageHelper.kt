package com.katorabian.editor.common.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import com.katorabian.editor.base.FILENAME_FORMAT
import com.katorabian.editor.base.MIMETYPE_IMAGE_JPG
import java.text.SimpleDateFormat
import java.util.Locale

private const val JPEG_COMPRESSION_QUALITY = 100

class ImageStorageHelper(private val context: Context) {

    fun saveBitmap(bitmap: Bitmap, onSuccess: () -> Unit, onError: () -> Unit) {
        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US).format(System.currentTimeMillis())
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, MIMETYPE_IMAGE_JPG)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

        uri?.let { imageUri ->
            val outputStream = resolver.openOutputStream(imageUri)
            outputStream?.let { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_COMPRESSION_QUALITY, stream)
                stream.flush()
                stream.close()
                onSuccess()
            } ?: onError()
        } ?: onError()
    }
}