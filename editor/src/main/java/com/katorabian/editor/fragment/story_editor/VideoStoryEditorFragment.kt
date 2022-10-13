package com.katorabian.editor.fragment.story_editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentVideoStoryEditorBinding
import com.katorabian.editor.model.entity.StoryVideoEditorStickerMetaData
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.helpers.PresentationHelpers.requestStoragePermission
import com.katorabian.editor.core.helpers.StoryVideoEditorRxFFmpegServiceManager
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getDominantColor
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.presentation.extension.hideSoftKeyboard
import com.katorabian.editor.presentation.extension.showMessage
import com.katorabian.editor.presentation.helpers.ImageEditorHelper
import com.katorabian.photoeditor.PhotoEditorView
import com.katorabian.photoeditor.PlayerManager
import wseemann.media.FFmpegMediaMetadataRetriever
import wseemann.media.FFmpegMediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
import wseemann.media.FFmpegMediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
import wseemann.media.FFmpegMediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
import wseemann.media.FFmpegMediaMetadataRetriever.OPTION_CLOSEST_SYNC
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream


class VideoStoryEditorFragment : Fragment() {
    private val safeArgs by navArgs<VideoStoryEditorFragmentArgs>()
    private val video by lazy { safeArgs.video }

    private var _binding: FragmentVideoStoryEditorBinding? = null
    private val binding get() = _binding!!

    private val playerManager by lazy { PlayerManager() }

    var videoSrcPath: String? = null
    var videoSrcFile: File? = null
    private lateinit var bitmapBackground: Bitmap
    private var averageColor: Int = 0x000000

    private var videoAngle = 0F
    private var videoScale = 0F
    private var videoViewWidth = 0
    private var videoViewHeight = 0
    private var mediaWidth = 0
    private var mediaHeight = 0
    private var videoXcoord = 0F
    private var videoYcoord = 0F

    var withAudio = true

    private var imageEditorHelper: ImageEditorHelper? = ImageEditorHelper(this, ::done)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(playerManager)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentVideoStoryEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    private fun done(photoEditorView: PhotoEditorView) {
        showStateLoading()
        binding.frameEditorLoadScreen.advVisible(true)
        getVideoView()?.let {
//                (getVideoView()?.parent?.parent as ViewGroup).let {
//                    showMessage("rotation ${it.rotation}, scale ${it.scaleX}:${it.scaleY}")
//                    videoAngle = it.rotation
            videoScale = it.scaleX
            videoViewWidth = it.measuredWidth
            videoViewHeight = it.measuredHeight
            videoXcoord =
                it.findViewById<FrameLayout>(com.katorabian.photoeditor.R.id.video_frame_root)?.x
                    ?: 0F
            videoYcoord =
                it.findViewById<FrameLayout>(com.katorabian.photoeditor.R.id.video_frame_root)?.y
                    ?: 0F
        }

        val canvas = Canvas(bitmapBackground)
        val paint = Paint()

        for (n in 0..photoEditorView.childCount) {
            photoEditorView.getChildAt(n)?.let { child ->
                if (child.id == com.katorabian.photoeditor.R.id.view_photo_editor_text) {
                    child.findViewById<TextView>(com.katorabian.photoeditor.R.id.tvPhotoEditorText)
                        ?.let {
                            handleView(it, canvas, paint)
                        }
                }
            }
        }

        val textStickersMetadata = mutableListOf<StoryVideoEditorStickerMetaData>()

        textStickersMetadata.add(
            StoryVideoEditorStickerMetaData(
                bitmapBackground.storeLocal(0).absolutePath,
                0, 0, 0f, 0f
            )
        )

        val context = context ?: return
        videoSrcFile?.let { file ->
            StoryVideoEditorRxFFmpegServiceManager.newIntent(
                context,
                file.absolutePath,
                binding.root.width,
                binding.root.height,
                videoViewWidth,
                videoViewHeight,
                mediaWidth,
                mediaHeight,
                videoScale,
                videoAngle,
                averageColor,
                withAudio,
                textStickersMetadata.toTypedArray()
            ).also {
                ContextCompat.startForegroundService(context, it)
            }
            showToast(getString(R.string.waiting_information_story_part1))
            showToast(getString(R.string.waiting_information_story_part2))
            _binding?.root?.postDelayed({
                kotlin.runCatching {
                    findNavController().popBackStack(R.id.story_selection_graph, true)
                }
            }, 500)

        } ?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
    }

