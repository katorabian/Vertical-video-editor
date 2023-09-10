package com.katorabian.editor.fragment.story_editor

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.app.job.JobWorkItem
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.widget.Toast
import androidx.core.net.toUri
import com.katorabian.base.EMPTY_STRING
import com.katorabian.base.NOT_FOUND
import com.katorabian.editor.base.presentation.activity.MainActivity
import com.katorabian.editor.core.SUFFIX_TEMP
import com.katorabian.editor.core.helpers.PathUtil.extractMimeTypeFromUrl
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.utils.other.Logger
import com.katorabian.editor.fragment.story_editor.FFmpegStoryCreatorServiceManager.Companion.MEDIA_HEIGHT
import com.katorabian.editor.fragment.story_editor.FFmpegStoryCreatorServiceManager.Companion.MEDIA_WIDTH
import com.katorabian.editor.fragment.story_editor.FFmpegStoryCreatorServiceManager.Companion.ROOT_VIEW_HEIGHT
import com.katorabian.editor.fragment.story_editor.FFmpegStoryCreatorServiceManager.Companion.ROOT_VIEW_WIDTH
import com.katorabian.editor.fragment.story_editor.FFmpegStoryCreatorServiceManager.Companion.VIDEO_VIEW_HEIGHT
import com.katorabian.editor.fragment.story_editor.FFmpegStoryCreatorServiceManager.Companion.VIDEO_VIEW_WIDTH
import com.katorabian.editor.fragment.story_editor.helper.FFmpegSubscriber
import com.katorabian.editor.fragment.story_editor.helper.ManagerCalculations
import com.katorabian.editor.fragment.story_editor.helper.NotificationHelper
import com.katorabian.editor.fragment.story_editor.helper.NotificationSender
import io.microshow.rxffmpeg.RxFFmpegInvoke
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.suspendCoroutine


class FFmpegStorySaverServiceManager : JobService(), NotificationSender {
    private enum class FFmpegOperation {
        IMAGE_TO_VIDEO,
        QUALITY,
        STICKER,
        SAVE_TO_STORAGE
    }

    @Volatile
    private var jobParams: JobParameters? = null
    @Volatile
    private var currentWorkItem: JobWorkItem? = null

    private val notifHelper = NotificationHelper(this)

    override fun onCreate() {
        super.onCreate()
        notifHelper.createNotificationChannel(this)
        startForeground(
            NotificationHelper.NOTIFICATION_ID,
            notifHelper.createNotification(this)
        )
    }

    override fun onStartJob(params: JobParameters?): Boolean {
        loge("onStartJob")
        jobParams = params
        completeCurrentAndGoNext()
        return true
    }

    private fun completeCurrentAndGoNext() {
        buildDir = null
        scope.launch {
            loge("completeCurrentAndGoNext")
            if (jobParams != null) {
                val prevWorkItem = currentWorkItem
                if (prevWorkItem != null) { //если ранее была инициализирована работа
                    jobParams?.completeWork(prevWorkItem) //засчитываем ее выполненной
                }

                val nextWorkItem = jobParams?.dequeueWork() //извлекаем следующую задачу
                currentWorkItem = nextWorkItem

                if (nextWorkItem != null) {
                    isSend.set(false)
                    handleData(nextWorkItem) //берем в работу
                } else
                    jobFinished(jobParams, false)
            } else
                jobFinished(jobParams, false)
        }
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        loge("onStopJob")
        notifHelper.notifyProcessEnded(this, NotificationHelper.Purpose.CANCEL)
        return false //TODO Возобновлять в случае ошибки?
    }

    override fun onDestroy() {
        if (isSend.get()) {
            notifHelper.notifyProcessEnded(
                this, NotificationHelper.Purpose.COMPLETE
            )
        }

        ffmpegSubscriber?.dispose() //аналог job.cancel() но в библиотеке RX
        scope.cancel()
        super.onDestroy()
    }


    private val context: Context get() = applicationContext
    private var ffmpegSubscriber: FFmpegSubscriber? = null
    private val calcs = ManagerCalculations()
    private val scope = CoroutineScope(Dispatchers.Default)
    private var isSend: AtomicBoolean = AtomicBoolean(false)

    private var srcFilePath: String = EMPTY_STRING

    @Volatile
    private var foregroundClickStickerPath: String? = null
    private var srcMimeType: String? = null

