package com.katorabian.editor.fragment.story_editor

import android.util.Log
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katorabian.editor.base.BASE_FETCH_LIMIT
import com.katorabian.editor.base.ONE
import com.katorabian.editor.model.HashTagModel
import com.katorabian.editor.model.Place
import com.katorabian.editor.model.UserModel
import com.katorabian.editor.helper.StoryCreatorNav
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class StoryEditorViewModel(
    private val storyCreatorNav: StoryCreatorNav
) : ViewModel() {
    private var jobHash: Job? = null
    private var jobUser: Job? = null

    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(
            "StoryEditorViewModel error",
            null,
            throwable
        )
    }

    fun goGlobalToPopupMetaStickerSelector(fragment: Fragment) {
        storyCreatorNav.globalToPopupMetaStickerSelector(fragment)
    }

    fun goGlobalToMapsDialog(fragment: Fragment) {
        storyCreatorNav.globalToMapsDialogFragment(fragment)
    }

    fun collectResultNavigation(fragment: Fragment, onMapsDialogFinished: (Place?) -> Unit) {
        storyCreatorNav.collectMapsDialogResultNavigation(fragment, onMapsDialogFinished)
    }

    fun goOutFromStoryGraph(fragment: Fragment) {
        storyCreatorNav.outFromStoryGraph(fragment)
    }

    fun searchUsers(
        query: String,
        page: Int = ONE,
        limit: Int = BASE_FETCH_LIMIT,
        scope: CoroutineScope = viewModelScope,
        onResult: (List<UserModel>?) -> Unit
    ) {
        jobUser?.cancel()
        jobUser = scope.launch(coroutineExceptionHandler) {
            delay(PRE_REQUEST_DELAY)
            val name = query.removePrefix("@").trim()
            onResult(
                if (name.isEmpty()) emptyList()
                else listOf(UserModel(id = name, username = name)).take(limit)
            )
        }
    }

    fun searchHashTags(
        query: String,
        page: Int = ONE,
        limit: Int = BASE_FETCH_LIMIT,
        onResult: (List<HashTagModel>?) -> Unit
    ) {
        jobHash?.cancel()
        jobHash = viewModelScope.launch(coroutineExceptionHandler) {
            delay(PRE_REQUEST_DELAY)
            val tag = query.removePrefix("#").trim()
            onResult(
                if (tag.isEmpty()) emptyList()
                else listOf(HashTagModel(total = "0", tag = tag)).take(limit)
            )
        }
    }

    fun sendStoryPublishedEvent() {
        // local export has no analytics backend
    }

    companion object {
        private const val PRE_REQUEST_DELAY = 300L
    }
}