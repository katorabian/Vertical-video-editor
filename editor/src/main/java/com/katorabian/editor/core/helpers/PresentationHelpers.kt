package com.katorabian.editor.core.helpers

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.database.getStringOrNull
import com.katorabian.editor.base.EMPTY_STRING
import com.katorabian.editor.base.MIMETYPE_IMAGE_JPG
import com.katorabian.editor.base.MIMETYPE_VIDEO_MP4
import com.katorabian.editor.core.presentation.component.media_selector.adapter.Folder
import com.katorabian.editor.model.PhotoMedia
import com.katorabian.editor.model.VideoMedia

object PresentationHelpers {

    fun getCollectionVideo(): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }

    fun getCollectionImage(): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }

    fun queryVideosFiles(
        contentResolver: ContentResolver?,
        folder: Folder
    ): MutableList<VideoMedia> {
        val videoList = mutableListOf<VideoMedia>()
        val collection = getCollectionVideo()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )
        val selection = if (folder.isBaseFolder()) null else "BUCKET_ID == ?"
        val selectionArgs = if (folder.isBaseFolder()) null else arrayOf(folder.id)
        val query = contentResolver?.query(
            collection,
            projection,
            selection,
            selectionArgs,
            "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
        )
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val mimeTypeColumn = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
            val widthColumn = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
            val heightColumn = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val duration = cursor.getInt(durationColumn)
                val size = cursor.getInt(sizeColumn)
                val date = runCatching { cursor.getString(dateColumn) }.getOrDefault(EMPTY_STRING)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val mimeType = cursor.getStringOrNull(mimeTypeColumn)
                    ?: PathUtil.extractMimeType(contentResolver, contentUri)
                    ?: MIMETYPE_VIDEO_MP4
                val width = cursor.getInt(widthColumn)
                val height = cursor.getInt(heightColumn)
                if (name != null) {
                    videoList += VideoMedia(id, contentUri, name, size, date, mimeType, width, height, duration)
                }
            }
        }
        return videoList
    }

    fun queryImagesFiles(
        contentResolver: ContentResolver?,
        folder: Folder
    ): MutableList<PhotoMedia> {
        val imageList = mutableListOf<PhotoMedia>()
        val collection = getCollectionImage()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT
        )
        val selection = if (folder.isBaseFolder()) null else "BUCKET_ID == ?"
        val selectionArgs = if (folder.isBaseFolder()) null else arrayOf(folder.id)
        val query = contentResolver?.query(
            collection,
            projection,
            selection,
            selectionArgs,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val mimeTypeColumn = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
            val widthColumn = cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val size = cursor.getInt(sizeColumn)
                val date = runCatching { cursor.getString(dateColumn) }.getOrDefault(EMPTY_STRING)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val mimeType = cursor.getStringOrNull(mimeTypeColumn)
                    ?: PathUtil.extractMimeType(contentResolver, contentUri)
                    ?: MIMETYPE_IMAGE_JPG
                val width = cursor.getInt(widthColumn)
                val height = cursor.getInt(heightColumn)
                if (name != null) {
                    imageList += PhotoMedia(id, contentUri, name, size, date, mimeType, width, height)
                }
            }
        }
        return imageList
    }

    fun queryVideosFolders(contentResolver: ContentResolver?): MutableSet<Folder> {
        val foldersSet = mutableSetOf<Folder>()
        val query = contentResolver?.query(
            getCollectionVideo(),
            arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.BUCKET_ID,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME
            ),
            null,
            null,
            "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
        )
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketDisplayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val folderId = cursor.getString(bucketIdColumn)
                val folder = cursor.getString(bucketDisplayNameColumn)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                foldersSet += Folder(id = folderId).apply {
                    name = folder
                    firstFileUri = contentUri
                }
            }
        }
        return foldersSet
    }

    fun queryImagesFolders(contentResolver: ContentResolver?): MutableSet<Folder> {
        val foldersSet = mutableSetOf<Folder>()
        val query = contentResolver?.query(
            getCollectionImage(),
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.BUCKET_ID,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            ),
            null,
            null,
            "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
        )
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val bucketDisplayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val folderId = cursor.getString(bucketIdColumn)
                val folder = cursor.getString(bucketDisplayNameColumn)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                foldersSet += Folder(id = folderId).apply {
                    name = folder
                    firstFileUri = contentUri
                }
            }
        }
        return foldersSet
    }
}