    private var buildDir: File? = null
    private fun initAndGetBuildDir() = sourceFileCopy(
        context, File(srcFilePath).toUri(), STORY_BUILD_RESULT_SUFFIX
    )?.also {
        buildDir = it
        if (!it.exists()) {
            it.parentFile?.mkdirs()
            it.mkdir()
        }
    }

    private fun runSaveVideoWithStickers(intent: Intent) {
        val url = srcFilePath

        //переопределяем сырец на хранилище для редактора
        val regularSrcFileName = "downloadStory${System.currentTimeMillis()}.mp4"
        val regularSrcFile = File(context.filesDir.path + SUFFIX_TEMP, regularSrcFileName)
        srcFilePath = regularSrcFile.absolutePath
        if (!regularSrcFile.exists()) {
            regularSrcFile.parentFile?.mkdirs()
        }

        //определяем тип сырца. вдруг это картинка а не видео
        val mimeType = extractMimeTypeFromUrl(url)
        srcMimeType = mimeType

        //хранилище для сырца
        val tempDestinationExt = mimeType?.split('/')?.last()?: "mp4"
        val tempDestinationName = "tempDownloadStory.$tempDestinationExt"
        val tempDestination = File(context.filesDir.path + SUFFIX_TEMP, tempDestinationName)
        if (!tempDestination.exists()) {
            tempDestination.parentFile?.mkdirs()
        }

        val inputStream = URL(url).openStream()
        val outputStream = FileOutputStream(tempDestination)

        val buffer = ByteArray(4096)
        var count: Int
        while (inputStream.read(buffer).also { count = it } != NOT_FOUND) {
            outputStream.write(buffer, 0, count)
        }
        inputStream.close()
        outputStream.close()

        val retriever = MediaMetadataRetriever()
        var mediaWidth: Int?
        var mediaHeight: Int?

        try {
            retriever.setDataSource(tempDestination.absolutePath)
            mediaWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt()
            mediaHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt()
        } catch (e: Exception) {
            mediaWidth = intent.getIntExtra(ROOT_VIEW_WIDTH, ZERO_INT)
            mediaHeight = intent.getIntExtra(ROOT_VIEW_HEIGHT, ZERO_INT)
        } finally {
            retriever.release()
        }

        //инициализируем калькулятор
        Intent(intent).apply {
            putExtra(MEDIA_WIDTH, mediaWidth)
            putExtra(MEDIA_HEIGHT, mediaHeight)
            calcs.extractValues(this)
        }

        if (mimeType?.split('/')?.first() == "image") {
            runEditorWithCallbacks(FFmpegOperation.IMAGE_TO_VIDEO, tempDestination)
        } else {
            runEditorWithCallbacks(FFmpegOperation.QUALITY, tempDestination)
        }
    }

