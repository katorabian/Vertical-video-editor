package com.katorabian.photoeditor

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
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.katorabian.photoeditor.player.PlayerManager
import com.katorabian.photoeditor.player.VideoHelper
import com.katorabian.photoeditor.player.models.ScaleType
import com.katorabian.photoeditor.player.models.SyncConditions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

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
        tv.surfaceTextureListener = getSurfaceTextureListener(tv, Uri.parse(url), ScaleType.NoScale)
        tv.visibility = View.VISIBLE
    }

    fun bindTextureViewWithVideo(
        tv: TextureView,
        uri: Uri,
        scaleType: ScaleType,
        resultCallback: (Boolean) -> Unit = {}
    ) = bindTextureViewWithVideo(tv, uri, scaleType, syncCondition = null, resultCallback)

    fun bindTextureViewWithVideo(
        tv: TextureView,
        uri: Uri,
        scaleType: ScaleType,
        syncCondition: MutableStateFlow<SyncConditions>?,
        resultCallback: (Boolean) -> Unit = {}
    ) {
        tv.surfaceTextureListener = getSurfaceTextureListener(
            tv, uri, scaleType,
            syncCondition, resultCallback
        )
        tv.visibility = View.VISIBLE
    }

    private fun getSurfaceTextureListener(
        tv: TextureView,
        uri: Uri,
        scaleType: ScaleType,
        syncCondition: MutableStateFlow<SyncConditions>? = null,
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
                        fun action() = onPreparedListener(
                            width, height, scaleType, tv, player, resultCallback
                        )

                        if (syncCondition != null) {
                            syncCondition.value = syncCondition.value.copy(
                                isBackReady = true
                            )
                            tv.findViewTreeLifecycleOwner()?.lifecycleScope?.launch {
                                syncCondition
                                    .filter { it.isFrontReady }
                                    .take(1)
                                    .collect {
                                        if (tv.context.isAlive()) action()
                                    }
                            }
                        } else action()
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
        mediaPlayer.start()
        resultCallback.invoke(true)
    }

    override fun onStop(owner: LifecycleOwner) {
        players.forEachIndexed { index, mediaPlayer ->
            if (bindTextureView.getOrNull(index) != null)
                mediaPlayer.pause()
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        players.forEachIndexed { index, mediaPlayer ->
            if (bindTextureView.getOrNull(index) != null)
                mediaPlayer.start()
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