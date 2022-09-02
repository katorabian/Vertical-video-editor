package com.katorabian.editor.core.helpers

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.navigation.NavController
import androidx.navigation.NavDirections
import com.katorabian.editor.model.EMPTY_STRING
import com.katorabian.editor.model.entity.Folder
import com.katorabian.editor.model.entity.PhotoMedia
import com.katorabian.editor.model.entity.VideoMedia

object PresentationHelpers {

    private fun getCollectionVideo(): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }

    private fun getCollectionImage(): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }

    fun NavController.safeNavigate(direction: NavDirections) {
        currentDestination?.getAction(direction.actionId)?.run {
            navigate(direction)
        }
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

                val video = kotlin.runCatching {
                    VideoMedia(id, contentUri, name, size, date, duration)
                }.getOrDefault( VideoMedia(id, contentUri, name, size, EMPTY_STRING, duration) )
                videoList += video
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

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val size = cursor.getInt(sizeColumn)
                val date = kotlin.runCatching { cursor.getString(dateColumn) }.getOrDefault(
                    EMPTY_STRING
                )

                val contentUri: Uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                val image = kotlin.runCatching {
                    PhotoMedia(id, contentUri, name, size, date)
                }.getOrDefault( PhotoMedia(id, contentUri, name, size, EMPTY_STRING) )
                imageList += image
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
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH,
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
            val relativePathColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {

                val id = cursor.getLong(idColumn)
                val folderId = cursor.getString(bucketIdColumn)
                val folder = cursor.getString(bucketDisplayNameColumn)
                val relativePath = cursor.getString(relativePathColumn)


                val contentUri: Uri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                foldersSet += Folder(id = folderId).apply {
                    name = folder
                    this.relativePath = relativePath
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
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH,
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
            val relativePathColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val folderId = cursor.getString(bucketIdColumn)
                val folder = cursor.getString(bucketDisplayNameColumn)
                val relativePath = cursor.getString(relativePathColumn)

                val contentUri: Uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                foldersSet += Folder(id = folderId).apply {
                    name = folder
                    this.relativePath = relativePath
                    firstFileUri = contentUri
                }
            }
        }
        return foldersSet
    }

    private fun ActivityResultCaller.requestMultiplePermissions(
        permissions: List<String>,
        success: () -> Unit, failed: () -> Unit
    ) {
        var launcher: ActivityResultLauncher<Array<String>>? = null
        launcher =
            registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                if (result.all { it.value }) {
                    success()
                } else {
                    failed()
                }
                launcher?.unregister()
            }
        launcher.launch(permissions.toTypedArray())
    }

    fun Fragment.requestMediaPermission(success: () -> Unit, failed: () -> Unit) {
        val arrayPermissions = mutableListOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        ).apply {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        requestMultiplePermissions(arrayPermissions, success, failed)
    }

    fun Fragment.requestStoragePermission(success: () -> Unit, failed: () -> Unit) {
        val arrayPermissions = mutableListOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
        ).apply {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        requestMultiplePermissions(arrayPermissions, success, failed)
    }

    fun Fragment.requestLocationPermission(success: () -> Unit, failed: () -> Unit) {
        val arrayPermissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        requestMultiplePermissions(arrayPermissions, success, failed)
    }

}