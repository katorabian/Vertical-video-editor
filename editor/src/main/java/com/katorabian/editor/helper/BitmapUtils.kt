package com.katorabian.editor.helper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.children
import com.katorabian.editor.core.SUFFIX_TEMP
import com.katorabian.editor.core.helpers.BitmapHelper.toByteArray
import com.katorabian.editor.core.utils.ui.drawOn
import com.katorabian.editor.R
import com.katorabian.photoeditor.PhotoEditorView
import java.io.File

fun PhotoEditorView.drawWithoutWidget(bitmap: Bitmap, paint: Paint) {
    val canvas = Canvas(bitmap)

    val mainImage = findViewById<ImageView>(com.katorabian.photoeditor.R.id.imgPhotoEditorImage)
    if (mainImage != null) {
        (mainImage.parent?.parent as ViewGroup).drawOn(canvas, paint)
    }

    children.filter { child -> child.id == com.katorabian.photoeditor.R.id.view_photo_editor_text }
        .map { child -> child.findViewById<TextView>(com.katorabian.photoeditor.R.id.tvPhotoEditorText) }
        .forEach { (it.parent?.parent as ViewGroup).drawOn(canvas, paint) }
}

fun PhotoEditorView.drawWithWidget(bitmap: Bitmap, paint: Paint) {
    val canvas = Canvas(bitmap)

    val mainImage = findViewById<ImageView>(com.katorabian.photoeditor.R.id.imgPhotoEditorImage)
    if (mainImage != null) {
        (mainImage.parent?.parent as ViewGroup).drawOn(canvas, paint)
    }

    children.filter { child ->
        child.id == com.katorabian.photoeditor.R.id.view_photo_editor_text || child.id == com.katorabian.photoeditor.R.id.item_story_hashtag_sticker
                || child.id == com.katorabian.photoeditor.R.id.item_story_tag_sticker
    }.map { child ->
        child.findViewById<TextView>(com.katorabian.photoeditor.R.id.tvPhotoEditorText)
    }.forEach { (it.parent?.parent as ViewGroup).drawOn(canvas, paint) }

    children.filter { child ->
        child.id == R.id.item_story_location_sticker
    }.forEach { it.drawOn(canvas, paint) }

    children.filter { child ->
        child.id == R.id.announce_sticker
    }.forEach { it.drawOn(canvas, paint) }

    children.filter { child ->
        child.id == R.id.post_sticker
    }.forEach { it.drawOn(canvas, paint) }
}

public fun Bitmap.toFile(context: Context, fileName: String): File {
    val file = File(context.filesDir?.path + SUFFIX_TEMP, fileName).apply {
        parentFile?.mkdirs()
        deleteOnExit()
    }
    file.writeBytes(this.toByteArray())
    return file
}