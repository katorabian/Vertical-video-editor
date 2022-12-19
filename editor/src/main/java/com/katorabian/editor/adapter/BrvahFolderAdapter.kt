package com.katorabian.editor.fragment.story_editor.adapter

import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.katorabian.editor.R
import com.katorabian.editor.databinding.ItemSearchFolderBinding
import com.katorabian.editor.model.entity.Folder
import com.katorabian.editor.core.helpers.UiHelper.loadPicWithBaseUrl2

class BrvahFolderAdapter(
    private val selectFolderCallback: (Folder) -> Unit
) : BaseQuickAdapter<Folder, BaseViewHolder>(R.layout.item_search_folder) {

    override fun convert(holder: BaseViewHolder, item: Folder) {
        ItemSearchFolderBinding
            .bind(holder.itemView)
            .apply {
                ivFolder.loadPicWithBaseUrl2(
                    fragment = null,
                    url = item.firstFileUri.toString(),
                    placeHolderId = R.drawable.super_placeholder,
                    errorPlaceHolderId = R.drawable.avatar_placeholder_with_border,
                )
                tvFolderName.text = item.getNameUi(context)
                itemSearchFolder.setOnClickListener {
                    selectFolderCallback(item)
                }
            }

    }
}

