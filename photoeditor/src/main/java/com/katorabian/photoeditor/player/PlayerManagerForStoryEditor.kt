package com.katorabian.photoeditor.player

import android.app.Activity
import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.katorabian.photoeditor.player.PlayerManager
import com.katorabian.photoeditor.player.VideoHelper
import com.katorabian.photoeditor.ScaleType

class PlayerManagerForStoryEditor(
    private val autoStart: Boolean = false
) : PlayerManager, DefaultLifecycleObserver {
    private val countMaxPlayer: Int = 1

    private var players: MutableList<MediaPlayer> =
        (0 until countMaxPlayer).map { MediaPlayer() }.toMutableList()
    private val bindTextureView: MutableList<TextureView?> =
        (0 until countMaxPlayer).map { null }.toMutableList()

    private fun getFreePlayer(tv: TextureView): MediaPlayer {
        var indexFreePlayer = bindTextureView.indexOf(null)
        if (indexFreePlayer == -1) {
            Log.i("AAA", "create $tv =MediaPlayer")
            players.add(MediaPlayer())
            indexFreePlayer = players.lastIndex
        }
        bindTextureView[indexFreePlayer] = tv
        return players[indexFreePlayer]
    }

    fun switchAudio(enable: Boolean) {
        if (enable) players.forEach { it.setVolume(1F, 1F) }
        else players.forEach { it.setVolume(0F, 0F) }
    }

    override fun free(tv: TextureView) {
        val index = bindTextureView.indexOf(tv)
        if (index == -1)
            return
        bindTextureView[index] = null
        players[index].stop()
        players[index].reset()
    }

    override fun bindTextureViewWithVideo(tv: TextureView, url: String) {
        tv.surfaceTextureListener = getSurfaceTextureListener(tv, Uri.parse(url), ScaleType.NoScale)
        tv.visibility = View.VISIBLE
    }

    fun bindTextureViewWithVideo(
        tv: TextureView,
        uri: Uri,
        scaleType: ScaleType,
        resultCallback: (Boolean) -> Unit = {}
    ) {
        tv.surfaceTextureListener = getSurfaceTextureListener(
            tv, uri, scaleType, resultCallback
        )
        tv.visibility = View.VISIBLE
    }

    private fun getSurfaceTextureListener(
        tv: TextureView,
        uri: Uri,
        scaleType: ScaleType,
        resultCallback: (Boolean) -> Unit = {}
    ) = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(
            surface: SurfaceTexture,
            width: Int,
            height: Int
        ) {
            try {
                Log.d("Video", "onSurfaceTextureAvailable")
                getFreePlayer(tv).apply {
                    setDataSource(tv.context, uri)
                    setSurface(Surface(surface))
                    isLooping = true
                    setVolume(1F, 1F)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
                        setVideoScalingMode(MediaCodec.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                    }
                    setOnPreparedListener { player ->
                        onPreparedListener(
                            width,
                            height,
                            scaleType,
                            tv,
                            player,
                            resultCallback
                        )
                    }
                    setOnErrorListener { _, _, _ ->
                        Log.d("Video", "setOnErrorListener")
                        tv.visibility = View.INVISIBLE
                        resultCallback.invoke(true)
                        true
                    }
                    prepareAsync()
                }
            } catch (e: java.lang.Exception) {
                Log.d("Video", "onSurfaceTextureAvailable ERROR")
                free(tv)
            }
        }

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            free(tv)
            return true
        }

        override fun onSurfaceTextureSizeChanged(
            surface: SurfaceTexture,
            width: Int,
            height: Int
        ) {
        }

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
    }

    private fun MediaPlayer.onPreparedListener(
        width: Int,
        height: Int,
        scaleType: ScaleType,
        textureView: TextureView,
        mediaPlayer: MediaPlayer,
        resultCallback: (Boolean) -> Unit
    ) {
        Log.d("Video", "setOnPreparedListener")
        val matrix = VideoHelper.getMatrix(
            width,
            height,
            videoWidth,
            videoHeight,
            scaleType
        )
        textureView.setTransform(matrix)
        if (autoStart) mediaPlayer.start()
        resultCallback.invoke(true)
    }

    override fun onStop(owner: LifecycleOwner) = onStop()
    fun onStop() {
        players.forEachIndexed { index, mediaPlayer ->
            val textureView = bindTextureView.getOrNull(index)
            if (textureView != null)
                mediaPlayer.pause()
        }
    }

    override fun onResume(owner: LifecycleOwner) = onResume()
    fun onResume() {
        players.forEachIndexed { index, mediaPlayer ->
            val textureView = bindTextureView.getOrNull(index)
            if (textureView != null) {
                mediaPlayer.start()
                textureView.alpha = 1F
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        players.forEach { it.release() }
        players = mutableListOf()
    }

    override fun recycle() {
        players.forEach {
            it.release()
        }
        players = mutableListOf()
    }

    private fun Context.isAlive() = runCatching {
        val activity = this as? Activity ?: return false
        return !activity.isFinishing && !activity.isDestroyed
    }.getOrDefault(false)

}