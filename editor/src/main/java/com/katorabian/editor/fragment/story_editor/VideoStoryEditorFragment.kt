package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
import android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.*
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.RequiresPermission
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
import com.katorabian.editor.model.entity.enums.PostDimension
import com.katorabian.editor.model.entity.enums.PostType
import com.katorabian.editor.core.helpers.PathUtil
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getAverageColorByUri
import com.katorabian.editor.core.helpers.UiHelper.reflectedWithCurrentTheme
import com.katorabian.editor.core.presentation.component.photoEditor.FileSaveHelper
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.presentation.extension.showMessage
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import com.katorabian.editor.fragment.story_editor.UserPostsViewModel
import io.microshow.rxffmpeg.RxFFmpegInvoke
import io.microshow.rxffmpeg.RxFFmpegSubscriber
import com.katorabian.photoeditor.*
import kotlinx.coroutines.*
import org.koin.androidx.viewmodel.ext.android.sharedViewModel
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

    private var myRxFFmpegSubscriber: MyRxFFmpegSubscriber? = null
    private val playerManager by lazy { PlayerManager() }
    private val mSaveFileHelper: FileSaveHelper by lazy {
        FileSaveHelper(requireActivity() as AppCompatActivity)
    }
    var mSaveImageUri: Uri? = null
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
    private var videoWidth = 0
    private var videoHeight = 0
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
        binding.navigateUp.setOnClickListener { goBack() }
        binding.ivAddText.setOnClickListener { addTextView() }
        binding.ivUndo.setOnClickListener { mPhotoEditor.undo() }
        binding.ivRedo.setOnClickListener { mPhotoEditor.redo() }
        binding.ivDone.setOnClickListener {
            if (binding.groupTextController.visibility == View.VISIBLE) unselectText()
//            else saveImage()
            else {
                /** TODO
                 * нужно заменить сохранение фото на создание видео
                 * и добавить возможность добавлять SurfaceView так же как сейчас добавляется imageView
                 *
                 * Получаем поворот и множитель масштаба
                 * */
                showMessage("${video.uri.path}\n${video.uri.encodedPath}")
                (mPhotoEditor.getVideoView()?.parent?.parent as ViewGroup).let {
                    showMessage("rotation ${it.rotation}, scale ${it.scaleX}:${it.scaleY}")
                    videoAngle = it.rotation
                    videoScale = it.scaleX
                    videoViewWidth = it.width
                    videoViewHeight = it.height
                    videoXcoord = it.findViewById<FrameLayout>(com.katorabian.photoeditor.R.id.video_frame_root)?.x?: 0F
                    videoYcoord = it.findViewById<FrameLayout>(com.katorabian.photoeditor.R.id.video_frame_root)?.y?: 0F
                }

                context?.let { _context ->
                    PathUtil.getPath(_context, video.uri)?.let {
                        File(it).apply {
                            getMediaDimensions(_context)
                            runFFmpegRxJava(this, FFmpegOperation.SCALE)
                        }
                    }?: run {
                        showMessage("srcFile undefined")
                        Log.e("video","srcFile undefined")
                    }
                }?: run {
                    showMessage("context == null")
                    Log.e("video","context == null")
                }
            }
        }

        binding.rvTextColorPicker.adapter = textColorPickerAdapter
        binding.rvTextFontPicker.adapter = fontPickerAdapter

        fontPickerAdapter.setOnColorPickerClickListener(fontPickerClickListener)
        binding.ivChangeGravity.setOnClickListener { selectGravity() }
        binding.ivChangeStyle.setOnClickListener { changeTextStyleClickListener() }
        binding.ivChangeBackground.setOnClickListener { changeBgClickListener() }

        view.post { initPhotoEditor(view.measuredHeight, view.measuredWidth) }
    }

    fun File.getMediaDimensions(context: Context) {
        if (!exists()) return
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, Uri.parse(absolutePath))

        videoWidth = retriever.extractMetadata(METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        videoHeight = retriever.extractMetadata(METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0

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

    private fun initPhotoEditor(height: Int, width: Int) {
        averageColor = getAverageColorByUri(binding.root.context, video.uri)
        binding.root.post {
            val bitmap = Bitmap.createBitmap(
                width,
                height,
                Bitmap.Config.ARGB_8888
            )
            Canvas(bitmap).drawColor(averageColor)
            binding.photoEditorView.source.setImageBitmap(bitmap)
            mPhotoEditor.addVideo(playerManager, video.uri)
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

    @RequiresPermission(allOf = [Manifest.permission.WRITE_EXTERNAL_STORAGE])
    private fun saveImage() {
        val fileName = System.currentTimeMillis().toString() + ".png"
        val hasStoragePermission = ContextCompat.checkSelfPermission(
            requireActivity(),
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        activity?.let {
            if (hasStoragePermission || FileSaveHelper.isSdkHigherThan28()) {
//                showMessage("Saving...")
                mSaveFileHelper.createFile(fileName, object : FileSaveHelper.OnFileCreateResult {

                    @RequiresPermission(allOf = [Manifest.permission.WRITE_EXTERNAL_STORAGE])
                    override fun onFileCreateResult(
                        created: Boolean,
                        filePath: String?,
                        error: String?,
                        uri: Uri?
                    ) {
                        if (created && filePath != null) {
                            val saveSettings = SaveSettings.Builder()
                                .setClearViewsEnabled(false)
                                .setTransparencyEnabled(true)
                                .build()

                            mPhotoEditor.saveAsFile(
                                filePath,
                                saveSettings,
                                object : PhotoEditor.OnSaveListener {
                                    override fun onSuccess(imagePath: String) {
                                        mSaveFileHelper.notifyThatFileIsNowPubliclyAvailable(
                                            it.contentResolver
                                        )
                                        mSaveImageUri = uri
                                        CoroutineScope(Dispatchers.Default).launch {
                                            delay(100)
                                            withContext(Dispatchers.Main) {
                                                PathUtil.getPath(requireContext(), uri!!)?.let {
                                                    createPost(it)
                                                }
                                            }
                                        }
                                        //TODO disable button while loading
//                                        binding.photoEditorView.source.setImageURI(mSaveImageUri)
                                    }

                                    override fun onFailure(exception: Exception) {
                                        showMessage(getString(R.string.smth_get_wrong))
                                    }
                                })
                        } else {
                            error?.let { showMessage(error) }
                        }
                    }
                })
            }
        }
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
        SCALE,
        PAD,
        ROTATE,
        STICKER
    }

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
        val scaleY = (videoViewWidth/videoWidth*videoHeight*videoScale/2).toDivisibleBy2()

        val text = when (operation) {
            FFmpegOperation.SCALE ->
                "scale=$scaleX:$scaleY"
            FFmpegOperation.PAD ->
                "pad=${rootView.width/2}:${rootView.height/2}" + //width & height of back frame
                ":${scaleX/2 + videoXcoord.toDivisibleBy2()/2}" +
                ":${scaleY/2 + videoYcoord.toDivisibleBy2()/2}" + //coordinates
                ":color=$averageColorString" //background color
            FFmpegOperation.ROTATE -> "rotate=${PI/180*videoAngle}" + //rotation
                ":c=$averageColorString" //background color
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

    private fun Float.toDivisibleBy2(): Int {
        val result = if (this % 2 < 1) this else this + 1
        return result.roundToInt()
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
                mFragment?.showMessage("Success")
                Log.e("$TAG, video","Success")
                onSuccess()
            }

            override fun onProgress(progress: Int, progressTime: Long) {
                val mFragment: VideoStoryEditorFragment? = mWeakReference.get()
//                mFragment?.setProgressDialog(progress, progressTime)
//                mFragment?.showMessage("progress: $progress, progressTime: $progressTime")
                Log.e("$TAG, video","progress: $progress, progressTime: $progressTime")
            }

            override fun onCancel() {
                val mFragment: VideoStoryEditorFragment? = mWeakReference.get()
//                mFragment?.cancelProgressDialog("Cancelled")
                mFragment?.showMessage("Cancelled")
                Log.e("$TAG, video","Cancelled")
            }

            override fun onError(message: String) {
                val mFragment: VideoStoryEditorFragment? = mWeakReference.get()
//                mFragment?.cancelProgressDialog("An error occurred：$message")
                mFragment?.showMessage("An error occurred：$message")
                Log.e("$TAG, video","An error occurred：$message")
            }
        }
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