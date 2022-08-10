package com.katorabian.editor.core.presentation.activity_viewmodels

import android.app.Application
import android.content.ContentValues
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import com.katorabian.editor.base.FILENAME_FORMAT
import com.katorabian.editor.base.MIMETYPE_VIDEO_MP4
import com.katorabian.editor.common.utils.ImageStorageHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

class UserPostsViewModel(application: Application) : AndroidViewModel(application) {
    fun addStoryToQueue(
        path: String,
        metaPath: String?,
        userIds: List<String>?,
        friends: Boolean,
        fullBitmapPath: String?
    ) {
        saveContent(fullBitmapPath ?: path)
    }

    fun saveContent(path: String) {
        val file = File(path)
        if (!file.exists()) return
        val lower = file.name.lowercase()
        if (lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".avi") || lower.endsWith(".webm")) {
            saveVideo(file)
        } else {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return
            ImageStorageHelper(getApplication()).saveBitmap(bitmap, {}, {})
        }
    }

    private fun saveVideo(file: File) {
        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US).format(System.currentTimeMillis())
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$name.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, MIMETYPE_VIDEO_MP4)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = getApplication<Application>().contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { output ->
            file.inputStream().use { input -> input.copyTo(output) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    }
}