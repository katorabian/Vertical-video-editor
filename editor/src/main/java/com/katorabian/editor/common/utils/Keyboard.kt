package com.katorabian.editor.common.utils

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.katorabian.editor.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

fun hideKeyboard(view: View?) {
    if (view == null) return
    runCatching {
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }
    view.clearFocus()
}

fun showKeyboardDeprecated(view: View) {
    view.requestFocus()
    val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    imm.showSoftInput(view, InputMethodManager.SHOW_FORCED)
}

fun Fragment.hideSoftKeyboard() {
    (activity as? AppCompatActivity)?.let {
        if (!it.isFinishing && !it.isDestroyed) {
            val inputMethodManager = it.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            it.currentFocus?.windowToken.let { token ->
                if (inputMethodManager.isAcceptingText) {
                    inputMethodManager.hideSoftInputFromWindow(token, 0)
                }
            }
        }
    }
}

class KeyboardListener {
    private val _kbOpenFlow = MutableStateFlow(0)
    private val kbOpenFlow = _kbOpenFlow.asStateFlow()

    fun setKeyboardHeightListener(
        fragment: Fragment,
        rootView: View,
        onHeightChanged: (Int) -> Unit
    ) {
        val activity = fragment.activity ?: return
        val lifecycleOwner = fragment.viewLifecycleOwner
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val keyboardHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            lifecycleOwner.lifecycleScope.launch {
                if (keyboardHeight >= activity.resources.getDimensionPixelSize(R.dimen.dp_64)) {
                    _kbOpenFlow.emit(keyboardHeight)
                } else {
                    _kbOpenFlow.emit(0)
                }
            }
            insets
        }
        lifecycleOwner.lifecycleScope.launch {
            kbOpenFlow.collect { keyboardHeight ->
                onHeightChanged(keyboardHeight)
            }
        }
    }

    fun setKeyboardVisibilityListener(
        activity: Activity?,
        lifecycleOwner: LifecycleOwner,
        visibilityCallback: (Boolean) -> Unit
    ) {
        val root = (activity ?: return).window.decorView
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            visibilityCallback(insets.isVisible(WindowInsetsCompat.Type.ime()))
            insets
        }
    }
}