package com.katorabian.editor.helper

import android.content.Intent
import android.media.MediaMetadataRetriever
import com.katorabian.base.EMPTY_STRING
import com.katorabian.base.ZERO
import com.katorabian.editor.FFmpegVideoCompressorServiceManager
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sqrt

internal class VideoCompressorCalculations {

    var scaledWidth: Int = ZERO
        private set
    var scaledHeight: Int = ZERO
        private set

    fun extractValues(intent: Intent) {
        val srcFilePath = intent.getStringExtra(SRC_FILE_PATH_KEY)

        val retriever = MediaMetadataRetriever()
        var mediaWidth: Int = 0
        var mediaHeight: Int = 0

        try {
            retriever.setDataSource(srcFilePath)
            mediaWidth = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt()?: ZERO
            mediaHeight = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt()?: ZERO

            val metaAngle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (metaAngle == 90 || metaAngle == 270) {
                mediaWidth = mediaHeight.also {
                    mediaHeight = mediaWidth
                }
            }
        } finally {
            retriever.release()
        }

        if (mediaWidth != ZERO && mediaHeight != ZERO) {
            // множитель для определния во сколько раз сжимать ширину и высоту
            val greaterSide = maxOf(mediaWidth, mediaHeight)
            val scaleMultiplier = ONE_FLOAT / greaterSide * 1080

            if (scaleMultiplier < 1) {
                val rawScaledWidth = (mediaWidth * scaleMultiplier).toInt()
                scaledWidth = rawScaledWidth - rawScaledWidth % EVEN_DIVIDER

                val rawScaledHeight = (mediaHeight * scaleMultiplier).toInt()
                scaledHeight = rawScaledHeight - rawScaledHeight % EVEN_DIVIDER
            }
        }
    }
}