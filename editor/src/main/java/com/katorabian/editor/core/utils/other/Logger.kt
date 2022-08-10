package com.katorabian.editor.core.utils.other

import android.util.Log

object Logger {
    fun logd(message: Any) = logd("", message)

    fun logd(shortTag: String, message: Any) {
        Log.d(shortTag.ifBlank { "Editor" }, message.toString())
    }

    fun loge(message: Any) = loge("", message)

    fun loge(shortTag: String, message: Any, exception: Throwable? = null) {
        val tag = shortTag.ifBlank { "Editor" }
        if (exception != null) {
            Log.e(tag, message.toString(), exception)
        } else if (message is Throwable) {
            Log.e(tag, Log.getStackTraceString(message))
        } else {
            Log.e(tag, message.toString())
        }
    }
}