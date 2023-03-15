package com.katorabian.editor.common.extensions

import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target

fun View.toggleVisibility(isVisible: Boolean) {
    this.isVisible = isVisible
}

fun ImageView.loadOnlyUri(
    uri: String?,
    placeHolderId: Int? = null,
    errorHolderId: Int? = null
) {
    var glideBuilder = Glide.with(this).load(uri)
    placeHolderId?.let { glideBuilder = glideBuilder.placeholder(it) }
    errorHolderId?.let { glideBuilder = glideBuilder.error(it) }
    glideBuilder.into(this)
}

fun RequestBuilder<Drawable>.addDrawableListener(
    onSuccess: (resource: Drawable?, dataSource: DataSource?) -> Unit = { _, _ -> },
    onFailure: (Exception?) -> Unit = {}
) = addListener(object : RequestListener<Drawable?> {
    override fun onResourceReady(
        resource: Drawable?,
        model: Any?,
        target: Target<Drawable?>?,
        dataSource: DataSource?,
        isFirstResource: Boolean
    ): Boolean {
        onSuccess(resource, dataSource)
        return false
    }

    override fun onLoadFailed(
        e: GlideException?,
        model: Any?,
        target: Target<Drawable?>?,
        isFirstResource: Boolean
    ): Boolean {
        onFailure(e)
        return false
    }
})