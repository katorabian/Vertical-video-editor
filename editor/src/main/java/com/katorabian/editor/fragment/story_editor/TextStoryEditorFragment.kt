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
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresPermission
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.children
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.gson.Gson
import com.katorabian.editor.BuildConfig
import com.katorabian.editor.R
import com.katorabian.editor.common.utils.other.PermissionsExtensions.requestStoragePermission
import com.katorabian.editor.common.utils.ui.collectResultNavigation
import com.katorabian.editor.databinding.FragmentTextStoryEditorBinding
import com.katorabian.editor.model.entity.EditorMetaData
import com.katorabian.editor.model.entity.EditorMetaGeneral
import com.katorabian.editor.model.entity.EditorMetaItem
import com.katorabian.editor.model.entity.enums.ShareType
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getDominantColor
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.core.helpers.UiHelper.toBitmap
import com.katorabian.editor.fragment.story_editor.PopupMetaStickerSelectorFragment.*
import com.katorabian.editor.presentation.activity.CreaterPost
import com.katorabian.editor.presentation.activity.SUFFIX_TEMP
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.presentation.extension.hideSoftKeyboard
import com.katorabian.photoeditor.PhotoEditorView
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream


class TextStoryEditorFragment : Fragment() {

    private var _binding: FragmentTextStoryEditorBinding? = null
    private val binding get() = _binding!!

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

    private lateinit var bitmapBackground: Bitmap
    private var averageColor: Int = 0x000000

    private var imageEditorHelper: ImageEditorHelper? = ImageEditorHelper(this, ::done)

    @SuppressLint("MissingPermission")
    // Permission ViewCreated
    private fun done(photoEditorView: PhotoEditorView, saveToStorage: Boolean): Boolean {
        saveImage(photoEditorView, saveToStorage)
        return true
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
        if (!BuildConfig.STORY_SECOND_PHASE)
            _binding?.imageEditor?.llOptionsControllerContainer?.advVisible(null)

        imageEditorHelper?.setImageBinding(binding.imageEditor)
        binding.ivBackground.setOnClickListener { selectNextBackground() }

        requestStoragePermission(
            success = {
                binding.navigateUp.setOnClickListener {
                    hideSoftKeyboard()
                    goBack()
                }

                binding.root.post {
                    _binding?.root?.apply {
                        bitmapBackground = Bitmap.createBitmap(
                            measuredWidth, measuredHeight, Bitmap.Config.ARGB_8888
                        )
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
            imageEditorHelper!!::handleResultPopupMetaStickerSelectorFragment)
    }

    private fun selectNextBackground() {
        selectedBackground = (selectedBackground + 1) % TextEditorBackground.values().size
    }

    @RequiresPermission(allOf = [Manifest.permission.WRITE_EXTERNAL_STORAGE])
    private fun saveImage(photoEditorView: PhotoEditorView, saveToStorage: Boolean) {
        val tagStickers = imageEditorHelper?.getTagMetaAndStickerViews()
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
        }

        showStateLoading()

        mainPaint(photoEditorView)

        val file = File(context?.filesDir?.path + SUFFIX_TEMP, "testResult.png").apply {
            parentFile?.mkdirs()
            deleteOnExit()
        }

        val fos = FileOutputStream(file)
        val bos = BufferedOutputStream(fos)
        bitmapBackground.compress(Bitmap.CompressFormat.PNG, 25, bos)
        bos.flush()
        bos.close()

        (activity as? CreaterPost)?.createStoryV2(file.absolutePath, metafile.absolutePath, saveToStorage)

        showToast(getString(R.string.waiting_information_story_part1))
        showToast(getString(R.string.waiting_information_story_part2))
        findNavController().popBackStack(R.id.story_selection_graph, true)
    }

    private fun mainPaint(photoEditorView: PhotoEditorView) {
//        bitmapBackground = Bitmap.createBitmap(
//            binding.root.measuredWidth, binding.root.measuredHeight, Bitmap.Config.ARGB_8888
//        )
//        Canvas(bitmapBackground).drawColor(averageColor)

        val canvas = Canvas(bitmapBackground)
        val paint = Paint()

        photoEditorView.findViewById<ImageView>(
            com.katorabian.photoeditor.R.id.imgPhotoEditorImage
        )?.let {
            handleView(it, canvas, paint)
        }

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

    private fun goBack() {
        findNavController().popBackStack()
    }

    private fun showMessageAndGoBack(message: String, inAddition: (() -> Unit)? = null) {
        showToast(message)
        goBack()
        inAddition?.invoke()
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