package com.katorabian.editor.model

import android.net.Uri
import android.os.Parcelable
import androidx.annotation.Keep
import com.katorabian.editor.base.DOT
import com.katorabian.editor.base.EMPTY_STRING
import com.katorabian.editor.base.NOT_FOUND
import com.katorabian.editor.base.SLASH
import com.katorabian.editor.base.ZERO
import com.katorabian.editor.base.ZERO_LONG
import kotlinx.parcelize.Parcelize

@Keep
@Parcelize
sealed class MediaContent(
    open val id: Long,
    open val uri: Uri,
    open val name: String,
    open val size: Int,
    open val date: String,
    open val mimeType: String,
    open val width: Int,
    open val height: Int
) : Parcelable {
    val path: String get() = uri.path.toString()
    val fileName: String get() = path.split(SLASH).last().let { name ->
        if (name.contains(Regex("(\\.\\S{2,6})$"))) name
        else name.split(DOT).first() + DOT + mimeType.split(SLASH).last()
    }
}

@Keep
@Parcelize
object EmptyContent : MediaContent(
    ZERO_LONG, Uri.EMPTY, EMPTY_STRING, ZERO, EMPTY_STRING, EMPTY_STRING, ZERO, ZERO
)

@Keep
@Parcelize
data class VideoMedia(
    override val id: Long,
    override val uri: Uri,
    override val name: String,
    override val size: Int,
    override val date: String,
    override val mimeType: String,
    override val width: Int = NOT_FOUND,
    override val height: Int = NOT_FOUND,
    val duration: Int
) : MediaContent(id, uri, name, size, date, mimeType, width, height) {
    fun getDurationVideoString(): String? {
        if (uri.toString() == EMPTY_STRING) return null
        return kotlin.runCatching {
            (duration / 60000).toString().padStart(2, '0') + ":" + ((duration / 1000) % 60).toString()
                .padStart(2, '0')
        }.getOrDefault(EMPTY_STRING)
    }
}

@Keep
@Parcelize
data class PhotoMedia(
    override val id: Long,
    override val uri: Uri,
    override val name: String,
    override val size: Int,
    override val date: String,
    override val mimeType: String,
    override val width: Int = NOT_FOUND,
    override val height: Int = NOT_FOUND
) : MediaContent(id, uri, name, size, date, mimeType, width, height)