package com.katorabian.editor.adapter

import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.katorabian.editor.R
import com.katorabian.editor.databinding.ItemTagBinding
import com.katorabian.editor.R as CoreR

data class UserTag(
    val name: String,
    val userId: String,
)

data class HashTag(
    val name: String
)

class BrvahUserTagAdapter(
    private val onSelectedListener: (UserTag) -> Unit
) : BaseQuickAdapter<UserTag, BaseViewHolder>(R.layout.item_tag) {

    override fun convert(holder: BaseViewHolder, item: UserTag) {

        ItemTagBinding.bind(holder.itemView).apply {
            txtTag.text = txtTag.resources.getString(CoreR.string.username_tag, item.name)

            root.setOnClickListener { onSelectedListener(item) }
        }
    }
}

class BrvahHashTagAdapter(
    private val onSelectedListener: (HashTag) -> Unit
) : BaseQuickAdapter<HashTag, BaseViewHolder>(R.layout.item_tag) {

    override fun convert(holder: BaseViewHolder, item: HashTag) {

        ItemTagBinding.bind(holder.itemView).apply {
            txtTag.text = item.name

            root.setOnClickListener { onSelectedListener(item) }
        }
    }
}