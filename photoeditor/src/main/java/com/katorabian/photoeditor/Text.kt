package com.katorabian.photoeditor

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.TextView

/**
 * Created by Burhanuddin Rashid on 14/05/21.
 *
 * @author <https:></https:>//github.com/burhanrashid52>
 */
internal class Text(
    private val mPhotoEditorView: PhotoEditorView,
    private val mMultiTouchListener: MultiTouchListener,
    private val mViewState: PhotoEditorViewState,
    private val mDefaultTextTypeface: Typeface?,
    private val mGraphicManager: GraphicManager
) : Graphic(
    context = mPhotoEditorView.context,
    graphicManager = mGraphicManager,
    viewType = ViewType.TEXT,
    layoutId = R.layout.view_photo_editor_text
) {

    constructor(
        mPhotoEditorView: PhotoEditorView,
        mMultiTouchListener: MultiTouchListener,
        mViewState: PhotoEditorViewState,
        mDefaultTextTypeface: Typeface?,
        mGraphicManager: GraphicManager,
        onTextTapCallback: (TextView.() -> Unit)? = null,
    ): this(
        mPhotoEditorView,
        mMultiTouchListener,
        mViewState,
        mDefaultTextTypeface,
        mGraphicManager
    ) {
        _onTextTapCallback = onTextTapCallback
    }
    private var _onTextTapCallback: (TextView.() -> Unit)? = null

    private var mTextView: TextView? = null
    fun buildView(text: String?, styleBuilder: TextStyleBuilder?) {
        mTextView?.apply {
            this.text = text
            styleBuilder?.applyStyle(this)
        }
    }

    private fun setupGesture() {
        val onGestureControl = buildGestureController(mPhotoEditorView, mViewState)
        mMultiTouchListener.setOnGestureControl(onGestureControl)
        val rootView = rootView
        rootView.setOnTouchListener(mMultiTouchListener)
    }

    override fun setupView(rootView: View) {
        mTextView = rootView.findViewById(R.id.tvPhotoEditorText)
        mTextView?.run {
            gravity = Gravity.CENTER
            typeface = mDefaultTextTypeface
            post {
                _onTextTapCallback?.invoke(this)
            }
        }
    }

    override fun onTextTap(view: View?) {
        (view as? TextView)?.let {
            _onTextTapCallback?.invoke(it)
        }
    }

    override fun updateView(view: View?) {
        val textInput = mTextView?.text.toString()
        val currentTextColor = mTextView?.currentTextColor ?: 0
        val photoEditorListener = mGraphicManager.onPhotoEditorListener
        photoEditorListener?.onEditTextChangeListener(view, textInput, currentTextColor)
    }

    init {
        setupGesture()
    }
}