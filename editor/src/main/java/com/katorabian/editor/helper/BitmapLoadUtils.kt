package com.katorabian.editor.helper

/**
 * Created by Oleksii Shliama (https://github.com/shliama).
 */
object BitmapLoadUtils {
    fun exifToDegrees(exifOrientation: Int): Int {
        val rotation: Int = when (exifOrientation) {
            ORIENTATION_ROTATE_90, ORIENTATION_TRANSPOSE -> 90
            ORIENTATION_ROTATE_180, ORIENTATION_FLIP_VERTICAL -> 180
            ORIENTATION_ROTATE_270, ORIENTATION_TRANSVERSE -> 270
            else -> 0
        }
        return rotation
    }

    // Constants used for the Orientation Exif tag.
    const val ORIENTATION_UNDEFINED = 0
    const val ORIENTATION_NORMAL = 1

    /**
     * Indicates the image is left right reversed mirror.
     */
    const val ORIENTATION_FLIP_HORIZONTAL = 2

    /**
     * Indicates the image is rotated by 180 degree clockwise.
     */
    const val ORIENTATION_ROTATE_180 = 3

    /**
     * Indicates the image is upside down mirror, it can also be represented by flip
     * horizontally firstly and rotate 180 degree clockwise.
     */
    const val ORIENTATION_FLIP_VERTICAL = 4

    /**
     * Indicates the image is flipped about top-left <--> bottom-right axis, it can also be
     * represented by flip horizontally firstly and rotate 270 degree clockwise.
     */
    const val ORIENTATION_TRANSPOSE = 5

    /**
     * Indicates the image is rotated by 90 degree clockwise.
     */
    const val ORIENTATION_ROTATE_90 = 6

    /**
     * Indicates the image is flipped about top-right <--> bottom-left axis, it can also be
     * represented by flip horizontally firstly and rotate 90 degree clockwise.
     */
    const val ORIENTATION_TRANSVERSE = 7

    /**
     * Indicates the image is rotated by 270 degree clockwise.
     */
    const val ORIENTATION_ROTATE_270 = 8
}