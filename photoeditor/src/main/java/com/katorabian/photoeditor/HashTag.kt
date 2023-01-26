package com.katorabian.photoeditor

import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.text.style.UnderlineSpan
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.katorabian.photoeditor.UiHelper.showKeyboard

/**
 * Created by Burhanuddin Rashid on 14/05/21.
 *
 * @author <https:></https:>//github.com/burhanrashid52>
 */
internal class HashTag(
    private val builder: PhotoEditor.Builder,
    private val mMultiTouchListener: MultiTouchListener,
    private val mViewState: PhotoEditorViewState,
    private val mDefaultTextTypeface: Typeface?,
    private val mGraphicManager: GraphicManager,
    private val textSelectCallback: TextView.() -> Unit
) : Graphic(
    context = builder.photoEditorView.context,
    graphicManager = mGraphicManager,
    viewType = ViewType.HASH_TAG,
    layoutId = R.layout.item_story_hashtag_sticker,
    unselectCallback = null
) {

    constructor(
        builder: PhotoEditor.Builder,
        mMultiTouchListener: MultiTouchListener,
        mViewState: PhotoEditorViewState,
        mDefaultTextTypeface: Typeface?,
        mGraphicManager: GraphicManager,
        onTextSelectCallback: TextView.() -> Unit,
        unselectCallback: (() -> Unit)? = null,
        textChangedCallback: ((String) -> Unit)? = null
    ): this(
        builder,
        mMultiTouchListener,
        mViewState,
        mDefaultTextTypeface,
        mGraphicManager,
        textSelectCallback = onTextSelectCallback
    ) {
        super.unselectCallback = unselectCallback
        _textChangedCallback = textChangedCallback
    }
    private var _textChangedCallback: ((String) -> Unit)? = null

    private var mTextView: TextView? = null
    fun buildView(text: String?, styleBuilder: TextStyleBuilder?) {
        mTextView?.apply {
            this.text = text
            styleBuilder?.applyStyle(this)

            val parent = parent as ViewGroup
            val tv = parent.findViewById<TextView>(R.id.tvPhotoEditorText)
            val ed = parent.findViewById<EditText>(R.id.edPhotoEditorText)
            ed?.let {
                it.setTextColor(tv.textColors)
                val textWatcher: TextWatcher = object : TextWatcher {
                    var backspacePressed = false
                    override fun beforeTextChanged(
                        s: CharSequence, start: Int, count: Int, after: Int
                    ) {
                        if (after < count) backspacePressed = true
                    }

                    override fun onTextChanged(
                        s: CharSequence, start: Int, before: Int, count: Int
                    ) {
                        if (backspacePressed) {
                            backspacePressed = false
                            val selectionPosition: Int = ed.selectionStart
                            tv.text = s
                            ed.setText(s)
                            ed.requestLayout()
                            ed.setSelection(selectionPosition)
                        }
                        _textChangedCallback?.invoke(s.toString())
                    }

                    override fun afterTextChanged(s: Editable) {
                        if (s.isBlank()) {
                            tv.text = "#"
                            ed.setText("#")
                            ed.setSelection(1)
                        }
                    }
                }

                ed.addTextChangedListener(textWatcher)
            }
            ed?.setText(text)
            ed?.visibility = View.VISIBLE
            visibility = View.GONE
            ed?.requestFocus()
            ed.postDelayed({
                showKeyboard(ed)
            }, 250)
        }
    }

    private fun setupGesture() {
        val onGestureControl =
            buildGestureController(builder, mViewState, textSelectCallback)
        mMultiTouchListener.setOnGestureControl(onGestureControl)
        val rootView = rootView
        rootView.setOnTouchListener(mMultiTouchListener)
    }

    override fun setupView(rootView: View) {
        mTextView = rootView.findViewById(R.id.tvPhotoEditorText)
        mTextView?.run {
            gravity = Gravity.CENTER
            typeface = mDefaultTextTypeface
        }
        Log.e("HashTag.class::setupView", "mTextView == null: ${mTextView == null}\n")
        rootView.post {
            mTextView?.let {
                textSelectCallback(it)
                val tv = it
                val ed = rootView.findViewById<EditText>(R.id.edPhotoEditorText)
                tv.text = ed.text
                ed.visibility = View.VISIBLE
                tv.visibility = View.GONE
                ed?.requestFocus()
                ed.postDelayed({
                    showKeyboard(ed)
                }, 250)
            }
        }
    }

    override fun onTextSelect(view: View?) {
//        builder.textUnselectCallback?.invoke()

        val mTextView = view as? TextView
        Log.e("HashTag.class::onTextSelect", "mTextView == null: ${mTextView == null}\n")
        mTextView?.let {
            textSelectCallback(it)
        }
    }

    override fun updateView(view: View?) {
        val textInput = mTextView?.text.toString()
        val currentTextColor = mTextView?.currentTextColor ?: 0
        val photoEditorListener = mGraphicManager.onPhotoEditorListener
        photoEditorListener?.onEditTextChangeListener(view, textInput, currentTextColor)
    }

    init {
        rootView.findViewById<EditText>(R.id.edPhotoEditorText)?.addTextChangedListener(object: TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                s?.let {
                    for (span: UnderlineSpan in s.getSpans(
                        0,
                        s.length,
                        UnderlineSpan::class.java
                    )) {
                        s.removeSpan(span)
                    }
                }
            }
        })
        setupGesture()
    }
}