package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.*
import android.widget.TextView
import android.widget.Toast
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
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import com.katorabian.editor.fragment.story_editor.UserPostsViewModel
import com.katorabian.photoeditor.*
import kotlinx.coroutines.*
import org.koin.androidx.viewmodel.ext.android.sharedViewModel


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
    private val mSaveFileHelper: FileSaveHelper by lazy {
        FileSaveHelper(requireActivity() as AppCompatActivity)
    }
    var mSaveImageUri: Uri? = null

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
                (mPhotoEditor.getVideoView()?.parent?.parent as ViewGroup).let {
                    showMessage("rotation ${it.rotation}, scale ${it.scaleX}:${it.scaleY}")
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
        val averageColor = getAverageColorByUri(binding.root.context, video.uri)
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
        ) {
            if (it?.success == true && it.message != null) {
                uploadMediaContent(it.message, listOf(path))
            }
        }
    }
    //todo:change
    private fun uploadMediaContent(postId: String, paths: List<String>) {
        postsViewModel.loadListOfPostMedia(binding.root.resources, postId, paths) {
            if (it?.success == true) postPublish(postId)
            else showMessage(it?.message)
        }
    }

    private fun postPublish(postId: String) {
        postsViewModel.publishPost(postId) {
            if (it?.success == true) {
                findNavController().popBackStack(R.id.nav_home, false)
            } else showMessage(resources.getString(R.string.smth_get_wrong))
        }
    }



    private fun goBack() {
        findNavController().popBackStack()
    }

    private fun showMessage(message: String?) {
        context.apply {
            message?.let { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
        }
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