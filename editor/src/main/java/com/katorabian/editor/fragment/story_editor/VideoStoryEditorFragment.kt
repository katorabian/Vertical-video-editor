package com.katorabian.editor.fragment.story_editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.*
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.TAG
import com.katorabian.editor.databinding.FragmentVideoStoryEditorBinding
import com.katorabian.editor.model.EMPTY_STRING
import com.katorabian.editor.model.entity.StoryVideoEditorStickerMetaData
import com.katorabian.editor.core.helpers.PresentationHelpers.requestStoragePermission
import com.katorabian.editor.core.helpers.StoryVideoEditorRxFFmpegServiceManager
import com.katorabian.editor.core.helpers.UiHelper
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.convertToBitmap
import com.katorabian.editor.core.helpers.UiHelper.getDominantColor
import com.katorabian.editor.core.helpers.UiHelper.reflectedWithCurrentTheme
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.presentation.extension.showMessage
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import com.katorabian.photoeditor.*
import ly.img.android.pesdk.backend.exif.IOUtils
import org.koin.androidx.viewmodel.ext.android.sharedViewModel
import wseemann.media.FFmpegMediaMetadataRetriever
import wseemann.media.FFmpegMediaMetadataRetriever.*
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream


class VideoStoryEditorFragment: Fragment(), OnPhotoEditorListener {
    private val safeArgs by navArgs<VideoStoryEditorFragmentArgs>()
    private val video by lazy { safeArgs.video }

    private val systemViewModel by sharedViewModel<SystemViewModel>()

    private var _binding: FragmentVideoStoryEditorBinding? = null
    private val binding get() = _binding!!

    private val mPhotoEditor by lazy { buildPhotoEditor() }
    private var mTxtCurrentTool: TextView? = null

    private val textColorPickerAdapter by lazy { TextColorPickerAdapter(activity!!) }
    private val fontPickerAdapter by lazy { FontPickerAdapter(activity!!) }

    private val playerManager by lazy { PlayerManager() }

