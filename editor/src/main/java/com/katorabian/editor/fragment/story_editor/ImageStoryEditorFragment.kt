package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.RequiresPermission
import androidx.core.net.toUri
import androidx.core.view.children
import androidx.core.view.marginLeft
import androidx.core.view.marginTop
import androidx.exifinterface.media.ExifInterface
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentImageStoryEditorBinding
import com.katorabian.editor.model.entity.StoryImageEditorStickerData
import com.katorabian.editor.core.helpers.BitmapHelper.rotate
import com.katorabian.editor.core.helpers.PathUtil.sourceFileCopy
import com.katorabian.editor.core.helpers.PresentationHelpers.requestStoragePermission
import com.katorabian.editor.core.helpers.UiHelper.advVisible
import com.katorabian.editor.core.helpers.UiHelper.convertToBitmap
import com.katorabian.editor.core.helpers.UiHelper.getDominantColorByUri
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.presentation.activity.CreaterPost
import com.katorabian.editor.presentation.helpers.ImageEditorHelper
import com.katorabian.editor.fragment.story_editor.UserPostsViewModel
import com.yalantis.ucrop.util.BitmapLoadUtils
import com.katorabian.photoeditor.PhotoEditorView
import org.koin.androidx.viewmodel.ext.android.sharedViewModel
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.lang.Float.min
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin


class ImageStoryEditorFragment : Fragment() {
    private val safeArgs by navArgs<ImageStoryEditorFragmentArgs>()
    private val image by lazy { safeArgs.image }

    private val postsViewModel by sharedViewModel<UserPostsViewModel>()

    private var _binding: FragmentImageStoryEditorBinding? = null
    private val binding get() = _binding!!

    private lateinit var bitmapBackground: Bitmap
    private var averageColor: Int = 0x000000

    private val textStickersMetadata = mutableListOf<StoryImageEditorStickerData>()
    var mSaveImageUri: Uri? = null

    private var imageEditorHelper: ImageEditorHelper? = ImageEditorHelper(this, ::done)

    private fun done(photoEditorView: PhotoEditorView) {
        saveImage(photoEditorView)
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
        imageEditorHelper?.setImageBinding(binding.imageEditor)
        requestStoragePermission(
            success = {
                binding.navigateUp.setOnClickListener {
                    goBack()
                }

                binding.root.post {
                    _binding?.root?.apply {
                        averageColor = getDominantColorByUri(binding.root.context, image.uri)
                        bitmapBackground = Bitmap.createBitmap(
                            measuredWidth, measuredHeight, Bitmap.Config.ARGB_8888
                        )
                        Canvas(bitmapBackground).drawColor(averageColor)
                        imageEditorHelper?.addBitmapPhotoEditorView(bitmapBackground)
                        bitmapBackground = Bitmap.createBitmap(bitmapBackground)

                        //TODO: Если дебажишь: ↑ убрать строку для отображения результата во фрагменте ↑
                        sourceFileCopy(context, image.uri, "sourceFileCopy")?.let { file ->
                            val bitmap = decodeBitmapFile(file)
                            imageEditorHelper?.addBitmapmPhotoEditor(bitmap)
                        } ?: showMessageAndGoBack(getString(R.string.failed_to_access_media_file))
                    }
                }
            },
            failed = {
                showToast(getString(R.string.error_permission))
                findNavController().popBackStack()
            }
        )
    }

    private fun decodeBitmapFile(file: File): Bitmap {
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
        ).rotate(rotation.toFloat())
    }

    private fun Bitmap.drawOver(bitmap: Bitmap, x: Float, y: Float) = apply {
        val canvas = Canvas(this)
        canvas.drawBitmap(bitmap, x, y, null)
    }

    @RequiresPermission(allOf = [Manifest.permission.WRITE_EXTERNAL_STORAGE])
    private fun saveImage(photoEditorView: PhotoEditorView) {
        showStateLoading()

        _binding?.root?.apply {
            var sourceBitmap: StoryImageEditorStickerData? = null
            textStickersMetadata.clear()

            photoEditorView.apply {

                sourceBitmap = findViewById<ImageView>(
                    com.katorabian.photoeditor.R.id.imgPhotoEditorImage
                )?.let {
                    val bitmap: Bitmap = it.convertToBitmap()
                    //                    val offset = it.getLeftAndTopOffset()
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
            }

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

                (activity as? CreaterPost)?.createStory(file.absolutePath)

                kotlin.runCatching {
                    showToast(getString(R.string.waiting_information_story_part1))
                    showToast(getString(R.string.waiting_information_story_part2))
                    _binding?.root?.postDelayed({
                        kotlin.runCatching {
                            findNavController().popBackStack(R.id.story_selection_graph, true)
                        }
                    }, 500)
                }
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
            left += (view.x) + view.marginLeft
            view = view.parent as View
        }
        return left + marginLeft + width / 2 + view.marginLeft
    }

    private fun View.getTopCenterOffsetRecursively(from: View): Float {
        var view = this
        var top = 0F

        while (view != from) {
            top += view.y + view.marginTop
            view = view.parent as View
        }
        return top + marginTop + height / 2 + view.marginTop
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

data class StoryTextStickerViewRect(
    val centerX: Float,
    val centerY: Float,
    val viewWidth: Float,
    val viewHeight: Float,
    val degAngle: Float,
    var diffX: Float = 0F,
    var diffY: Float = 0F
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
        val angle = (degAngle / 180 * Math.PI).toFloat()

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
//        val s = Pair(
            min(
                min(rotAxy.first, rotBxy.first),
                min(rotCxy.first, rotDxy.first)
            ) + centerX,
            min(
                min(rotAxy.second, rotBxy.second),
                min(rotCxy.second, rotDxy.second)
            ) + centerY
        )

        /** передача результатов формул */
//        return Pair(
//            diffX,
//            diffY
//        )
    }

    companion object {
        fun collectData(view: View, centerX: Float, centerY: Float): StoryTextStickerViewRect {
            val scaleMultiplier = (view.parent.parent as View).scaleX
            val angle = (view.parent.parent as View).rotation
            val scaledWidth = view.width * scaleMultiplier
            val scaledHeight = view.height * scaleMultiplier

            /** наработки снизу */
//            val progAngle = (angle / 180 * Math.PI).toFloat()
//
//            val initialX = centerX - scaledWidth / 2
//            val initialY = centerY - scaledHeight / 2
//
//            val calcX = (-scaledWidth)/2 * cos(progAngle) - (scaledHeight)/2 * sin(progAngle)
//            val calcY = -(-scaledWidth)/2 * sin(progAngle) + (-scaledHeight)/2 * cos(progAngle)

            return StoryTextStickerViewRect(
                centerX, centerY,
                scaledWidth, scaledHeight,
                -angle,
//                centerX - abs(calcX),
//                centerY - abs(calcY)
            )
        }

        const val correctFactor = 10
    }
}