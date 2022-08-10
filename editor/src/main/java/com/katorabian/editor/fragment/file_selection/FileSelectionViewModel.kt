package com.katorabian.editor.fragment.file_selection

import android.util.Log
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katorabian.editor.common.utils.GetBuildConfig
import com.katorabian.editor.core.utils.other.Logger.loge
import com.katorabian.editor.core.presentation.component.media_selector.adapter.Folder
import com.katorabian.editor.model.MediaContent
import com.katorabian.editor.helper.StoryCreatorNav
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class FileSelectionViewModel(
    private val queryFiles: QueryFiles,
    private val storyCreatorNav: StoryCreatorNav,
    private val buildConfig: GetBuildConfig
) : ViewModel() {

    val viewState = MutableStateFlow(FileSelectionViewState())

    private var queryMediaJob: Job? = null
    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(
            "FileSelectionViewModel error",
            null,
            throwable
        )
    }

    init {
        queryMedia()
    }

    fun queryMedia() {
        viewState.value = viewState.value
            .copy(isLoading = true, isError = false)
        if (queryMediaJob?.isActive == true) return
        queryMediaJob = viewModelScope.launch(Dispatchers.IO + coroutineExceptionHandler) {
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

    fun fileSelectionToVideoStoryEditor(fragment: Fragment, mediaContent: MediaContent?) {
        storyCreatorNav.fileSelectionToVideoStoryEditor(fragment, mediaContent)
    }

    fun fileSelectionToImageStoryEditor(fragment: Fragment, mediaContent: MediaContent?) {
        storyCreatorNav.fileSelectionToImageStoryEditor(fragment, mediaContent)
    }

    fun fileSelectionToAllFolders(fragment: Fragment) {
        storyCreatorNav.fileSelectionToAllFolders(fragment)
    }

    fun getApplicationId() = buildConfig.getApplicationId()

    override fun onCleared() {
        viewModelScope.cancel()
        super.onCleared()
    }
}

