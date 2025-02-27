package com.katorabian.editor.core.utils.ui

import android.widget.EditText

object EditTextExtensions {
    fun EditText.setSafeText(text: String) {
        if (this.text.toString() != text)
            setText(text)
    }
}