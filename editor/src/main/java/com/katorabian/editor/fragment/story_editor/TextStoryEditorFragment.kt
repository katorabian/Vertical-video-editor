package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresPermission
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.children
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.katorabian.editor.R
import com.katorabian.editor.base.presentation.activity.CreaterPost
import com.katorabian.editor.base.presentation.extension.hideSoftKeyboard
import com.katorabian.editor.common.utils.other.PermissionsExtensions.requestStoragePermission
import com.katorabian.editor.common.utils.ui.collectResultNavigation
import com.katorabian.editor.common.utils.ui.showToast
import com.katorabian.editor.databinding.FragmentTextStoryEditorBinding
import com.katorabian.editor.core.helpers.SoftInputModeHelper.Companion.changeSoftInputModeForLifecycle
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getDominantColor
import com.katorabian.editor.core.helpers.UiHelper.toBitmap
import com.katorabian.editor.fragment.story_editor.ImageEditorHelper
import com.katorabian.editor.fragment.story_editor.PopupMetaStickerSelectorFragment.*
import com.katorabian.photoeditor.PhotoEditorView
import java.io.File


class TextStoryEditorFragment : Fragment() {

    private var _binding: FragmentTextStoryEditorBinding? = null
    private val binding get() = checkNotNull(_binding)

    private var selectedBackground: Int = 0
        set(value) {
            field = value
            val currentBgEnum = TextEditorBackground.values()[value]

            val bgDrawable = ResourcesCompat
                .getDrawable(resources, currentBgEnum.backgroundId, null)
            val bgBitmap: Bitmap = bgDrawable!!.toBitmap()!!
            averageColor = bgBitmap.getDominantColor()
            Canvas(bitmapBackground).drawBitmap(
                bgBitmap,
                Rect(0, 0, bgBitmap.width, bgBitmap.height),
                Rect(0, 0, bitmapBackground.width, bitmapBackground.height),
                Paint()
            )
            imageEditorHelper?.setPhotoEditorBackground(bitmapBackground)
            binding.ivBackground.setImageResource(currentBgEnum.iconId)
        }

    private val bitmapBackground: Bitmap by lazy {
        Bitmap.createBitmap(
            binding.imageEditor.photoEditorView.measuredWidth,
            binding.imageEditor.photoEditorView.measuredHeight,
            Bitmap.Config.ARGB_8888
        )
    }
    private var averageColor: Int = 0x000000

    private var imageEditorHelper: ImageEditorHelper? = ImageEditorHelper(this, ::done)

    @SuppressLint("MissingPermission")
    // Permission ViewCreated
    private fun done(
        photoEditorView: PhotoEditorView,
        saveToStorage: Boolean,
        metafile: File?,
        setUserTags: List<String>?,
        friends: Boolean = false
    ): Boolean {
        saveImage(photoEditorView, saveToStorage, metafile, setUserTags, friends)
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        changeSoftInputModeForLifecycle(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentTextStoryEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        imageEditorHelper?.setImageBinding(binding.imageEditor)
        binding.ivBackground.setOnClickListener { selectNextBackground() }

        requestStoragePermission(
            success = {
                binding.navigateUp.setOnClickListener {
                    hideSoftKeyboard()
                    goBack()
                }

                binding.imageEditor.photoEditorView.post {
                    _binding?.imageEditor?.photoEditorView?.apply {
                        selectedBackground = 0
                        imageEditorHelper?.addTextSticker()
                    }
                }
            },
            failed = {
                showToast(getString(R.string.error_permission))
                findNavController().popBackStack()
            }
        )
        collectResultNavigation(
            PopupMetaStickerSelectorFragment::class.java,
            imageEditorHelper!!::handleResultPopupMetaStickerSelectorFragment
        )

    }

    private fun selectNextBackground() {
        selectedBackground = (selectedBackground + 1) % TextEditorBackground.values().size
    }

    @RequiresPermission(allOf = [Manifest.permission.WRITE_EXTERNAL_STORAGE])
    private fun saveImage(
        photoEditorView: PhotoEditorView,
        saveToStorage: Boolean,
        metafile: File?,
        setUserTags: List<String>?,
        friends: Boolean = false
    ) {
        showStateLoading()

        val paint = Paint()

        photoEditorView.drawWithoutWidget(bitmapBackground, paint)
        val file = bitmapBackground.toFile(context ?: return, "testResult.png")

        val bitmapCover = Bitmap.createBitmap(
            binding.imageEditor.photoEditorView.measuredWidth,
            binding.imageEditor.photoEditorView.measuredHeight,
            Bitmap.Config.ARGB_8888
        )
        Canvas(bitmapCover).drawBitmap(bitmapBackground, 0f, 0f, paint)
        photoEditorView.drawWithWidget(bitmapCover, paint)
        val fileCover = bitmapCover.toFile(context ?: return, "coverResult.png")

        (activity as? CreaterPost)?.apply {
            if (saveToStorage) saveToStorage(fileCover.absolutePath)
            createStory(
                file.absolutePath,
                metafile?.absolutePath,
                setUserTags?.toList(),
                friends = friends
            )
        }

        showToast(getString(R.string.waiting_information_story_part1))
        showToast(getString(R.string.waiting_information_story_part2))
        findNavController().popBackStack(R.id.story_selection_graph, true)
    }

    private fun showStateLoading() {
        binding.root.children.forEach {
            if (it.id == R.id.pbLoading)
                it.advVisible(true)
            else
                it.isEnabled = false
        }
    }

    private fun goBack() {
        findNavController().popBackStack()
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

    enum class TextEditorBackground(
        @DrawableRes val iconId: Int,
        @DrawableRes val backgroundId: Int
    ) {
        ZERO(R.drawable.ic_stories_background_0, R.drawable.stories_background_0),
        ONE(R.drawable.ic_stories_background_1, R.drawable.stories_background_1),
        TWO(R.drawable.ic_stories_background_2, R.drawable.stories_background_2),
        THREE(R.drawable.ic_stories_background_3, R.drawable.stories_background_3),
        FOUR(R.drawable.ic_stories_background_4, R.drawable.stories_background_4),
        FIVE(R.drawable.ic_stories_background_5, R.drawable.stories_background_5),
        SIX(R.drawable.ic_stories_background_6, R.drawable.stories_background_6),
        SEVEN(R.drawable.ic_stories_background_7, R.drawable.stories_background_7),
        EIGHT(R.drawable.ic_stories_background_8, R.drawable.stories_background_8),
        NINE(R.drawable.ic_stories_background_9, R.drawable.stories_background_9),
        TEN(R.drawable.ic_stories_background_10, R.drawable.stories_background_10),
        ELEVEN(R.drawable.ic_stories_background_11, R.drawable.stories_background_11)
    }
}