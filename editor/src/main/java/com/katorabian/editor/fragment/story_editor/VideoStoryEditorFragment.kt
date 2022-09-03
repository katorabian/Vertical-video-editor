package com.katorabian.editor.fragment.story_editor

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.*
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.TAG
import com.katorabian.editor.databinding.FragmentVideoStoryEditorBinding
import com.katorabian.editor.model.EMPTY_STRING
import com.katorabian.editor.model.entity.enums.PostDimension
import com.katorabian.editor.model.entity.enums.PostType
import com.katorabian.editor.core.helpers.PathUtil
import com.katorabian.editor.core.helpers.PresentationHelpers.requestStoragePermission
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getAverageColorByUri
import com.katorabian.editor.core.helpers.UiHelper.reflectedWithCurrentTheme
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.presentation.extension.showMessage
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import com.katorabian.editor.fragment.story_editor.UserPostsViewModel
import io.microshow.rxffmpeg.RxFFmpegInvoke
import io.microshow.rxffmpeg.RxFFmpegSubscriber
import com.katorabian.photoeditor.*
import ly.img.android.pesdk.backend.exif.IOUtils
import org.koin.androidx.viewmodel.ext.android.sharedViewModel
import wseemann.media.FFmpegMediaMetadataRetriever
import wseemann.media.FFmpegMediaMetadataRetriever.*
import java.io.*
import java.lang.ref.WeakReference
import kotlin.math.PI
import kotlin.math.roundToInt


class VideoStoryEditorFragment: Fragment(), OnPhotoEditorListener {
    private val safeArgs by navArgs<VideoStoryEditorFragmentArgs>()
    private val video by lazy { safeArgs.video }

    private val systemViewModel by sharedViewModel<SystemViewModel>()
    private val postsViewModel by sharedViewModel<UserPostsViewModel>()

    private var _binding: FragmentVideoStoryEditorBinding? = null
    private val binding get() = _binding!!

    private val mPhotoEditor by lazy { buildPhotoEditor() }
    private var mTxtCurrentTool: TextView? = null

    private val textColorPickerAdapter by lazy { TextColorPickerAdapter(activity!!) }
    private val fontPickerAdapter by lazy { FontPickerAdapter(activity!!) }

    private val playerManager by lazy { PlayerManager() }

    private var myRxFFmpegSubscriber: MyRxFFmpegSubscriber? = null

    var videoSrcPath: String? = null
    var videoSrcFile: File? = null
    private var averageColor: Int = 0x000000
    private val averageColorString: String
        get() = String
            .format("#%06X", 0xFFFFFF and averageColor)
            .replace("#", "")
            .toLowerCase()

