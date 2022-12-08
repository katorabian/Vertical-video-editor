package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.RequiresPermission
import androidx.core.net.toUri
import androidx.core.view.children
import androidx.exifinterface.media.ExifInterface
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.BuildConfig
import com.katorabian.editor.R
import com.katorabian.editor.base.presentation.activity.CreaterPost
import com.katorabian.editor.base.presentation.activity.SUFFIX_TEMP
import com.katorabian.editor.base.presentation.extension.hideSoftKeyboard
import com.katorabian.editor.common.utils.other.PermissionsExtensions.requestStoragePermission
import com.katorabian.editor.common.utils.ui.collectResultNavigation
import com.katorabian.editor.common.utils.ui.showToast
import com.katorabian.editor.databinding.FragmentImageStoryEditorBinding
import com.katorabian.editor.core.helpers.BitmapHelper.rotate
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.helpers.SoftInputModeHelper.Companion.changeSoftInputModeForLifecycle
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.getDominantColorByUri
import com.katorabian.editor.fragment.story_editor.PopupMetaStickerSelectorFragment.*
import com.yalantis.ucrop.util.BitmapLoadUtils
import com.katorabian.photoeditor.PhotoEditorView
import com.katorabian.editor.core.helpers.toHexString
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream


class ImageStoryEditorFragment : Fragment() {
    private val safeArgs by navArgs<ImageStoryEditorFragmentArgs>()
    private val image by lazy { safeArgs.image }

    private var _binding: FragmentImageStoryEditorBinding? = null
    private val binding get() = _binding!!

    private lateinit var bitmapBackground: Bitmap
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
        if (!BuildConfig.STORY_SECOND_PHASE)
            _binding?.imageEditor?.llOptionsControllerContainer?.advVisible(null)

        imageEditorHelper?.setImageBinding(binding.imageEditor)
        requestStoragePermission(
            success = {
                binding.navigateUp.setOnClickListener {
                    hideSoftKeyboard()
                    goBack()
                }

                binding.imageEditor.photoEditorView.post {
                    _binding?.imageEditor?.photoEditorView?.apply {
                        sourceFileCopy(image.uri)?.let { file ->
                            averageColor = getDominantColorByUri(binding.root.context, file.toUri())
                            view.backgroundTintList = ColorStateList.valueOf(
                                Color.parseColor("#${averageColor.toHexString()}")
                            )
                            bitmapBackground = Bitmap.createBitmap(
                                measuredWidth, measuredHeight, Bitmap.Config.ARGB_8888
                            )
                            Canvas(bitmapBackground).drawColor(averageColor)
                            imageEditorHelper?.setPhotoEditorBackground(bitmapBackground)
                            val bitmap = decodeBitmapFile(file) ?: return@post
                            imageEditorHelper?.addImageSticker(bitmap)
                        } ?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
//                        imageEditorHelper?.addTextView()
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

        collectResultNavigation(
            MetaLocationSelectorFragment::class.java,
            imageEditorHelper!!::handleResultMetaLocationSelectorFragment)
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

        (activity as? CreaterPost)?.createStory(
            file.absolutePath,
            metafile?.absolutePath,
            saveToStorage,
            setUserTags?.toList(),
            friends)

        showToast(getString(R.string.waiting_information_story_part1))
        showToast(getString(R.string.waiting_information_story_part2))
        findNavController().popBackStack(R.id.story_selection_graph, true)
    }

    private fun mainPaint(photoEditorView: PhotoEditorView) {
        bitmapBackground = Bitmap.createBitmap(
            binding.imageEditor.photoEditorView.measuredWidth,
            binding.imageEditor.photoEditorView.measuredHeight,
            Bitmap.Config.ARGB_8888
        )
        Canvas(bitmapBackground).drawColor(averageColor)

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

        if (tvContainer.width <= 0 || tvContainer.height <= 0)
            return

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
}

