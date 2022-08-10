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
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.katorabian.editor.common.extensions.collectResultNavigation
import com.katorabian.editor.common.extensions.showToast
import com.katorabian.editor.common.utils.ImageStorageHelper
import com.katorabian.editor.common.utils.hideSoftKeyboard
import com.katorabian.editor.core.helpers.SoftInputModeHelper.Companion.changeSoftInputModeForLifecycle
import com.katorabian.editor.core.presentation.UiHelper.advVisible
import com.katorabian.editor.core.presentation.UiHelper.getDominantColor
import com.katorabian.editor.core.presentation.UiHelper.toBitmap
import com.katorabian.editor.core.presentation.activity_viewmodels.UserPostsViewModel
import com.katorabian.editor.core.presentation.appbar.appBarController
import com.katorabian.editor.core.utils.other.PermissionsExtensions.requestStoragePermission
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentTextStoryEditorBinding
import com.katorabian.photoeditor.PhotoEditorView
import com.katorabian.editor.fragment.sticker_selection.PopupMetaStickerSelectorFragment
import com.katorabian.editor.helper.drawWithWidget
import com.katorabian.editor.helper.drawWithoutWidget
import com.katorabian.editor.helper.toFile
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.File
import com.katorabian.editor.R as CoreR

class TextStoryEditorFragment : Fragment() {

    private var _binding: FragmentTextStoryEditorBinding? = null
    private val binding get() = checkNotNull(_binding)

    private val viewModel by viewModel<StoryEditorViewModel>()
    private val postViewModel by activityViewModel<UserPostsViewModel>()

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
        appBarController()?.hideAppBar()
        updatePaddingsForHost()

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
                showToast(CoreR.string.error_permission)
                findNavController().popBackStack()
            }
        )
        collectResultNavigation(
            PopupMetaStickerSelectorFragment::class.java,
            imageEditorHelper!!::handleResultPopupMetaStickerSelectorFragment
        )

        binding.imageEditor.ivSaveStory.setOnClickListener {
            val bitmap = getBitmapFromView(binding.imageEditor.photoEditorView)
            saveBitmapToStorage(bitmap)
        }
    }

    private fun getBitmapFromView(view: View): Bitmap {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)

        return bitmap
    }

    private fun saveBitmapToStorage(bitmap: Bitmap) {
        val activitySafe = activity ?: return
        val imageStorageHelper = ImageStorageHelper(activitySafe)

        imageStorageHelper.saveBitmap(bitmap,
            onSuccess = {
                showToast(CoreR.string.story_will_be_storaged)
            },
            onError = {
                showToast(CoreR.string.error_save_photo)
            }
        )
    }

    private fun updatePaddingsForHost() {
        val paddingVertical = resources.getDimensionPixelOffset(CoreR.dimen.dp_16)
        binding.root.updatePadding(top = paddingVertical, bottom = paddingVertical)
        binding.root.clipChildren = false
        binding.root.clipToPadding = false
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

        postViewModel.addStoryToQueue(
            path = file.absolutePath,
            metaPath = metafile?.absolutePath,
            userIds = setUserTags?.toList(),
            friends = friends,
            fullBitmapPath = fileCover.absolutePath.takeIf {
                saveToStorage
            }
        )
        showToast(CoreR.string.waiting_information_story_part1)
        showToast(CoreR.string.waiting_information_story_part2)
        viewModel.goOutFromStoryGraph(this)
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
        imageEditorHelper?.cleanBinding()
        _binding = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        imageEditorHelper = null
        super.onDestroy()
    }

    enum class TextEditorBackground(
        @DrawableRes val iconId: Int,
        @DrawableRes val backgroundId: Int
    ) {
        ZERO(
            CoreR.drawable.ic_stories_background_0,
            CoreR.drawable.stories_background_0
        ),
        ONE(
            CoreR.drawable.ic_stories_background_1,
            CoreR.drawable.stories_background_1
        ),
        TWO(
            CoreR.drawable.ic_stories_background_2,
            CoreR.drawable.stories_background_2
        ),
        THREE(
            CoreR.drawable.ic_stories_background_3,
            CoreR.drawable.stories_background_3
        ),
        FOUR(
            CoreR.drawable.ic_stories_background_4,
            CoreR.drawable.stories_background_4
        ),
        FIVE(
            CoreR.drawable.ic_stories_background_5,
            CoreR.drawable.stories_background_5
        ),
        SIX(
            CoreR.drawable.ic_stories_background_6,
            CoreR.drawable.stories_background_6
        ),
        SEVEN(
            CoreR.drawable.ic_stories_background_7,
            CoreR.drawable.stories_background_7
        ),
        EIGHT(
            CoreR.drawable.ic_stories_background_8,
            CoreR.drawable.stories_background_8
        ),
        NINE(
            CoreR.drawable.ic_stories_background_9,
            CoreR.drawable.stories_background_9
        ),
        TEN(
            CoreR.drawable.ic_stories_background_10,
            CoreR.drawable.stories_background_10
        ),
        ELEVEN(
            CoreR.drawable.ic_stories_background_11,
            CoreR.drawable.stories_background_11
        )
    }
}