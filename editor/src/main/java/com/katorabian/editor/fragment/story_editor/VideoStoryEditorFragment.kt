package com.katorabian.editor.fragment.story_editor

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
import android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
import android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
import android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
import android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.Keep
import androidx.core.view.children
import androidx.core.view.postDelayed
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.katorabian.editor.common.extensions.collectResultNavigation
import com.katorabian.editor.common.extensions.showToast
import com.katorabian.editor.common.utils.hideSoftKeyboard
import com.katorabian.base.IMAGE_PNG_EXT
import com.katorabian.editor.core.SUFFIX_TEMP
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.helpers.SoftInputModeHelper.Companion.changeSoftInputModeForLifecycle
import com.katorabian.photoeditor.player.models.ScaleType
import com.katorabian.editor.core.presentation.UiHelper.advVisible
import com.katorabian.editor.core.presentation.UiHelper.getDominantColor
import com.katorabian.editor.core.presentation.appbar.appBarController
import com.katorabian.editor.core.utils.other.PermissionsExtensions.requestStoragePermission
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentVideoStoryEditorBinding
import com.katorabian.photoeditor.PhotoEditorView
import com.katorabian.photoeditor.player.PlayerManagerForStoryEditor
import com.katorabian.editor.FFmpegStoryCreatorServiceManager
import com.katorabian.editor.fragment.sticker_selection.PopupMetaStickerSelectorFragment
import com.katorabian.editor.helper.dateFormatPattern
import com.katorabian.editor.helper.drawWithWidget
import com.katorabian.editor.helper.drawWithoutWidget
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.katorabian.editor.core.helpers.toHexString
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.katorabian.editor.core.R as CoreR

class VideoStoryEditorFragment : Fragment() {
    private val videoUri: String? get() = arguments?.getString(VIDEO_URI_KEY)
    private val fromCamera: Boolean get() = arguments?.getBoolean(FROM_CAMERA_KEY) ?: false
    private val videoExt: String? get() = arguments?.getString(VIDEO_EXT_KEY)

    private val viewModel by viewModel<StoryEditorViewModel>()
    private var _binding: FragmentVideoStoryEditorBinding? = null
    private val binding get() = checkNotNull(_binding)

    private val playerManager by lazy { com.katorabian.photoeditor.player.PlayerManagerForStoryEditor() }

    var videoSrcPath: String? = null
    var videoSrcFile: File? = null
    private lateinit var bitmapBackground: Bitmap
    private var averageColor: Int = 0x000000

    private var videoAngle = 0F
    private var videoScale = 0F
    private var videoViewWidth = 0F
    private var videoViewHeight = 0F
    private var mediaWidth = 0
    private var mediaHeight = 0
    private var videoXcoord = 0F
    private var videoYcoord = 0F
    private var videoLength = 0

    var withAudio = true

    private var imageEditorHelper: ImageEditorHelper? =
        ImageEditorHelper(this, ::done, ::switchAudio)

