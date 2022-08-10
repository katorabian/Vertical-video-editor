package com.katorabian.editor.core.helpers

import android.graphics.Bitmap
import android.graphics.Matrix
import java.io.ByteArrayOutputStream

object BitmapHelper {
    fun Bitmap.rotate(deg: Float): Bitmap {
        val matrix = Matrix()
        matrix.postRotate(deg)
        return Bitmap.createBitmap(
            this,
            0,
            0,
            this.width,
            this.height,
            matrix,
            true
        )
    }

    fun Bitmap.toByteArray(quality: Int = 100): ByteArray {
        return ByteArrayOutputStream().use { bos ->
            this.compress(Bitmap.CompressFormat.JPEG, quality, bos)
            bos.toByteArray()
        }
    }
}