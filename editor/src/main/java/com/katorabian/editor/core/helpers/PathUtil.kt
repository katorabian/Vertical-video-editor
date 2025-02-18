package com.katorabian.editor.core.helpers

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.MimeTypeMap
import androidx.core.net.toFile
import androidx.fragment.app.Fragment
import com.katorabian.editor.base.DOT
import com.katorabian.editor.base.NOT_FOUND
import com.katorabian.editor.base.ZERO
import com.katorabian.editor.core.SUFFIX_TEMP
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID

object PathUtil {
    fun Fragment.sourceFileCopy(
        uri: Uri?,
        fileName: String? = null,
        rootSubDirectory: String = SUFFIX_TEMP,
        deleteOnExit: Boolean = true
    ): File? = sourceFileCopy(context, uri, fileName, rootSubDirectory, deleteOnExit)

    fun sourceFileCopy(
        context: Context?,
        uri: Uri?,
        fileName: String? = null,
        rootSubDirectory: String? = SUFFIX_TEMP,
        deleteOnExit: Boolean = true
    ): File? {
        val _uri = uri ?: return null
        val _context = context ?: return null
        val _fileName = fileName ?: run {
            val extension = ".${_uri.path?.split('.')?.lastOrNull()}"
            UUID.randomUUID().toString() + extension
        }

        var parcelFileDescriptor: ParcelFileDescriptor? = null
        return try {
            parcelFileDescriptor = _context.contentResolver.openFileDescriptor(
                _uri, "r", null
            ) ?: return null

            val resultName = correctFileNameWithExt(_context, _uri, _fileName)
            val inputStream = FileInputStream(parcelFileDescriptor.fileDescriptor)
            val srcFile = File(_context.filesDir.path + rootSubDirectory, resultName)
            srcFile.parentFile?.mkdirs()
            val outputStream = FileOutputStream(srcFile)
            inputStream.copyTo(outputStream)
            inputStream.close()
            outputStream.close()
            if (deleteOnExit) srcFile.deleteOnExit()
            srcFile
        } catch (e: java.lang.Exception) {
            simpleSourceFileCopy(e, _context, _fileName, _uri)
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
        } catch (_: java.lang.Exception) {
            null
        } finally {
            inputStream?.close()
            outputStream?.close()
        }
    }

    fun extractMimeType(file: File): String? {
        val path = file.absolutePath
        val initialSuffix = path.substringAfterLast(DOT).lowercase()
        if (initialSuffix.length != path.length) {
            mimeTypeFromExtension(initialSuffix)?.let { return it }
        }
        return kotlin.runCatching {
            val retriever = MediaMetadataRetriever()
            val inputStream = FileInputStream(file.absolutePath)
            retriever.setDataSource(inputStream.fd)
            val mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            inputStream.close()
            mimeType
        }.getOrNull()
    }

    fun extractMimeType(context: Context, uri: Uri): String? {
        uri.path?.let {
            extractMimeType(File(it))?.let { mime -> return mime }
        }
        return kotlin.runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        }.getOrNull()
    }

    fun extractMimeType(contentResolver: ContentResolver, uri: Uri): String? {
        if (uri.scheme != null && uri.scheme.equals(ContentResolver.SCHEME_CONTENT)) {
            return contentResolver.getType(uri)
        }
        val fileExtension = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
        return if (fileExtension != null) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                fileExtension.lowercase(Locale.ENGLISH)
            )
        } else null
    }

    fun mimeTypeFromExtension(extSuffix: String): String? {
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extSuffix)
    }

    fun correctFileNameWithExt(mimeType: String?, expectedFileName: String): String {
        return kotlin.runCatching {
            val nameWithNoSuffix = expectedFileName.split(DOT).let {
                if (it.count() > 1 && it.last().length <= 5)
                    it.minus(it.last()).joinToString(DOT)
                else expectedFileName
            }
            mimeType?.let {
                val ext = extensionFromMimeType(it)
                if (ext == null) expectedFileName
                else "$nameWithNoSuffix.$ext"
            } ?: expectedFileName
        }.getOrDefault(expectedFileName)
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
}