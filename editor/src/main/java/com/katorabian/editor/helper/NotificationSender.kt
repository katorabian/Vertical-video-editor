package com.katorabian.editor.fragment.story_editor.helper

interface NotificationSender {
    fun updateProgress(progress: Int, max: Int = MAX_PERCENT)
    fun showToastOnUiThread(resId: Int)
}