package com.katorabian.photoeditor

import android.net.Uri
import android.util.Log
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.core.view.updateLayoutParams
import com.katorabian.editor.core.R as CoreR

/**
 * Created by Burhanuddin Rashid on 14/05/21.
 *
 * @author <https:></https:>//github.com/burhanrashid52>
 */
internal class VideoSticker(
    private val builder: PhotoEditor.Builder,
    private val mMultiTouchListener: MultiTouchListener,
    private val mViewState: PhotoEditorViewState,
    graphicManager: GraphicManager?,
    mUnselectCallback: (() -> Unit)? = null
) : Graphic(
    context = builder.photoEditorView.context,
    graphicManager = graphicManager,
    viewType = ViewType.VIDEO,
    layoutId = R.layout.view_photo_editor_video,
    unselectCallback = mUnselectCallback
) {

    private var textureView: TextureView? = null
    fun buildView(
        playerManager: PlayerManagerForStoryEditor,
        videoUri: Uri,
        predefinedWidth: Int,
        predefinedHeight: Int
    ) {
        Log.d("Video", "buildView")
        if (predefinedWidth != 0) {
            textureView?.updateLayoutParams<ViewGroup.LayoutParams> {
                width = predefinedWidth
                height = predefinedHeight
                textureView?.setTag(CoreR.id.video_sticker_measured_from_camera, true)
            }
        }

        textureView?.let {
            playerManager.bindTextureViewWithVideo(
                it,
                videoUri,
                if (predefinedWidth != 0) {
                    predefinedWidth.toFloat() / predefinedHeight
                } else {
                    null
                }
            )
        }
    }

    private fun setupGesture() {
        val onGestureControl = buildGestureController(
            builder, mViewState, null
        )
        mMultiTouchListener.setOnGestureControl(onGestureControl)
        rootView.setOnTouchListener(mMultiTouchListener)
    }

    override fun setupView(rootView: View) {
        textureView = rootView.findViewById(R.id.texturePhotoEditorVideo)
    }

    init {
        setupGesture()
    }
}