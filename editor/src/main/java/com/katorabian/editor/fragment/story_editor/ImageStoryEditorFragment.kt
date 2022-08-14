package com.katorabian.editor.fragment.story_editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.*
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.TAG
import com.katorabian.editor.databinding.FragmentImageStoryEditorBinding
import com.katorabian.editor.core.helpers.PathUtil
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getAverageColorByUri
import com.katorabian.editor.core.helpers.UiHelper.reflectedWithCurrentTheme
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import com.katorabian.photoeditor.OnPhotoEditorListener
import com.katorabian.photoeditor.PhotoEditor
import com.katorabian.photoeditor.TextStyleBuilder
import com.katorabian.photoeditor.ViewType
import org.koin.androidx.viewmodel.ext.android.sharedViewModel


class ImageStoryEditorFragment: Fragment(), OnPhotoEditorListener {
    private val safeArgs by navArgs<ImageStoryEditorFragmentArgs>()
    private val image by lazy { safeArgs.image }

    private val systemViewModel by sharedViewModel<SystemViewModel>()

    private var _binding: FragmentImageStoryEditorBinding? = null
    private val binding get() = _binding!!

    private val mPhotoEditor by lazy { buildPhotoEditor() }
    private var mTxtCurrentTool: TextView? = null

    private val textColorPickerAdapter by lazy { TextColorPickerAdapter(activity!!) }
    private val fontPickerAdapter by lazy { FontPickerAdapter(activity!!) }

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
        binding.ivDone.setOnClickListener { unselectText() }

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
        val averageColor = getAverageColorByUri(binding.root.context, image.uri)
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
                    ivDone.advVisible(true)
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
        binding.apply {
            ivAddText.advVisible(true)
            groupTextController.advVisible(false)
            ivDone.advVisible(false)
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



    private fun goBack() {
        findNavController().popBackStack()
    }

    private fun showMessage(message: String?) {
        context.apply {
            message?.let { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}