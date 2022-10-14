package com.katorabian.editor.presentation.callback

import android.os.CountDownTimer
import android.util.Log

class TimeIndicatorCallback(
    val maxDuration: Long
) {
    //qwerty
    @Volatile private var timer: CountDownTimer? = null
    var onStartCallback: (() -> Unit)? = null
    var onEndCallback: (() -> Unit)? = null
    var onTickCallback: ((Long) -> Unit)? = null

    /** Removes previous timer & creates new one */
    fun createTimer(): TimeIndicatorCallback {
        timer = object: CountDownTimer(maxDuration, 100L) {
            override fun onTick(millisUntilFinished: Long) {
                Log.e("videoTimer", "onTick: " + (maxDuration - millisUntilFinished).toString())
                onTickCallback?.invoke(maxDuration - millisUntilFinished)
            }
            override fun onFinish() {
                Log.e("videoTimer", "onFinish")
                onEndCallback?.invoke()
            }
        }
        return this
    }

    fun setOnStartCallback(callback: () -> Unit): TimeIndicatorCallback {
        onStartCallback = callback
        return this
    }

    fun setOnEndCallback(callback: () -> Unit): TimeIndicatorCallback {
        onEndCallback = callback
        return this
    }

    fun setOnTickCallback(callback: (Long) -> Unit): TimeIndicatorCallback {
        onTickCallback = callback
        return this
    }

    fun start(): TimeIndicatorCallback {
        onTickCallback?.invoke(0)
        timer?.start()
        return this
    }

    fun cancel(): TimeIndicatorCallback {
        timer?.cancel()
        timer = null
        onTickCallback?.invoke(0)
        return this
    }

    companion object {
        fun create(maxDuration: Long): TimeIndicatorCallback {
            return TimeIndicatorCallback(maxDuration)
        }
    }
}