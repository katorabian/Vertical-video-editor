package com.katorabian.editor.fragment.story_editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.google.gson.Gson
import com.katorabian.editor.BuildConfig
import com.katorabian.editor.R
import com.katorabian.editor.common.utils.other.PermissionsExtensions.requestStoragePermission
import com.katorabian.editor.common.utils.ui.collectResultNavigation
import com.katorabian.editor.databinding.FragmentVideoStoryEditorBinding
import com.katorabian.editor.model.entity.EditorMetaData
import com.katorabian.editor.model.entity.EditorMetaGeneral
import com.katorabian.editor.model.entity.EditorMetaItem
import com.katorabian.editor.model.entity.StoryVideoEditorStickerMetaData
import com.katorabian.editor.model.entity.enums.ShareType
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.helpers.StoryVideoEditorRxFFmpegServiceManager
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getDominantColor
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.presentation.activity.SUFFIX_TEMP
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.presentation.extension.hideSoftKeyboard
import com.katorabian.editor.presentation.extension.showMessage
import com.katorabian.photoeditor.PhotoEditorView
import com.katorabian.photoeditor.PlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    private var videoViewWidth = 0F
    private var videoViewHeight = 0F
    private var mediaWidth = 0
    private var mediaHeight = 0
    private var videoXcoord = 0F
    private var videoYcoord = 0F

    var withAudio = true

    private var imageEditorHelper: ImageEditorHelper? =
        ImageEditorHelper(this, ::done, ::switchAudio)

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

    private fun done(photoEditorView: PhotoEditorView, saveToStorage: Boolean): Boolean {
        //TODO метастикеры нужно также передать в сервис
        /**val tagStickers = imageEditorHelper?.getTagMetaAndStickerViews()
        val hashtagStickers = imageEditorHelper?.getHashTagMetaAndSticker()

        val editorItems = mutableListOf<EditorMetaItem>()
        tagStickers?.forEach {
            val textView = it.second
            editorItems.add(
                EditorMetaItem.Reference(
                    EditorMetaData.Text(
                        (textView.textSize / resources.displayMetrics.density).toInt(),
                        textView.text.toString(),
                        "#${textView.currentTextColor}"
                    ),
                    EditorMetaData.Style(
                        textView.background.let { currentDrBg ->
                            val index = TextColorPickerAdapter.getDefaultColorBackground(
                                requireContext()
                            ).indexOf(currentDrBg)
                            if (index != -1) TextColorPickerAdapter.getDefaultColors(
                                requireContext()
                            )[index]
                            else 0xFFFFFF
                        }.let { "#$it" }, 10
                    ),
                    it.first,
                    EditorMetaItem.Reference.Type.TAG,
                )
            )
        }
        hashtagStickers?.forEach {
            val textView = it.second
            editorItems.add(
                EditorMetaItem.Reference(
                    EditorMetaData.Text(
                        (textView.textSize / resources.displayMetrics.density).toInt(),
                        textView.text.toString(),
                        "#${textView.currentTextColor}"
                    ),
                    EditorMetaData.Style(
                        textView.background.let { currentDrBg ->
                            val index = TextColorPickerAdapter.getDefaultColorBackground(
                                requireContext()
                            ).indexOf(currentDrBg)
                            if (index != -1) TextColorPickerAdapter.getDefaultColors(
                                requireContext()
                            )[index]
                            else 0xFFFFFF
                        }.let { "#$it" }, 10
                    ),
                    it.first,
                    EditorMetaItem.Reference.Type.HASHTAG,
                )
            )
        }

        val stickerMeta = EditorMetaGeneral(editorItems)
        val metaJson = Gson().toJson(stickerMeta)
        val metafile = File(context?.filesDir?.path + SUFFIX_TEMP, "meta.json").apply {
            parentFile?.mkdirs()
            deleteOnExit()
            bufferedWriter().use { out -> out.write(metaJson) }
        }*/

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
            showToast(getString(R.string.cant_post_without_media))
            return false
        }

        val canvas = Canvas(bitmapBackground)
        val paint = Paint()

        for (n in 0..photoEditorView.childCount) {
            photoEditorView.getChildAt(n)?.let { child ->
                if (child.id == com.katorabian.photoeditor.R.id.view_photo_editor_text) {
                    child.findViewById<TextView>(
                        com.katorabian.photoeditor.R.id.tvPhotoEditorText
                    )?.let { handleView(it, canvas, paint) }
                }
            }
        }

        val textStickersMetadata = mutableListOf<StoryVideoEditorStickerMetaData>()

        textStickersMetadata.add(
            StoryVideoEditorStickerMetaData(
                bitmapBackground.storeSticker(0).absolutePath, 0, 0, 0f, 0f
            )
        )

        val context = context ?: return false
        videoSrcFile?.let { file ->
            StoryVideoEditorRxFFmpegServiceManager.newIntent(
                context,
                Bitmap.createBitmap(
                    binding.root.width, binding.root.height, Bitmap.Config.ARGB_8888
                ).also {
                    Canvas(it).drawColor(averageColor)
                }.storePngImage("storyBackground.png").absolutePath,
                file.absolutePath,
                binding.root.width,
                binding.root.height,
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
                convert(textStickersMetadata),
                saveToStorage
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
        return true
    }

    fun <T> convert(arr: List<T>): ArrayList<T> {
        val list: ArrayList<T> = ArrayList()
        for (i in arr) {
            list.add(i)
        }
        return list
    }


    private fun handleView(it: View, canvas: Canvas, paint: Paint) {
        val tvContainer = it.parent.parent as ViewGroup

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

        if (!BuildConfig.STORY_SECOND_PHASE)
            _binding?.imageEditor?.llOptionsControllerContainer?.advVisible(null)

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
                            showToast(getString(R.string.failed_to_access_media_file))
                            findNavController().popBackStack()
                        }
                    }
                }
                setOnClickListeners()
            }, failed = {
                showToast(getString(R.string.error_permission))
                findNavController().popBackStack()
            }
        )
        collectResultNavigation(
            PopupMetaStickerSelectorFragment::class.java,
            imageEditorHelper!!::handleResultPopupMetaStickerSelectorFragment)
    }

    private fun prepareScreenAndEditor(context: Context) {
        sourceFileCopy(video.uri, "sourceFileCopy.mp4")?.let {
            retrieveMediaData(it, binding.root.context)
            videoSrcPath = it.absolutePath
            videoSrcFile = it
            bitmapBackground = Bitmap.createBitmap(
                binding.root.measuredWidth, binding.root.measuredHeight, Bitmap.Config.ARGB_8888
            )
            Canvas(bitmapBackground).drawColor(Color.TRANSPARENT)
            imageEditorHelper?.setPhotoEditorBackground(bitmapBackground)
            binding.root.setBackgroundColor(averageColor)
            Log.d("Video", "onViewCreated")
            imageEditorHelper?.mPhotoEditor?.addVideo(
                playerManager, video.uri
            )
            binding.frameEditorLoadScreen.advVisible(null)
        } ?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
    }

    private fun resizeVideoView() {
        var videoView: TextureView?
        CoroutineScope(Dispatchers.Default).launch {
            do {
                withContext(Dispatchers.Main) {
                    videoView = getVideoView()
                    if (videoView != null && mediaHeight != 0) {
                        videoView!!.updateLayoutParams<FrameLayout.LayoutParams> {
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
            if (withAudio) R.drawable.ic_baseline_volume_up_24
            else R.drawable.ic_baseline_volume_mute_24
        )
    }

    private fun retrieveMediaData(file: File, context: Context) {
        if (!file.exists()) return
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, Uri.parse(file.absolutePath))

        averageColor =
            retriever.getFrameAtTime(0, OPTION_CLOSEST_SYNC)?.getDominantColor() ?: Color.WHITE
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

    private fun Bitmap.storeSticker(bitmapNumber: Int): File {
        return storePngImage("sticker$bitmapNumber.png")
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