    private var videoAngle = 0F
    private var videoScale = 0F
    private var videoViewWidth = 0
    private var videoViewHeight = 0
    private var mediaWidth = 0
    private var mediaHeight = 0
    private var videoXcoord = 0F
    private var videoYcoord = 0F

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
                        initPhotoEditor(view.measuredHeight, view.measuredWidth) {
                            defineSourcePath(view.context) {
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
        binding.ivChangeGravity.setOnClickListener { selectGravity() }
        binding.ivChangeStyle.setOnClickListener { changeTextStyleClickListener() }
        binding.ivChangeBackground.setOnClickListener { changeBgClickListener() }
        binding.navigateUp.setOnClickListener { goBack() }
        binding.ivAddText.setOnClickListener { addTextView() }
        binding.ivUndo.setOnClickListener { mPhotoEditor.undo() }
        binding.ivRedo.setOnClickListener { mPhotoEditor.redo() }
        binding.ivDone.setOnClickListener {
            if (binding.groupTextController.visibility == View.VISIBLE) unselectText()
            else {
                /** TODO
                 * нужно заменить сохранение фото на создание видео
                 * и добавить возможность добавлять SurfaceView так же как сейчас добавляется imageView
                 *
                 * Получаем поворот и множитель масштаба
                 * */
                showMessage("Сохраняем только видео в данном формате")
                showMessage("Еще никуда не отправляем")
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

                videoSrcFile?.let {
                    runFFmpegRxJava(it, FFmpegOperation.LENGTH)
                }?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
            }
        }
    }

    private fun prepareColorLists() {
        binding.rvTextColorPicker.adapter = textColorPickerAdapter
        binding.rvTextFontPicker.adapter = fontPickerAdapter
        fontPickerAdapter.setOnColorPickerClickListener(fontPickerClickListener)
    }

    private fun defineSourcePath(context: Context, inAddition: ((File) -> Unit)? = null) {
        PathUtil.getPath(context, video.uri)?.let {
            videoSrcPath = it
            val file = File(it).apply {
                defineMediaDimensions(this, binding.root.context)
            }
            videoSrcFile = file
            inAddition?.invoke(file)
        }?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
    }

    private fun defineMediaDimensions(file: File, context: Context) {
        if (!file.exists()) return
        val retriever = FFmpegMediaMetadataRetriever()
        retriever.setDataSource(context, Uri.parse(file.absolutePath))

        mediaWidth = retriever.extractMetadata(METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        mediaHeight = retriever.extractMetadata(METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0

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
        averageColor = getAverageColorByUri(binding.root.context, video.uri)
        binding.root.post {
            binding.root.setBackgroundColor(Color.BLACK) //TODO temp solution
//            binding.root.setBackgroundColor(averageColor) //temp solution
/*
            val bitmap = Bitmap.createBitmap(
                width,
                height,
                Bitmap.Config.ARGB_8888
            )
            Canvas(bitmap).drawColor(averageColor)
            binding.photoEditorView.source.setImageBitmap(bitmap)
            mPhotoEditor.addVideo(playerManager, video.uri)
*/
            inAddition?.invoke()
        }
    }

    private fun addTextView() {
        val textEditorDialogFragment = TextEditorDialogFragment.show(
            requireActivity() as AppCompatActivity
        )
        textEditorDialogFragment.setOnTextEditorListener(
            object : TextEditorDialogFragment.TextEditorListener {
                override fun onDone(inputText: String?, colorCode: Int) {
                    val styleBuilder = TextStyleBuilder()
                    styleBuilder.withTextColor(colorCode)
                    mPhotoEditor.addText(inputText, styleBuilder)
                }
            }
        )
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
            }
            .setOnTextUnselectCallback {
                unselectText()
                mTxtCurrentTool = null
            }
            .build()
            .also {
                it.setOnPhotoEditorListener(this@VideoStoryEditorFragment)
            }
    }

    private fun unselectText() {
        binding.apply {
            ivAddText.advVisible(true)
            groupTextController.advVisible(false)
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
            mTxtCurrentTool?.typeface = typeface
        }
    }

    private val bgPickerClickListener =
        object : TextColorPickerAdapter.OnColorPickerClickListener {
            override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
                mTxtCurrentTool?.background = colorBg
            }
        }

    private val colorPickerClickListener =
        object : TextColorPickerAdapter.OnColorPickerClickListener {
            override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
                mTxtCurrentTool?.setTextColor(colorCode)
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


    private fun createPost(path: String) {
        postsViewModel.createPost(
            PostDimension.VERTICAL,
            PostType.STORY,
            EMPTY_STRING
        ) { qrResponse, postType ->
            if (qrResponse?.success == true && qrResponse.message != null) {
                uploadMediaContent(qrResponse.message, listOf(path), postType)
            }
        }
    }

    //todo:change
    private fun uploadMediaContent(postId: String, paths: List<String>, postType: PostType) {
        postsViewModel.loadListOfPostMedia(binding.root.resources, postId, paths) {
            if (it?.success == true) postPublish(postId, postType)
            else showMessage(it?.message)
        }
    }

    private fun postPublish(postId: String, postType: PostType) {
        postsViewModel.publishPost(postId, postType) {
            if (it?.success == true) {
                findNavController().popBackStack(R.id.nav_home, false)
            } else showMessage(resources.getString(R.string.smth_get_wrong))
        }
    }

    enum class FFmpegOperation {
        LENGTH,
        QUALITY,
        SCALE,
        PAD,
        ROTATE,
        STICKER,
        FINISH
    }

    private var commandPrefix: String = EMPTY_STRING
    private var commandSuffix: String = EMPTY_STRING
    private var mediaDimen: Float = 0F
    private var videoViewDimen: Float = 0F
    private var xScaleMultiplier: Float = 0F
    private var yScaleMultiplier: Float = 0F
    private var scaleX: Int = 0
    private var scaleY: Int = 0
    private val textStickers = mutableListOf<TextView>()
    private fun runFFmpegRxJava(file: File,  operation: FFmpegOperation) {
        context?.let { context ->
            val srcFile: File = sourceFileCopy(context, file, "storyCopy.mp4")?: run {
                showMessageAndGoBack("Не удалось получить доступ к видео")
                return
            }
            val newFile = File(context.filesDir, "newStory.mp4")
            newFile.parentFile?.mkdirs()


            val rootView = binding.root

            commandPrefix = "ffmpeg -y -i ${srcFile.absolutePath} "
            commandSuffix = " -preset superfast ${newFile.absolutePath}" //output
            mediaDimen = mediaWidth.toFloat() / mediaHeight
            videoViewDimen = videoViewWidth.toFloat() / videoViewHeight

            if (operation == FFmpegOperation.SCALE) {
                _binding?.photoEditorView?.apply {
                    textStickers.clear()
                    for (n in 0 .. childCount) { getChildAt(n)?.let { child ->
                        if (child.id == com.katorabian.photoeditor.R.id.view_photo_editor_text) {
                            child.findViewById<TextView>(com.katorabian.photoeditor.R.id.tvPhotoEditorText)?.let {
                                textStickers.add(it)
                            }
                        }

                    }}
                }
                xScaleMultiplier =
                    if (mediaDimen > videoViewDimen) 1F
                    else 1F * mediaWidth / mediaHeight
                yScaleMultiplier =
                    if (mediaDimen > videoViewDimen) 1F * mediaWidth / mediaHeight
                    else 1F

                scaleX =
                    if (mediaDimen > videoViewDimen) (videoViewWidth * videoScale * xScaleMultiplier).toDivisibleBy2()
                    else (videoViewHeight * videoScale * xScaleMultiplier).toDivisibleBy2()
                scaleY =
                    if (mediaDimen > videoViewDimen) (videoViewWidth * videoScale * yScaleMultiplier).toDivisibleBy2()
                    else (videoViewHeight * videoScale * yScaleMultiplier).toDivisibleBy2()
            }

            val text = when (operation) {
                FFmpegOperation.LENGTH -> "-t 15"
                FFmpegOperation.QUALITY -> "-vcodec mpeg4 -q:v 10 -r:v 24"
                FFmpegOperation.SCALE ->
                    "-vf scale=${scaleX.toDivisibleBy2()}:${scaleY.toDivisibleBy2()}"
                FFmpegOperation.PAD ->
                    "-vf pad=${rootView.width}:${rootView.height}" + //width & height of back frame
                            ":${((videoViewWidth - scaleX)/2).toDivisibleBy2()}" +
                            ":${((videoViewHeight - scaleY)/2).toDivisibleBy2()}" + //coordinates
                            ":color=$averageColorString" //background color
                FFmpegOperation.ROTATE -> {
                    "-vf rotate=${PI / 180 * videoAngle}" + //rotation
                            ":c=$averageColorString" //background color
                }
                FFmpegOperation.STICKER -> {
                    if (textStickers.isNotEmpty())
                        textStickers.removeFirst().let {
                            val bitmap = it.convertToBitmap()
                            Log.e("vidx", "${it.width}:${it.height}")
                            "-i ${bitmap.storeLocal().absolutePath} " +
                                    "-filter_complex " +
                                    "overlay=" +
                                    "${(it.getLeftCenterOffsetRecursively() - (bitmap.width / 2)).toDivisibleBy2()}:" +
                                    "${(it.getTopCenterOffsetRecursively() - (bitmap.height / 2)).toDivisibleBy2()}"
                        } else return
                }
                else -> return
            }
            Log.e("vidx", text)

            val commands = (commandPrefix + text + commandSuffix).split(" ").toTypedArray()
            myRxFFmpegSubscriber = MyRxFFmpegSubscriber(this) {

                _binding?.textureVideo?.apply {
                    if (visibility != View.GONE) {
                        playerManager.destroy()
                        advVisible(null)
                    }
                }

                when (operation) {
                    FFmpegOperation.LENGTH ->  runFFmpegRxJava(newFile, FFmpegOperation.QUALITY)
                    FFmpegOperation.QUALITY ->  runFFmpegRxJava(newFile, FFmpegOperation.SCALE)
                    FFmpegOperation.SCALE ->  runFFmpegRxJava(newFile, FFmpegOperation.PAD)
                    FFmpegOperation.PAD ->  runFFmpegRxJava(newFile, FFmpegOperation.ROTATE)
                    FFmpegOperation.ROTATE -> {
                        if (textStickers.isNotEmpty()) runFFmpegRxJava(newFile, FFmpegOperation.STICKER)
                        else onVideoBuildComplete(newFile)
                    }
                    FFmpegOperation.STICKER -> {
                        if (textStickers.isNotEmpty()) runFFmpegRxJava(newFile, FFmpegOperation.STICKER)
                        else onVideoBuildComplete(newFile)
                    }
                    else -> onVideoBuildComplete(newFile)
                }
            }

            //开始执行FFmpeg命令
            RxFFmpegInvoke.getInstance()
                .runCommandRxJava(commands)
                .subscribe(myRxFFmpegSubscriber)
        }?: run {
            showMessageAndGoBack("Загрузка прервана")
            return
        }
    }

    private fun onVideoBuildComplete(newFile: File) {
        showMessage("Стикеры")
        activity?.runOnUiThread {
            mPhotoEditor.clearAllViews()
            mPhotoEditor.addVideo(playerManager, Uri.parse(newFile.absolutePath))
        }
    }

    private fun View.getLeftCenterOffsetRecursively(): Float {
        var view = this
        var left = 0F
        while (view.parent != binding.root) {
            left += view.x
            view = view.parent as View
        }
        return left + (width) / 2
    }

    private fun View.getTopCenterOffsetRecursively(): Float {
        var view = this
        var top = 0F
        while (view != binding.root) {
            top += view.y
            view = view.parent as View
        }
        return top + (height / 2)
    }

    private fun sourceFileCopy(context: Context, file: File, fileName: String): File? {
        val fileUri = Uri.fromFile(file)
        val parcelFileDescriptor =
            context.contentResolver.openFileDescriptor(fileUri, "r", null)

        return parcelFileDescriptor?.let {
            val inputStream = FileInputStream(parcelFileDescriptor.fileDescriptor)
            val srcFile = File(context.filesDir, fileName)
            srcFile.parentFile?.mkdirs()
            val outputStream = FileOutputStream(srcFile)
            IOUtils.copy(inputStream, outputStream)
            srcFile.apply { deleteOnExit() }
        }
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

    private fun Bitmap.storeLocal(): File {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).apply { mkdirs() }
        val file = File(dir, "sticker.png").apply { deleteOnExit() }
        val fos = FileOutputStream(file)
        val bos = BufferedOutputStream(fos)
        compress(Bitmap.CompressFormat.PNG, 50, bos)
        bos.flush()
        bos.close()
        return file
    }

    private fun TextView.convertToBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )
        layout(left, top, right, bottom)
        draw(Canvas(bitmap))

        val tvContainer = parent.parent as ViewGroup
        val matrix = Matrix()
        matrix.postRotate(tvContainer.rotation)
        matrix.postScale(tvContainer.scaleX, tvContainer.scaleY)
        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
    }

