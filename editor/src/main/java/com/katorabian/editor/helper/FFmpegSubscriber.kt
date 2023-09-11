package com.katorabian.editor.fragment.story_editor.helper

import com.katorabian.editor.core.R
import com.katorabian.editor.core.utils.other.Logger
import io.microshow.rxffmpeg.RxFFmpegSubscriber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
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
        val notifSender = mWeakReference.get()

        if (notifSender != null) {
            val calcProgress: Pair<Int, Int> = calcProgress(progress)
            notifSender.updateProgress(calcProgress.first, calcProgress.second)
        } else {
            Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onProgress: weakReference lost")
        }
    }

    override fun onCancel() {
        Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onCancel")
        val notifSender = mWeakReference.get()

        if (notifSender != null) {
            notifSender.showToastOnUiThread(R.string.video_compilation_canceled)
            continuation.resumeWith(Result.success(FFmpegResult.Cancel))
        } else {
            Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onCancel: weakReference lost")
        }
    }

    override fun onError(message: String) {
        Logger.loge("onError $message")
        val notifSender = mWeakReference.get()

        if (notifSender != null) {
            notifSender.showToastOnUiThread(R.string.video_build_error)
            continuation.resumeWith(Result.success(FFmpegResult.Failure))
        } else {
            Logger.loge(VIDX_LOG_TAG, "RxFFmpegSubscriber::onError: weakReference lost")
            Logger.loge(VIDX_LOG_TAG, "An error occurred：$message")
        }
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