package com.katorabian.editor.helper

import androidx.fragment.app.Fragment
import com.katorabian.editor.model.model.MediaContent

interface StoryCreatorNav {

    fun fileSelectionToVideoStoryEditor(fragment: Fragment, mediaContent: MediaContent?)

    fun fileSelectionToImageStoryEditor(fragment: Fragment, mediaContent: MediaContent?)

    fun fileSelectionToAllFolders(fragment: Fragment)


}