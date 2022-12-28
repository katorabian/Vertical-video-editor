package com.katorabian.photoeditor

import android.net.Uri
import android.util.Log
import android.view.TextureView
import android.view.View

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
    fun buildView(playerManager: PlayerManager, videoUri: Uri) {
        Log.d("Video", "buildView")
        textureView?.let {
            playerManager.bindTextureViewWithVideo(
                it,
                videoUri,
                false,
                PlayerManager.ScaleType.WITHOUT_TRANSFORM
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