    private var resizeVideoViewJob: Job? = null
    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(
            "VideoStoryEditorFragment error",
            null,
            throwable
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(playerManager)
        changeSoftInputModeForLifecycle(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentVideoStoryEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    private fun done(
        photoEditorView: PhotoEditorView,
        saveToStorage: Boolean,
        metafile: File?,
        setUserTags: List<String>?,
        friends: Boolean = false
    ): Boolean {

        (getVideoView()?.parent?.parent as? ViewGroup)?.let {
            showStateLoading()
            binding.frameEditorLoadScreen.advVisible(true)

            videoAngle = it.rotation
            videoScale = it.scaleX
            videoViewWidth = it.measuredWidth.toFloat()
            videoViewHeight = it.measuredHeight.toFloat()
            val videoRect = Rect()
            (it as View).getHitRect(videoRect)
            videoXcoord = videoRect.exactCenterX()
            videoYcoord = videoRect.exactCenterY()
        } ?: run {
            showToast(CoreR.string.cant_post_without_media)
            return false
        }

        val nonClickStickerPath = collectNonClickableTextStickers(photoEditorView)
            .storeSticker(clickable = false)
            .absolutePath

        val clickStickerPath = if (saveToStorage) {
            collectClickableTextStickers(photoEditorView)
                .storeSticker(clickable = true)
                .absolutePath
        } else null

        val backgroundPath = collectBackground()

        val context = context ?: return false
        videoSrcFile?.let { file ->
            val intent = FFmpegStoryCreatorServiceManager.newIntent(
                backgroundPath,
                file.absolutePath,
                binding.imageEditor.photoEditorView.width,
                binding.imageEditor.photoEditorView.height,
                videoXcoord,
                videoYcoord,
                videoViewWidth,
                videoViewHeight,
                mediaWidth,
                mediaHeight,
                videoScale,
                videoAngle,
                averageColor,
                withAudio,
                nonClickStickerPath,
                clickStickerPath,
                metafile?.absolutePath,
                saveToStorage,
                setUserTags,
                videoLength,
                friends = friends
            )

            FFmpegStoryCreatorServiceManager.enqueueJob(context, intent)

            showToast(CoreR.string.waiting_information_story_part1)
            showToast(CoreR.string.waiting_information_story_part2)
            _binding?.root?.postDelayed(500) {
                kotlin.runCatching {
                    viewModel.goOutFromStoryGraph(this)
                }
            }
        } ?: showMessageAndGoBack(getString(CoreR.string.failed_to_access_media_file))
        return true
    }

    private fun collectNonClickableTextStickers(
        photoEditorView: PhotoEditorView
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(
            binding.imageEditor.photoEditorView.width,
            binding.imageEditor.photoEditorView.height,
            Bitmap.Config.ARGB_8888
        )
        photoEditorView.drawWithoutWidget(bitmap, Paint())
        return bitmap
    }

    private fun collectClickableTextStickers(
        photoEditorView: PhotoEditorView
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(
            binding.imageEditor.photoEditorView.width,
            binding.imageEditor.photoEditorView.height,
            Bitmap.Config.ARGB_8888
        )
        photoEditorView.drawWithWidget(bitmap, Paint())
        return bitmap
    }

    private fun collectBackground(): String {
        val backgroundPath = Bitmap.createBitmap(
            binding.imageEditor.photoEditorView.width,
            binding.imageEditor.photoEditorView.height,
            Bitmap.Config.ARGB_8888
        )
        Canvas(backgroundPath).drawColor(averageColor)
        return backgroundPath.storePngImage("storyBackground.png").absolutePath
    }

    fun <T> convert(arr: List<T>): ArrayList<T> {
        val list: ArrayList<T> = ArrayList()
        for (i in arr) {
            list.add(i)
        }
        return list
    }


    private fun handleView(it: View, canvas: Canvas, paint: Paint) {
        val tvContainer = it.parent?.parent as ViewGroup

        val bitmapView = Bitmap.createBitmap(
            tvContainer.width, tvContainer.height, Bitmap.Config.ARGB_8888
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
            Rect(0, 0, tvContainer.width, tvContainer.height),
            paint
        )
        canvas.restore()
    }

    private fun showStateLoading() {
        binding.root.children.forEach {
            if (it.id == R.id.pbLoading) it.advVisible(true)
            else it.isEnabled = false
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        appBarController()?.hideAppBar()
        updatePaddingsForHost()

        imageEditorHelper?.setImageBinding(binding.imageEditor)

        binding.frameEditorLoadScreen.advVisible(true)
        requestStoragePermission(
            success = {
                binding.root.post {
                    activity?.runOnUiThread {
                        kotlin.runCatching {
                            context?.let {
                                prepareScreenAndEditor(it) //main initializing
                                resizeVideoView() //texture resizing
                            } ?: throw RuntimeException()
                        }.getOrElse {
                            showToast(CoreR.string.failed_to_access_media_file)
                            findNavController().popBackStack()
                        }
                    }
                }
                setOnClickListeners()
            }, failed = {
                showToast(CoreR.string.error_permission)
                findNavController().popBackStack()
            }
        )
        collectResultNavigation(
            PopupMetaStickerSelectorFragment::class.java,
            imageEditorHelper!!::handleResultPopupMetaStickerSelectorFragment
        )

    }

    private fun updatePaddingsForHost() {
        val paddingVertical = resources.getDimensionPixelOffset(CoreR.dimen.dp_16)
        binding.root.updatePadding(top = paddingVertical, bottom = paddingVertical)
        binding.root.clipChildren = false
        binding.root.clipToPadding = false
    }

    private fun prepareScreenAndEditor(context: Context) {
        val sdf = SimpleDateFormat(dateFormatPattern, Locale.ROOT)
        sourceFileCopy(
            Uri.parse(videoUri),
            "${STORY_EDITOR_VIDEO_SOURCE_NAME}_${sdf.format(Date())}.$videoExt"
        )?.let {
            retrieveMediaData(it, binding.root.context)
            videoSrcPath = it.absolutePath
            videoSrcFile = it

            val editorWidth = binding.imageEditor.photoEditorView.measuredWidth
            val editorHeight = binding.imageEditor.photoEditorView.measuredHeight

            bitmapBackground = Bitmap.createBitmap(
                editorWidth,
                editorHeight,
                Bitmap.Config.ARGB_8888
            )
            Canvas(bitmapBackground).drawColor(Color.TRANSPARENT)
            imageEditorHelper?.setPhotoEditorBackground(bitmapBackground)
            binding.root.setBackgroundColor(averageColor)
            Log.d("Video", "onViewCreated")
            val scaleType = if (fromCamera) {
                ScaleType.CustomCrop(editorWidth, editorHeight)
            } else {
                ScaleType.NoScale
            }

            imageEditorHelper?.mPhotoEditor?.addVideo(
                playerManager, Uri.parse(videoUri), scaleType
            )
            binding.frameEditorLoadScreen.advVisible(null)
        } ?: showMessageAndGoBack(getString(CoreR.string.failed_to_access_media_file))
    }

    private fun TextureView?.alreadyMeasured(): Boolean {
        return this
            ?.getTag(CoreR.id.video_sticker_measured_from_camera) == true
    }

    private fun resizeVideoView() {
        var videoView: TextureView?
        if (resizeVideoViewJob?.isActive == true) return
        resizeVideoViewJob = lifecycleScope.launch(Dispatchers.IO + coroutineExceptionHandler) {
            do {
                withContext(Dispatchers.Main) {
                    videoView = getVideoView()
                    if (videoView != null && mediaHeight != 0) {
                        videoView!!.updateLayoutParams<FrameLayout.LayoutParams> {
                            if (videoView.alreadyMeasured())
                                return@updateLayoutParams

                            val viewRatio =
                                videoView!!.measuredWidth.toFloat() / videoView!!.measuredHeight.toFloat()
                            val videoRatio = mediaWidth.toFloat() / mediaHeight.toFloat()

                            val scaleX = if (viewRatio > videoRatio) viewRatio / videoRatio
                            else 1.0f //экран шире
                            val scaleY = if (viewRatio <= videoRatio) videoRatio / viewRatio
                            else 1.0f //видос шире

                            width = (videoView!!.measuredWidth.toFloat() / scaleX).toInt()
                            height = (videoView!!.measuredHeight.toFloat() / scaleY).toInt()
                        }
                        binding.frameEditorLoadScreen.advVisible(null)
                    }
                    videoView
                } ?: run {
                    delay(100)
                }
            } while (videoView == null)
        }
    }

    private fun recalculateVideoView(videoView: TextureView) {
        val layPar = videoView.layoutParams as? FrameLayout.LayoutParams

        val viewRatio =
            videoView.measuredWidth.toFloat() / videoView.measuredHeight.toFloat()
        val videoRatio = mediaWidth.toFloat() / mediaHeight.toFloat()

        val scaleX = if (viewRatio > videoRatio) viewRatio / videoRatio
        else 1.0f //экран шире
        val scaleY = if (viewRatio <= videoRatio) videoRatio / viewRatio
        else 1.0f //видос шире

        layPar?.width = (videoView.measuredWidth.toFloat() / scaleX).toInt()
        layPar?.height = (videoView.measuredHeight.toFloat() / scaleY).toInt()
    }

    private fun getVideoView(): TextureView? = imageEditorHelper?.mPhotoEditor?.getVideoView()

    private fun setOnClickListeners() {
        binding.navigateUp.setOnClickListener {
            hideSoftKeyboard()
            goBack()
        }
    }

    private fun switchAudio(audioSwitcher: ImageView) {
        withAudio = !withAudio
        playerManager.switchAudio(withAudio)
        audioSwitcher.setImageResource(
            if (withAudio) CoreR.drawable.ic_baseline_volume_up_24
            else CoreR.drawable.ic_baseline_volume_mute_24
        )
    }

    private fun retrieveMediaData(file: File, context: Context) {
        if (!file.exists()) return
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, Uri.parse(file.absolutePath))

        averageColor =
            retriever.getFrameAtTime(0, OPTION_CLOSEST_SYNC)?.getDominantColor() ?: Color.WHITE
        binding.root.backgroundTintList = ColorStateList.valueOf(
            Color.parseColor("#${averageColor.toHexString()}")
        )
        mediaWidth = retriever.extractMetadata(METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        mediaHeight = retriever.extractMetadata(METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        videoLength = retriever.extractMetadata(METADATA_KEY_DURATION)?.toIntOrNull() ?: 0

        val metaAngle = retriever.extractMetadata(METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (metaAngle == 90 || metaAngle == 270) {
            mediaWidth = mediaHeight.also {
                mediaHeight = mediaWidth
            }
        }
        retriever.release()
    }

    private fun Bitmap.storeSticker(clickable: Boolean): File {
        val suffixClickable = if (clickable) "clickable" else "non_clickable"
        return storePngImage("sticker_${suffixClickable}_${System.currentTimeMillis()}.$IMAGE_PNG_EXT")
    }

    private fun Bitmap.storePngImage(fileName: String): File {
        val filePath = if (context?.filesDir?.path == null)
            null
        else
            File(context?.filesDir?.path + SUFFIX_TEMP)
        val file = File(
            filePath
                ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            fileName
        ).apply {
            parentFile?.mkdirs()
            deleteOnExit()
        }

        val fos = FileOutputStream(file)
        val bos = BufferedOutputStream(fos)
        compress(Bitmap.CompressFormat.PNG, 25, bos)
        bos.flush()
        bos.close()
        return file
    }

    private fun showMessageAndGoBack(message: String, inAddition: (() -> Unit)? = null) {
        showToast(message)
        goBack()
        inAddition?.invoke()
    }

    private fun goBack() {
        findNavController().popBackStack()
    }

    override fun onDestroy() {
        imageEditorHelper = null
        lifecycle.removeObserver(playerManager)
        super.onDestroy()
    }

    override fun onDestroyView() {
        imageEditorHelper?.cleanBinding()
        _binding = null
        super.onDestroyView()
    }

    companion object {
        @Keep
        private const val STORY_EDITOR_VIDEO_SOURCE_NAME = "story_editor_video_source"

        @Keep
        private const val VIDEO_URI_KEY = "videoUri"

        @Keep
        private const val FROM_CAMERA_KEY = "fromCamera"

        @Keep
        private const val VIDEO_EXT_KEY = "videoExt"
    }
}