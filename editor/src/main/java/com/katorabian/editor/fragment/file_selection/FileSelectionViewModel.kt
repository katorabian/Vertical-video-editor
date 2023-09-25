package com.katorabian.editor.file_selection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katorabian.editor.core.utils.other.Logger.loge
import com.katorabian.editor.model.model.Folder
import com.katorabian.editor.model.model.MediaContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class FileSelectionViewModel(
    private val queryFiles: QueryFiles
) : ViewModel() {

    val viewState = MutableStateFlow(FileSelectionViewState())

    init {
        queryMedia()
    }

    fun queryMedia() {
        viewState.value = viewState.value
            .copy(isLoading = true, isError = false)
        viewModelScope.launch(Dispatchers.IO) {
            val mediaList = mutableListOf<MediaContent>()
            try {
                mediaList.addAll(queryFiles.queryImagesFiles(viewState.value.folder))
                mediaList.addAll(queryFiles.queryVideosFiles(viewState.value.folder))
                mediaList.sortByDescending { it.date }
                viewState.value = viewState.value
                    .copy(mediaList = mediaList, isLoading = false)
            } catch (e: Exception) {
                loge("FileSelectionViewModel.queryMedia", e.message ?: "Ошибка получения файлов", e)
                viewState.value = viewState.value
                    .copy(isError = true, isLoading = false)
            }
        }
    }

    fun onPopupFolderSelectFragment(result: Folder) {
        viewState.value = viewState.value
            .copy(folder = result)
        queryMedia()
    }
}

