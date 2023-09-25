package com.katorabian.editor

import androidx.recyclerview.widget.DiffUtil
import com.katorabian.editor.adapter.HashTag
import com.katorabian.editor.adapter.UserTag

object UserTagItemSelectUiDiffCallback : DiffUtil.ItemCallback<UserTag>() {
    override fun areItemsTheSame(
        oldItem: UserTag,
        newItem: UserTag
    ): Boolean {
        return oldItem == newItem
    }

    override fun areContentsTheSame(
        oldItem: UserTag,
        newItem: UserTag
    ): Boolean {
        return oldItem == newItem
    }
}

object HashTagItemSelectUiDiffCallback : DiffUtil.ItemCallback<HashTag>() {
    override fun areItemsTheSame(
        oldItem: HashTag,
        newItem: HashTag
    ): Boolean {
        return oldItem == newItem
    }

    override fun areContentsTheSame(
        oldItem: HashTag,
        newItem: HashTag
    ): Boolean {
        return oldItem == newItem
    }
}