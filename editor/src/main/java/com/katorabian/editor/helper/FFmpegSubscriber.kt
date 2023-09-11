package com.katorabian.editor.fragment.story_editor.helper

import com.katorabian.editor.core.R
import com.katorabian.editor.core.utils.other.Logger
import io.microshow.rxffmpeg.RxFFmpegSubscriber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import kotlin.coroutines.Continuation

class FFmpegSubscriber(
    manager: NotificationSender,
    private val continuation: Continuation<FFmpegResult>,
    private val videoEditPhase: Int = FIRST_PART,
    private val phasesCount: Int = FIRST_PART,
) : RxFFmpegSubscriber() {
    private val mWeakReference = WeakReference(manager)

    override fun onFinish() {
        Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onFinish")
        mWeakReference.get()?.apply {
            val calcProgress: Pair<Int, Int> = calcProgress(MAX_PERCENT)
            updateProgress(calcProgress.first, calcProgress.second)
            continuation.resumeWith(Result.success(FFmpegResult.Success))
        }?: Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onFinish: weakReference lost")
    }

    override fun onProgress(progress: Int, progressTime: Long) {
        Logger.logd(VIDX_LOG_TAG, "progress: $progress, progressTime: $progressTime")
        mWeakReference.get()?.apply {
            CoroutineScope(Dispatchers.Main).launch {
                val calcProgress: Pair<Int, Int> = calcProgress(progress)
                updateProgress(calcProgress.first, calcProgress.second)
            }
        }?: Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onProgress: weakReference lost")
    }

    override fun onCancel() {
        Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onCancel")
        mWeakReference.get()?.apply {
            CoroutineScope(Dispatchers.Main).launch {
                showToast(R.string.video_compilation_canceled)
            }
            continuation.resumeWith(Result.success(FFmpegResult.Cancel))
        }?: Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onCancel: weakReference lost")
    }

    override fun onError(message: String) {
        Logger.loge("onError $message")
        mWeakReference.get()?.apply {
            CoroutineScope(Dispatchers.Main).launch {
                showToast(R.string.video_build_error)
            }
            Logger.loge(VIDX_LOG_TAG, "An error occurred：$message")
            continuation.resumeWith(Result.success(FFmpegResult.Failure))
        }?: Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onError: weakReference lost")
    }

    private fun calcProgress(rawProgress: Int): Pair<Int, Int> {
        return if (phasesCount > ONE) {
            val totalPercents = phasesCount * MAX_PERCENT
            val totalCompletePercent = ((videoEditPhase - ONE) * MAX_PERCENT) + rawProgress
            totalCompletePercent to totalPercents
        } else rawProgress to 100
    }


    enum class FFmpegResult { Success, Failure, Cancel }

}