package com.katorabian.editor.meta

import android.os.Build
import android.os.LocaleList
import android.os.Parcelable
import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize
import java.util.Date

@Keep
@Parcelize
data class EditorMetaBaseDto(
    val createdDateTime: String = Date().toString(),
    val createdDevice: String = "${Build.MODEL} SDK: ${Build.VERSION.SDK_INT}",
    val createdRegion: String = LocaleList.getDefault().get(0).language
) : Parcelable

@Keep
@Parcelize
data class EditorMetaDataDto(
    val _id: String? = null,
    val frame: FrameDto? = null,
    val location: LocationDto? = null,
    val style: StyleDto? = null,
    val text: TextDto? = null,
    val url: String? = null
) : Parcelable {
    @Keep
    @Parcelize
    data class TextDto(
        @SerializedName("font-size") val fontSize: Int,
        @SerializedName("text") val text: String,
        @SerializedName("text-color") val textColor: String,
        @SerializedName("style") val style: String?
    ) : Parcelable

    @Keep
    @Parcelize
    data class LocationDto(
        val lat: Double? = 0.0,
        val lon: Double? = 0.0
    ) : Parcelable

    @Keep
    @Parcelize
    data class StyleDto(
        @SerializedName("background-color") val backgroundColor: String,
        @SerializedName("corner-radius") val cornerRadius: Int
    ) : Parcelable

    @Keep
    @Parcelize
    data class FrameDto(
        @SerializedName("scale") val scale: Float,
        @SerializedName("centerX") val centerX: Float,
        @SerializedName("centerY") val centerY: Float,
        val rotation: Float,
        val pivotX: Float,
        val pivotY: Float,
        val targetId: String? = null
    ) : Parcelable
}

@Keep
@Parcelize
open class EditorMetaItemDto(
    val widget: WidjetDto? = null,
    val data: EditorMetaDataDto = EditorMetaDataDto(),
    @SerializedName("_id") val id: String? = null,
    val url: String? = null,
    val location: EditorMetaDataDto.LocationDto? = null,
    val text: EditorMetaDataDto.TextDto? = null,
    val style: EditorMetaDataDto.StyleDto? = null,
    val frame: EditorMetaDataDto.FrameDto? = null
) : Parcelable {
    @Keep
    @Parcelize
    enum class WidjetDto : Parcelable {
        LOCATION, USERPOST, ANNOUNCE, STORY, TAG, HASHTAG, IMAGE, VIDEO
    }
}

@Keep
@Parcelize
data class EditorMetaGeneralDto(
    val items: List<EditorMetaItemDto> = listOf(),
    val meta: EditorMetaBaseDto = EditorMetaBaseDto(),
    val version: String = "1.0.2"
) : Parcelable