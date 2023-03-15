package com.katorabian.editor.fragment.story_editor.file_selection

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView.OnScrollListener.SCROLL_STATE_IDLE
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.katorabian.editor.common.extensions.*
import com.katorabian.editor.R
import com.katorabian.editor.common.utils.other.PermissionsExtensions.requestStorageAndVideoCameraPermission
import com.katorabian.photoeditor.player.PlayerManagerForPreviewLocal
import com.katorabian.editor.databinding.FragmentFileSelectionBinding
import com.katorabian.editor.model.model.ItemFileSelectionUi
import com.katorabian.editor.model.model.PhotoMedia
import com.katorabian.editor.model.model.VideoMedia
import com.katorabian.editor.fragment.story_editor.PopupFolderSelectFragment
import org.koin.androidx.viewmodel.ext.android.viewModel


class FileSelectionFragment : Fragment() {
    private val playerManager by lazy { PlayerManagerForPreviewLocal() }

    private val viewModel: FileSelectionViewModel by viewModel()

    private var _binding: FragmentFileSelectionBinding? = null
    private val binding get() = checkNotNull(_binding)

    private val adapter: FileSelectionAdapter by lazy {
        FileSelectionAdapter(
            playerManager,
            ::initCamera,
            ::onItemClick
        )
    }

    private fun initCamera(previewView: PreviewView) {
        val context = context ?: return
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder()
                .build()
            preview.setSurfaceProvider(previewView.surfaceProvider)
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    viewLifecycleOwner, cameraSelector, preview
                )
            } catch (exc: Exception) {
                showToast(R.string.error_camera)
            }

        }, ContextCompat.getMainExecutor(context))
    }

    private fun onItemClick(mediaContent: ItemFileSelectionUi) {
        when (mediaContent.mediaContent) {
            null -> {
                popBackStack()
            }

            is VideoMedia -> {
                safeNavigate(
                    FileSelectionFragmentDirections.actionStorySelectionFragmentToVideoStoryEditorFragment(
                        mediaContent.mediaContent as VideoMedia
                    )
                )
            }

            is PhotoMedia -> {
                safeNavigate(
                    FileSelectionFragmentDirections.actionStorySelectionFragmentToImageStoryEditorFragment(
                        mediaContent.mediaContent as PhotoMedia
                    )
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycle.addObserver(playerManager)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentFileSelectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.navigateUp.setOnClickListener { findNavController().popBackStack() }

        requestStorageAndVideoCameraPermission(
            success = {
                bindCameraCaller()
            },
            failed = {
                showToast(getString(R.string.error_permission))
                findNavController().popBackStack()
            }
        )

        binding.spinner.setOnClickListener {
            showAllFolder()
        }
        binding.networkState.btnRetry.setOnClickListener {
            viewModel.queryMedia()
        }

        collectUiState(viewModel.viewState, ::updateScreenState)
        collectResultNavigation(
            PopupFolderSelectFragment::class.java,
            viewModel::onPopupFolderSelectFragment
        )
    }

    private fun showAllFolder() {
        safeNavigate(FileSelectionFragmentDirections.actionStorySelectionFragmentToPopupFolderSelectFragment())
    }

    private fun updateScreenState(viewState: FileSelectionViewState) {
        binding.spinnerStorage.text = run {
            val context = requireContext()
            when {
                viewState.folder.name == null -> context.getString(R.string.root)
                viewState.folder.isBaseFolder() -> context.getString(R.string.gallery)
                else -> viewState.folder.name.toString()
            }
        }
        binding.networkState.progress.isVisible = viewState.isLoading
        binding.networkState.containerErrorState.isVisible = viewState.isError

        adapter.setNewInstance(
            LIST_ITEM_FIRST_CAMERA.plus(viewState.mediaList.map {
                ItemFileSelectionUi(it)
            })
                .toMutableList()
        )
    }

    private fun bindCameraCaller() {
        binding.rvLocalMedia.adapter = adapter
        binding.rvLocalMedia.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            var stateScrolling = false
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                when (newState) {
                    SCROLL_STATE_IDLE -> {
                        if (stateScrolling) {
                            stateScrolling = false
                            playerManager.onResume()
                        }
                    }
                    else -> {
                        stateScrolling = true
                        playerManager.onPause()
                    }
                }
            }
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        playerManager.recycle()
        binding.rvLocalMedia.adapter = null
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycle.removeObserver(playerManager)
    }

    companion object {
        private val LIST_ITEM_FIRST_CAMERA =
            listOf(ItemFileSelectionUi(null, type = ItemFileSelectionUi.CAMERA_HOLDER))
    }
}