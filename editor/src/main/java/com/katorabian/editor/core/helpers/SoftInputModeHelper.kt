package com.katorabian.editor.core.helpers

import android.view.WindowManager
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleObserver
import com.katorabian.editor.core.helpers.UiHelper.getSoftInputMode

/**
 * Lifecycle operating class for changing soft input mode
 * during fragment lifecycle
 * in single activity application
 * */
class SoftInputModeHelper(
    fragment: Fragment,
    private val preferMode: Int = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
) {
    private var originalWinSoftInputMode: Int? = null

    private val observer: LifecycleObserver by lazy {
        LifecycleEventObserver { source, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> {
                    originalWinSoftInputMode = fragment.activity?.window?.getSoftInputMode()
                    fragment.activity?.window?.setSoftInputMode(preferMode)
                }
                Lifecycle.Event.ON_DESTROY -> {
                    originalWinSoftInputMode?.let {
                        fragment.activity?.window?.setSoftInputMode(it)
                    }
                    fragment.lifecycle.removeObserver(observer)
                }
            }
        }
    }

    init {
        fragment.lifecycle.addObserver(observer)
    }

    companion object {
        fun Fragment.changeSoftInputModeForLifecycle(
            preferMode: Int = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        ): SoftInputModeHelper {
            return SoftInputModeHelper(this, preferMode)
        }
    }
}