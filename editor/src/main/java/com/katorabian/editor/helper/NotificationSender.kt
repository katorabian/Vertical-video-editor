package com.katorabian.editor.fragment.story_editor.helper

interface NotificationSender {
    fun updateProgress(progress: Int, max: Int = 100)
    fun showToast(resId: Int)
}