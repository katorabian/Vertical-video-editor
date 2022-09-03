package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.*
import android.widget.TextView
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.TAG
import com.katorabian.editor.databinding.FragmentImageStoryEditorBinding
import com.katorabian.editor.model.EMPTY_STRING
import com.katorabian.editor.model.entity.enums.PostDimension
import com.katorabian.editor.model.entity.enums.PostType
import com.katorabian.editor.core.helpers.PathUtil
import com.katorabian.editor.core.helpers.UiHelper.advClickable
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getDominantColorByUri
import com.katorabian.editor.core.helpers.UiHelper.reflectedWithCurrentTheme
import com.katorabian.editor.core.presentation.component.photoEditor.FileSaveHelper
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.presentation.extension.showMessage
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import com.katorabian.editor.fragment.story_editor.UserPostsViewModel
import com.katorabian.photoeditor.*
import kotlinx.coroutines.*
import org.koin.androidx.viewmodel.ext.android.sharedViewModel
import kotlin.Exception


class ImageStoryEditorFragment : Fragment(), OnPhotoEditorListener {
    private val safeArgs by navArgs<ImageStoryEditorFragmentArgs>()
    private val image by lazy { safeArgs.image }

    private val systemViewModel by sharedViewModel<SystemViewModel>()
    private val postsViewModel by sharedViewModel<UserPostsViewModel>()

    private var _binding: FragmentImageStoryEditorBinding? = null
    private val binding get() = _binding!!

    private val mPhotoEditor by lazy { buildPhotoEditor() }
    private var mTxtCurrentTool: TextView? = null

    private val textColorPickerAdapter by lazy { TextColorPickerAdapter(activity!!) }
    private val fontPickerAdapter by lazy { FontPickerAdapter(activity!!) }

    private val mSaveFileHelper: FileSaveHelper by lazy {
        FileSaveHelper(requireActivity() as AppCompatActivity)
    }
    var mSaveImageUri: Uri? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentImageStoryEditorBinding.inflate(inflater, container, false)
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
            else saveImage()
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
        val averageColor = getDominantColorByUri(binding.root.context, image.uri)
        binding.root.post {
            val bitmap = Bitmap.createBitmap(
                width,
                height,
                Bitmap.Config.ARGB_8888
            )
            Canvas(bitmap).drawColor(averageColor)
            binding.photoEditorView.source.setImageBitmap(bitmap)
            mPhotoEditor.addImage(
                BitmapFactory.decodeFile(
                    PathUtil.getPath(requireContext(), image.uri)
                )
            )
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


    private fun buildPhotoEditor() = (context ?: binding.root.context).let {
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
                it.setOnPhotoEditorListener(this@ImageStoryEditorFragment)
            }
    }

    private fun unselectText() {
        _binding?.apply {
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

        textEditorDialogFragment.setOnTextEditorListener(object :
            TextEditorDialogFragment.TextEditorListener {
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
        Log.e(
            TAG,
            "onAddViewListener() called with: viewType = [$viewType], numberOfAddedViews = [$numberOfAddedViews]"
        )
    }

    override fun onRemoveViewListener(viewType: ViewType?, numberOfAddedViews: Int) {
        Log.e(
            TAG,
            "onRemoveViewListener() called with: viewType = [$viewType], numberOfAddedViews = [$numberOfAddedViews]"
        )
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
        binding.ivDone.advClickable(false)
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
                                        if (view == null) return
                                        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Default) {
                                            delay(100)
                                            withContext(Dispatchers.Main) {
                                                context?.let {
                                                    uri?.let { uri ->
                                                        PathUtil.getPath(it, uri)?.let {
                                                            createPost(it)
                                                        }
                                                    }
                                                } ?: run {
                                                    showMessage(
                                                        getString(
                                                            R.string.fragment_closed_before_editor_finished
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        _binding?.ivDone?.advClickable(true)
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
        // Временно поставил для проверки
        activity?.let {
            postsViewModel.loadListOfPostMedia(resources, postId, paths) {
                if (it?.success == true) postPublish(postId)
                else showMessage(it?.message)
            }
        }
    }

    private fun postPublish(postId: String) {
        postsViewModel.publishPost(postId, PostType.STORY) {
            if (it?.success == true) {
                findNavController().popBackStack(R.id.nav_home, false)
            } else showMessage(resources.getString(R.string.smth_get_wrong))
        }
    }


    private fun goBack() {
        findNavController().popBackStack()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}