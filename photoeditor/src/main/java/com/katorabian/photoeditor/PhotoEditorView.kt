package com.katorabian.photoeditor

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RelativeLayout

class PhotoEditorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : RelativeLayout(context, attrs, defStyle) {
    private val sourceImage = FilterImageView(context)
    var drawingView: DrawingView
        private set
    private val filterView = ImageFilterView(context)
    private var clipSourceImage = false

    init {
        val sourceParams = createSourceLayoutParams(attrs)
        val filterParams = createAlignedLayoutParams(filterView, FILTER_VIEW_ID, GONE)
        drawingView = DrawingView(context)
        val drawingParams = createAlignedLayoutParams(drawingView, DRAWING_VIEW_ID, GONE)

        sourceImage.setOnImageChangedListener(object : FilterImageView.OnImageChangedListener {
            override fun onBitmapLoaded(sourceBitmap: Bitmap?) {
                filterView.setFilterEffect(PhotoFilter.NONE)
                filterView.setSourceBitmap(sourceBitmap)
            }
        })

        addView(sourceImage, sourceParams)
        addView(filterView, filterParams)
        addView(drawingView, drawingParams)
    }

    @SuppressLint("Recycle")
    private fun createSourceLayoutParams(attrs: AttributeSet?): LayoutParams {
        sourceImage.id = SOURCE_VIEW_ID
        sourceImage.adjustViewBounds = true
        sourceImage.scaleType = ImageView.ScaleType.FIT_CENTER

        attrs?.let {
            val styled = context.obtainStyledAttributes(it, R.styleable.PhotoEditorView)
            styled.getDrawable(R.styleable.PhotoEditorView_photo_src)?.let(sourceImage::setImageDrawable)
            styled.recycle()
        }

        val size = if (clipSourceImage) {
            ViewGroup.LayoutParams.WRAP_CONTENT
        } else {
            ViewGroup.LayoutParams.MATCH_PARENT
        }
        return LayoutParams(size, size).apply {
            addRule(CENTER_IN_PARENT, TRUE)
        }
    }

    private fun createAlignedLayoutParams(view: View, viewId: Int, visibility: Int): LayoutParams {
        view.visibility = visibility
        view.id = viewId
        return LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ).apply {
            addRule(CENTER_IN_PARENT, TRUE)
            addRule(ALIGN_TOP, SOURCE_VIEW_ID)
            addRule(ALIGN_BOTTOM, SOURCE_VIEW_ID)
            addRule(ALIGN_LEFT, SOURCE_VIEW_ID)
            addRule(ALIGN_RIGHT, SOURCE_VIEW_ID)
        }
    }

    val source: ImageView
        get() = sourceImage

    fun saveFilter(onSaveBitmap: OnSaveBitmap) {
        if (filterView.visibility != VISIBLE) {
            onSaveBitmap.onBitmapReady(sourceImage.bitmap)
            return
        }
        filterView.saveBitmap(object : OnSaveBitmap {
            override fun onBitmapReady(saveBitmap: Bitmap?) {
                saveBitmap?.let(sourceImage::setImageBitmap)
                filterView.visibility = GONE
                onSaveBitmap.onBitmapReady(saveBitmap)
            }

            override fun onFailure(e: Exception?) {
                onSaveBitmap.onFailure(e)
            }
        })
    }

    fun setFilterEffect(filterType: PhotoFilter?) {
        filterView.visibility = VISIBLE
        filterView.setSourceBitmap(sourceImage.bitmap)
        filterView.setFilterEffect(filterType)
    }

    fun setFilterEffect(customEffect: CustomEffect?) {
        filterView.visibility = VISIBLE
        filterView.setSourceBitmap(sourceImage.bitmap)
        filterView.setFilterEffect(customEffect)
    }

    fun setClipSourceImage(clip: Boolean) {
        clipSourceImage = clip
        sourceImage.layoutParams = createSourceLayoutParams(null)
    }

    companion object {
        private const val SOURCE_VIEW_ID = 1
        private const val DRAWING_VIEW_ID = 2
        private const val FILTER_VIEW_ID = 3
    }
}