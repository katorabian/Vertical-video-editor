package com.katorabian.editor.common.models

import androidx.annotation.StringRes
import com.katorabian.editor.common.R
import com.katorabian.base.EMPTY_STRING
import java.io.IOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException

sealed class UiText {
    data class DynamicString(val value: String) : UiText() {
        override fun toString(): String {
            return value
        }
    }
    data class StringResource(@StringRes val id: Int) : UiText()

    companion object {
        fun unknownError(): UiText {
            return StringResource(R.string.error_unknown)
        }

        fun ioError(): UiText {
            return StringResource(R.string.error_no_connection)
        }

        fun ioErrorServer(): UiText {
            return StringResource(R.string.error_no_connection_server)
        }

        fun httpException(): UiText {
            return StringResource(R.string.error_http)
        }
        fun baseException(): UiText {
            return StringResource(R.string.error_server_again)
        }
        fun fromThrowable(throwable: Throwable?): UiText {
            return when (throwable) {
                is SSLHandshakeException -> {
                    ioErrorServer()
                }

                is SocketTimeoutException -> {
                    ioErrorServer()
                }

                is IOException -> {
                    ioError()
                }

                is editorException.editorHttpException -> {
                    httpException()
                }

                else -> {
                    if (throwable?.message == null) {
                        unknownError()
                    } else {
                        DynamicString(throwable.message ?: EMPTY_STRING)
                    }
                }
            }
        }
    }
}