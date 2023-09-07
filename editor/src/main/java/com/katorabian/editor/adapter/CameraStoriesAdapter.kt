package com.katorabian.editor.fragment.story_editor.adapter

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.katorabian.editor.core.adapters.AbstractBindingViewHolder
import com.katorabian.editor.core.presentation.UiHelper.advVisible
import com.katorabian.editor.databinding.ItemCameraPageHolderBinding
import com.katorabian.editor.databinding.ItemTextEditorHolderBinding
import com.katorabian.editor.fragment.story_editor.helper.TimeIndicatorCallback
import com.katorabian.editor.fragment.story_editor.CameraFragment.Companion.VIDEO_MAX_DURATION

class CameraStoriesAdapter(
    private val videoTimeCallback: TimeIndicatorCallback,
    private val makePhoto: () -> Unit,
    private val startVideoRecording: (ImageView) -> Unit,
    private val _endVideoRecording: () -> Unit,
    private val goTextStoryEditor: () -> Unit,
): RecyclerView.Adapter<AbstractBindingViewHolder>() {

    internal fun finishPart(binding: ItemCameraPageHolderBinding) {
        _endVideoRecording()
        binding.prIndicator.let { it.progress = it.max }
    }

    override fun getItemViewType(position: Int): Int {
        return position
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AbstractBindingViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TEXT_EDITOR -> TextEditorViewHolder(
                ItemTextEditorHolderBinding.inflate(
                    inflater, parent, false
                )
            )

            else -> CameraStoriesViewHolder(
                ItemCameraPageHolderBinding.inflate(
                    inflater, parent, false
                )
            )
        }
    }

    override fun onBindViewHolder(holder: AbstractBindingViewHolder, position: Int) =
        holder.onBind(position)

    override fun getItemCount(): Int = 3

    inner class CameraStoriesViewHolder(
        private val binding: ItemCameraPageHolderBinding
    ): AbstractBindingViewHolder(binding.root) {
        var videoRecordingActive = false

        override fun onBind(itemPosition: Int) {
            binding.prIndicator.advVisible(
                if (itemPosition == PHOTO_CAMERA) null
                else true
            )

            binding.icLaunchCameraOuter.setOnClickListener {
                when (itemPosition) {
                    PHOTO_CAMERA -> makePhoto()
                    VIDEO_CAMERA -> videoRecording()
                }
            }
            binding.prIndicator.max = videoTimeCallback.maxDuration.toInt()
            videoTimeCallback
                .setOnStartCallback { binding.prIndicator.progress = 0 }
                .setOnEndCallback {
                    finishPart(binding)
                }
                .setOnTickCallback {
                    binding.prIndicator.progress = (it % VIDEO_MAX_DURATION).toInt()
                }
        }

        private fun videoRecording() {
            videoRecordingActive = !videoRecordingActive
            binding.setStateActive(videoRecordingActive)
            if (videoRecordingActive) startVideoRecording(binding.icLaunchCameraInner)
            else _endVideoRecording()
        }
    }

    inner class TextEditorViewHolder(
        private val binding: ItemTextEditorHolderBinding
    ): AbstractBindingViewHolder(binding.root) {
        override fun onBind(itemPosition: Int) {
            binding.root.setOnClickListener { goTextStoryEditor() }
        }
    }

    companion object {
        const val PHOTO_CAMERA = 0
        const val TEXT_EDITOR = 1
        val VIDEO_CAMERA = 2
    }

    fun ItemCameraPageHolderBinding.setStateActive(stateActive: Boolean) {
        icLaunchCameraInner.imageTintList =
            if (stateActive) ColorStateList.valueOf(Color.RED)
            else ColorStateList.valueOf(Color.WHITE)
    }
}