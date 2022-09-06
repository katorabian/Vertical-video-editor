package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentImageStoryEditorBinding
import com.katorabian.editor.model.EMPTY_STRING
import com.katorabian.editor.model.entity.StoryImageEditorStickerMetaData
import com.katorabian.editor.model.entity.enums.PostDimension
import com.katorabian.editor.model.entity.enums.PostType
import com.katorabian.editor.core.helpers.PresentationHelpers.requestStoragePermission
import com.katorabian.editor.core.helpers.UiHelper.advClickable
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.convertToBitmap
import com.katorabian.editor.core.helpers.UiHelper.getDominantColorByUri
import com.katorabian.editor.core.helpers.UiHelper.reflectedWithCurrentTheme
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.presentation.extension.showMessage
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

    private val textStickersMetadata = mutableListOf<StoryImageEditorStickerMetaData>()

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

                binding.root.post { _binding?.root?.apply {
                    initPhotoEditor(measuredHeight, measuredWidth)
                    sourceFileCopy(context, image.uri, "sourceFileCopy")?.let { file ->
                        val bitmap = decodeBitmapFile(file)
                        mPhotoEditor.addImage(bitmap)
                        binding.frameEditorLoadScreen.advVisible(null)
                    }?: showMessageAndGoBack("Не удалось получить доступ к изображению")
                } }
            },
            failed = {
                binding.navigateUp.setOnClickListener { goBack() }
            }
        )
    }

    private fun decodeBitmapFile(file: File) = BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options()
    )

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
    }

    private fun Bitmap.drawOver(bitmap: Bitmap, x: Float, y: Float) = apply {
        val canvas = Canvas(this)
        canvas.drawBitmap(bitmap, x, y, null)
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

    override fun onAddViewListener(viewType: ViewType?, numberOfAddedViews: Int) {}
    override fun onRemoveViewListener(viewType: ViewType?, numberOfAddedViews: Int) {}
    override fun onStartViewChangeListener(viewType: ViewType?) {}
    override fun onStopViewChangeListener(viewType: ViewType?) {}
    override fun onTouchSourceImage(event: MotionEvent?) {}

    @RequiresPermission(allOf = [Manifest.permission.WRITE_EXTERNAL_STORAGE])
    private fun saveImage() {
        binding.ivDone.advClickable(false)
        binding.frameEditorLoadScreen.advVisible(true)

        _binding?.root?.apply {
            var sourceBitmap: StoryImageEditorStickerMetaData? = null
            textStickersMetadata.clear()

            _binding?.photoEditorView?.apply {

                sourceBitmap = findViewById<ImageView>(
                    com.katorabian.photoeditor.R.id.imgPhotoEditorImage
                )?.let {
                    val bitmap: Bitmap = it.convertToBitmap()
//                    val offset = it.getLeftAndTopOffset()
                    val leftOffset = it.getLeftCenterOffsetRecursively(binding.root)
                    val topOffset = it.getTopCenterOffsetRecursively(binding.root)
                    StoryImageEditorStickerMetaData(
                        bitmap,
                        bitmap.width,
                        bitmap.height,
                        leftOffset,
                        topOffset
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
                                    StoryImageEditorStickerMetaData(
                                        bitmap,
                                        bitmap.width,
                                        bitmap.height,
                                        leftOffset,
                                        topOffset
                                    )
                                )
                            }
                    }
                }}
            }?: showMessageAndGoBack("Создание изображения прервано")

            //TODO Сервис или поток
            sourceBitmap?.let {
                bitmapBackground.drawOver(
                    it.bitmap,
                    it.leftCenterOffset - (it.width/2),
                    it.topCenterOffset - (it.height/2)
                )
            }
            while (textStickersMetadata.isNotEmpty()) {
                textStickersMetadata.removeFirst().let {
                    bitmapBackground.drawOver(
                        it.bitmap,
                        it.leftCenterOffset - (it.width/2),
                        it.topCenterOffset - (it.height/2)
                    )
                }
            }

            bitmapBackground.run {
                //TODO REMOVE JUST FOR TESTING
                val file = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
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
                file
            }
            _binding?.frameEditorLoadScreen?.advVisible(null)
            showMessage("Ready")


        }

//        mSaveImageUri = file.toUri()
//        context?.let {
//            PathUtil.getPath(it, file.toUri())?.let {
//                createPost(it)
//            }
//        } ?: run {
//            showToast(R.string.fragment_closed_before_editor_finished)
//        }
//        _binding?.ivDone?.advClickable(true)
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

    private fun showMessageAndGoBack(message: String, inAddition: (() -> Unit)? = null) {
        showMessage(message)
        goBack()
        inAddition?.invoke()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}