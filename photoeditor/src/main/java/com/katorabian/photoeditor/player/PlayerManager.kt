package com.katorabian.photoeditor.player

import android.view.TextureView

interface PlayerManager {
    fun free(tv: TextureView)
    fun bindTextureViewWithVideo(
        tv: TextureView,
        url: String
    )

    fun recycle()
}