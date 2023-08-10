package com.katorabian.editor.fragment.story_editor.adapter

import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.katorabian.editor.R
import com.katorabian.editor.core.presentation.UiHelper.loadPicWithBaseUrl2
import com.katorabian.editor.databinding.ItemSearchFolderBinding
import com.katorabian.editor.model.model.Folder
import com.katorabian.editor.core.R as CoreR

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
                tvFolderName.text = when {
                    item.name == null -> context.getString(CoreR.string.root)
                    item.isBaseFolder() -> context.getString(CoreR.string.gallery)
                    else -> item.name.toString()
                }
                itemSearchFolder.setOnClickListener {
                    selectFolderCallback(item)
                }
            }

    }
}

