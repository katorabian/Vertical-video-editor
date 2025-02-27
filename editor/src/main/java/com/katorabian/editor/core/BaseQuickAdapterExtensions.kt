package com.katorabian.editor.core

import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder

fun <T, VH : BaseViewHolder> BaseQuickAdapter<T, VH>.setData(newData: List<T>?) {
    if (newData == null) return
    if (data.isEmpty() || newData.isEmpty()) {
        setNewInstance(newData.toMutableList())
    } else {
        setDiffNewData(newData.toMutableList())
    }
}