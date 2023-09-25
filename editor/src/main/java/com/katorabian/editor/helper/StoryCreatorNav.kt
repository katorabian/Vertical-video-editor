package com.katorabian.editor.helper

import androidx.fragment.app.Fragment
import com.katorabian.editor.model.model.MediaContent
import com.katorabian.editor.model.model.PhotoMedia
import com.katorabian.editor.model.model.Place
import com.katorabian.editor.model.model.VideoMedia

interface StoryCreatorNav {

    fun fileSelectionToVideoStoryEditor(fragment: Fragment, mediaContent: MediaContent?)
    fun fileSelectionToImageStoryEditor(fragment: Fragment, mediaContent: MediaContent?)
    fun fileSelectionToAllFolders(fragment: Fragment)

    fun cameraFragmentToStorySelection(fragment: Fragment)
    fun cameraFragmentToTextStoryEditor(fragment: Fragment)
    fun cameraFragmentToImageStoryEditor(fragment: Fragment, mediaContent: PhotoMedia)
    fun cameraFragmentToVideoStoryEditor(
        fragment: Fragment,
        mediaContent: VideoMedia,
        fromCamera: Boolean
    )


    fun globalToMapsDialogFragment(fragment: Fragment)
    fun globalToPopupMetaStickerSelector(fragment: Fragment)
    fun collectMapsDialogResultNavigation(fragment: Fragment, onMapsDialogFinished: (Place?) -> Unit)

    fun outFromStoryGraph(fragment: Fragment)

}