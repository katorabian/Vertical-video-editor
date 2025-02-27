package com.katorabian.photoeditor.player.models

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.TextureView

open class Player {
    open val player: MediaPlayer = MediaPlayer()
    open var textureView: TextureView? = null
    open var surface: SurfaceTexture? = null //extended
    open var sourceUrl: String = "" //extended

    open fun free() {
        textureView = null
        player.stop()
        player.reset()
        surface?.release()
    }
}