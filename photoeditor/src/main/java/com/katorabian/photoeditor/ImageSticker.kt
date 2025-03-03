package com.katorabian.photoeditor

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RelativeLayout
import com.bumptech.glide.Glide

/**
 * Created by Burhanuddin Rashid on 14/05/21.
 *
 * @author <https:></https:>//github.com/burhanrashid52>
 */
internal class ImageSticker(
    private val builder: PhotoEditor.Builder,
    private val mMultiTouchListener: MultiTouchListener,
    private val mViewState: PhotoEditorViewState,
    graphicManager: GraphicManager?,
    mUnselectCallback: (() -> Unit)? = null
) : Graphic(
    context = builder.photoEditorView.context,
    graphicManager = graphicManager,
    viewType = ViewType.IMAGE,
    layoutId = R.layout.view_photo_editor_image,
    unselectCallback = mUnselectCallback
) {
    private var imageView: ImageView? = null
    fun buildView(desiredImage: Bitmap?) {
        rootView.layoutParams = RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        Glide.with(context).load(desiredImage).into(imageView ?: return)
    }

    private fun setupGesture() {
        val onGestureControl = buildGestureController(
            builder, mViewState, null
        )
        mMultiTouchListener.setOnGestureControl(onGestureControl)
        rootView.setOnTouchListener(mMultiTouchListener)
    }

    override fun setupView(rootView: View) {
        imageView = rootView.findViewById(R.id.imgPhotoEditorImage)
    }

    init {
        setupGesture()
    }
}