    private fun runEditorWithCallbacks(
        operation: FFmpegOperation,
        initialFile: File? = null
    ) {
        logd("runEditorWithCallbacks::${operation.name}")
        /** Инициализировать каждый раз! Не исправлять!*/
        val readFrom: File = sourceFileCopy(
            context, File(initialFile?.absolutePath?: srcFilePath).toUri(), STORY_COPY_SUFFIX
        ) ?: run {
            jobFinished(jobParams, false)
            return
        }
        if (!readFrom.exists()) {
            readFrom.parentFile?.mkdirs()
            readFrom.mkdir()
        }

        val commandPrefix = StringBuilder(C_MAIN_PREFIX).append(readFrom).append(' ') // input
        if (operation !in arrayOf(FFmpegOperation.STICKER, FFmpegOperation.SAVE_TO_STORAGE))
            commandPrefix.append(C_MAX_QUEUE_SIZE).append(' ')

        val outputFile = when (operation) {
            FFmpegOperation.IMAGE_TO_VIDEO, FFmpegOperation.QUALITY -> srcFilePath
            FFmpegOperation.STICKER, FFmpegOperation.SAVE_TO_STORAGE -> (buildDir?: initAndGetBuildDir())?.absolutePath
        }
        val commandSuffix = StringBuilder(C_MAIN_SUFFIX)
            .append(C_BIT_SPEED_LIMIT).append(' ')
            .append(outputFile)

        val command = StringBuilder()
        when (operation) {
            FFmpegOperation.IMAGE_TO_VIDEO -> { command
                .append(C_START_COMMAND).append(' ')
                .append(C_LOOP).append(' ')
                .append(C_TIME_LIMIT).append(' ')
                .append(C_INPUT).append(' ').append(initialFile).append(' ')
                .append(C_VIDEO_CODEC).append(' ')
                .append(C_COLOR_SPACE_FORMAT).append(' ').append(srcFilePath)

                commandPrefix.clear()
                commandSuffix.clear()
            }
            FFmpegOperation.QUALITY -> command
                /** QUALITY */
                .append(C_VIDEO_CODEC).append(' ')
                .append(C_COLOR_SPACE_FORMAT).append(' ')
//                .append(C_FRAMERATE_LIMIT).append(' ')
                /** SCALE */
                .append(C_VIDEO_FILTER).append(' ')
                .append(C_SAVE_LENGTH).append(',')
                .append(C_SCALE)
                .append(calcs.scaledWidth.toInt()).append(':')
                .append(calcs.scaledHeight.toInt())
            FFmpegOperation.STICKER -> command
                .append(C_INPUT).append(' ').append(foregroundClickStickerPath).append(' ')
                .append(C_FILTER_COMPLEX).append(' ').append(C_OVERLAY)
                .append(COORD_AXIS_MIN).append(':')
                .append(COORD_AXIS_MIN)
            FFmpegOperation.SAVE_TO_STORAGE -> {
                onVideoStoreComplete()
                return
            }
        }

        val commands: Array<String> = commandPrefix
            .append(command)
            .append(commandSuffix)
            .also {
                loge(command.toString())
                loge(it.toString())
            }
            .split(" ").toTypedArray()

        scope.launch {
            val ffmpegResult = runFFmpegEditProcess(
                arrayOfCommands = commands,
                videoEditPhase = operation.ordinal + ITER,
                phasesCount = FFmpegOperation.values().count()
            )

            when (ffmpegResult) {
                FFmpegSubscriber.FFmpegResult.Success -> {
                    toggleServiceStageFrom(operation)
                }
                FFmpegSubscriber.FFmpegResult.Failure -> {
                    completeCurrentAndGoNext()
                }
                FFmpegSubscriber.FFmpegResult.Cancel -> {
                    jobFinished(jobParams, false) //Перезапускать?
                }
            }
        }
    }

    private suspend fun runFFmpegEditProcess(
        arrayOfCommands: Array<String>,
        videoEditPhase: Int = FIRST_PART,
        phasesCount: Int = FIRST_PART,
    ): FFmpegSubscriber.FFmpegResult {
        return suspendCoroutine { continuation -> //coroutine callback trigger
            val subscriber = FFmpegSubscriber(
                manager = this@FFmpegStorySaverServiceManager,
                continuation = continuation,
                videoEditPhase = videoEditPhase,
                phasesCount = phasesCount,
            )
            ffmpegSubscriber = subscriber
            RxFFmpegInvoke.getInstance().runCommand(arrayOfCommands, subscriber)
        }
    }

    private fun toggleServiceStageFrom(currOperation: FFmpegOperation) {
        when (currOperation) {
            FFmpegOperation.IMAGE_TO_VIDEO -> runEditorWithCallbacks(FFmpegOperation.QUALITY)
            FFmpegOperation.QUALITY -> runEditorWithCallbacks(
                if (foregroundClickStickerPath != null)
                    FFmpegOperation.STICKER
                else
                    FFmpegOperation.SAVE_TO_STORAGE
            )
            FFmpegOperation.STICKER -> runEditorWithCallbacks(FFmpegOperation.SAVE_TO_STORAGE)
            FFmpegOperation.SAVE_TO_STORAGE -> completeCurrentAndGoNext()
        }
    }

    private fun onVideoStoreComplete() {
        val intent = Intent(MainActivity.BROADCAST_ACTION)
        intent.putExtra(MainActivity.PARAM_COVER_RESULT, buildDir?.absolutePath)
        intent.putExtra(MainActivity.SAVE_TO_STORAGE, true)
        sendBroadcast(intent)

        completeCurrentAndGoNext()
    }

    private fun handleData(params: JobWorkItem) {
        params.intent.apply {
            srcFilePath = getStringExtra(SRC_FILE_PATH) ?: EMPTY_STRING
            foregroundClickStickerPath = getStringExtra(FOREGROUND_CLICK_STICKER_PATH)
            runSaveVideoWithStickers(params.intent)
        }
    }

    override fun updateProgress(progress: Int, max: Int) {
        notifHelper.updateProgress(this, SINGLE_PART, SINGLE_PART, progress, max)
    }

