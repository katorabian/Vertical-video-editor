package com.katorabian.photoeditor

import android.graphics.Matrix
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

class PlayerManagerForStoryEditor : PlayerManager, DefaultLifecycleObserver {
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
        tv.surfaceTextureListener = getSurfaceTextureListener(tv, Uri.parse(url))
        tv.visibility = View.VISIBLE
    }

    fun bindTextureViewWithVideo(
        tv: TextureView,
        uri: Uri,
        aspectRate: Float? = null
    ) {
        tv.surfaceTextureListener = getSurfaceTextureListener(tv, uri, aspectRate)
        tv.visibility = View.VISIBLE
    }

    private fun getSurfaceTextureListener(
        tv: TextureView,
        uri: Uri,
        aspectRate: Float? = null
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
                    setOnPreparedListener {
                        Log.d("Video", "setOnPreparedListener")
                        val matrix = getMatrix(
                            width,
                            height,
                            videoWidth,
                            videoHeight,
                            aspectRate
                        )
                        tv.setTransform(matrix)
                        start()
                    }
                    setOnErrorListener { _, _, _ ->
                        Log.d("Video", "setOnErrorListener")
                        tv.visibility = View.INVISIBLE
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

    override fun onStop(owner: LifecycleOwner) {
        players.forEachIndexed { index, mediaPlayer ->
            if (bindTextureView[index] != null)
                mediaPlayer.pause()
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        players.forEachIndexed { index, mediaPlayer ->
            if (bindTextureView[index] != null)
                mediaPlayer.start()
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        players.forEach { it.release() }
        players = mutableListOf()
    }

    private fun getMatrix(
        viewWidth: Int,
        viewHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        aspectRate: Float?
    ): Matrix {
        if (aspectRate == null) return Matrix()

        val viewRatio = viewWidth / viewHeight.toFloat()
        val videoRatio = videoWidth / videoHeight.toFloat()

        val scaleY = if (viewRatio > videoRatio) viewRatio / videoRatio else 1.0f //экран шире
        val scaleX = if (viewRatio <= videoRatio) videoRatio / viewRatio else 1.0f //видос шире

        val matrix = Matrix()
        matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
        return matrix
    }

    override fun recycle() {
        players.forEach {
            it.release()
        }
        players = mutableListOf()
    }

}