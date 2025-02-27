package com.katorabian.editor.helper

import android.content.Intent
import android.media.MediaMetadataRetriever
import com.katorabian.editor.base.ZERO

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
            val metaAngle = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: ZERO

            if (rotated90degrees(metaAngle)) {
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
            val scaleMultiplier = ONE_FLOAT / greaterSide * MAX_SIDE_COMPRESS_LIMIT

            if (scaleMultiplier < ONE) {
                val rawScaledWidth = (mediaWidth * scaleMultiplier).toInt()
                scaledWidth = rawScaledWidth - rawScaledWidth % EVEN_DIVIDER

                val rawScaledHeight = (mediaHeight * scaleMultiplier).toInt()
                scaledHeight = rawScaledHeight - rawScaledHeight % EVEN_DIVIDER
            }
        }
    }

    private fun rotated90degrees(angle: Int) = angle == DEGREES_90 || angle == DEGREES_270

    companion object {
        private const val MAX_SIDE_COMPRESS_LIMIT = 1080 //в будущем этот параметр можно вынести в аргументы
        private const val DEGREES_90 = 90
        private const val DEGREES_270 = 270
    }
}