package com.katorabian.editor.core.utils.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import androidx.core.graphics.withSave
import androidx.core.view.drawToBitmap

fun View.drawOn(canvas: Canvas, paint: Paint) {
    val bitmapView = try {
        this.drawToBitmap()
    } catch (_: Exception) {
        return
    }

    canvas.withSave {
        val offsetX = pivotX
        val offsetY = pivotY

        canvas.translate(x, y)
        canvas.scale(scaleX, scaleY, offsetX, offsetY)
        canvas.rotate(rotation, offsetX, offsetY)
        canvas.drawBitmap(
            bitmapView,
            Rect(0, 0, width, height),
            Rect(0, 0, width, height), paint
        )
    }
}