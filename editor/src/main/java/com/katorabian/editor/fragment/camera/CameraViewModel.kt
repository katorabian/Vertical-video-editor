package com.katorabian.editor.fragment.camera

import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModel
import com.katorabian.editor.core.presentation.GetBuildConfig
import com.katorabian.editor.model.model.PhotoMedia
import com.katorabian.editor.model.model.VideoMedia
import com.katorabian.editor.helper.StoryCreatorNav

class CameraViewModel(
    private val storyCreatorNav: StoryCreatorNav,
    private val buildConfig: GetBuildConfig
): ViewModel() {

    fun goStorySelection(fragment: Fragment) {
        storyCreatorNav.cameraFragmentToStorySelection(fragment)
    }

    fun goTextStoryEditor(fragment: Fragment) {
        storyCreatorNav.cameraFragmentToTextStoryEditor(fragment)
    }

    fun goImageStoryEditor(fragment: Fragment, mediaContent: PhotoMedia) {
        storyCreatorNav.cameraFragmentToImageStoryEditor(fragment, mediaContent)
    }

    fun goVideoStoryEditor(
        fragment: Fragment,
        mediaContent: VideoMedia,
        fromCamera: Boolean
    ) {
        storyCreatorNav.cameraFragmentToVideoStoryEditor(fragment, mediaContent, fromCamera)
    }

    fun getApplicationId() = buildConfig.getApplicationId()
}