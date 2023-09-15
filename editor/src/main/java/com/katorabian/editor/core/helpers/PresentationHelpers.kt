package com.katorabian.editor.core.helpers

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.core.database.getStringOrNull
import androidx.core.net.toFile
import androidx.navigation.NavController
import androidx.navigation.NavDirections
import com.katorabian.base.EMPTY_STRING
import com.katorabian.base.VIDEO_MP4_EXT
import com.katorabian.editor.model.model.Folder
import com.katorabian.editor.model.model.PhotoMedia
import com.katorabian.editor.model.model.VideoMedia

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

    fun NavController.safeNavigate(direction: NavDirections) {
        kotlin.runCatching {
            currentDestination?.getAction(direction.actionId)?.run {
                navigate(direction)
            } ?: run {
                Log.e("safeNavigate", direction.toString())
            }
        }.getOrElse { Log.e("safeNavigate", Log.getStackTraceString(it)) }
    }

    fun NavController.safeDialogNavigate(currentDestinationId: Int, direction: NavDirections) {
        kotlin.runCatching {
            if (currentDestination?.id == currentDestinationId)
                safeNavigate(direction)
            else
                Log.e("safeNavigate", direction.toString())
        }.getOrElse { Log.e("safeNavigate", Log.getStackTraceString(it)) }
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
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
        )

        val selection = if (folder.isBaseFolder()) {
            null
        } else {
            "BUCKET_ID == ?"
        }

        val selectionArgs = if (folder.isBaseFolder()) {
            null
        } else {
            arrayOf(folder.id)
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        val query = contentResolver?.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val mimeTypeColumn = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val duration = cursor.getInt(durationColumn)
                val size = cursor.getInt(sizeColumn)
                val date = kotlin.runCatching { cursor.getString(dateColumn) }.getOrDefault(
                    EMPTY_STRING
                )

                val contentUri: Uri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                val mimeType = cursor.getStringOrNull(mimeTypeColumn)
                    ?: PathUtil.extractMimeType(contentResolver, contentUri)
                    ?: VIDEO_MP4_EXT

                if (name != null) {
                    val video = kotlin.runCatching {
                        VideoMedia(id, contentUri, name, size, date, mimeType, duration)
                    }.getOrDefault(
                        VideoMedia(
                            id, contentUri, name, size,
                            EMPTY_STRING, mimeType, duration
                        )
                    )
                    videoList += video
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
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
        )

        val selection = if (folder.isBaseFolder()) {
            null
        } else {
            "BUCKET_ID == ?"
        }


        val selectionArgs = if (folder.isBaseFolder()) {
            null
        } else {
            arrayOf(folder.id)
        }

        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        val query = contentResolver?.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val mimeTypeColumn = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val size = cursor.getInt(sizeColumn)
                val date = kotlin.runCatching { cursor.getString(dateColumn) }.getOrDefault(
                    EMPTY_STRING
                )
                val mimeType = cursor.getStringOrNull(mimeTypeColumn)?: "image/jpeg"

                val contentUri: Uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                if (name != null) {
                    val image = kotlin.runCatching {
                        PhotoMedia(id, contentUri, name, size, date, mimeType)
                    }.getOrDefault(PhotoMedia(id, contentUri, name, size, EMPTY_STRING, mimeType))
                    imageList += image
                }
            }
        }
        return imageList
    }

    fun queryVideosFolders(contentResolver: ContentResolver?): MutableSet<Folder> {
        val foldersSet: MutableSet<Folder> = mutableSetOf()

        val collection = getCollectionVideo()

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )

        val selection = null
        val selectionArgs = null

        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC"

        val query = contentResolver?.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )

        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val bucketIdColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketDisplayNameColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

            while (cursor.moveToNext()) {

                val id = cursor.getLong(idColumn)
                val folderId = cursor.getString(bucketIdColumn)
                val folder = cursor.getString(bucketDisplayNameColumn)


                val contentUri: Uri = ContentUris.withAppendedId(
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
        val foldersSet: MutableSet<Folder> = mutableSetOf()

        val collection = getCollectionImage()

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )

        val selection = null
        val selectionArgs = null

        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC"

        val query = contentResolver?.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val bucketIdColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketDisplayNameColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val folderId = cursor.getString(bucketIdColumn)
                val folder = cursor.getString(bucketDisplayNameColumn)

                val contentUri: Uri = ContentUris.withAppendedId(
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