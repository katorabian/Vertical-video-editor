package com.katorabian.editor.fragment.story_editor.helper

import com.katorabian.editor.core.R
import com.katorabian.editor.core.utils.other.Logger
import com.katorabian.editor.fragment.story_editor.FFmpegStoryCreatorServiceManager.Companion.FIRST_PART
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
        Logger.loge("vidx", "RxFFmpegSubscriber::onFinish")
        mWeakReference.get()?.apply {
            val calcProgress: Pair<Int, Int> = calcProgress(100)
            updateProgress(calcProgress.first, calcProgress.second)
            continuation.resumeWith(Result.success(FFmpegResult.Success))
        }?: Logger.loge("vidx", "RxFFmpegSubscriber::onFinish: weakReference lost")
    }

    override fun onProgress(progress: Int, progressTime: Long) {
        Logger.logd("vidx", "progress: $progress, progressTime: $progressTime")
        mWeakReference.get()?.apply {
            CoroutineScope(Dispatchers.Main).launch {
                val calcProgress: Pair<Int, Int> = calcProgress(progress)
                updateProgress(calcProgress.first, calcProgress.second)
            }
        }?: Logger.loge("vidx", "RxFFmpegSubscriber::onProgress: weakReference lost")
    }

    override fun onCancel() {
        Logger.loge("vidx", "RxFFmpegSubscriber::onCancel")
        mWeakReference.get()?.apply {
            CoroutineScope(Dispatchers.Main).launch {
                showToast(R.string.video_compilation_canceled)
            }
            continuation.resumeWith(Result.success(FFmpegResult.Cancel))
        }?: Logger.loge("vidx", "RxFFmpegSubscriber::onCancel: weakReference lost")
    }

    override fun onError(message: String) {
        Logger.loge("onError $message")
        mWeakReference.get()?.apply {
            CoroutineScope(Dispatchers.Main).launch {
                showToast(R.string.video_build_error)
            }
            Logger.loge("vidx", "An error occurred：$message")
            continuation.resumeWith(Result.success(FFmpegResult.Failure))
        }?: Logger.loge("vidx", "RxFFmpegSubscriber::onError: weakReference lost")
    }

    private fun calcProgress(rawProgress: Int): Pair<Int, Int> {
        return if (phasesCount > 1) {
            val totalPercents = phasesCount * 100
            val totalCompletePercent = ((videoEditPhase - 1) * 100) + rawProgress
            totalCompletePercent to totalPercents
        } else rawProgress to 100
    }


    enum class FFmpegResult { Success, Failure, Cancel }
}