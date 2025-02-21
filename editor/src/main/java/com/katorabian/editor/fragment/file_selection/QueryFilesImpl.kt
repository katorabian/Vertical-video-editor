package com.katorabian.editor.fragment.file_selection

import android.content.ContentResolver
import com.katorabian.editor.core.helpers.PresentationHelpers
import com.katorabian.editor.core.presentation.component.media_selector.adapter.Folder
import com.katorabian.editor.model.MediaContent

interface QueryFiles {
    fun queryImagesFiles(folder: Folder): List<MediaContent>
    fun queryVideosFiles(folder: Folder): List<MediaContent>
}

class QueryFilesImpl(private val contentResolver: ContentResolver) : QueryFiles {
    override fun queryImagesFiles(folder: Folder): List<MediaContent> {
        return PresentationHelpers.queryImagesFiles(contentResolver, folder)
    }

    override fun queryVideosFiles(folder: Folder): List<MediaContent> {
        return PresentationHelpers.queryVideosFiles(contentResolver, folder)
    }
}