package com.katorabian.editor.model

import com.chad.library.adapter.base.entity.MultiItemEntity

data class ItemFileSelectionUi(
    val mediaContent: MediaContent?,
    val type: Int = FILE_HOLDER
) : MultiItemEntity {
    companion object {
        const val CAMERA_HOLDER = 0
        const val FILE_HOLDER = 1
    }

    override val itemType: Int
        get() = this.type
}