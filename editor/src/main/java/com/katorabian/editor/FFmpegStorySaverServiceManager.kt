package com.katorabian.editor

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.app.job.JobWorkItem
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.net.toUri
import com.katorabian.editor.base.EMPTY_STRING
import com.katorabian.editor.base.IMAGE_KEY
import com.katorabian.editor.base.NOT_FOUND
import com.katorabian.editor.base.SPACE
import com.katorabian.editor.base.VIDEO_MP4_EXT
import com.katorabian.editor.base.ZERO
import com.katorabian.editor.core.SUFFIX_TEMP
import com.katorabian.editor.core.helpers.PathUtil.extractMimeType
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.utils.other.Logger
import com.katorabian.editor.helper.COORD_AXIS_MIN
import com.katorabian.editor.helper.FFmpegSubscriber
import com.katorabian.editor.helper.FIRST_PART
import com.katorabian.editor.helper.MEDIA_HEIGHT
import com.katorabian.editor.helper.MEDIA_WIDTH
import com.katorabian.editor.helper.NotificationHelper
import com.katorabian.editor.helper.NotificationSender
import com.katorabian.editor.helper.ROOT_VIEW_HEIGHT
import com.katorabian.editor.helper.ROOT_VIEW_WIDTH
import com.katorabian.editor.helper.SINGLE_PART
import com.katorabian.editor.helper.SRC_FILE_PATH_KEY
import com.katorabian.editor.helper.StoryManagerCalculations
import com.katorabian.editor.helper.VIDEO_VIEW_HEIGHT
import com.katorabian.editor.helper.VIDEO_VIEW_WIDTH
import com.katorabian.editor.helper.VideoEditorKeys.BROADCAST_ACTION
import com.katorabian.editor.helper.VideoEditorKeys.PARAM_COVER_RESULT
import com.katorabian.editor.helper.VideoEditorKeys.SAVE_TO_STORAGE
import com.katorabian.editor.helper.dateFormatPattern
import io.microshow.rxffmpeg.RxFFmpegInvoke
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(
            "FFmpegStorySaverServiceManager error",
            null,
            throwable
        )
    }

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
        toastHandler = Handler(Looper.getMainLooper())
        completeCurrentAndGoNext()
        return true
    }

    private fun completeCurrentAndGoNext() {
        buildDir = null
        calcScope.launch {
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
        return true
    }

    override fun onDestroy() {
        if (isSend.get()) {
            notifHelper.notifyProcessEnded(
                this, NotificationHelper.Purpose.COMPLETE
            )
        }

        ffmpegSubscriber?.dispose() //аналог job.cancel() но в библиотеке RX
        toastHandler = null
        mainScope.cancel()
        calcScope.cancel()
        ioScope.cancel()
        super.onDestroy()
    }


    private val context: Context get() = applicationContext
    private var ffmpegSubscriber: FFmpegSubscriber? = null
    private val calcs = StoryManagerCalculations()
    private val mainScope = CoroutineScope(Dispatchers.Main + coroutineExceptionHandler)
    private val calcScope = CoroutineScope(Dispatchers.Default + coroutineExceptionHandler)
    private val ioScope = CoroutineScope(Dispatchers.IO + coroutineExceptionHandler)
    private var toastHandler: Handler? = null
    private var isSend: AtomicBoolean = AtomicBoolean(false)

    private var srcFilePath: String = EMPTY_STRING

    @Volatile
    private var foregroundClickStickerPath: String? = null
    private var srcMimeType: String? = null

    private var buildDir: File? = null
    private suspend fun initAndGetBuildDir(): File? = withContext(ioScope.coroutineContext) {
        sourceFileCopy(
            context, File(srcFilePath).toUri(), STORY_RESULT_NAME
        )?.also {
            buildDir = it
            if (!it.exists()) {
                it.parentFile?.mkdirs()
                it.mkdir()
            }
        }
    }

    private fun runSaveVideoWithStickers(intent: Intent) {
        val url = srcFilePath

        //инициируем файл для всего сервиса-обработчика
        val sdf = SimpleDateFormat(dateFormatPattern, Locale.ROOT)
        val regularSrcFileName = "$REGULAR_FILE_NAME_PREFIX${sdf.format(Date())}.$currVideoExt"
        val regularSrcFile = File(context.filesDir.path + SUFFIX_TEMP, regularSrcFileName)
        srcFilePath = regularSrcFile.absolutePath
        if (!regularSrcFile.exists()) {
            regularSrcFile.parentFile?.mkdirs()
        }

        //определяем тип изначальной медяхи. вдруг это картинка а не видео
        val mimeType = extractMimeType(File(url))
        Logger.loge("mimeType: ", mimeType.toString())
        srcMimeType = mimeType

        //хранилище для изначальной медяхи
        currVideoExt = mimeType?.split('/')?.last() ?: VIDEO_MP4_EXT
        val tempDestinationName = TEMP_FILE_PATH
        val tempDestination = File(context.filesDir.path + SUFFIX_TEMP, tempDestinationName)
        if (!tempDestination.exists()) {
            tempDestination.parentFile?.mkdirs()
        }

        val inputStream = URL(url).openStream()
        val outputStream = FileOutputStream(tempDestination)

        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count: Int
        while (inputStream.read(buffer).also { count = it } != NOT_FOUND) {
            outputStream.write(buffer, ZERO, count)
        }
        inputStream.close()
        outputStream.close()

        val retriever = MediaMetadataRetriever()
        var mediaWidth: Int?
        var mediaHeight: Int?

        try {
            retriever.setDataSource(tempDestination.absolutePath)
            mediaWidth =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt()
            mediaHeight =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt()
        } catch (e: Exception) {
            mediaWidth = intent.getIntExtra(ROOT_VIEW_WIDTH, ZERO)
            mediaHeight = intent.getIntExtra(ROOT_VIEW_HEIGHT, ZERO)
        } finally {
            retriever.release()
        }

        //инициализируем калькулятор
        Intent(intent).apply {
            putExtra(MEDIA_WIDTH, mediaWidth)
            putExtra(MEDIA_HEIGHT, mediaHeight)
            calcs.extractValues(this)
        }

        if (mimeType?.split('/')?.first() == IMAGE_KEY) {
            runEditorWithCallbacks(FFmpegOperation.IMAGE_TO_VIDEO, tempDestination)
        } else {
            runEditorWithCallbacks(FFmpegOperation.QUALITY, tempDestination)
        }
    }

    private fun runEditorWithCallbacks(
        operation: FFmpegOperation,
        initialFile: File? = null
    ) = mainScope.launch {
        logd("runEditorWithCallbacks::${operation.name}")
        /** Инициализировать каждый раз! Не исправлять!*/
        val readFrom: File = withContext(ioScope.coroutineContext) {
            sourceFileCopy(
                context,
                File(initialFile?.absolutePath ?: srcFilePath).toUri(),
                STORY_COPY_NAME
            )
        } ?: run {
            jobFinished(jobParams, false)
            return@launch
        }
        if (!readFrom.exists()) {
            readFrom.parentFile?.mkdirs()
            readFrom.mkdir()
        }

        val commandPrefix = StringBuilder(C_MAIN_PREFIX).append(readFrom).append(' ') // input
        if (operation !in arrayOf(FFmpegOperation.STICKER, FFmpegOperation.SAVE_TO_STORAGE))
            commandPrefix.append(C_MAX_QUEUE_SIZE).append(' ')

        val outputFile = when (operation) {
            FFmpegOperation.IMAGE_TO_VIDEO, FFmpegOperation.QUALITY -> {
                srcFilePath
            }

            FFmpegOperation.STICKER, FFmpegOperation.SAVE_TO_STORAGE -> {
                (buildDir ?: initAndGetBuildDir())?.absolutePath
            }
        }
        val commandSuffix = StringBuilder(C_MAIN_SUFFIX)
            .append(C_BIT_SPEED_LIMIT).append(' ')
            .append(outputFile)

        val command = StringBuilder()
        when (operation) {
            FFmpegOperation.IMAGE_TO_VIDEO -> {
                command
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
                .append(C_FRAMERATE_LIMIT).append(' ')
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
                return@launch
            }
        }

        val commands: Array<String> = commandPrefix
            .append(command)
            .append(commandSuffix)
            .also {
                loge(command.toString())
                loge(it.toString())
            }
            .split(SPACE).toTypedArray()

        calcScope.launch {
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
        kotlin.runCatching {
            File(File(srcFilePath).parentFile, STORY_COPY_NAME).delete()
            File(File(srcFilePath).parentFile, TEMP_FILE_PATH).delete()
            File(srcFilePath).delete()
        }
        val intent = Intent(BROADCAST_ACTION)
        intent.putExtra(PARAM_COVER_RESULT, buildDir?.absolutePath)
        intent.putExtra(SAVE_TO_STORAGE, true)
        sendBroadcast(intent)

        completeCurrentAndGoNext()
    }

    private fun handleData(params: JobWorkItem) {
        params.intent.apply {
            srcFilePath = getStringExtra(SRC_FILE_PATH_KEY) ?: EMPTY_STRING
            foregroundClickStickerPath = getStringExtra(FOREGROUND_CLICK_STICKER_PATH)
            runSaveVideoWithStickers(params.intent)
        }
    }

    override fun updateProgress(progress: Int, max: Int) {
        notifHelper.updateProgress(this, SINGLE_PART, SINGLE_PART, progress, max)
    }

    override fun showToastOnUiThread(resId: Int) {
        toastHandler?.post {
            Toast.makeText(context.applicationContext, getString(resId), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        @Volatile
        private var currVideoExt: String = VIDEO_MP4_EXT
        private val TEMP_FILE_PATH get() = "$TEMP_FILE_NAME_PREFIX.$currVideoExt"
        private const val TEMP_FILE_NAME_PREFIX = "tempStorySaverFile"
        private const val REGULAR_FILE_NAME_PREFIX = "storySaverFile_"
        private val STORY_COPY_NAME get() = "saved_storyCopy.$currVideoExt"
        private val STORY_RESULT_NAME: String
            get() {
                val sdf = SimpleDateFormat(dateFormatPattern, Locale.ROOT)
                return "saved_story_video_${sdf.format(Date())}.$currVideoExt"
            }

        private const val ITER = 1

        /** Commands patterns */
        private const val C_START_COMMAND = "ffmpeg"
        private const val C_FRAMERATE_LIMIT = "-r:v 30" //30 fps is too low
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

        private const val FOREGROUND_CLICK_STICKER_PATH = "foreground_click_sticker_path"

        private const val JOB_ID = 223322
        fun enqueueJob(context: Context, data: Intent) {
            val componentName =
                ComponentName(context, FFmpegStorySaverServiceManager::class.java)
            val jobInfo = JobInfo.Builder(JOB_ID, componentName)
                .apply {
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                        setRequiresStorageNotLow(true)                    }
                }.build()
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
                putExtra(SRC_FILE_PATH_KEY, srcFilePath)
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