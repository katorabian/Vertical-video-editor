package com.katorabian.editor.fragment.story_editor

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.app.job.JobWorkItem
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.net.toUri
import com.katorabian.base.EMPTY_STRING
import com.katorabian.base.SPACE
import com.katorabian.base.VIDEO_MP4_EXT
import com.katorabian.base.ZERO
import com.katorabian.editor.base.presentation.activity.MainActivity
import com.katorabian.editor.base.presentation.fragment.main.MainFragmentV2
import com.katorabian.editor.core.helpers.PathUtil.extractMimeTypeFromUrl
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.utils.other.Logger
import com.katorabian.editor.fragment.story_editor.helper.COORD_AXIS_MIN
import com.katorabian.editor.fragment.story_editor.helper.DOMINANT_COLOR
import com.katorabian.editor.fragment.story_editor.helper.FFmpegSubscriber
import com.katorabian.editor.fragment.story_editor.helper.FIRST_PART
import com.katorabian.editor.fragment.story_editor.helper.MEDIA_HEIGHT
import com.katorabian.editor.fragment.story_editor.helper.MEDIA_WIDTH
import com.katorabian.editor.fragment.story_editor.helper.ManagerCalculations
import com.katorabian.editor.fragment.story_editor.helper.NotificationHelper
import com.katorabian.editor.fragment.story_editor.helper.NotificationSender
import com.katorabian.editor.fragment.story_editor.helper.ROOT_VIEW_HEIGHT
import com.katorabian.editor.fragment.story_editor.helper.ROOT_VIEW_WIDTH
import com.katorabian.editor.fragment.story_editor.helper.SINGLE_PART
import com.katorabian.editor.fragment.story_editor.helper.VIDEO_SCALE
import com.katorabian.editor.fragment.story_editor.helper.VIDEO_VIEW_HEIGHT
import com.katorabian.editor.fragment.story_editor.helper.VIDEO_VIEW_WIDTH
import com.katorabian.editor.fragment.story_editor.helper.VIDEO_X_COORD
import com.katorabian.editor.fragment.story_editor.helper.VIDEO_Y_COORD
import com.katorabian.editor.fragment.story_editor.helper.VIDX_LOG_TAG
import com.katorabian.editor.fragment.story_editor.helper.ZERO_FLOAT
import io.microshow.rxffmpeg.RxFFmpegInvoke
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.suspendCoroutine
import kotlin.math.PI

class FFmpegStoryCreatorServiceManager : JobService(), NotificationSender {
    private enum class FFmpegOperation {
        QUALITY,
        SRC_ROTATE,
        INSERT,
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
        toastHandler = Handler(Looper.getMainLooper())
        completeCurrentAndGoNext()
        return true
    }

    private fun completeCurrentAndGoNext() {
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
        Looper.loop()
        return false //TODO Возобновлять в случае ошибки?
    }

    override fun onDestroy() {
        if (isSend.get()) {
            notifHelper.notifyProcessEnded(
                this, NotificationHelper.Purpose.COMPLETE
            )
        }

        ffmpegSubscriber?.dispose() //аналог job.cancel() но в библиотеке RX
        ffmpegSubscriber = null
        toastHandler = null
        mainScope.cancel()
        calcScope.cancel()
        ioScope.cancel()
        super.onDestroy()
    }


    private val context: Context get() = applicationContext
    private var ffmpegSubscriber: FFmpegSubscriber? = null
    private val calcs = ManagerCalculations()
    private val mainScope = CoroutineScope(Dispatchers.Main)
    private val ioScope = CoroutineScope(Dispatchers.IO)
    private val calcScope = CoroutineScope(Dispatchers.Default)
    private var toastHandler: Handler? = null
    private var isSend: AtomicBoolean = AtomicBoolean(false)

    private var backgroundImagePath: String = EMPTY_STRING
    private var srcFilePath: String = EMPTY_STRING
    private var videoAngle: Float = ZERO_FLOAT
    private var audioFlag: Boolean = true
    private var friends: Boolean = false

    @Volatile
    private var foregroundNonClickStickerPath: String? = null
    private var foregroundClickStickerPath: String? = null
    private var metaPath: String? = null
    private var saveToStorage: Boolean = false
    private var setUserTags: Array<String>? = null
    private var fullLength: Int = ZERO
    private var partNumber: Int = ZERO

