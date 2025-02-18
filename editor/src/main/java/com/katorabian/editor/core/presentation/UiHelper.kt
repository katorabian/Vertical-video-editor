package com.katorabian.editor.core.presentation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.View
import android.widget.ImageView
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import com.bumptech.glide.Glide
import com.katorabian.editor.core.helpers.PathUtil

object UiHelper {
    fun View.advVisible(_visibility: Boolean?) {
        visibility = if (_visibility == true) View.VISIBLE
        else if (_visibility == false) View.INVISIBLE
        else View.GONE
    }

    fun View.advAlphaVisible(_visibility: Boolean) {
        alpha = if (_visibility) 1F else 0F
    }

    fun <F : android.app.Activity> ImageView.loadPicWithBaseUrl2(
        fragment: F? = null,
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        @DrawableRes errorPlaceHolderId: Int? = null
    ) {
        val glideBuilder = Glide.with(fragment ?: context).load(url.toString())
        placeHolderId?.let { glideBuilder.placeholder(it) }
        errorPlaceHolderId?.let { glideBuilder.error(it) }
        glideBuilder.into(this)
    }

    fun Drawable.toBitmap(): Bitmap? {
        if (this is BitmapDrawable && bitmap != null) {
            return bitmap
        }
        val bitmap = if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        } else {
            Bitmap.createBitmap(intrinsicWidth, intrinsicHeight, Bitmap.Config.ARGB_8888)
        }
        val canvas = Canvas(bitmap)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        return bitmap
    }

    @ColorInt
    fun getDominantColorByUri(context: Context, imageUri: Uri): Int {
        return kotlin.runCatching {
            val path = PathUtil.sourceFileCopy(context, imageUri)?.absolutePath
            val bitmap = BitmapFactory.decodeFile(path)
            bitmap.getDominantColor()
        }.getOrDefault(Color.WHITE)
    }

    @ColorInt
    fun Bitmap.getDominantColor(): Int {
        val newBitmap = Bitmap.createScaledBitmap(this, 1, 1, true)
        val color = newBitmap.getPixel(0, 0)
        newBitmap.recycle()
        return color
    }

    fun View.toBitmap(width: Int, height: Int): Bitmap {
        val b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        layout(left, top, right, bottom)
        draw(c)
        return b
    }
}