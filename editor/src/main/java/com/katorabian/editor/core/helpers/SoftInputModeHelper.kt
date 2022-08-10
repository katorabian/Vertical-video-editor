package com.katorabian.editor.core.helpers

import android.view.WindowManager
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleObserver

class SoftInputModeHelper(
    fragment: Fragment,
    private val preferMode: Int = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
) {
    private var originalWinSoftInputMode: Int? = null

    private val observer: LifecycleObserver by lazy {
        LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> {
                    originalWinSoftInputMode =
                        fragment.activity?.window?.attributes?.softInputMode
                    fragment.activity?.window?.setSoftInputMode(preferMode)
                }

                Lifecycle.Event.ON_DESTROY -> {
                    originalWinSoftInputMode?.let {
                        fragment.activity?.window?.setSoftInputMode(it)
                    }
                    fragment.lifecycle.removeObserver(observer)
                }

                else -> {}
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