package com.katorabian.editor.core.presentation.appbar

import androidx.fragment.app.Fragment

interface AppBarController {
    fun hideAppBar()
    fun showAppBar()
}

fun Fragment.appBarController(): AppBarController? {
    return activity as? AppBarController
}