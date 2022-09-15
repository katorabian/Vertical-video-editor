package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.*
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.rotationMatrix
import androidx.core.net.toUri
import androidx.core.view.children
import androidx.exifinterface.media.ExifInterface
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentImageStoryEditorBinding
import com.katorabian.editor.model.EMPTY_STRING
import com.katorabian.editor.model.entity.StoryImageEditorStickerData
import com.katorabian.editor.model.entity.enums.PostDimension
import com.katorabian.editor.model.entity.enums.PostType
import com.katorabian.editor.core.helpers.BitmapHelper.rotate
import com.katorabian.editor.core.helpers.PresentationHelpers.requestStoragePermission
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.convertToBitmap
import com.katorabian.editor.core.helpers.UiHelper.getDominantColorByUri
import com.katorabian.editor.core.helpers.UiHelper.hideKeyboard
import com.katorabian.editor.core.helpers.UiHelper.reflectedWithCurrentTheme
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import com.katorabian.editor.fragment.story_editor.UserPostsViewModel
import com.katorabian.photoeditor.OnPhotoEditorListener
import com.katorabian.photoeditor.PhotoEditor
import com.katorabian.photoeditor.TextStyleBuilder
import com.katorabian.photoeditor.ViewType
import ly.img.android.pesdk.backend.exif.IOUtils
import org.koin.androidx.viewmodel.ext.android.sharedViewModel
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.lang.Float.min
import java.util.Collections.rotate
import kotlin.math.cos
import kotlin.math.sin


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

    private lateinit var bitmapBackground: Bitmap
    private var averageColor: Int = 0x000000

    private val textStickersMetadata = mutableListOf<StoryImageEditorStickerData>()
    private val statusBarHeight by lazy {
        val intArr = IntArray(2)
        _binding?.root?.getLocationOnScreen(intArr)?.let {
            intArr[1]
        }?: 0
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
        requestStoragePermission(
            success = {
                binding.navigateUp.setOnClickListener {
                    unselectText()
                    goBack()
                }
                binding.ivAddText.setOnClickListener {
                    unselectText()
                    addTextView()
                }
                binding.ivUndo.setOnClickListener {
                    unselectText()
                    mPhotoEditor.undo()
                }
                binding.ivRedo.setOnClickListener {
                    unselectText()
                    mPhotoEditor.redo()
                }
                binding.ivDone.setOnClickListener {
                    if (binding.groupTextController.visibility == View.VISIBLE)
                        unselectText()
                    else
                        saveImage()
                }

                binding.rvTextColorPicker.adapter = textColorPickerAdapter
                binding.rvTextFontPicker.adapter = fontPickerAdapter

                fontPickerAdapter.setOnColorPickerClickListener(fontPickerClickListener)
                binding.ivChangeGravity.setOnClickListener {
                    unselectText(false)
                    selectGravity()
                }
                binding.ivChangeStyle.setOnClickListener {
                    unselectText(false)
                    changeTextStyleClickListener()
                }
                binding.ivChangeBackground.setOnClickListener {
                    unselectText(false)
                    changeBgClickListener()
                }

                binding.root.post { _binding?.root?.apply {
                    initPhotoEditor(measuredHeight, measuredWidth)
                    sourceFileCopy(context, image.uri, "sourceFileCopy")?.let { file ->
                        val bitmap = decodeBitmapFile(file)
                        mPhotoEditor.addImage(bitmap)
                    }?: showMessageAndGoBack("Не удалось получить доступ к изображению")
                } }
            },
            failed = {
                binding.navigateUp.setOnClickListener { goBack() }
            }
        )
    }

    private fun decodeBitmapFile(file: File): Bitmap {
        val exif = ExifInterface(file.absolutePath)

        val rotation = when (
            exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ) {
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            else -> 0
        }

        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options()
        ).rotate(rotation.toFloat())
    }

    private fun sourceFileCopy(context: Context, uri: Uri, fileName: String): File? {
        val parcelFileDescriptor =
            context.contentResolver.openFileDescriptor(uri, "r", null)

        return parcelFileDescriptor?.let {
            val inputStream = FileInputStream(parcelFileDescriptor.fileDescriptor)
            val srcFile = File(context.filesDir, fileName)
            srcFile.parentFile?.mkdirs()
            val outputStream = FileOutputStream(srcFile)
            IOUtils.copy(inputStream, outputStream)
            srcFile.apply { deleteOnExit() }
        }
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
        averageColor = getDominantColorByUri(binding.root.context, image.uri)
        bitmapBackground = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )
        Canvas(bitmapBackground).drawColor(averageColor)
        binding.photoEditorView.source.setImageBitmap(bitmapBackground)
        bitmapBackground = Bitmap.createBitmap(bitmapBackground)
        //TODO: Если дебажишь: ↑ убрать строку для отображения результата во фрагменте ↑
    }

    private fun Bitmap.drawOver(bitmap: Bitmap, x: Float, y: Float) = apply {
        val canvas = Canvas(this)
        canvas.drawBitmap(bitmap, x, y, null)
    }


    private fun addTextView() {
        val styleBuilder = TextStyleBuilder()
        styleBuilder.withTextColor(Color.BLACK)
        mPhotoEditor.addText(EMPTY_STRING, styleBuilder)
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
                binding.groupTextController.advVisible(true)
            }
            .setOnTextUnselectCallback {
                unselectText()
                mTxtCurrentTool?.let {
                    (it.parent as? ViewGroup)?.findViewById<EditText>(
                        com.katorabian.photoeditor.R.id.edPhotoEditorText
                    )?.let {
                        it.clearFocus()
                        hideKeyboard(it)
                    }

                    if (it.text.isEmpty()) binding.photoEditorView.removeView(it)
                }
                mTxtCurrentTool = null
            }
            .build()
            .also {
                it.setOnPhotoEditorListener(this@ImageStoryEditorFragment)
            }
    }

    private fun unselectText(hideTextController: Boolean = true) {
        mTxtCurrentTool?.let {
            val tv = it
            val ed = (it.parent as? ViewGroup)?.findViewById<EditText>(
                com.katorabian.photoeditor.R.id.edPhotoEditorText
            )
            ed?.let { ed ->
                tv.text = ed.text
                ed.clearFocus()
                tv.visibility = View.VISIBLE
                ed.visibility = View.GONE
                hideKeyboard(tv)
            }
        }
        _binding?.apply {
            if (hideTextController) {
                ivAddText.advVisible(true)
                groupTextController.advVisible(false)
            }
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
            mTxtCurrentTool?.let {
                (it.parent as? ViewGroup)?.findViewById<EditText>(
                    com.katorabian.photoeditor.R.id.edPhotoEditorText
                )?.let {
                    it.typeface = typeface
                }
                it.typeface = typeface
            }
        }
    }

    private val bgPickerClickListener =
        object : TextColorPickerAdapter.OnColorPickerClickListener {
            override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
                mTxtCurrentTool?.let {
                    (it.parent as? ViewGroup)?.findViewById<EditText>(
                        com.katorabian.photoeditor.R.id.edPhotoEditorText
                    )?.let {
                        it.background = colorBg
                    }
                    it.background = colorBg
                }
            }
        }

    private val colorPickerClickListener =
        object : TextColorPickerAdapter.OnColorPickerClickListener {
            override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
                mTxtCurrentTool?.let {
                    (it.parent as? ViewGroup)?.findViewById<EditText>(
                        com.katorabian.photoeditor.R.id.edPhotoEditorText
                    )?.let {
                        it.setTextColor(colorCode)
                    }
                    it.setTextColor(colorCode)
                }
            }
        }

    override fun onAddViewListener(viewType: ViewType?, numberOfAddedViews: Int) {}
    override fun onRemoveViewListener(viewType: ViewType?, numberOfAddedViews: Int) {}
    override fun onStartViewChangeListener(viewType: ViewType?) {}
    override fun onStopViewChangeListener(viewType: ViewType?) {}
    override fun onTouchSourceImage(event: MotionEvent?) {}

    @RequiresPermission(allOf = [Manifest.permission.WRITE_EXTERNAL_STORAGE])
    private fun saveImage() {
        showStateLoading()

        _binding?.root?.apply {
            var sourceBitmap: StoryImageEditorStickerData? = null
            textStickersMetadata.clear()

            _binding?.photoEditorView?.apply {

                sourceBitmap = findViewById<ImageView>(
                    com.katorabian.photoeditor.R.id.imgPhotoEditorImage
                )?.let {
                    val bitmap: Bitmap = it.convertToBitmap()
                    val offset = it.getLeftAndTopOffset()
                    val leftOffset = it.getLeftCenterOffsetRecursively(binding.root)
                    val topOffset = it.getTopCenterOffsetRecursively(binding.root)

                    StoryImageEditorStickerData(
                        bitmap, it.width, it.height,
                        StoryTextStickerViewRect.collectData(
                            it, leftOffset, topOffset
                        )
                    )
                }

                for (n in 0 .. childCount) { getChildAt(n)?.let { child ->
                    if (child.id == com.katorabian.photoeditor.R.id.view_photo_editor_text) {
                        child.findViewById<TextView>(com.katorabian.photoeditor.R.id.tvPhotoEditorText)
                            ?.let {
                                val bitmap: Bitmap = it.convertToBitmap()
//                                val offset = it.getLeftAndTopOffset()
                                val leftOffset = it.getLeftCenterOffsetRecursively(binding.root)
                                val topOffset = it.getTopCenterOffsetRecursively(binding.root)
                                textStickersMetadata.add(
                                    StoryImageEditorStickerData(
                                        bitmap, it.width, it.height,
                                        StoryTextStickerViewRect.collectData(
                                            it, leftOffset, topOffset
                                        )
                                    )
                                )
                            }
                    }
                }}
            }?: showMessageAndGoBack("Создание изображения прервано")

            //TODO Сервис или поток
            sourceBitmap?.let {
                val newRectCoords = it.stickerRect.getLeftAndTopCoordCalculated()
                bitmapBackground.drawOver(
                    it.bitmap,
                    newRectCoords.first,
                    newRectCoords.second
                )
            }
            while (textStickersMetadata.isNotEmpty()) {
                textStickersMetadata.removeFirst().let {
                    val newRectCoords = it.stickerRect.getLeftAndTopCoordCalculated()
                    bitmapBackground.drawOver(
                        it.bitmap,
                        newRectCoords.first,
                        newRectCoords.second
                    )
                }
            }

            bitmapBackground.run {
                //TODO JUST FOR TESTING после завершения редактора заменить этот блок на storeLocal()
                val file = File(
                    context.filesDir,
//                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    //TODO: Если дебажишь: ↑ убрать строку для сохранения результата в галерею ↑
                    "testResult.png"
                ).apply {
                    parentFile?.mkdirs()
                    deleteOnExit()
                }

                val fos = FileOutputStream(file)
                val bos = BufferedOutputStream(fos)
                compress(Bitmap.CompressFormat.PNG, 50, bos)
                bos.flush()
                bos.close()
                mSaveImageUri = file.toUri()

                createPost(file.absolutePath)
                //TODO: Если дебажишь: ↑ убрать строку для отключения отправки и выхода с фрагмента ↑
            }
        }
    }

    private fun View.getLeftAndTopOffset(): Pair<Float, Float> {
        val pts = FloatArray(2)
        matrix.mapPoints(pts)

        val location = IntArray(2)
        getLocationInWindow(location)
        return (pts[0] + location[0]) to (pts[1] + location[1])
    }

    private fun View.getLeftCenterOffsetRecursively(from: View): Float {
        var view = this
        var left = 0F

        while (view != from) {
            left += (view.x)
            view = view.parent as View
        }
        return left + width / 2
    }

    private fun View.getTopCenterOffsetRecursively(from: View): Float {
        var view = this
        var top = 0F

        while (view != from) {
            top += view.y
            view = view.parent as View
        }
        return top + height / 2
    }

    private fun Bitmap.storeLocal(bitmapNumber: Int): File {
        val file = File(
            context?.filesDir?:
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "sticker$bitmapNumber.png"
        ).apply {
            parentFile?.mkdirs()
            deleteOnExit()
        }

        val fos = FileOutputStream(file)
        val bos = BufferedOutputStream(fos)
        compress(Bitmap.CompressFormat.PNG, 50, bos)
        bos.flush()
        bos.close()
        return file
    }

    private fun showStateLoading() {
        binding.root.children.forEach {
            if (it.id == R.id.pbLoading)
                it.advVisible(true)
            else
                it.isEnabled = false
        }
    }

    private fun hideStateLoading() {
        binding.root.children.forEach {
            if (it.id == R.id.pbLoading)
                it.advVisible(null)
            else
                it.isEnabled = true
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
            } else {
                hideStateLoading()
            }
        }
    }

    //todo:change
    private fun uploadMediaContent(postId: String, paths: List<String>, postType: PostType) {
        postsViewModel.loadListOfPostMedia(resources, postId, paths) {
            if (it?.success == true) {
                postPublish(postId)
            } else {
                hideStateLoading()
                context?.applicationContext?.let { context ->
                    Toast.makeText(context, it?.message.toString(), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun postPublish(postId: String) {
        postsViewModel.publishPost(postId, PostType.STORY) {
            if (it?.success == true) {
                kotlin.runCatching {
                    findNavController().popBackStack(R.id.story_selection_graph, true)
                }
            } else {
                hideStateLoading()
                context?.applicationContext?.let { context ->
                    Toast.makeText(
                        context,
                        it?.message?: context.getString(R.string.smth_get_wrong),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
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
        _binding = null
    }

}

data class StoryTextStickerViewRect(
    val centerX: Float,
    val centerY: Float,
    val viewWidth: Float,
    val viewHeight: Float,
    val angle: Float
) {
    val left: Float = -viewWidth / 2
    val top: Float = -viewHeight / 2
    val right: Float = viewWidth / 2
    val bottom: Float = viewHeight / 2

    fun getLeftAndTopCoordCalculated(): Pair<Float, Float> {
        val rawAxy = Pair(left, top)
        val rawBxy = Pair(right, top)
        val rawCxy = Pair(right, bottom)
        val rawDxy = Pair(left, bottom)

        //TODO mb need to use delay offset

        val rotAxy = Pair(
            rawAxy.first * cos(angle) - rawAxy.second * sin(angle),
            rawAxy.first * sin(angle) + rawAxy.second * cos(angle)
        )
        val rotBxy = Pair(
            rawBxy.first * cos(angle) - rawBxy.second * sin(angle),
            rawBxy.first * sin(angle) + rawBxy.second * cos(angle)
        )
        val rotCxy = Pair(
            rawCxy.first * cos(angle) - rawCxy.second * sin(angle),
            rawCxy.first * sin(angle) + rawCxy.second * cos(angle)
        )
        val rotDxy = Pair(
            rawDxy.first * cos(angle) - rawDxy.second * sin(angle),
            rawDxy.first * sin(angle) + rawDxy.second * cos(angle)
        )
        Log.e("vidx", ".")
        Log.e("vidx", "rxa: ${rotAxy.first}, rya: ${rotAxy.second}")
        Log.e("vidx", "rxb: ${rotBxy.first}, ryb: ${rotBxy.second}")
        Log.e("vidx", "rxc: ${rotCxy.first}, ryc: ${rotCxy.second}")
        Log.e("vidx", "rxd: ${rotDxy.first}, ryd: ${rotDxy.second}")

        return Pair(
            min(
                min(rotAxy.first, rotBxy.first),
                min(rotCxy.first, rotDxy.first)
            ) + centerX,
            min(
                min(rotAxy.second, rotBxy.second),
                min(rotCxy.second, rotDxy.second)
            ) + centerY
        )
    }

    companion object {
        fun collectData(view: View, centerX: Float, centerY: Float): StoryTextStickerViewRect {
            val scaleMultiplier = (view.parent.parent as View).scaleX
            return StoryTextStickerViewRect(
                centerX, centerY,
                view.width * scaleMultiplier, view.height * scaleMultiplier,
                -(view.parent.parent as View).rotation
            )
        }
    }
}