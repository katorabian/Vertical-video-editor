package com.katorabian.editor.fragment.file_selection

import com.katorabian.editor.model.model.Folder
import com.katorabian.editor.model.model.MediaContent

data class FileSelectionViewState(
    val isLoading: Boolean = false,
    val isError: Boolean = false,
    val folder: Folder = Folder.BASE_FOLDER,
    val mediaList: List<MediaContent> = listOf()
)