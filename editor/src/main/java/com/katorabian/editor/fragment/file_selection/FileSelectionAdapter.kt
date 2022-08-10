package com.katorabian.editor.fragment.file_selection

import android.util.Log
import android.view.View
import android.widget.AbsListView
import androidx.camera.view.PreviewView
import androidx.core.view.isVisible
import androidx.viewbinding.ViewBinding
import com.chad.library.adapter.base.BaseMultiItemQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.katorabian.editor.common.extensions.loadOnlyUri
import com.katorabian.editor.base.EMPTY_STRING
import com.katorabian.photoeditor.player.PlayerManager
import com.katorabian.editor.model.ItemFileSelectionUi
import com.katorabian.editor.model.VideoMedia
import com.katorabian.editor.R
import com.katorabian.editor.databinding.ItemCameraPreviewBinding
import com.katorabian.editor.databinding.ItemFileSelectionBinding
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FileSelectionAdapter(
    private val outerScope: CoroutineScope,
    private val playerManager: PlayerManager,
    private val onInitCamera: (PreviewView) -> Unit,
    private val actionSelect: (ItemFileSelectionUi) -> Unit
) : BaseMultiItemQuickAdapter<ItemFileSelectionUi, FileSelectionAdapter.FileSelectionViewHolder>() {

    init {
        addItemType(ItemFileSelectionUi.CAMERA_HOLDER, R.layout.item_camera_preview)
        addItemType(ItemFileSelectionUi.FILE_HOLDER, R.layout.item_file_selection)
    }

    override fun convert(holder: FileSelectionViewHolder, item: ItemFileSelectionUi) {
        when (holder.itemViewType) {
            ItemFileSelectionUi.CAMERA_HOLDER -> holder.bindCameraPreview()
            ItemFileSelectionUi.FILE_HOLDER -> holder.bindMediaContent(item)
        }
        holder.itemView.setOnClickListener { actionSelect(item) }
    }

    override fun onViewRecycled(holder: FileSelectionViewHolder) {
        super.onViewRecycled(holder)
        holder.onViewRecycled()
    }

    inner class FileSelectionViewHolder(view: View) : BaseViewHolder(view) {
        private var binding: ViewBinding? = null
        var job: Job? = null

        private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
            Log.e(
                "FileSelectionAdapter error",
                null,
                throwable
            )
        }

        fun bindCameraPreview() {
            binding = ItemCameraPreviewBinding.bind(itemView).apply {
                onInitCamera(viewFinder)
            }
        }

        fun bindMediaContent(item: ItemFileSelectionUi) {
            binding = ItemFileSelectionBinding.bind(itemView).apply {
                job?.cancel()
                job = null
                playerManager.free(tvItemPostProfile)

                ivItemPostProfile.loadOnlyUri(
                    item.mediaContent?.uri.toString(),
                    com.katorabian.editor.R.drawable.super_placeholder
                )
                val isVideoMedia = item.mediaContent is VideoMedia
                val contentUri = item.mediaContent?.uri.toString()
                if (isVideoMedia && contentUri.isNotEmpty()) {
                    job = outerScope.launch(Dispatchers.IO + coroutineExceptionHandler) {
                        // ждем пока скролл остановится после этого запускаем загрузку видео
                        while (recyclerView.scrollState != AbsListView.OnScrollListener.SCROLL_STATE_IDLE) {
                            delay(TIMEOUT_START_VIDEO)
                        }
                        withContext(Dispatchers.Main) {
                            playerManager.bindTextureViewWithVideo(
                                tvItemPostProfile,
                                contentUri,
                            )
                        }
                    }
                }
                tvDuration.text =
                    if (isVideoMedia && contentUri.isNotEmpty())
                        (item.mediaContent as? VideoMedia)?.getDurationVideoString()
                    else
                        EMPTY_STRING

            }
        }

        fun onViewRecycled() {
            when (binding) {
                is ItemCameraPreviewBinding -> viewRecycledCamera()
                is ItemFileSelectionBinding -> (binding as? ItemFileSelectionBinding)?.viewRecycledMedia()
            }
        }

        private fun viewRecycledCamera() {
            binding = null
        }

        private fun ItemFileSelectionBinding.viewRecycledMedia() {
            job?.cancel()
            job = null
            ivItemPostProfile.setImageDrawable(null)
            playerManager.free(tvItemPostProfile)
            tvItemPostProfile.isVisible = false
            binding = null
        }
    }

    companion object {
        const val TIMEOUT_START_VIDEO = 1500L
    }
}