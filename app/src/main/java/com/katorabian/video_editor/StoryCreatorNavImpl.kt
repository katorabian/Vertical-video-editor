package com.katorabian.video_editor

import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.katorabian.editor.common.extensions.collectResultNavigation
import com.katorabian.editor.common.extensions.popBackStack
import com.katorabian.editor.common.extensions.safeNavigate
import com.katorabian.editor.model.MediaContent
import com.katorabian.editor.model.PhotoMedia
import com.katorabian.editor.model.Place
import com.katorabian.editor.model.VideoMedia
import com.katorabian.editor.helper.StoryCreatorNav

class StoryCreatorNavImpl : StoryCreatorNav {

    override fun fileSelectionToVideoStoryEditor(fragment: Fragment, mediaContent: MediaContent?) {
        val video = mediaContent as VideoMedia
        fragment.safeNavigate(
            R.id.videoStoryEditorFragment,
            Bundle().apply {
                putString("videoUri", video.uri.toString())
                putString("videoExt", video.mimeType.split('/').last())
                putBoolean("fromCamera", false)
            }
        )
    }

    override fun fileSelectionToImageStoryEditor(fragment: Fragment, mediaContent: MediaContent?) {
        val image = mediaContent as PhotoMedia
        fragment.safeNavigate(
            R.id.imageStoryEditorFragment,
            Bundle().apply { putString("imageUri", image.uri.toString()) }
        )
    }

    override fun fileSelectionToAllFolders(fragment: Fragment) {
        fragment.safeNavigate(R.id.popupFolderSelectFragment)
    }

    override fun cameraFragmentToStorySelection(fragment: Fragment) {
        fragment.safeNavigate(R.id.storySelectionFragment)
    }

    override fun cameraFragmentToTextStoryEditor(fragment: Fragment) {
        fragment.safeNavigate(R.id.textStoryEditorFragment)
    }

    override fun cameraFragmentToImageStoryEditor(fragment: Fragment, mediaContent: PhotoMedia) {
        fragment.safeNavigate(
            R.id.imageStoryEditorFragment,
            Bundle().apply { putString("imageUri", mediaContent.uri.toString()) }
        )
    }

    override fun cameraFragmentToVideoStoryEditor(
        fragment: Fragment,
        mediaContent: VideoMedia,
        fromCamera: Boolean
    ) {
        fragment.safeNavigate(
            R.id.videoStoryEditorFragment,
            Bundle().apply {
                putString("videoUri", mediaContent.uri.toString())
                putString("videoExt", mediaContent.mimeType.split('/').last())
                putBoolean("fromCamera", fromCamera)
            }
        )
    }

    override fun globalToMapsDialogFragment(fragment: Fragment) {
        fragment.safeNavigate(R.id.mapsDialogFragment)
    }

    override fun globalToPopupMetaStickerSelector(fragment: Fragment) {
        fragment.safeNavigate(R.id.popupMetaStickerSelectorFragment)
    }

    override fun collectMapsDialogResultNavigation(
        fragment: Fragment,
        onMapsDialogFinished: (Place?) -> Unit
    ) {
        fragment.collectResultNavigation<Place>(
            PlacePickerDialogFragment::class.java,
            action = { onMapsDialogFinished(it as? Place) }
        )
    }

    override fun outFromStoryGraph(fragment: Fragment) {
        fragment.findNavController().popBackStack(R.id.cameraFragment, false)
    }
}