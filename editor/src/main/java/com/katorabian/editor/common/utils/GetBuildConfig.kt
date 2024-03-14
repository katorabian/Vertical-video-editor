package com.katorabian.editor.common.utils

interface GetBuildConfig {
    val isRelease: Boolean

    fun isQA(): Boolean
    fun isDebug(): Boolean
    fun getVersion(): String
    fun getApplicationId(): String
    fun isRedesign(): Boolean
}