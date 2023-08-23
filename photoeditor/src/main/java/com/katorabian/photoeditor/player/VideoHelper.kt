package com.katorabian.photoeditor.player

import android.content.Context
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.katorabian.photoeditor.ScaleType

object VideoHelper {
    fun getMatrix(
        viewWidth: Int,
        viewHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        scaleType: ScaleType
    ): Matrix {
        val viewRatio: Float
        val videoRatio: Float
        val scaleY: Float
        val scaleX: Float
        //scaleX = 1 -> растянуто на ширину всей view
        //scaleY = 1 -> растянуто на высоту всей view
        when (scaleType) {
            ScaleType.CenterCrop -> {
                viewRatio = viewWidth / viewHeight.toFloat()
                videoRatio = videoWidth / videoHeight.toFloat()

                scaleY = if (viewRatio > videoRatio) viewRatio / videoRatio else 1.0f //экран шире
                scaleX = if (viewRatio <= videoRatio) videoRatio / viewRatio else 1.0f //видос шире
            }

            ScaleType.FitCenter -> {
                viewRatio = viewWidth / viewHeight.toFloat()
                videoRatio = videoWidth / videoHeight.toFloat()

                if (viewRatio > videoRatio) {
                    scaleY = 1F
                    scaleX = 1F / viewRatio * videoRatio
                } else {
                    scaleY = 1F / videoRatio * viewRatio
                    scaleX = 1F
                }
            }

            ScaleType.PostsFitCenter -> {
                viewRatio = viewWidth / viewHeight.toFloat()
                videoRatio = videoWidth / videoHeight.toFloat()
                if (videoRatio <= 1.0f) {
                    scaleY =
                        if (viewRatio > videoRatio) viewRatio / videoRatio else 1.0f //экран шире
                    scaleX =
                        if (viewRatio <= videoRatio) videoRatio / viewRatio else 1.0f //видос шире
                } else {
                    if (viewRatio > videoRatio) {
                        scaleY = 1F
                        scaleX = 1F / viewRatio * videoRatio
                    } else {
                        scaleY = 1F / videoRatio * viewRatio
                        scaleX = 1F
                    }
                }
            }

            ScaleType.FitWidth -> {
                scaleX = 1F
                val pY = viewWidth * (videoHeight / videoWidth.toFloat())
                scaleY = minOf(pY / viewHeight, 1F)
            }

            ScaleType.NoScale -> {
                scaleX = 1F
                scaleY = 1F
            }

            is ScaleType.CustomCrop -> {
                viewRatio = scaleType.width / scaleType.height.toFloat()
                videoRatio = videoWidth / videoHeight.toFloat()

                scaleY = if (viewRatio > videoRatio) viewRatio / videoRatio else 1.0f //экран шире
                scaleX = if (viewRatio <= videoRatio) videoRatio / viewRatio else 1.0f //видос шире
            }
        }
        val matrix = Matrix()
        matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
        return matrix
    }

    fun getLocalDuration(context: Context, uri: Uri): Long {
        return try {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(context, uri)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0
        } catch (e: Exception) {
            e.printStackTrace()
            0
        }
    }

    fun durationOfRemoteVideo(url: String?): Int {
        if (url == null) {
            return -1
        }

        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(url, emptyMap())
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toIntOrNull()
                ?: -1
        }.getOrDefault(-1)
    }
}