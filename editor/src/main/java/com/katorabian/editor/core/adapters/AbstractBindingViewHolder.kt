package com.katorabian.editor.core.adapters

import android.view.View
import androidx.recyclerview.widget.RecyclerView

abstract class AbstractBindingViewHolder(view: View) : RecyclerView.ViewHolder(view) {
    open fun onBind(itemPosition: Int) {}
    open fun onRecycled() {}
    open fun onDetachedFromWindow() {}
    open fun onAttachedToWindow() {}
}