    override fun showToast(resId: Int) {
        Toast.makeText(context, getString(resId), Toast.LENGTH_SHORT).show()
    }

    private fun StringBuilder.logPreCropData(): StringBuilder {
        loge("mediaWidth / mediaHeight: ${calcs.mediaWidth} / ${calcs.mediaHeight}")
        loge("corrMediaWidth / corrMediaHeight: ${calcs.corrMediaWidth} / ${calcs.corrMediaHeight}")
        loge("videoViewRatio: ${calcs.videoViewRatio}")
        loge("mediaRatio: ${calcs.mediaRatio}")
        return this
    }

    private fun StringBuilder.logSqrtData(): StringBuilder {
        loge("scaledWidth / scaledHeight`: ${calcs.scaledWidth} / ${calcs.scaledHeight}`")
        loge("scaleX / scaleY: ${calcs.scaledWidth} / ${calcs.scaledHeight}")
        return this
    }

    companion object {
        private const val STORY_COPY_SUFFIX = "storyCopy.mp4"
        private val STORY_BUILD_RESULT_SUFFIX
            get() = "storyVideo${Date().time}.mp4"

        internal const val ZERO_INT = 0
        internal const val COORD_AXIS_MIN = 0
        internal const val SINGLE_PART = 1 //video less then 15 sec => no need to cut
        private const val ITER = 1
        internal const val FIRST_PART = 1

        /** Commands patterns */
        private const val C_START_COMMAND = "ffmpeg"
        private const val C_FRAMERATE_LIMIT = "-r:v 24" //24 fps is too low
        private const val C_MAIN_PREFIX = "ffmpeg -y -i "
        private const val C_MAIN_SUFFIX = " -preset superfast -crf 23 "
        private const val C_INPUT = "-i"
        private const val C_VIDEO_FILTER = "-vf"
        private const val C_FILTER_COMPLEX = "-filter_complex"
        private const val C_TIME_LIMIT = "-t 15"
        private const val C_BIT_SPEED_LIMIT = "-b:v 5M -strict -2"
        private const val C_VIDEO_CODEC = "-c:v libx264"
        private const val C_COLOR_SPACE_FORMAT = "-pix_fmt yuv420p"
        private const val C_SAVE_LENGTH = "setpts=PTS" //abort bad consequences from framerate limit
        private const val C_LOOP = "-loop 1" //for image
        private const val C_SCALE = "scale="
        private const val C_OVERLAY = "overlay="
        private const val C_MAX_QUEUE_SIZE = "-max_muxing_queue_size 9999"

        private const val SRC_FILE_PATH = "src_file_path"
        private const val FOREGROUND_CLICK_STICKER_PATH = "foreground_click_sticker_path"

        private const val JOB_ID = 111
        fun enqueueJob(context: Context, data: Intent) {
            val componentName =
                ComponentName(context, FFmpegStorySaverServiceManager::class.java)
            val jobInfo = JobInfo.Builder(JOB_ID, componentName)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build()
            val jobScheduler = context.getSystemService(JOB_SCHEDULER_SERVICE) as JobScheduler

            val workItem = JobWorkItem(data)
            jobScheduler.enqueue(jobInfo, workItem)
        }

        fun newIntent(
            srcFilePath: String,
            videoViewWidth: Int,
            videoViewHeight: Int,
            clickStickerPath: String?
        ): Intent {
            return Intent().apply {
                putExtra(SRC_FILE_PATH, srcFilePath)
                putExtra(VIDEO_VIEW_WIDTH, videoViewWidth.toFloat())
                putExtra(VIDEO_VIEW_HEIGHT, videoViewHeight.toFloat())
                putExtra(ROOT_VIEW_WIDTH, videoViewWidth)
                putExtra(ROOT_VIEW_HEIGHT, videoViewHeight)
                putExtra(MEDIA_WIDTH, videoViewWidth) // вычислять и добавлять данные в handleData
                putExtra(MEDIA_HEIGHT, videoViewHeight) // вычислять и добавлять данные в handleData
                putExtra(FOREGROUND_CLICK_STICKER_PATH, clickStickerPath)
            }
        }

        private fun loge(message: String) = Logger.loge(
            "vidx",
            "${FFmpegStorySaverServiceManager::class.java.simpleName}: $message"
        )
        private fun logd(message: String) = Logger.logd(
            "vidx",
            "${FFmpegStorySaverServiceManager::class.java.simpleName}: $message"
        )
    }
}