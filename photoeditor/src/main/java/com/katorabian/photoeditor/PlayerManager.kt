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

class PlayerManager(countMaxPlayer: Int = 1) : DefaultLifecycleObserver {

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

    fun free(tv: TextureView) {
        val index = bindTextureView.indexOf(tv)
        if (index == -1)
            return
        bindTextureView[index] = null
        players[index].stop()
        players[index].reset()
    }

    fun bindTextureViewWithVideo(
        tv: TextureView,
        uri: Uri,
        cover: Boolean = true,
    ) {
        tv.surfaceTextureListener = getSurfaceTextureListener(tv, uri, cover)
        tv.visibility = View.VISIBLE
    }

    private fun getSurfaceTextureListener(
        tv: TextureView,
        uri: Uri,
        cover: Boolean = true,
    ) = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(
            surface: SurfaceTexture,
            width: Int,
            height: Int
        ) {
            try {
                getFreePlayer(tv).apply {
                    if (cover) {
                        setDataSource("${uri}_cover")
                    } else {
                        setDataSource(tv.context, uri)
                    }
                    setSurface(Surface(surface))
                    isLooping = true
                    setVolume(0f, 0f)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
                        setVideoScalingMode(MediaCodec.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                    }
                    setOnPreparedListener {
                        val matrix = getMatrix(
                            width,
                            height,
                            videoWidth,
                            videoHeight
                        )
                        tv.setTransform(matrix)
                        start()
                    }
                    setOnErrorListener { _, _, _ ->
                        tv.visibility = View.INVISIBLE
                        true
                    }
                    prepareAsync()
                }
            } catch (e: java.lang.Exception) {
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
        videoHeight: Int
    ): Matrix {
        val viewRatio = viewWidth / viewHeight.toFloat()
        val videoRatio = videoWidth / videoHeight.toFloat()

        val scaleY =
            if (viewRatio > videoRatio) viewRatio / videoRatio else 1.0f
        val scaleX =
            if (viewRatio <= videoRatio) videoRatio / viewRatio else 1.0f

        val matrix = Matrix()
        matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
        return matrix
    }

}