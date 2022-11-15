package com.katorabian.editor.core.helpers

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.fragment.app.Fragment
import com.katorabian.editor.presentation.activity.SUFFIX_TEMP
import ly.img.android.pesdk.backend.exif.IOUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.URISyntaxException
import java.net.URL
import java.util.UUID

object PathUtil {
    /**
     * Gets the file path of the given Uri.
     */
    @SuppressLint("NewApi")
    @Throws(URISyntaxException::class)
    fun getPath(context: Context, uri: Uri): String? {
        var uri = uri
        var selection: String? = null
        var selectionArgs: Array<String>? = null
        // Uri is different in versions after KITKAT (Android 4.4), we need to
        // deal with different Uris.
        if (DocumentsContract.isDocumentUri(
                context.applicationContext,
                uri
            )
        ) {
            if (isExternalStorageDocument(uri)) {
                val docId = DocumentsContract.getDocumentId(uri)
                val split = docId.split(":").toTypedArray()
                return Environment.getExternalStorageDirectory().toString() + "/" + split[1]
            } else if (isDownloadsDocument(uri)) {
                val id = DocumentsContract.getDocumentId(uri)
                uri = ContentUris.withAppendedId(
                    Uri.parse("content://downloads/public_downloads"),
                    java.lang.Long.valueOf(id)
                )
            } else if (isMediaDocument(uri)) {
                val docId = DocumentsContract.getDocumentId(uri)
                val split = docId.split(":").toTypedArray()
                val type = split[0]
                if ("image" == type) {
                    uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                } else if ("video" == type) {
                    uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else if ("audio" == type) {
                    uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
                selection = "_id=?"
                selectionArgs = arrayOf(split[1])
            }
        }
        if ("content".equals(uri.scheme, ignoreCase = true)) {
            val projection = arrayOf(MediaStore.Images.Media.DATA)
            var cursor: Cursor? = null
            try {
                cursor = context.contentResolver
                    .query(uri, projection, selection, selectionArgs, null)
                val column_index: Int =
                    cursor!!.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                if (cursor.moveToFirst()) {
                    return cursor.getString(column_index)
                }
            } catch (_: Exception) {
            }
        } else if ("file".equals(uri.scheme, ignoreCase = true)) {
            return uri.path
        }
        return null
    }

    /**
     * @param uri The Uri to check.
     * @return Whether the Uri authority is ExternalStorageProvider.
     */
    fun isExternalStorageDocument(uri: Uri): Boolean {
        return "com.android.externalstorage.documents" == uri.authority
    }

    /**
     * @param uri The Uri to check.
     * @return Whether the Uri authority is DownloadsProvider.
     */
    fun isDownloadsDocument(uri: Uri): Boolean {
        return "com.android.providers.downloads.documents" == uri.authority
    }

    /**
     * @param uri The Uri to check.
     * @return Whether the Uri authority is MediaProvider.
     */
    fun isMediaDocument(uri: Uri): Boolean {
        return "com.android.providers.media.documents" == uri.authority
    }

    fun Fragment.sourceFileCopy(
        uri: Uri?,
        fileName: String = run {
            val ending = ".${uri?.path?.split('.')?.lastOrNull()}"
            UUID.randomUUID().toString() + ending
        }
    ): File? {
        return sourceFileCopy(this.context, uri, fileName)
    }

    fun sourceFileCopy(
        context: Context?,
        uri: Uri?,
        fileName: String = run {
            val ending = ".${uri?.path?.split('.')?.lastOrNull()}"
            UUID.randomUUID().toString() + ending
        }
    ): File? {
        if (uri == null) return null
        return context?.let { context ->
            var parcelFileDescriptor: ParcelFileDescriptor? = null
            try {
                parcelFileDescriptor =
                    context.contentResolver.openFileDescriptor(uri, "r", null)

                parcelFileDescriptor?.let {
                    val inputStream = FileInputStream(parcelFileDescriptor.fileDescriptor)
                    val srcFile = File(context.filesDir.path + SUFFIX_TEMP, fileName)
                    srcFile.parentFile?.mkdirs()
                    val outputStream = FileOutputStream(srcFile)
                    IOUtils.copy(inputStream, outputStream)
                    srcFile.apply { deleteOnExit() }
                }
            } catch (E: java.lang.Exception) {
                null
            } finally {
                parcelFileDescriptor?.close()
            }
        }
    }

    private val TRASH_META_PARTS = arrayOf("meta", "storyBackground", "sticker", "testResult", "sourceFileCopy")
    fun File.deleteManuallySavedMediaTrash(): Boolean {
//        val partsJoined = "(meta|storyBackground|sticker|testResult|sourceFileCopy)"
        val partsJoined = TRASH_META_PARTS.joinToString("|")
        return walkBottomUp().fold(true) { res, it ->
            if (it.path.contains(Regex("($partsJoined)")))
                (it.delete() || !it.exists()) && res
            else false
        }
    }

    fun getRawFileIS(link: String): InputStream {
        return URL(link).openStream()
    }
}
