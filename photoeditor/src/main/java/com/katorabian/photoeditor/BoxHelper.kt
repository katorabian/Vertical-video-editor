package com.katorabian.photoeditor

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView

/**
 * Created by Burhanuddin Rashid on 18/05/21.
 *
 * @author <https:></https:>//github.com/burhanrashid52>
 */
internal class BoxHelper(
    private val builder: PhotoEditor.Builder,
    private val mViewState: PhotoEditorViewState
) {
    private val mPhotoEditorView: PhotoEditorView = builder.photoEditorView

    fun clearHelperBox() {
        builder.textUnselectCallback?.invoke()
        for (i in 0 until mPhotoEditorView.childCount) {
            val childAt = mPhotoEditorView.getChildAt(i)
            val frmBorder = childAt.findViewById<ViewGroup>(R.id.frmBorder)

            val tv = childAt.findViewById<TextView>(R.id.tvPhotoEditorText)
            val ed = childAt.findViewById<EditText>(R.id.edPhotoEditorText)
            tv?.text = ed.text
            ed?.clearFocus()
            tv?.visibility = View.VISIBLE
            ed?.visibility = View.GONE

            frmBorder?.setBackgroundResource(0)
            val imgClose = childAt.findViewById<ImageView>(R.id.imgPhotoEditorClose)
            imgClose?.visibility = View.GONE
        }
        builder.deleteButton?.visibility = View.GONE
        mViewState.clearCurrentSelectedView()
    }

    fun clearAllViews(drawingView: DrawingView?) {
        builder.textUnselectCallback?.invoke()
        for (i in 0 until mViewState.addedViewsCount) {
            mPhotoEditorView.removeView(mViewState.getAddedView(i))
        }
        drawingView?.let {
            if (mViewState.containsAddedView(it)) {
                mPhotoEditorView.addView(it)
            }
        }

        mViewState.clearAddedViews()
        mViewState.clearRedoViews()
        drawingView?.clearAll()
    }
}