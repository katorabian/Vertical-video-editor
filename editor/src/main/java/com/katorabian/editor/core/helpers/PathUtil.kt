package com.katorabian.editor.core.helpers

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.net.toFile
import androidx.fragment.app.Fragment
import com.katorabian.base.DOT
import com.katorabian.base.MIMETYPE_TEXT_editor
import com.katorabian.base.MIMETYPE_VIDEO_AVI
import com.katorabian.base.MIMETYPE_VIDEO_MOV
import com.katorabian.base.MIMETYPE_VIDEO_MP4
import com.katorabian.base.NOT_FOUND
import com.katorabian.base.ONE
import com.katorabian.base.VIDEO_AVI_EXT
import com.katorabian.base.VIDEO_MOV_EXT
import com.katorabian.base.VIDEO_MP4_EXT
import com.katorabian.base.ZERO
import com.katorabian.editor.core.SUFFIX_TEMP
import com.katorabian.editor.core.presentation.helpers.IOUtils
import com.katorabian.editor.core.utils.other.Logger.logd
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URISyntaxException
import java.net.URL
import java.util.*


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
        val uri = uri ?: return null
        val context = context ?: return null

        var parcelFileDescriptor: ParcelFileDescriptor? = null
        return try {
            parcelFileDescriptor =
                context.contentResolver.openFileDescriptor(uri, "r", null) ?: return null

            val resultName = correctFileNameWithExt(context, uri, fileName)

            val inputStream = FileInputStream(parcelFileDescriptor.fileDescriptor)
            val srcFile = File(context.filesDir.path + SUFFIX_TEMP, resultName)
            srcFile.parentFile?.mkdirs()
            val outputStream = FileOutputStream(srcFile)
            IOUtils.copy(inputStream, outputStream)
            srcFile.apply { deleteOnExit() }
        } catch (e: java.lang.Exception) {
            simpleSourceFileCopy(e, context, fileName, uri)
        } finally {
            parcelFileDescriptor?.close()
        }
    }

    private fun simpleSourceFileCopy(
        e: Exception,
        context: Context,
        outputFileName: String,
        inputUri: Uri
    ): File? {
        var inputStream: InputStream? = null
        var outputStream: OutputStream? = null
        return try {
            if (e is FileNotFoundException) {
                inputStream = inputUri.toFile().inputStream()

                val outputFile = File(context.filesDir.path + SUFFIX_TEMP, outputFileName)
                if (!outputFile.exists()) {
                    outputFile.parentFile?.mkdirs()
                }
                outputStream = FileOutputStream(outputFile)

                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var count: Int
                while (inputStream.read(buffer).also { count = it } != NOT_FOUND) {
                    outputStream.write(buffer, ZERO, count)
                }
                return outputFile
            } else null
        } catch (e: java.lang.Exception) {
            null
        } finally {
            inputStream?.close()
            outputStream?.close()
        }
    }

    private const val HEAD_KEY = "HEAD"
    private const val MIN_EXTENSION_LENGTH = 5

    @Deprecated("Требуется интернет подключение")
    fun extractMimeTypeFromWebUrl(link: String): String? {
        return kotlin.runCatching {
            val url = URL(link)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = HEAD_KEY
            connection.connect()

            // Получаем MIME-тип файла из HTTP-заголовков
            connection.contentType
        }.getOrElse {
            logd("PathUtil::extractMimeTypeFromUrl ${Log.getStackTraceString(it)}")

            val dotIndex = link.lastIndexOf(DOT)
            if (dotIndex != NOT_FOUND && dotIndex - link.length <= MIN_EXTENSION_LENGTH) {
                val extension = link.subSequence(dotIndex + ONE, link.length).toString()
                mimeTypeFromExtension(extension)
            } else
                null
        }
    }

    fun extractMimeType(file: File): String? {
        // Ручной перебор
        val manualSortedMimeType: String? = tryExtractMimeTypeManually(file)
        if (manualSortedMimeType != null)
            return manualSortedMimeType

        // При помощи ретривера
        val retrievedMimeType = kotlin.runCatching {
            val retriever = MediaMetadataRetriever()
            val inputStream = FileInputStream(file.absolutePath)
            retriever.setDataSource(inputStream.fd)
            val mimeType =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            inputStream.close()
            mimeType
        }.getOrNull()
        return retrievedMimeType
    }

    fun extractMimeType(context: Context, uri: Uri): String? {
        // Ручной перебор
        uri.path?.let {
            val manualSortedMimeType: String? = tryExtractMimeTypeManually(File(it))
            if (manualSortedMimeType != null)
                return manualSortedMimeType
        }

        // При помощи ретривера
        return kotlin.runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        }.getOrNull()
    }

    fun extractMimeType(contentResolver: ContentResolver, uri: Uri): String? {
        var mimeType: String? = null

        if (uri.scheme != null && uri.scheme.equals(ContentResolver.SCHEME_CONTENT)) {
            mimeType = contentResolver.getType(uri)
        } else {
            val fileExtension = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            if (fileExtension != null) {
                mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    fileExtension.lowercase(Locale.ENGLISH)
                )
            }
        }

        return mimeType
    }

    private fun tryExtractMimeTypeManually(file: File): String? {
        val path = file.absolutePath
        val initialSuffix = path
            .substringAfterLast(DOT)
            .lowercase()
        val isDefSuffixSafe = initialSuffix.length != path.length

        val manualSortedMimeType: String? = run {
            if (isDefSuffixSafe)
                mimeTypeFromExtension(initialSuffix)
            else
                null
        }
        return manualSortedMimeType
    }

    fun mimeTypeFromExtension(extSuffix: String): String? {
        return when (extSuffix.lowercase()) {
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            VIDEO_MP4_EXT, "mpeg4" -> MIMETYPE_VIDEO_MP4
            VIDEO_AVI_EXT -> MIMETYPE_VIDEO_AVI
            VIDEO_MOV_EXT -> MIMETYPE_VIDEO_MOV

            "jpg", "jpeg" -> "image/jpg"
            "png" -> "image/png"
            "svg" -> "image/svg+xml"
            "gif" -> "image/gif"
            "heic" -> "image/heic"

            "editor" -> MIMETYPE_TEXT_editor
            else -> null
        }
    }

    fun correctFileNameWithExt(mimeType: String?, expectedFileName: String): String {
        return kotlin.runCatching {
            val nameWithNoSuffix = expectedFileName.split(DOT).let {
                if (it.count() > 1 && it.last().length <= MIN_EXTENSION_LENGTH)
                    it.minus(it.last()).joinToString(DOT)
                else expectedFileName
            }

            val nameChanged = mimeType?.let {

                val ext = extensionFromMimeType(it)
                if (ext == null) expectedFileName
                else "$nameWithNoSuffix.$ext"
            }
            nameChanged
        }.getOrDefault(expectedFileName) ?: expectedFileName
    }

    fun extensionFromMimeType(mimeType: String): String? {
        return when (mimeType.lowercase()) {
            "video/x-matroska", "video/mkv" -> "mkv"
            "video/webm" -> "webm"
            "video/mp4", "video/mpeg4" -> "mp4"
            "video/avi" -> "avi"
            "video/mov" -> "mov"
            "image/jpg", "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/svg+xml", "image/svg" -> "svg"
            "image/gif" -> "gif"
            "image/heic" -> "heic"
            else -> null
        }
    }

    fun correctFileNameWithExt(context: Context, uri: Uri, expectedFileName: String): String {
        val mimeType = extractMimeType(context, uri)
        return correctFileNameWithExt(mimeType, expectedFileName)
    }

    private val TRASH_META_PARTS = arrayOf(
        "meta",
        "storyBackground",
        "sticker",
        "testResult",
        "sourceFileCopy",
        "storyCopy",
        "external"
    ).map { it.lowercase() }

    fun File.deleteManuallySavedMediaTrash(): Boolean {
        val partsJoined = TRASH_META_PARTS.joinToString("|")
        return walkBottomUp().fold(true) { res, it ->
            if (it.path.lowercase().contains(Regex("($partsJoined)")))
                (it.delete() || !it.exists()) && res
            else
                false
        }
    }

    fun getRawFileIS(link: String): InputStream {
        return URL(link).openStream()
    }
}