    private fun Float.toDivisibleBy2(): Int {
        val result = if (this % 2 < 1) this else this + 1
        return result.roundToInt()
    }

    private fun Int.toDivisibleBy2(): Int {
        return if (this % 2 < 1) this else this + 1
    }

    companion object {
        class MyRxFFmpegSubscriber(
            fragment: VideoStoryEditorFragment?,
            private val onSuccess: () -> Unit
        ) : RxFFmpegSubscriber() {

            private val mWeakReference = WeakReference(fragment)

            override fun onFinish() {
                val mFragment: VideoStoryEditorFragment? = mWeakReference.get()
//            mFragment?.cancelProgressDialog("Success")
                //TODO mFragment?.showMessage("Success")
                Log.e("$TAG, video","Success")
                onSuccess()
            }

            override fun onProgress(progress: Int, progressTime: Long) {
                val mFragment: VideoStoryEditorFragment? = mWeakReference.get()
//                mFragment?.setProgressDialog(progress, progressTime)
                //TODO mFragment?.showMessage("progress: $progress, progressTime: $progressTime")
                Log.e("$TAG, video","progress: $progress, progressTime: $progressTime")
            }

            override fun onCancel() {
                val mFragment: VideoStoryEditorFragment? = mWeakReference.get()
//                mFragment?.cancelProgressDialog("Cancelled")
                //TODO mFragment?.showMessage("Cancelled")
                Log.e("$TAG, video","Cancelled")
            }

            override fun onError(message: String) {
                val mFragment: VideoStoryEditorFragment? = mWeakReference.get()
//                mFragment?.cancelProgressDialog("An error occurred：$message")
                //TODO mFragment?.showMessage("An error occurred：$message")
                Log.e("$TAG, video","An error occurred：$message")
            }
        }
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
        myRxFFmpegSubscriber?.dispose()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}