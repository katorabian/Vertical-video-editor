package com.katorabian.editor.adapter

import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.katorabian.editor.core.presentation.UiHelper.loadPicWithBaseUrl2
import com.katorabian.editor.core.presentation.component.media_selector.adapter.Folder
import com.katorabian.editor.R
import com.katorabian.editor.databinding.ItemSearchFolderBinding
import com.katorabian.editor.R as CoreR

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
                    placeHolderId = CoreR.drawable.super_placeholder,
                    errorPlaceHolderId = CoreR.drawable.avatar_placeholder_round_deprecated,
                )
                tvFolderName.text = item.nameFormatted(root.context)
                itemSearchFolder.setOnClickListener {
                    selectFolderCallback(item)
                }
            }

    }
}

