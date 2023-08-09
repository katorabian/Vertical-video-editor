package com.katorabian.photoeditor.player.base

import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaMetadataRetriever
import android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
import android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.core.view.isVisible
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.katorabian.photoeditor.player.MAX_VIDEO_ITEM_COUNT
import com.katorabian.photoeditor.player.PlayerManager
import com.katorabian.photoeditor.player.VideoHelper.getMatrix
import com.katorabian.photoeditor.player.models.Player
import com.katorabian.photoeditor.ScaleType

private const val TOO_LOW_VIDEO_SIZE = 100

abstract class BasePlayerManager<T : Player>(
    countMaxPlayer: Int = MAX_VIDEO_ITEM_COUNT,
    private val scaleType: ScaleType,
    private val needTryLoadCover: Boolean = false,
    private val coverDefault: Boolean = false,
    private val errorListener: () -> Unit = {},
) : DefaultLifecycleObserver, PlayerManager {

    protected var players: MutableList<T> =
        (0 until countMaxPlayer).map { getNewPlayer() }.toMutableList()

    private fun getFreePlayer(tv: TextureView): T? {
        return try {
            getPlayer(tv)?.apply {
                free(tv)
            }
            val player = players.find { it.textureView == null } ?: run {
                players.add(getNewPlayer())
                players.last()
            }
            player.textureView = tv
            return player
        } catch (e: java.lang.Exception) {
            free(tv)
            null
        }
    }

    protected fun getPlayer(tv: TextureView): T? {
        return players.find { it.textureView == tv }
    }

    protected abstract fun getNewPlayer(): T

    override fun free(tv: TextureView) {
        val player = players.filter { it.textureView == tv }
        player.forEach { it.free() }
    }

    override fun bindTextureViewWithVideo(
        tv: TextureView,
        url: String,
    ) = bindTextureViewWithVideo(tv, url) {}

    fun bindTextureViewWithVideo(
        tv: TextureView,
        url: String,
        resultCallback: (Boolean) -> Unit = {}
    ) {
        tv.isVisible = true
        if (tv.surfaceTexture == null) {
            tv.surfaceTextureListener = getSurfaceTextureListener(tv, url, resultCallback)
        } else {
            loadPlayer(
                tv,
                url,
                tv.surfaceTexture ?: return,
                tv.width,
                tv.height,
                needTryLoadCover && coverDefault,
                resultCallback
            )
        }
    }

    private fun getSurfaceTextureListener(
        tv: TextureView,
        url: String,
        resultCallback: (Boolean) -> Unit = {}
    ) = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(
            surface: SurfaceTexture,
            width: Int,
            height: Int
        ) {
            loadPlayer(
                tv, url, surface, width, height,
                needTryLoadCover && coverDefault, resultCallback
            )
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

    private fun getSurfaceTextureListener(
        tv: TextureView, url: String
    ) = getSurfaceTextureListener(tv, url) {}

    protected open fun loadPlayer(
        tv: TextureView,
        url: String,
        surface: SurfaceTexture,
        width: Int,
        height: Int,
        cover: Boolean,
        resultCallback: (Boolean) -> Unit = {}
    ) {
        getFreePlayer(tv)?.apply {
            player.loadUrl(tv, url, cover, surface, width, height, resultCallback)
            if (sourceUrl != url) sourceUrl = url
        }
    }

    private fun MediaPlayer.loadUrl(
        tv: TextureView,
        url: String,
        cover: Boolean,
        surface: SurfaceTexture,
        width: Int,
        height: Int,
        resultCallback: (Boolean) -> Unit = {}
    ) {
        try {
            val uriParse = Uri.parse(url)
            setDataSource(tv.context, uriParse)
            setSurface(Surface(surface))
            isLooping = true
            setVolume(0F, 0F)
            setVideoScalingMode(MediaCodec.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
            setOnPreparedListener {
                onPreparedListener(
                    url,
                    width,
                    height,
                    tv,
                    resultCallback
                )
            }
            setOnErrorListener { _, _, _ ->
                stop()
                reset()
                if (coverDefault && needTryLoadCover && cover) {
                    loadUrl(tv, url, false, surface, width, height)
                } else if (needTryLoadCover && !cover && !coverDefault) {
                    loadUrl(tv, url, true, surface, width, height)
                } else {
                    free(tv)
                }
                cover
            }
            prepareAsync()
        } catch (e: Exception) {
            free(tv)
            if (needTryLoadCover && !cover) {
                loadPlayer(tv, url, surface, width, height, true) {}
            } else {
                errorListener()
            }
        }
    }

    private fun MediaPlayer.onPreparedListener(
        url: String,
        width: Int,
        height: Int,
        tv: TextureView,
        resultCallback: (Boolean) -> Unit = {}
    ) {
        val (mediaWidth, mediaHeight) =
            if (videoWidth < TOO_LOW_VIDEO_SIZE || videoHeight < TOO_LOW_VIDEO_SIZE) {
                val retriever = MediaMetadataRetriever()

                // может возникнуть ошибка при инициализации с одним параметром,
                // однако передача 2х параметров подойдёт не во всех случаях
                kotlin.runCatching {
                    retriever.setDataSource(url)
                }.getOrElse {
                    retriever.setDataSource(url, emptyMap())
                }

                val mediaWidth = retriever.extractMetadata(METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                val mediaHeight = retriever.extractMetadata(METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                mediaWidth to mediaHeight
            } else videoWidth to videoHeight

        val matrix = getMatrix(
            width,
            height,
            mediaWidth,
            mediaHeight,
            scaleType
        )
        tv.setTransform(matrix)
        mediaPlayerReadyListener(this, tv)
        resultCallback(true)
    }

    protected abstract fun mediaPlayerReadyListener(mediaPlayer: MediaPlayer, tv: TextureView)
    fun pausePlayer(tv: TextureView) {
        players.find { it.textureView == tv }?.let { player ->
            if (player.textureView != null && player.player.isPlaying)
                player.player.pause()
        }
    }

    fun resumePlayer(tv: TextureView) {
        players.find { it.textureView == tv }?.let { player ->
            if (player.textureView != null && !player.player.isPlaying)
                player.player.start()
        }
    }

    override fun onPause(owner: LifecycleOwner) {
        players.forEach { player ->
            if (player.textureView != null)
                player.player.pause()
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        players.forEach { player ->
            if (player.textureView != null)
                player.player.start()
        }
    }

    fun onPause() {
        players.forEach { player ->
            if (player.textureView != null && player.player.isPlaying)
                player.player.pause()
        }
    }

    fun onResume() {
        players.forEach { player ->
            if (player.textureView != null && !player.player.isPlaying)
                player.player.start()
        }
    }

    override fun recycle() {
        players.forEach {
            it.free()
            it.player.release()
        }
        players = mutableListOf()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        players.forEach { it.player.release() }
        players = mutableListOf()
    }
}