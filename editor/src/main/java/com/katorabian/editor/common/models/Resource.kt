package com.katorabian.editor.common.models

sealed class Resource<T> {
    class Success<T>(val data: T) : Resource<T>()
    class Error<T>(val uiText: UiText = UiText.DynamicString("error")) : Resource<T>()
}

fun <T> Resource<T>.dataOrNull(): T? {
    return when (this) {
        is Resource.Success -> this.data
        is Resource.Error -> null
    }
}