package com.katorabian.photoeditor

import android.view.View

/**
 * Created by Burhanuddin Rashid on 14/05/21.
 *
 * @author <https:></https:>//github.com/burhanrashid52>
 */
internal class CustomViewSticker(
    override val rootView: View,
    private val builder: PhotoEditor.Builder,
    private val mMultiTouchListener: MultiTouchListener,
    private val mViewState: PhotoEditorViewState,
    graphicManager: GraphicManager?,
    private val unselectCallback: (() -> Unit)? = null
) : Graphic(
    context = builder.photoEditorView.context,
    graphicManager = graphicManager,
    viewType = ViewType.IMAGE,
    rootView = rootView
) {

    private fun setupGesture() {
        val onGestureControl = buildGestureController(
            builder, mViewState, null, unselectCallback
        )
        mMultiTouchListener.setOnGestureControl(onGestureControl)
        rootView.setOnTouchListener(mMultiTouchListener)
    }

    override fun setupView(rootView: View) {
        /* Already set in constructor */
    }

    init {
        setupGesture()
    }
}