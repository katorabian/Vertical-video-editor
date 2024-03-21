package com.katorabian.editor.fragment.file_selection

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
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.katorabian.editor.common.extensions.collectResultNavigation
import com.katorabian.editor.common.extensions.collectUiState
import com.katorabian.editor.common.extensions.popBackStack
import com.katorabian.editor.common.extensions.showToast
import com.katorabian.base.DOT
import com.katorabian.base.FILE_LIMIT_SIZE
import com.katorabian.base.IMAGE_EXT
import com.katorabian.base.SUPPORTED_VIDEO_EXT
import com.katorabian.editor.core.helpers.PathUtil
import com.katorabian.photoeditor.player.PlayerManagerForPreviewLocal
import com.katorabian.editor.core.presentation.appbar.appBarController
import com.katorabian.editor.core.utils.other.PermissionsExtensions
import com.katorabian.editor.core.utils.other.PermissionsExtensions.createMaterialAlertDialogBuilderWithMoreOptions
import com.katorabian.editor.core.utils.other.PermissionsExtensions.requestStorageAndVideoCameraPermission
import com.katorabian.editor.model.model.ItemFileSelectionUi
import com.katorabian.editor.model.model.PhotoMedia
import com.katorabian.editor.model.model.VideoMedia
import com.katorabian.editor.databinding.FragmentFileSelectionBinding
import com.katorabian.editor.fragment.folder_selection.PopupFolderSelectFragment
import org.koin.androidx.viewmodel.ext.android.viewModel
import com.katorabian.editor.core.R as CoreR

class FileSelectionFragment : Fragment() {
    private val playerManager by lazy { PlayerManagerForPreviewLocal() }

    private var goneToSettings: Boolean = false

    private val viewModel: FileSelectionViewModel by viewModel()

    private var _binding: FragmentFileSelectionBinding? = null
    private val binding get() = checkNotNull(_binding)

    private val adapter: FileSelectionAdapter by lazy {
        FileSelectionAdapter(
            viewLifecycleOwner.lifecycleScope, playerManager, ::initCamera, ::onItemClick
        )
    }

    private fun initCamera(previewView: PreviewView) {
        val context = context ?: return
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(previewView.surfaceProvider)
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    viewLifecycleOwner, cameraSelector, preview
                )
            } catch (exc: Exception) {
                showToast(CoreR.string.error_camera)
            }

        }, ContextCompat.getMainExecutor(context))
    }

    private fun onItemClick(mediaContent: ItemFileSelectionUi) {
        val contentExt = mediaContent.mediaContent?.let define@{ media ->
            val mimeType = media.mimeType.takeIf { it.isNotEmpty() }
                ?: context?.let { ctx -> PathUtil.extractMimeType(ctx, media.uri) }

            val ext = mimeType?.let {
                PathUtil.extensionFromMimeType(mimeType)
            } ?: media.name.substringAfterLast(DOT)

            return@define ext
        }

        val isSupportedMediaFormat = contentExt in SUPPORTED_VIDEO_EXT || contentExt in IMAGE_EXT
        if (mediaContent.mediaContent != null && !isSupportedMediaFormat) {
            showToast(CoreR.string.unsupported_media_format)
            return
        }
        val size = mediaContent.mediaContent?.size
        if (size != null && size > FILE_LIMIT_SIZE) {
            showToast(CoreR.string.error_file_too_large)
            return
        }

        when (mediaContent.mediaContent) {
            null -> {
                popBackStack()
            }

            is VideoMedia -> {
                viewModel.fileSelectionToVideoStoryEditor(this, mediaContent.mediaContent)
            }

            is PhotoMedia -> {
                viewModel.fileSelectionToImageStoryEditor(this, mediaContent.mediaContent)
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
        appBarController()?.hideAppBar()
        updatePaddingsForHost()

        binding.navigateUp.setOnClickListener { findNavController().popBackStack() }

        requestStorageAndVideoCameraPermission(
            success = ::onPermissionReceived, partial = {
                context?.let {
                    if (PermissionsExtensions.checkStoragePermissionGranted(it) && PermissionsExtensions.checkPhotoCameraPermissionGranted(
                            it
                        )
                    ) onPermissionReceived()
                    else showPermissionDialog()
                } ?: onPermissionDenied()
            }, failed = ::onPermissionDenied
        )

        binding.spinner.setOnClickListener {
            showAllFolder()
        }
        binding.networkState.btnRetry.setOnClickListener {
            viewModel.queryMedia()
        }

        collectUiState(viewModel.viewState, ::updateScreenState)
        collectResultNavigation(
            PopupFolderSelectFragment::class.java, viewModel::onPopupFolderSelectFragment
        )
    }

    private fun updatePaddingsForHost() {
        val paddingVertical = resources.getDimensionPixelOffset(CoreR.dimen.dp_16)
        binding.root.updatePadding(top = paddingVertical, bottom = paddingVertical)
        binding.root.clipChildren = false
        binding.root.clipToPadding = false
    }

    private fun showPermissionDialog() {
        createMaterialAlertDialogBuilderWithMoreOptions(appId = viewModel.getApplicationId(),
            messageId = CoreR.string.information_disable_storage_picking,
            actionForNegative = {
                showToast(CoreR.string.error_permission)
                findNavController().popBackStack()
            },
            additionalForPositive = { goneToSettings = true })
    }

    private fun onPermissionDenied() {
        showToast(CoreR.string.error_permission)
        findNavController().popBackStack()
    }

    private fun onPermissionReceived() {
        bindCameraCaller()
    }

    private fun showAllFolder() {
        viewModel.fileSelectionToAllFolders(this)
    }

    private fun updateScreenState(viewState: FileSelectionViewState) {
        binding.spinnerStorage.text = run {
            val context = requireContext()
            when {
                viewState.folder.name == null -> context.getString(CoreR.string.root)
                viewState.folder.isBaseFolder() -> context.getString(CoreR.string.gallery)
                else -> viewState.folder.name.toString()
            }
        }
        binding.networkState.progress.isVisible = viewState.isLoading
        binding.networkState.containerErrorState.isVisible = viewState.isError

        adapter.setNewInstance(
            LIST_ITEM_FIRST_CAMERA.plus(viewState.mediaList.map {
                ItemFileSelectionUi(it)
            }).toMutableList()
        )
    }

    private fun bindCameraCaller() {
        binding.rvLocalMedia.adapter = adapter
        binding.rvLocalMedia.setHasFixedSize(true)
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

    override fun onResume() {
        super.onResume()
        if (goneToSettings) {
            goneToSettings = false

            context?.let {
                if (PermissionsExtensions.checkStoragePermissionGranted(it) && PermissionsExtensions.checkPhotoCameraPermissionGranted(
                        it
                    )
                ) onPermissionReceived()
                else showPermissionDialog()
            } ?: onPermissionDenied()
        }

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