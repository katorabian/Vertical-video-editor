package com.katorabian.photoeditor.player.base

import android.media.MediaPlayer
import android.view.TextureView
import com.katorabian.photoeditor.R
import com.katorabian.photoeditor.player.MAX_VIDEO_ITEM_COUNT
import com.katorabian.photoeditor.player.models.Player
import com.katorabian.photoeditor.ScaleType

abstract class BasePlayerManagerForPreview(
    countMaxPlayer: Int = MAX_VIDEO_ITEM_COUNT,
    scaleType: ScaleType = ScaleType.CenterCrop,
    needTryLoadCover: Boolean = false,
    coverDefault: Boolean = false
) : BasePlayerManager<Player>(countMaxPlayer, scaleType, needTryLoadCover, coverDefault) {

    override fun getNewPlayer(): Player {
        return Player()
    }

    override fun mediaPlayerReadyListener(mediaPlayer: MediaPlayer, tv: TextureView) {
        val startOnReady = tv.getTag(R.id.START_PLAYER_ON_READY_STATE)
        if (startOnReady != false) {
            mediaPlayer.start()
        }
    }
}