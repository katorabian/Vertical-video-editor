package com.katorabian.photoeditor.player.models

sealed class ScaleType {
    object CenterCrop: ScaleType()
    object FitCenter: ScaleType()
    object PostsFitCenter: ScaleType()
    object FitWidth: ScaleType()
    object NoScale: ScaleType()
    data class CustomCrop(val width: Int, val height: Int): ScaleType()
}