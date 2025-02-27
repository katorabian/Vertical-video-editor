package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.Keep
import androidx.annotation.RequiresPermission
import androidx.core.net.toUri
import androidx.core.view.children
import androidx.core.view.updatePadding
import androidx.exifinterface.media.ExifInterface
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.katorabian.editor.common.extensions.collectResultNavigation
import com.katorabian.editor.common.extensions.showToast
import com.katorabian.editor.common.utils.hideSoftKeyboard
import com.katorabian.editor.core.helpers.BitmapHelper.rotate
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.helpers.SoftInputModeHelper.Companion.changeSoftInputModeForLifecycle
import com.katorabian.editor.core.presentation.UiHelper.advVisible
import com.katorabian.editor.core.presentation.UiHelper.getDominantColorByUri
import com.katorabian.editor.core.presentation.activity_viewmodels.UserPostsViewModel
import com.katorabian.editor.core.presentation.appbar.appBarController
import com.katorabian.editor.core.utils.other.PermissionsExtensions.requestStoragePermission
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentImageStoryEditorBinding
import com.katorabian.photoeditor.PhotoEditorView
import com.katorabian.editor.fragment.sticker_selection.PopupMetaStickerSelectorFragment
import com.katorabian.editor.helper.BitmapLoadUtils
import com.katorabian.editor.helper.drawWithWidget
import com.katorabian.editor.helper.drawWithoutWidget
import com.katorabian.editor.helper.toFile
import com.katorabian.editor.core.helpers.toHexString
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.File
import com.katorabian.editor.R as CoreR


class ImageStoryEditorFragment : Fragment() {
    private val imageUri: String? get() = arguments?.getString(IMAGE_URI_KEY)
    private val viewModel by viewModel<StoryEditorViewModel>()
    private val postViewModel by activityViewModel<UserPostsViewModel>()

    private var _binding: FragmentImageStoryEditorBinding? = null
    private val binding get() = checkNotNull(_binding)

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
        _binding = FragmentImageStoryEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        appBarController()?.hideAppBar()
        updatePaddingsForHost()

        imageEditorHelper?.setImageBinding(binding.imageEditor)
        requestStoragePermission(
            success = {
                binding.navigateUp.setOnClickListener {
                    hideSoftKeyboard()
                    goBack()
                }

                binding.imageEditor.photoEditorView.post {
                    _binding?.imageEditor?.photoEditorView?.apply {
                        sourceFileCopy(Uri.parse(imageUri))?.let { file ->
                            averageColor = getDominantColorByUri(binding.root.context, file.toUri())
                            view.backgroundTintList = ColorStateList.valueOf(
                                Color.parseColor("#${averageColor.toHexString()}")
                            )
                            Canvas(bitmapBackground).drawColor(averageColor)
                            imageEditorHelper?.setPhotoEditorBackground(bitmapBackground)
                            val bitmap = decodeBitmapFile(file) ?: return@post
                            imageEditorHelper?.addImageSticker(bitmap)
                        }
                            ?: showMessageAndGoBack(getString(CoreR.string.failed_to_access_media_file))
//                        imageEditorHelper?.addTextView()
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

    }

    private fun updatePaddingsForHost() {
        val paddingVertical = resources.getDimensionPixelOffset(CoreR.dimen.dp_16)
        binding.root.updatePadding(top = paddingVertical, bottom = paddingVertical)
        binding.root.clipChildren = false
        binding.root.clipToPadding = false
    }

    private fun decodeBitmapFile(file: File): Bitmap? {
        val exif = ExifInterface(file.absolutePath)
        val rotation = BitmapLoadUtils.exifToDegrees(
            exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        )
        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options()
        )?.rotate(rotation.toFloat()) ?: return null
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

        val canvas = Canvas(bitmapBackground)
        canvas.drawColor(averageColor)
        val paint = Paint()
        photoEditorView.drawWithoutWidget(bitmapBackground, paint)
        val file = bitmapBackground.toFile(context ?: return, "testResult.png")

        val bitmapCover = Bitmap.createBitmap(
            binding.imageEditor.photoEditorView.measuredWidth,
            binding.imageEditor.photoEditorView.measuredHeight,
            Bitmap.Config.ARGB_8888
        )
        Canvas(bitmapCover).drawColor(averageColor)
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

    private fun showMessageAndGoBack(message: String, inAddition: (() -> Unit)? = null) {
        showToast(message)
        goBack()
        inAddition?.invoke()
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

    companion object {
        @Keep
        private const val IMAGE_URI_KEY = "imageUri"
    }
}

