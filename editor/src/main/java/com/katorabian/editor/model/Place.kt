package com.katorabian.editor.model

import android.os.Parcelable
import androidx.annotation.Keep
import kotlinx.parcelize.Parcelize

@Keep
@Parcelize
data class Place(
    val placeName: String?,
    val placeAddress: String?,
    val coordinate: CoordinatePoint?,
    val city: String?,
    val countryCode: String? = null
) : Parcelable

@Keep
@Parcelize
data class CoordinatePoint(
    val latitude: Double?,
    val longitude: Double?
) : Parcelable