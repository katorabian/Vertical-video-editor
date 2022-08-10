package com.katorabian.editor.core.presentation.component.media_selector.adapter

import android.content.Context
import android.net.Uri
import android.os.Parcelable
import androidx.annotation.Keep
import com.katorabian.editor.R
import com.katorabian.editor.base.EMPTY_STRING
import kotlinx.parcelize.Parcelize

@Parcelize
@Keep
data class Folder(
    val id: String?,
    var name: String? = null,
    var firstFileUri: Uri = Uri.EMPTY
) : Parcelable {

    fun nameFormatted(context: Context) = when {
        name == null -> context.getString(R.string.root)
        isBaseFolder() -> context.getString(R.string.gallery)
        else -> name.toString()
    }

    fun isBaseFolder(): Boolean {
        return name == BASE_FOLDER.name
    }

    companion object {
        val BASE_FOLDER = Folder(EMPTY_STRING).apply { name = GALLERY }
        private const val GALLERY = "GALLERYGALLERYGALLERYGALLERYGALLERYGALLERY"
    }
}