    private var buildDir: File? = null
    private suspend fun initAndGetBuildDir(): File? = withContext(ioScope.coroutineContext) {
        sourceFileCopy(
            context, File(srcFilePath).toUri(), BUILD_RESULT_STORY_NAME
        )?.also {
            buildDir = it
            if (!it.exists()) {
                it.parentFile?.mkdirs()
                it.mkdir()
            }
        }
    }

    private var storeDir: File? = null
    private suspend fun initAndGetStoreDir(): File? = withContext(ioScope.coroutineContext) {
        sourceFileCopy(
            context, File(srcFilePath).toUri(), STORE_RESULT_STORY_NAME
        )?.also {
            storeDir = it
            if (!it.exists()) {
                it.parentFile?.mkdirs()
                it.mkdir()
            }
        }
    }

    private fun runVideoCreator() = runEditorWithCallbacks(FFmpegOperation.QUALITY)
    private fun runVideoCutter() = cutNextPart(FIRST_PART, getPartsCount())

    private fun cutNextPart(currentPart: Int, partsCount: Int) {
        if (currentPart > partsCount) {
            completeCurrentAndGoNext()
            return
        }

        loge("cutNextPart $currentPart")
        val writeTo = File(File(srcFilePath).parentFile, longStoryPart(currentPart))
        if (!writeTo.exists()) {
            writeTo.parentFile?.mkdirs()
        }

        val fromSeconds = calculateFromSeconds(partsCount, currentPart)
        val toSeconds = calculateToSeconds(partsCount, currentPart)

        val commands = StringBuilder()
            .append(C_MAIN_PREFIX).append(srcFilePath)
            .append(' ').append(C_MAX_QUEUE_SIZE)
            .append(C_FROM_SECONDS).append(fromSeconds)
            .append(C_TO_SECONDS).append(toSeconds)
            .append(' ').append(C_VIDEO_FILTER)
            .append(' ').append(C_CLEAR_TIMESTAMPTS)
            .append(' ').append(C_VIDEO_CODEC)
            .append(' ').append(C_VIDEO_AUDIO_COPY_SUFFIX_FOR_CODEC)
            .append(' ').append(writeTo)

        loge(commands.toString())
        val arrayOfCommands = commands.split(SPACE).toTypedArray()

        calcScope.launch {
            val ffmpegResult = runFFmpegEditProcess(arrayOfCommands)

            when (ffmpegResult) {
                FFmpegSubscriber.FFmpegResult.Success -> { //run service next iteration
                    val intent: Intent = Intent(currentWorkItem!!.intent).also {
                        it.putExtra(SRC_FILE_PATH_KEY, writeTo.absolutePath)
                        it.putExtra(PART_NUMBER, currentPart)
                    }
                    enqueueJob(context, intent)
                    cutNextPart(currentPart + ONE, partsCount)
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

    private fun calculateToSeconds(partsCount: Int, currentPart: Int) = if (
        partsCount != SINGLE_PART //запланировано разделить на несколько кусков
        && currentPart == partsCount - ONE //текущий кусок - ПРЕДпоследний
        && (fullLength % MAX_DURATION_MILLIS) / MILLIS_IN_SECONDS == MIN_DURATION_SECONDS //длина последнего около 3х секунд
    ) {
        //сдвигаем границу его окончания на 1 секунду к старту
        MAX_DURATION_SECONDS * currentPart - ONE
    } else {
        //оставляем согласно обрезке на части установленной длины
        MAX_DURATION_SECONDS * currentPart
    }

    private fun calculateFromSeconds(partsCount: Int, currentPart: Int) = if (
        partsCount != SINGLE_PART //запланировано разделить на несколько кусков
        && currentPart == partsCount //текущий кусок - последний
        && (fullLength % MAX_DURATION_MILLIS) / MILLIS_IN_SECONDS == MIN_DURATION_SECONDS //длина последнего около 3х секунд
    ) {
        //сдвигаем старт обрезки на одну секунду к старту
        MAX_DURATION_SECONDS * (currentPart - ONE) - ONE
    } else {
        //оставляем согласно обрезке на части установленной длины
        MAX_DURATION_SECONDS * (currentPart - ONE)
    }

    private suspend fun runFFmpegEditProcess(
        arrayOfCommands: Array<String>,
        videoEditPhase: Int = FIRST_PART,
        phasesCount: Int = FIRST_PART,
    ): FFmpegSubscriber.FFmpegResult {
        return suspendCoroutine { continuation -> //coroutine callback trigger
            val subscriber = FFmpegSubscriber(
                manager = this@FFmpegStoryCreatorServiceManager,
                continuation = continuation,
                videoEditPhase = videoEditPhase,
                phasesCount = phasesCount,
            )
            ffmpegSubscriber = subscriber
            RxFFmpegInvoke.getInstance().runCommand(arrayOfCommands, subscriber)
        }
    }

    private fun getPartsCount(): Int {
        val lastPartLongEnough = fullLength % MAX_DURATION_MILLIS > MIN_DURATION_MILLIS
        val fullPartsCount = fullLength / MAX_DURATION_MILLIS

        return if (lastPartLongEnough)
            fullPartsCount + ONE
        else
            fullPartsCount
    }

    private fun runEditorWithCallbacks(operation: FFmpegOperation) = mainScope.launch {
        logd("runEditorWithCallbacks::${operation.name}")
        /** Инициализировать каждый раз! Не исправлять!*/
        val readFrom: File = withContext(ioScope.coroutineContext) {
            sourceFileCopy(context, File(srcFilePath).toUri(), STORY_COPY_NAME)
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

        val outputPath = when (operation) {
            FFmpegOperation.STICKER -> initAndGetBuildDir()?.absolutePath
            FFmpegOperation.SAVE_TO_STORAGE -> initAndGetStoreDir()?.absolutePath
            else -> srcFilePath
        }
        val commandSuffix = StringBuilder(C_MAIN_SUFFIX)
            .append(C_BIT_SPEED_LIMIT).append(' ')
            .append(outputPath)

        val command = StringBuilder()
        when (operation) {
            FFmpegOperation.QUALITY -> command
                /** QUALITY */
                .append(C_VIDEO_CODEC).append(' ')
                .append(C_COLOR_SPACE_FORMAT).append(' ')
//                .append(C_FRAMERATE_LIMIT).append(' ')
                /** SOUND */
                .append(if (!audioFlag) C_MUTE else EMPTY_STRING)
                .append(C_VIDEO_FILTER).append(' ')
                .append(C_SAVE_LENGTH).append(',')
                /** CROP CAMERA RATIO */
                .logPreCropData()
                .append(C_CROP)
                .append(calcs.corrMediaWidth).append(':') // width
                .append(calcs.corrMediaHeight).append(':') // height
                .append((calcs.mediaWidth - calcs.corrMediaWidth) / 2).append(':') // x
                .append((calcs.mediaHeight - calcs.corrMediaHeight) / 2) // y
                .append(',')
                /** SCALE */
                .append(C_SCALE)
                .append(calcs.scaledWidth.toInt()).append(':')
                .append(calcs.scaledHeight.toInt())

            FFmpegOperation.SRC_ROTATE -> command
                .append(C_VIDEO_FILTER).append(' ')
                /** INSERT IN BACKGROUND */
                .append(C_PAD)
                .logSqrtData()
                .append(calcs.squareSide.toInt()).append(':') // width
                .append(calcs.squareSide.toInt()).append(':') // height
                .append(((calcs.squareSide - calcs.scaledWidth) / 2).toInt()).append(':') // x
                .append(((calcs.squareSide - calcs.scaledHeight) / 2).toInt()).append(':') // y
                .append(C_COLOR).append(calcs.averageColorString) // background color
                .append(',')
                /** ROTATION */
                .append(C_ROTATE)
                .append(PI / 180 * videoAngle).append(':') // rotation
                .append(C_COLOR_SHORT).append(calcs.averageColorString) // background color
                .append(',')
                /** CROP */
                .append(C_CROP)
                .append(calcs.newSrcWidth.toInt()).append(':') // width
                .append(calcs.newSrcHeight.toInt()).append(':') // height
                .append(calcs.cropXfrom.toInt()).append(':') // x
                .append(calcs.cropYfrom.toInt()) // y
            FFmpegOperation.INSERT -> command
                .append(C_VIDEO_FILTER).append(' ')
                .append(C_PAD)
                .append(calcs.rootViewWidth).append(':') // width of back frame
                .append(calcs.rootViewHeight).append(':') // height of back frame
                .append(calcs.sqrMostLeftPoint.toInt()).append(':') // x
                .append(calcs.sqrMostTopPoint.toInt()).append(':') // y
                .append(C_COLOR).append(calcs.averageColorString) // background color
            FFmpegOperation.STICKER -> command.apply {
                if (foregroundNonClickStickerPath != null) {
                    append(C_INPUT).append(' ').append(foregroundNonClickStickerPath).append(' ')
                    append(C_FILTER_COMPLEX).append(' ').append(C_OVERLAY)
                    append(COORD_AXIS_MIN).append(':')
                    append(COORD_AXIS_MIN).also {
                        foregroundNonClickStickerPath = null
                    }
                }
            }
            FFmpegOperation.SAVE_TO_STORAGE -> command.apply {
                if (foregroundClickStickerPath != null) {
                    append(C_INPUT).append(' ').append(foregroundClickStickerPath).append(' ')
                    append(C_FILTER_COMPLEX).append(' ').append(C_OVERLAY)
                    append(COORD_AXIS_MIN).append(':')
                    append(COORD_AXIS_MIN).also {
                        foregroundClickStickerPath = null
                    }
                }
            }
        }
        loge(command.toString())

        if (command.isBlank()) {
            onVideoBuildComplete(srcFilePath, saveToStorage = saveToStorage)
            return@launch
        }

        val commands: Array<String> = commandPrefix
            .append(command)
            .append(commandSuffix)
            .split(SPACE).toTypedArray()

        calcScope.launch {
            val ffmpegResult = runFFmpegEditProcess(
                arrayOfCommands = commands,
                videoEditPhase = operation.ordinal + ONE,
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

    /**
     * Переключает состояния основного процесса для одного (15-тисекундного) отрезка видео
     * */
    private fun toggleServiceStageFrom(operation: FFmpegOperation) {
        when (operation) {
            FFmpegOperation.QUALITY -> runEditorWithCallbacks(FFmpegOperation.SRC_ROTATE)
            FFmpegOperation.SRC_ROTATE -> {
                if (foregroundNonClickStickerPath != null) {
                    runEditorWithCallbacks(FFmpegOperation.INSERT)
                } else {
                    onVideoBuildComplete(srcFilePath, saveToStorage = saveToStorage)
                }
            }

            FFmpegOperation.INSERT -> {
                if (foregroundNonClickStickerPath != null) {
                    runEditorWithCallbacks(FFmpegOperation.STICKER)
                } else {
                    onVideoBuildComplete(srcFilePath, saveToStorage = saveToStorage)
                }
            }

            FFmpegOperation.STICKER -> {
                if (foregroundNonClickStickerPath != null) {
                    runEditorWithCallbacks(FFmpegOperation.STICKER)
                } else buildDir.let {
                    onVideoBuildComplete(
                        it?.absolutePath ?: srcFilePath,
                        saveToStorage = saveToStorage
                    )
                }
            }

            FFmpegOperation.SAVE_TO_STORAGE -> onVideoStoreComplete()
        }
    }

    private fun onVideoStoreComplete() {
        if (saveToStorage) {
            val intent = Intent(MainFragmentV2.BROADCAST_ACTION)
            intent.putExtra(MainFragmentV2.PARAM_COVER_RESULT, storeDir?.absolutePath)
            intent.putExtra(MainFragmentV2.SAVE_TO_STORAGE, true)
            intent.putExtra(MainFragmentV2.FRIENDS, friends)
            sendBroadcast(intent)
        }

        completeCurrentAndGoNext()
    }

    private fun onVideoBuildComplete(
        newFilePath: String,
        newFilePathCover: String = newFilePath,
        saveToStorage: Boolean
    ) {
        if (isSend.compareAndSet(false, true)) {
            logd("onVideoBuildComplete")
            val intent = Intent(MainFragmentV2.BROADCAST_ACTION)
            intent.putExtra(MainFragmentV2.PARAM_RESULT, newFilePath)
            intent.putExtra(MainFragmentV2.META_PATH_RESULT, metaPath)
            intent.putExtra(MainFragmentV2.SET_USER_TAGS, setUserTags)
            intent.putExtra(MainFragmentV2.FRIENDS, friends)

            if (saveToStorage && foregroundClickStickerPath == null) {
                intent.putExtra(MainFragmentV2.PARAM_COVER_RESULT, newFilePathCover)
                intent.putExtra(MainFragmentV2.SAVE_TO_STORAGE, true)
                sendBroadcast(intent)
            } else if (!saveToStorage) {
                sendBroadcast(intent)

                // оставим этот варнинг чтоб всем понятно было
            } else if (saveToStorage && foregroundClickStickerPath != null) {
                sendBroadcast(intent)
                runEditorWithCallbacks(FFmpegOperation.SAVE_TO_STORAGE)
                return@onVideoBuildComplete
            }
        }
        completeCurrentAndGoNext()
    }

    private fun handleData(params: JobWorkItem) {
        params.intent.apply {
            backgroundImagePath = getStringExtra(BACKGROUND_IMAGE_PATH) ?: EMPTY_STRING
            srcFilePath = getStringExtra(SRC_FILE_PATH_KEY) ?: EMPTY_STRING
            videoAngle = getFloatExtra(VIDEO_ANGLE, ZERO_FLOAT) //0F
            audioFlag = getBooleanExtra(AUDIO_FLAG, true)
            friends = getBooleanExtra(FRIENDS, false)
            foregroundNonClickStickerPath = getStringExtra(FOREGROUND_NON_CLICK_STICKER_PATH)
            foregroundClickStickerPath = getStringExtra(FOREGROUND_CLICK_STICKER_PATH)
            metaPath = getStringExtra(META_PATH)
            saveToStorage = getBooleanExtra(SAVE_TO_STORAGE, false)
            setUserTags = getStringArrayExtra(SET_USER_TAGS)
            fullLength = getIntExtra(FULL_LENGTH, ZERO) //0
            partNumber = getIntExtra(PART_NUMBER, ZERO) //0
            calcs.extractValues(this)
        }
        loge("fullLength: $fullLength")

        val mimeType = extractMimeTypeFromUrl(srcFilePath)
        currVideoExt = mimeType?.split('/')?.last()?: VIDEO_MP4_EXT

        /** Runs just once */
        if (fullLength > MAX_DURATION_MILLIS && partNumber == ZERO) runVideoCutter()
        else runVideoCreator()
    }

    override fun updateProgress(progress: Int, max: Int) {
        notifHelper.updateProgress(context, partNumber, getPartsCount(), progress, max)
    }

    override fun showToastOnUiThread(resId: Int) {
        toastHandler?.post {
            Toast.makeText(context.applicationContext, getString(resId), Toast.LENGTH_SHORT).show()
        }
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
        @Volatile
        private var currVideoExt: String = VIDEO_MP4_EXT
        private val STORY_COPY_NAME get() = "created_storyCopy.$currVideoExt"
        private val BUILD_RESULT_STORY_NAME get() = "creator_story_video_${Date().time}.$currVideoExt"
        private val STORE_RESULT_STORY_NAME get() = "creator_story_with_stickers_${Date().time}.$currVideoExt"

        private fun longStoryPart(num: Int): String = "creator_cut_longStory_$num.$currVideoExt"
        private const val MAX_DURATION_MILLIS = 15000
        private const val MAX_DURATION_SECONDS = 15
        private const val MIN_DURATION_MILLIS = 3000
        private const val MIN_DURATION_SECONDS = 3
        private const val MILLIS_IN_SECONDS = 1000
        private const val ONE = 1

        /** Commands patterns */
        private const val C_FRAMERATE_LIMIT = "-r:v 24" //24 fps is too low
        private const val C_MAIN_PREFIX = "ffmpeg -y -i "
        private const val C_MAIN_SUFFIX = " -preset superfast -crf 23 " //compress rate from 1 to 51 //1 == no compress
        private const val C_INPUT = "-i"
        private const val C_VIDEO_FILTER = "-vf"
        private const val C_FILTER_COMPLEX = "-filter_complex"
        private const val C_BIT_SPEED_LIMIT = "-b:v 5M -strict -2"
        private const val C_VIDEO_CODEC = "-c:v libx264"
        private const val C_VIDEO_AUDIO_COPY_SUFFIX_FOR_CODEC = "-c:a aac" //need as optional part of command C_VIDEO_CODEC
        private const val C_COLOR_SPACE_FORMAT = "-pix_fmt yuv420p"
        private const val C_SAVE_LENGTH = "setpts=PTS"
        private const val C_CLEAR_TIMESTAMPTS = "setpts=PTS-STARTPTS" //need to avoid video-track freezing
        private const val C_SCALE = "scale="
        private const val C_MUTE = " -an"
        private const val C_PAD = "pad="
        private const val C_COLOR = "color="
        private const val C_COLOR_SHORT = "c="
        private const val C_ROTATE = "rotate="
        private const val C_CROP = "crop="
        private const val C_OVERLAY = "overlay="
        private const val C_MAX_QUEUE_SIZE = "-max_muxing_queue_size 9999"
        private const val C_FROM_SECONDS = " -ss "
        private const val C_TO_SECONDS = " -to "

        private const val BACKGROUND_IMAGE_PATH = "background_path"
        private const val SRC_FILE_PATH_KEY = "src_file_path"
        private const val VIDEO_ANGLE = "video_angle"
        private const val AUDIO_FLAG = "audio_flag"
        private const val FOREGROUND_CLICK_STICKER_PATH = "foreground_click_sticker_path"
        private const val FOREGROUND_NON_CLICK_STICKER_PATH = "foreground_non_click_sticker_path"
        private const val META_PATH = "metaPath"
        private const val SAVE_TO_STORAGE = "save_to_storage"
        private const val SET_USER_TAGS = "set_user_tags"
        private const val FULL_LENGTH = "full_length"
        private const val PART_NUMBER = "part_number"
        private const val FRIENDS = "friends"

        private const val JOB_ID = 111
        fun enqueueJob(context: Context, data: Intent) {
            val componentName =
                ComponentName(context, FFmpegStoryCreatorServiceManager::class.java)
            val jobInfo = JobInfo.Builder(JOB_ID, componentName)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build()
            val jobScheduler = context.getSystemService(JOB_SCHEDULER_SERVICE) as JobScheduler

            val workItem = JobWorkItem(data)
            jobScheduler.enqueue(jobInfo, workItem)
        }

        fun newIntent(
            backgroundPath: String, srcFilePath: String,
            rootViewWidth: Int, rootViewHeight: Int,
            videoXcoord: Float, videoYcoord: Float,
            videoViewWidth: Float, videoViewHeight: Float,
            mediaWidth: Int, mediaHeight: Int,
            videoScale: Float, videoAngle: Float,
            averageColor: Int, audioFlag: Boolean,
            nonClickStickerPath: String, clickStickerPath: String?, metaPath: String?,
            saveToStorage: Boolean, setUserTags: List<String>?,
            fullLength: Int, partNumber: Int = ZERO,
            friends: Boolean = false
        ): Intent {
            return Intent().apply {
                putExtra(BACKGROUND_IMAGE_PATH, backgroundPath)
                putExtra(SRC_FILE_PATH_KEY, srcFilePath)
                putExtra(ROOT_VIEW_WIDTH, rootViewWidth)
                putExtra(ROOT_VIEW_HEIGHT, rootViewHeight)
                putExtra(VIDEO_X_COORD, videoXcoord)
                putExtra(VIDEO_Y_COORD, videoYcoord)
                putExtra(VIDEO_VIEW_WIDTH, videoViewWidth)
                putExtra(VIDEO_VIEW_HEIGHT, videoViewHeight)
                putExtra(MEDIA_WIDTH, mediaWidth)
                putExtra(MEDIA_HEIGHT, mediaHeight)
                putExtra(VIDEO_SCALE, videoScale)
                putExtra(VIDEO_ANGLE, videoAngle)
                putExtra(DOMINANT_COLOR, averageColor)
                putExtra(AUDIO_FLAG, audioFlag)
                putExtra(FOREGROUND_NON_CLICK_STICKER_PATH, nonClickStickerPath)
                putExtra(FOREGROUND_CLICK_STICKER_PATH, clickStickerPath)
                putExtra(META_PATH, metaPath)
                putExtra(SAVE_TO_STORAGE, saveToStorage)
                putExtra(SET_USER_TAGS, setUserTags?.toTypedArray())
                putExtra(FULL_LENGTH, fullLength)
                putExtra(PART_NUMBER, partNumber)
                putExtra(FRIENDS, friends)
            }
        }

        private fun loge(message: String) = Logger.loge(
            VIDX_LOG_TAG,
            "${FFmpegStoryCreatorServiceManager::class.java.simpleName}: $message"
        )
        private fun logd(message: String) = Logger.logd(
            VIDX_LOG_TAG,
            "${FFmpegStoryCreatorServiceManager::class.java.simpleName}: $message"
        )
    }

}