    private fun handleView(it: View, canvas: Canvas, paint: Paint) {
        val tvContainer = it.parent.parent as ViewGroup

        val bitmapView = Bitmap.createBitmap(
            tvContainer.width,
            tvContainer.height,
            Bitmap.Config.ARGB_8888
        )
        val canvasView = Canvas(bitmapView)
        tvContainer.draw(canvasView)

        canvas.save()

        val x = tvContainer.x
        val y = tvContainer.y

        val offsetX = tvContainer.pivotX
        val offsetY = tvContainer.pivotY

        canvas.translate(x, y)

        canvas.scale(tvContainer.scaleX, tvContainer.scaleY, offsetX, offsetY)
        canvas.rotate(tvContainer.rotation, offsetX, offsetY)

        canvas.drawBitmap(
            bitmapView,
            Rect(0, 0, tvContainer.width, tvContainer.height),
            Rect(0, 0, tvContainer.width, tvContainer.height), paint
        )
        canvas.restore()
    }

    private fun showStateLoading() {
        binding.root.children.forEach {
            if (it.id == R.id.pbLoading)
                it.advVisible(true)
            else
                it.isEnabled = false
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        imageEditorHelper?.setImageBinding(binding.imageEditor)

        playerManager.bindTextureViewWithVideo(
            binding.textureVideo,
            video.uri,
            false,
            PlayerManager.ScaleType.FIT_CENTER
        )

        requestStoragePermission(
            success = {
                binding.root.post {
                    activity?.runOnUiThread {
                        try {
                            sourceFileCopy(
                                context ?: return@runOnUiThread,
                                video.uri,
                                "sourceFileCopy"
                                )?.let {
                                retrieveMediaData(it, binding.root.context)
                                videoSrcPath = it.absolutePath
                                videoSrcFile = it
                                bitmapBackground = Bitmap.createBitmap(
                                    binding.root.measuredWidth,
                                    binding.root.measuredHeight,
                                    Bitmap.Config.ARGB_8888
                                )
                                Canvas(bitmapBackground).drawColor(Color.TRANSPARENT)
                                imageEditorHelper?.addBitmapPhotoEditorView(bitmapBackground)
                                binding.root.setBackgroundColor(averageColor)
//                            mPhotoEditor.addVideo(playerManager, video.uri)
                                binding.frameEditorLoadScreen.advVisible(null)
                                imageEditorHelper?.addTextView()
                            }
                                ?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))


                            /*
                                    var videoView: TextureView? = null
                                    CoroutineScope(Dispatchers.Default).launch {
                                        do {
                                            withContext(Dispatchers.Main) {
                                                videoView = mPhotoEditor.getVideoView()
                                                if (videoView != null && mediaHeight != 0) {
                                                    videoView!!.updateLayoutParams<FrameLayout.LayoutParams> {
                                                        height = videoView!!.measuredWidth / mediaWidth * mediaHeight
                                                        Log.e("qweq: height", "$height")
                                                        Log.e("qweq: videoView!!.measuredWidth", "${videoView!!.measuredWidth}")
                                                        Log.e("qweq: mediaWidth", "$mediaWidth")
                                                        Log.e("qweq: mediaHeight",  "$mediaHeight")
                                                    }
                                                    binding.frameEditorLoadScreen.advVisible(null)
                                                }
                                                videoView
                                            }?: run {
                                                delay(100)
                                            }
                                        } while (videoView == null)
                                    }
                            */

                        } catch (e: java.lang.Exception) {
                                findNavController().popBackStack()
                            }
                        }
                    }
                setOnClickListeners()
            },
            failed = {
                showToast(getString(R.string.error_permission))
                findNavController().popBackStack()
            }
        )

    }

    private fun getVideoView(): TextureView? {
//        return mPhotoEditor.getVideoView()
        return _binding?.textureVideo
    }

    private fun setOnClickListeners() {
        binding.navigateUp.setOnClickListener {
            hideSoftKeyboard()
            goBack()
        }
        binding.ivAudioSwitcher.setOnClickListener {
            withAudio = !withAudio
            playerManager.switchAudio(withAudio)
            binding.ivAudioSwitcher.setImageResource(
                if (withAudio) R.drawable.ic_baseline_volume_up_24
                else R.drawable.ic_baseline_volume_mute_24
            )
        }
    }

    private fun retrieveMediaData(file: File, context: Context) {
        if (!file.exists()) return
        val retriever = FFmpegMediaMetadataRetriever()
        retriever.setDataSource(context, Uri.parse(file.absolutePath))

        averageColor = retriever
            .getFrameAtTime(0, OPTION_CLOSEST_SYNC)
            ?.getDominantColor()
            ?: Color.WHITE
        mediaWidth = retriever.extractMetadata(METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        mediaHeight = retriever.extractMetadata(METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0

        val metaAngle = retriever.extractMetadata(METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (metaAngle == 90 || metaAngle == 270) {
            mediaWidth = mediaHeight.also {
                mediaHeight = mediaWidth
            }
        }
        retriever.release()
    }

    private fun View.getLeftCenterOffsetRecursively(from: View): Float {
        var view = this
        var left = 0F
        while (view.parent != from) {
            left += view.x
            view = view.parent as View
        }
        return left + (width) / 2
    }

    private fun View.getTopCenterOffsetRecursively(from: View): Float {
        var view = this
        var top = 0F
        while (view != from) {
            top += view.y
            view = view.parent as View
        }
        return top + (height / 2)
    }

    /** Реализация с поворотами видео
    private fun runFFmpegRxJava(file: File,  operation: FFmpegOperation) {
    val srcPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
    srcPath.mkdirs()
    val srcFile = File(srcPath, "storyCopy.mp4").apply {
    deleteOnExit()
    }

    val input = BufferedInputStream(FileInputStream(file))
    val output = BufferedOutputStream(FileOutputStream(srcFile))

    while (input.available() > 0) {
    output.write(input.readBytes())
    }
    input.close()
    output.close()

    val newFilePath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
    newFilePath.mkdirs()
    val newFile = File(newFilePath, "newStory.mp4")
    val rootView = binding.root

    val commandPrefix = "ffmpeg -y -i ${srcFile.absolutePath} -vf "
    val commandSuffix = " -preset superfast ${newFile.absolutePath}" //output

    val scaleX = (videoViewWidth*videoScale/2).toDivisibleBy2()
    val scaleY = (videoViewWidth/mediaWidth*mediaHeight*videoScale/2).toDivisibleBy2()

    val text = when (operation) {
    FFmpegOperation.SCALE ->
    "scale=${scaleX.toDivisibleBy2()}:${scaleY.toDivisibleBy2()}"
    FFmpegOperation.PAD ->
    "pad=${rootView.width/2}:${rootView.height/2}" + //width & height of back frame
    ":${scaleX/2 + videoXcoord.toDivisibleBy2()/2}" +
    ":${scaleY/2 + videoYcoord.toDivisibleBy2()/2}" + //coordinates
    ":color=$averageColorString" //background color
    FFmpegOperation.ROTATE -> {
    "rotate=${PI / 180 * videoAngle}" + //rotation
    ":c=$averageColorString" //background color
    }
    else -> return
    }
    Log.e("vidx", text)

    val commands = (commandPrefix + text + commandSuffix).split(" ").toTypedArray()
    myRxFFmpegSubscriber = MyRxFFmpegSubscriber(this) {

    mPhotoEditor.clearAllViews()
    mPhotoEditor.addVideo(playerManager, Uri.parse(newFile.absolutePath))

    when (operation) {
    FFmpegOperation.SCALE ->  runFFmpegRxJava(newFile, FFmpegOperation.PAD)
    FFmpegOperation.PAD ->  runFFmpegRxJava(newFile, FFmpegOperation.ROTATE)
    FFmpegOperation.ROTATE ->  runFFmpegRxJava(newFile, FFmpegOperation.STICKER)
    else -> {
    showMessage("Стикеры")
    }
    }
    }

    //开始执行FFmpeg命令
    RxFFmpegInvoke.getInstance()
    .runCommandRxJava(commands)
    .subscribe(myRxFFmpegSubscriber)
    }
     */

    private fun Bitmap.storeLocal(bitmapNumber: Int): File {
        val file = File(
            context?.filesDir?:
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "sticker$bitmapNumber.png"
        ).apply {
            parentFile?.mkdirs()
            deleteOnExit()
        }

        val fos = FileOutputStream(file)
        val bos = BufferedOutputStream(fos)
        compress(Bitmap.CompressFormat.PNG, 50, bos)
        bos.flush()
        bos.close()
        return file
    }

    private fun showMessageAndGoBack(message: String, inAddition: (() -> Unit)? = null) {
        showMessage(message)
        goBack()
        inAddition?.invoke()
    }

    private fun goBack() {
        findNavController().popBackStack()
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycle.removeObserver(playerManager)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        imageEditorHelper?.cleanBinding()
        _binding = null
    }

    override fun onDetach() {
        super.onDetach()
        imageEditorHelper = null
    }

}