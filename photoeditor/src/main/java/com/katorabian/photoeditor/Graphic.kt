package com.katorabian.photoeditor

import android.content.Context
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import com.katorabian.photoeditor.MultiTouchListener.OnGestureControl
import com.katorabian.photoeditor.UiHelper.hideKeyboard
import com.katorabian.photoeditor.UiHelper.showKeyboard

/**
 * Created by Burhanuddin Rashid on 14/05/21.
 *
 * @author <https:></https:>//github.com/burhanrashid52>
 */
abstract class Graphic {
    val context: Context
    val viewType: ViewType
    val graphicManager: GraphicManager?
    var unselectCallback: (() -> Unit)? = null

    open val rootView: View

    constructor(
        context: Context,
        layoutId: Int,
        viewType: ViewType,
        graphicManager: GraphicManager?,
        unselectCallback: (() -> Unit)?
    ) {
        this.context = context
        this.viewType = viewType
        this.graphicManager = graphicManager
        this.unselectCallback = unselectCallback

        if (layoutId == 0) {
            throw UnsupportedOperationException("Layout id cannot be zero. Please define a layout")
        }
        rootView = LayoutInflater.from(context).inflate(layoutId, null)
        setupView(rootView)
        setupRemoveView(rootView)
    }

    constructor(
        context: Context,
        rootView: View,
        viewType: ViewType,
        graphicManager: GraphicManager?,
        unselectCallback: (() -> Unit)?
    ) {
        this.context = context
        this.viewType = viewType
        this.graphicManager = graphicManager
        this.rootView = rootView
        this.unselectCallback = unselectCallback

        setupView(rootView)
        setupRemoveView(rootView)
    }

    open fun onTextSelect(view: View?) {
        //for showing adapters
    }

    open fun updateView(view: View?) {
        //Optional for subclass to override
    }

    private fun setupRemoveView(rootView: View) {
        //We are setting tag as ViewType to identify what type of the view it is
        //when we remove the view from stack i.e onRemoveViewListener(ViewType viewType, int numberOfAddedViews);
        rootView.tag = viewType
        val imgClose = rootView.findViewById<ImageView>(R.id.imgPhotoEditorClose)
        imgClose?.setOnClickListener { graphicManager?.removeView(this@Graphic) }
    }

    protected fun toggleSelection() {
        val frmBorder = rootView.findViewById<View>(R.id.frmBorder)
        val imgClose = rootView.findViewById<View>(R.id.imgPhotoEditorClose)
        if (frmBorder != null) {
            frmBorder.setBackgroundResource(R.drawable.rounded_border_tv)
            frmBorder.tag = true
        }
        if (imgClose != null) {
            imgClose.visibility = View.VISIBLE
        }

        if (viewType == ViewType.TEXT || viewType == ViewType.TAG || viewType == ViewType.HASH_TAG) {
            val textView = rootView.findViewById<TextView>(R.id.tvPhotoEditorText)
            textView?.let {
                onTextSelect(it)
            }
        }
    }

    protected fun buildGestureController(
        builder: PhotoEditor.Builder,
        viewState: PhotoEditorViewState,
        selectCallback: (TextView.() -> Unit)? = null,
        onClickListener: ((View) -> Unit)? = null,
        onLongClickListener: (() -> Boolean)? = null,
    ): OnGestureControl {
        return object : OnGestureControl {
            override fun onClick() {
                if (rootView != viewState.currentSelectedView) {
                    unselectCallback?.invoke()
                }

                val tv = rootView.findViewById<TextView>(R.id.tvPhotoEditorText)
                val ed = rootView.findViewById<EditText>(R.id.edPhotoEditorText)

                tv?.let { tv ->
                    toggleSelection()
                    ed.setText(tv.text)
                    ed.visibility = View.VISIBLE
                    tv.visibility = View.GONE
                    ed.requestFocus()
                    ed.setSelection(tv.text.length)
                    ed.postDelayed({
                        showKeyboard(ed)
                    }, 250)
                    ed.setOnFocusChangeListener { view, focused -> if (!focused) hideKeyboard(view) }
                    viewState.currentSelectedView = rootView
                }?: run {
                    updateView(rootView)
                }

                onClickListener?.invoke(rootView)
            }

            override fun onLongClick() {
                onLongClickListener?.invoke()
            }

            override fun onFling() {
                if (viewState.currentSelectedView != rootView) {
                    val boxHelper = BoxHelper(builder, viewState)
                    boxHelper.clearHelperBox()
                    toggleSelection()
                    // Change the in-focus view
                    viewState.currentSelectedView = rootView
                }
                val textView = rootView.findViewById<TextView>(R.id.tvPhotoEditorText)
                Log.e("Graphic.class::onFling", "textView == null: ${textView == null}\n")
                textView?.let {
                    Log.e("Graphic.class::onFling", "selectCallback == null: ${selectCallback == null}\n")
                    selectCallback?.invoke(it)
                }
            }

            override fun onScroll() {
                if (viewState.currentSelectedView != rootView) {
                    val boxHelper = BoxHelper(builder, viewState)
                    boxHelper.clearHelperBox()
//                    toggleSelection()
                    // Change the in-focus view
                    viewState.currentSelectedView = rootView
                }
            }
        }
    }

    open fun setupView(rootView: View) {}
}