    var videoSrcPath: String? = null
    var videoSrcFile: File? = null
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
        return binding.root.reflectedWithCurrentTheme(systemViewModel)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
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
                        defineSourcePath(view.context) {
                            val bitmap = Bitmap.createBitmap(
                                binding.root.measuredWidth,
                                binding.root.measuredHeight,
                                Bitmap.Config.ARGB_8888
                            )
                            Canvas(bitmap).drawColor(Color.TRANSPARENT)
                            binding.photoEditorView.source.setImageBitmap(bitmap)
                            binding.root.setBackgroundColor(averageColor)
//                            mPhotoEditor.addVideo(playerManager, video.uri)
                            binding.frameEditorLoadScreen.advVisible(null)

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
                        }
                    }
                }
                setOnClickListeners()
                prepareColorLists()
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
        binding.ivChangeGravity.setOnClickListener {
            unselectText(false)
            selectGravity()
        }
        binding.ivChangeStyle.setOnClickListener {
            unselectText(false)
            changeTextStyleClickListener()
        }
        binding.ivChangeBackground.setOnClickListener {
            unselectText(false)
            changeBgClickListener()
        }
        binding.navigateUp.setOnClickListener {
            unselectText()
            goBack()
        }
        binding.ivAddText.setOnClickListener {
            unselectText()
            addTextView()
        }
        binding.ivUndo.setOnClickListener {
            unselectText()
            mPhotoEditor.undo()
        }
        binding.ivRedo.setOnClickListener {
            unselectText()
            mPhotoEditor.redo()
        }
        binding.ivAudioSwitcher.setOnClickListener {
            withAudio = !withAudio
            playerManager.switchAudio(withAudio)
            binding.ivAudioSwitcher.setImageResource(
                if (withAudio) R.drawable.ic_baseline_volume_up_24
                else R.drawable.ic_baseline_volume_mute_24
            )
        }
        binding.ivDone.setOnClickListener {
            if (binding.groupTextController.visibility == View.VISIBLE) unselectText()
            else {
                binding.frameEditorLoadScreen.advVisible(true)
                getVideoView()?.let {
//                (getVideoView()?.parent?.parent as ViewGroup).let {
//                    showMessage("rotation ${it.rotation}, scale ${it.scaleX}:${it.scaleY}")
//                    videoAngle = it.rotation
                    videoScale = it.scaleX
                    videoViewWidth = it.measuredWidth
                    videoViewHeight = it.measuredHeight
                    videoXcoord = it.findViewById<FrameLayout>(com.katorabian.photoeditor.R.id.video_frame_root)?.x?: 0F
                    videoYcoord = it.findViewById<FrameLayout>(com.katorabian.photoeditor.R.id.video_frame_root)?.y?: 0F
                }

                val textStickersMetadata = mutableListOf<StoryVideoEditorStickerMetaData>()
                _binding?.photoEditorView?.apply {
                    textStickersMetadata.clear()
                    for (n in 0 .. childCount) { getChildAt(n)?.let { child ->
                        if (child.id == com.katorabian.photoeditor.R.id.view_photo_editor_text) {
                            child.findViewById<TextView>(com.katorabian.photoeditor.R.id.tvPhotoEditorText)?.let {
                                val bitmap: Bitmap = it.convertToBitmap()
                                textStickersMetadata.add(
                                    StoryVideoEditorStickerMetaData(
                                        bitmap.storeLocal(n).absolutePath,
                                        bitmap.width,
                                        bitmap.height,
                                        it.getLeftCenterOffsetRecursively(binding.root),
                                        it.getTopCenterOffsetRecursively(binding.root)
                                    )
                                )
                            }
                        }
                    }}
                }

                val context = context?: return@setOnClickListener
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
                    showToast("Подготовка видеоистории займет продолжительное время")
                    showToast("Мы уведомим вас, когда история будет доступна")
                    _binding?.root?.postDelayed({
                        kotlin.runCatching {
                            findNavController().popBackStack(R.id.story_selection_graph, true)
                        }
                    }, 500)

                }?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
            }
        }
    }

    private fun prepareColorLists() {
        binding.rvTextColorPicker.adapter = textColorPickerAdapter
        binding.rvTextFontPicker.adapter = fontPickerAdapter
        fontPickerAdapter.setOnColorPickerClickListener(fontPickerClickListener)
    }

    private fun sourceFileCopy(context: Context, uri: Uri, fileName: String): File? {
        val parcelFileDescriptor =
            context.contentResolver.openFileDescriptor(uri, "r", null)

        return parcelFileDescriptor?.let {
            val inputStream = FileInputStream(parcelFileDescriptor.fileDescriptor)
            val srcFile = File(context.filesDir, fileName)
            srcFile.parentFile?.mkdirs()
            val outputStream = FileOutputStream(srcFile)
            IOUtils.copy(inputStream, outputStream)
            srcFile.apply { deleteOnExit() }
        }
    }

    private fun defineSourcePath(context: Context, inAddition: ((File) -> Unit)? = null) {
        sourceFileCopy(context, video.uri, "sourceFileCopy")?.let {
            retrieveMediaData(it, binding.root.context)
            videoSrcPath = it.absolutePath
            videoSrcFile = it
            inAddition?.invoke(it)
        }?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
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

    private fun changeBgClickListener() {
        binding.rvTextColorPicker.scrollToPosition(0)
        textColorPickerAdapter.setOnColorPickerClickListener(
            bgPickerClickListener
        )
        binding.rvTextFontPicker.advVisible(null)
        binding.rvTextColorPicker.advVisible(true)
    }

    private fun changeTextStyleClickListener() {
        binding.rvTextFontPicker.scrollToPosition(0)
        binding.rvTextColorPicker.scrollToPosition(0)
        textColorPickerAdapter.setOnColorPickerClickListener(
            colorPickerClickListener
        )
        binding.rvTextFontPicker.advVisible(true)
        binding.rvTextColorPicker.advVisible(true)
    }

    private fun selectGravity() {
        binding.rvTextFontPicker.advVisible(null)
        binding.rvTextColorPicker.advVisible(null)
        mTxtCurrentTool?.apply {
            when (gravity) {
                Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL ->
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                Gravity.END or Gravity.CENTER_VERTICAL ->
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                Gravity.START or Gravity.CENTER_VERTICAL ->
                    gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
            }
        }
    }

    private fun initPhotoEditor(height: Int, width: Int, inAddition: (() -> Unit)? = null) {
        binding.root.post {
//            binding.root.setBackgroundColor(averageColor) //temp solution
/*
            val bitmap = Bitmap.createBitmap(
                width,
                height,
                Bitmap.Config.ARGB_8888
            )
            Canvas(bitmap).drawColor(averageColor)
            binding.photoEditorView.source.setImageBitmap(bitmap)

*/
            inAddition?.invoke()
        }
    }

    private fun addTextView() {
        val styleBuilder = TextStyleBuilder()
        styleBuilder.withTextColor(Color.BLACK)
        mPhotoEditor.addText(EMPTY_STRING, styleBuilder)
    }


    private fun buildPhotoEditor() = (context?: binding.root.context).let {
        PhotoEditor.Builder(it, binding.photoEditorView)
            .setPinchTextScalable(true)
            .setClipSourceImage(true)
            .setDefaultTextTypeface(
                ResourcesCompat.getFont(it, R.font.bangers_regular)
            )
            .setOnTextSelectCallback {
                mTxtCurrentTool = this
                binding.apply {
                    ivAddText.advVisible(false)
                    groupTextController.advVisible(true)
                }
                binding.groupTextController.advVisible(true)
            }
            .setOnTextUnselectCallback {
                unselectText()
                mTxtCurrentTool?.let {
                    (it.parent as? ViewGroup)?.findViewById<EditText>(
                        com.katorabian.photoeditor.R.id.edPhotoEditorText
                    )?.let {
                        it.clearFocus()
                        UiHelper.hideKeyboard(it)
                    }

                    if (it.text.isEmpty()) binding.photoEditorView.removeView(it)
                }
                mTxtCurrentTool = null
            }
            .build()
            .also {
                it.setOnPhotoEditorListener(this@VideoStoryEditorFragment)
            }
    }

    private fun unselectText(hideTextController: Boolean = true) {
        mTxtCurrentTool?.let {
            val tv = it
            val ed = (it.parent as? ViewGroup)?.findViewById<EditText>(
                com.katorabian.photoeditor.R.id.edPhotoEditorText
            )
            ed?.let { ed ->
                tv.text = ed.text
                ed.clearFocus()
                tv.visibility = View.VISIBLE
                ed.visibility = View.GONE
                UiHelper.hideKeyboard(tv)
            }
        }
        _binding?.apply {
            if (hideTextController) {
                ivAddText.advVisible(true)
                groupTextController.advVisible(false)
            }
            rvTextColorPicker.advVisible(null)
            rvTextFontPicker.advVisible(null)
        }
    }

    override fun onEditTextChangeListener(rootView: View?, text: String?, colorCode: Int) {
        val textEditorDialogFragment = TextEditorDialogFragment.show(
            requireActivity() as AppCompatActivity,
            text.toString(),
            colorCode
        )

        textEditorDialogFragment.setOnTextEditorListener (object : TextEditorDialogFragment.TextEditorListener {
            override fun onDone(inputText: String?, colorCode: Int) {
                val styleBuilder = TextStyleBuilder()
                styleBuilder.withTextColor(colorCode)
                if (rootView != null) {
                    mPhotoEditor.editText(rootView, inputText, styleBuilder)
                }
            }
        })
    }

    private val fontPickerClickListener = object : FontPickerAdapter.OnColorPickerClickListener {
        override fun onFontPickerClickListener(typeface: Typeface) {
            mTxtCurrentTool?.let {
                (it.parent as? ViewGroup)?.findViewById<EditText>(
                    com.katorabian.photoeditor.R.id.edPhotoEditorText
                )?.let {
                    it.typeface = typeface
                }
                it.typeface = typeface
            }
        }
    }

    private val bgPickerClickListener =
        object : TextColorPickerAdapter.OnColorPickerClickListener {
            override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
                mTxtCurrentTool?.let {
                    (it.parent as? ViewGroup)?.findViewById<EditText>(
                        com.katorabian.photoeditor.R.id.edPhotoEditorText
                    )?.let {
                        it.background = colorBg
                    }
                    it.background = colorBg
                }
            }
        }

    private val colorPickerClickListener =
        object : TextColorPickerAdapter.OnColorPickerClickListener {
            override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
                mTxtCurrentTool?.let {
                    (it.parent as? ViewGroup)?.findViewById<EditText>(
                        com.katorabian.photoeditor.R.id.edPhotoEditorText
                    )?.let {
                        it.setTextColor(colorCode)
                    }
                    it.setTextColor(colorCode)
                }
            }
        }

    override fun onAddViewListener(viewType: ViewType?, numberOfAddedViews: Int) {
        Log.e(TAG, "onAddViewListener() called with: viewType = [$viewType], numberOfAddedViews = [$numberOfAddedViews]")
    }

    override fun onRemoveViewListener(viewType: ViewType?, numberOfAddedViews: Int) {
        Log.e(TAG, "onRemoveViewListener() called with: viewType = [$viewType], numberOfAddedViews = [$numberOfAddedViews]")
    }

    override fun onStartViewChangeListener(viewType: ViewType?) {
        Log.e(TAG, "onStartViewChangeListener() called with: viewType = [$viewType]")
    }

    override fun onStopViewChangeListener(viewType: ViewType?) {
        Log.e(TAG, "onStopViewChangeListener() called with: viewType = [$viewType]")
    }

    override fun onTouchSourceImage(event: MotionEvent?) {
        Log.e(TAG, "onTouchView() called with: event = [$event]")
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
        _binding = null
    }

}