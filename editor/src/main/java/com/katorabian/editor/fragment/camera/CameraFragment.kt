package com.katorabian.editor.fragment.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCapture.ERROR_FILE_IO
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback
import com.google.android.material.tabs.TabLayoutMediator
import com.katorabian.editor.common.extensions.popBackStack
import com.katorabian.editor.common.extensions.showToast
import com.katorabian.editor.common.extensions.toggleVisibility
import com.katorabian.editor.common.models.UiText
import com.katorabian.editor.base.EMPTY_STRING
import com.katorabian.editor.base.FILENAME_FORMAT
import com.katorabian.editor.base.MIMETYPE_IMAGE_JPG
import com.katorabian.editor.base.MIMETYPE_VIDEO_MP4
import com.katorabian.editor.base.VIDEO_MP4_EXT
import com.katorabian.editor.base.ZERO
import com.katorabian.editor.base.ZERO_LONG
import com.katorabian.editor.core.presentation.appbar.appBarController
import com.katorabian.editor.core.presentation.component.media_selector.adapter.Folder
import com.katorabian.editor.core.utils.other.Logger.loge
import com.katorabian.editor.core.utils.other.PermissionsExtensions
import com.katorabian.editor.core.utils.other.PermissionsExtensions.createMaterialAlertDialogBuilderWithMoreOptions
import com.katorabian.editor.core.utils.other.PermissionsExtensions.createMultiplePermissionsLauncher
import com.katorabian.editor.core.utils.other.PermissionsExtensions.requestStorageAndVideoCameraPermission
import com.katorabian.editor.model.PhotoMedia
import com.katorabian.editor.model.VideoMedia
import com.katorabian.editor.databinding.FragmentCameraBinding
import com.katorabian.editor.adapter.CameraStoriesAdapter
import com.katorabian.editor.helper.TimeIndicatorCallback
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import com.katorabian.editor.R as CoreR

class CameraFragment : Fragment() {

    private var goneToSettings: Boolean = false
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null

    private val folder by lazy { Folder.BASE_FOLDER }
    private var modeCamera = CameraSelector.DEFAULT_BACK_CAMERA
    private var lastCameraMediaType = CameraMediaType.UNDEFINED
    private var separateCameraUseCases = AtomicBoolean(false)
    private var camera: Camera? = null

    private val viewModel by viewModel<CameraViewModel>()

    private var _binding: FragmentCameraBinding? = null
    private val binding get() = checkNotNull(_binding)

    private val audioCallerLauncher = createMultiplePermissionsLauncher(
        success = {},
        failed = ::showAudioPermissionDialog,
        unregisterOnLaunched = false
    )


    private val videoTimerCallback by lazy { TimeIndicatorCallback(VIDEO_MAX_DURATION) }
    private val adapter by lazy {
        CameraStoriesAdapter(
            videoTimerCallback,
            ::takePhotoDelegate,
            ::startRecording,
            ::endRecording,
            ::goTextStoryEditor
        )
    }

    private var onPageChangeCallback: OnPageChangeCallback? = null

    private val tabConfigurationStrategy by lazy {
        TabLayoutMediator.TabConfigurationStrategy { tab, position ->
            tab.text = when (position) {
                CameraStoriesAdapter.PHOTO_CAMERA -> getString(CoreR.string.photo)
                CameraStoriesAdapter.TEXT_EDITOR -> getString(CoreR.string.text_adjective)
                else -> getString(CoreR.string.video)
            }
        }
    }

    private var tabLayoutMediator: TabLayoutMediator? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCameraBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        appBarController()?.hideAppBar()
        updatePaddingsForHost()
        setUpClickListeners()

        requestStorageAndVideoCameraPermission(
            success = ::onPermissionReceived,
            failed = ::checkOrRequestPermissionsAgain
        )
        bindViewPager()
    }

    private fun setUpClickListeners() {
        with(binding) {
            navigateUp.setOnClickListener { findNavController().popBackStack() }
            ivFlash.setOnClickListener { setFlashOnOff() }
            icModeCamera.setOnClickListener {
                modeCamera = if (modeCamera == CameraSelector.DEFAULT_BACK_CAMERA)
                    CameraSelector.DEFAULT_FRONT_CAMERA
                else
                    CameraSelector.DEFAULT_BACK_CAMERA
                startCamera(modeCamera, lastCameraMediaType)
            }
            ivGoGallery.setOnClickListener {
                viewModel.goStorySelection(this@CameraFragment)
            }
        }
    }

    private fun setFlashOnOff(forceOff: Boolean = false) {
        val shouldTurnOff = forceOff || camera?.cameraInfo?.torchState?.value == TorchState.ON

        camera?.cameraControl?.enableTorch(!shouldTurnOff)

        binding.ivFlash.setImageResource(
            if (shouldTurnOff) CoreR.drawable.discover_flash_off else CoreR.drawable.discover_flash_on
        )
    }

    private fun updatePaddingsForHost() {
        val paddingVertical = resources.getDimensionPixelOffset(CoreR.dimen.dp_16)
        binding.root.updatePadding(top = paddingVertical, bottom = paddingVertical)
        binding.root.clipChildren = false
        binding.root.clipToPadding = false
    }

    private fun onPermissionReceived() = startCamera(modeCamera, lastCameraMediaType)
    private fun checkOrRequestPermissionsAgain() {
        context?.let {
            val storageGranted = PermissionsExtensions.checkStoragePermissionGranted(it)
            val cameraGranted = PermissionsExtensions.checkPhotoCameraPermissionGranted(it)
            if (storageGranted && cameraGranted)
                onPermissionReceived()
            else {
                showGeneralPermissionDialog(
                    if (!cameraGranted && !storageGranted)
                        PermissionsExtensions.RequiredPermission.STORAGE_AND_CAMERA
                    else if (!cameraGranted)
                        PermissionsExtensions.RequiredPermission.CAMERA
                    else
                        PermissionsExtensions.RequiredPermission.STORAGE
                )
            }
        } ?: onPermissionDenied()
    }

    private fun onPermissionDenied() {
        showToast(CoreR.string.error_permission)
        findNavController().popBackStack()
    }

    private fun showGeneralPermissionDialog(required: PermissionsExtensions.RequiredPermission) {
        val messageId = when (required) {
            PermissionsExtensions.RequiredPermission.CAMERA ->
                CoreR.string.information_disable_camera

            PermissionsExtensions.RequiredPermission.STORAGE ->
                CoreR.string.information_disable_storage_picking

            else ->
                CoreR.string.information_disable_storage_and_camera
        }
        createMaterialAlertDialogBuilderWithMoreOptions(
            appId = viewModel.getApplicationId(),
            messageId = messageId,
            actionForNegative = ::onPermissionDenied,
            additionalForPositive = { goneToSettings = true },
            negativeButtonText = getString(CoreR.string.to_previous_screen)
        )
    }

    private fun showAudioPermissionDialog() {
        createMaterialAlertDialogBuilderWithMoreOptions(
            appId = viewModel.getApplicationId(),
            messageId = CoreR.string.information_disable_audiotracking,
            actionForNegative = {},
            additionalForPositive = { goneToSettings = true }
        )
    }

    override fun onResume() {
        super.onResume()
        if (goneToSettings) {
            goneToSettings = false
            checkOrRequestPermissionsAgain()
        }

        if (onPageChangeCallback == null) onPageChangeCallback = createPageChangeCallback()
        onPageChangeCallback?.let { binding.vpStoriesCamera.registerOnPageChangeCallback(it) }
    }

    private fun createPageChangeCallback() = object : OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            super.onPageSelected(position)
            val isVideoPageNow = position == CameraStoriesAdapter.VIDEO_CAMERA
            if (isVideoPageNow) {
                context?.let {
                    if (!PermissionsExtensions.checkVideoCameraPermissionGranted(it)) {
                        audioCallerLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    }
                }
            } else endRecording()

            val currCameraMediaType = mediaTypeFromPage(position)
            if (separateCameraUseCases.get()) {
                val noNeedAnyCamera = currCameraMediaType == CameraMediaType.UNDEFINED
                val cameraTypeAgain = currCameraMediaType == lastCameraMediaType
                if (!noNeedAnyCamera && !cameraTypeAgain) {
                    startCamera(modeCamera, currCameraMediaType)
                }
            }
            lastCameraMediaType = currCameraMediaType
        }
    }

    private fun mediaTypeFromPage(pagePos: Int): CameraMediaType {
        return when (pagePos) {
            CameraStoriesAdapter.PHOTO_CAMERA -> CameraMediaType.IMAGE
            CameraStoriesAdapter.VIDEO_CAMERA -> CameraMediaType.VIDEO
            else -> CameraMediaType.UNDEFINED
        }
    }

    private fun bindViewPager() {
        binding.apply {
            vpStoriesCamera.adapter = adapter

            tabLayoutMediator =
                TabLayoutMediator(tlStoriesCamera, vpStoriesCamera, tabConfigurationStrategy)
            tabLayoutMediator?.attach()

            vpStoriesCamera.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)

                    val isTextEditor = position == CameraStoriesAdapter.TEXT_EDITOR
                    binding.ivFlash.toggleVisibility(!isTextEditor)

                    if (isTextEditor) setFlashOnOff(forceOff = true)
                }
            })

            tlStoriesCamera.getTabAt(CameraStoriesAdapter.TEXT_EDITOR)?.view?.setOnClickListener {
                goTextStoryEditor()
            }
        }
    }

    private fun goTextStoryEditor() {
        viewModel.goTextStoryEditor(this)
    }

    private fun takePhotoDelegate() {
        if (recording == null)
            takePhoto()
    }

    private fun startRecording(icLaunchCamera: ImageView) {
        videoTimerCallback.createTimer()
        if (recording == null)
            takeVideo(icLaunchCamera)
    }

    private fun endRecording() {
        val curRecording = recording
        if (curRecording != null) {
            curRecording.stop()
            recording = null
        }
    }

    private fun getPreviewDimension(): Pair<Int, Int> {
        val height = binding.run { viewFinder.measuredHeight - cameraBottomPanel.measuredHeight }
        val width = binding.viewFinder.measuredWidth
        return width to height
    }

    @SuppressLint("RestrictedApi")
    private fun startCamera(cameraSelector: CameraSelector, mediaType: CameraMediaType) {
        val activitySafe = getActivityOrExit() ?: return
        val cameraProviderFuture = ProcessCameraProvider.getInstance(activitySafe)

        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.viewFinder.surfaceProvider)
                }

            val (previewWidth, previewHeight) = getPreviewDimension()
            imageCapture = ImageCapture.Builder()
                .also { builder ->
                    val cameraManager = activitySafe
                        .getSystemService(Context.CAMERA_SERVICE) as CameraManager

                    val maxHeight = getCaptureMaxPossibleHeight(cameraManager, modeCamera)
                    val correctHeight = maxHeight ?: previewHeight

                    val calcWidth = correctHeight.toFloat() / previewHeight * previewWidth
                    val correctWidth = ceil(calcWidth).toInt()

                    builder.setTargetResolution(
                        Size(correctWidth, correctHeight)
                    )
                }
                .build()

            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(
                        Quality.HIGHEST,
                        FallbackStrategy.higherQualityOrLowerThan(Quality.SD)
                    )
                )
                .build()
            videoCapture = VideoCapture.withOutput(recorder)

            rebindCamera(mediaType, cameraProvider, cameraSelector, preview)

        }, ContextCompat.getMainExecutor(activitySafe))
    }

    // Девайсы Xiaomi с SDK <= 28 могут не суметь запустить камеры с полным набором функций
    private fun rebindCamera(
        mediaType: CameraMediaType,
        cameraProvider: ProcessCameraProvider,
        cameraSelector: CameraSelector,
        preview: Preview,
    ) {
        cameraProvider.unbindAll()
        runCatching {
            val captureUseCase = if (separateCameraUseCases.get()) {
                if (mediaType == CameraMediaType.VIDEO)
                    arrayOf(videoCapture)
                else
                    arrayOf(imageCapture)
            } else {
                arrayOf(imageCapture, videoCapture)
            }

            camera = cameraProvider.bindToLifecycle(
                viewLifecycleOwner,
                cameraSelector,
                preview,
                *captureUseCase
            )
        }.getOrElse { exception ->
            loge(exception)
            if (!separateCameraUseCases.get()) {
                separateCameraUseCases.set(true)
                rebindCamera(mediaType, cameraProvider, cameraSelector, preview)
            } else {
                showErrorAndGoBack(
                    UiText.StringResource(CoreR.string.error_camera)
                )
            }
        }
    }

    private fun showErrorAndGoBack(uiText: UiText? = null) {
        val message = uiText ?: UiText.StringResource(CoreR.string.error_camera)

        showToast(message)
        popBackStack()
    }

    private fun getCaptureMaxPossibleHeight(
        cameraManager: CameraManager,
        modeCamera: CameraSelector
    ): Int? {
        return when (modeCamera) {
            CameraSelector.DEFAULT_BACK_CAMERA -> {
                val cameraId = cameraManager.cameraIdList[0]
                val characteristics = cameraManager.getCameraCharacteristics(cameraId)

                val configMap = characteristics
                    .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)

                val jpegSizes: Array<Size>? = configMap
                    ?.getOutputSizes(ImageFormat.JPEG)

                val maxQualitySize = jpegSizes?.maxByOrNull { it.width * it.height }
                val result = maxQualitySize?.height

                result
            }

            CameraSelector.DEFAULT_FRONT_CAMERA -> {
                val cameraIds = cameraManager.cameraIdList
                var maxHeight: Int = 0
                for (cameraId in cameraIds) {
                    val characteristics = cameraManager.getCameraCharacteristics(cameraId)

                    val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                    if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                        val configMap = characteristics
                            .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)

                        val sizes: Array<Size>? = configMap
                            ?.getOutputSizes(ImageFormat.JPEG)

                        val maxQualitySize = sizes?.maxByOrNull { it.width * it.height }
                        val newHeight = maxQualitySize?.height ?: continue

                        if (newHeight > maxHeight) {
                            maxHeight = newHeight
                        }
                    }
                }
                maxHeight
            }

            else -> null
        }
    }

    private fun takePhoto(retry: Boolean = false) {
        val imageCapture = imageCapture ?: return
        val activitySafe = getActivityOrExit() ?: return

        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
            .format(System.currentTimeMillis())
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, MIMETYPE_IMAGE_JPG)
            if (!retry) {
                put(MediaStore.Images.Media.BUCKET_ID, folder.id)
                put(MediaStore.Images.Media.BUCKET_DISPLAY_NAME, folder.name)
            } else {
                if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "Pictures/${getString(CoreR.string.app_name)}"
                    )
                }
            }
        }

        val outputOptions = ImageCapture.OutputFileOptions
            .Builder(
                activitySafe.contentResolver ?: return,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(activitySafe),
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exc: ImageCaptureException) {
                    if (exc.imageCaptureError == ERROR_FILE_IO) {
                        showToast(CoreR.string.error_save_photo_in_video_folder)
                        if (!retry)
                            takePhoto(true)
                    } else {
                        showToast(CoreR.string.error_save_photo)
                    }
                }

                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val arg = context?.getString(CoreR.string.app_name)
                        ?: run { activity?.getString(CoreR.string.app_name) }
                        ?: return

                    if (retry) {
                        showToast(CoreR.string.save_photo_default_folder, arg)
                    }

                    val mediaContent = PhotoMedia(
                        0L, output.savedUri ?: return,
                        EMPTY_STRING, ZERO, EMPTY_STRING,
                        MIMETYPE_IMAGE_JPG
                    )

                    viewModel.goImageStoryEditor(this@CameraFragment, mediaContent)
                }
            }
        )
    }

    private fun takeVideo(icLaunchCamera: ImageView) {
        val videoCapture = this.videoCapture ?: return
        val activitySafe = getActivityOrExit() ?: return

        // create and start a new recording session
        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
            .format(System.currentTimeMillis())
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, MIMETYPE_VIDEO_MP4)
            put(MediaStore.Video.Media.BUCKET_ID, folder.id)
            put(MediaStore.Video.Media.BUCKET_DISPLAY_NAME, folder.name)
        }

        val mediaStoreOutputOptions = MediaStoreOutputOptions
            .Builder(
                activitySafe.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )
            .setContentValues(contentValues)
            .build()
        recording = videoCapture.output.prepareRecording(activitySafe, mediaStoreOutputOptions)
            .apply {
                val recordAudioPermission = PermissionChecker
                    .checkSelfPermission(activitySafe, Manifest.permission.RECORD_AUDIO)

                if (recordAudioPermission == PermissionChecker.PERMISSION_GRANTED) {
                    withAudioEnabled()
                }
            }
            .start(ContextCompat.getMainExecutor(activitySafe)) { recordEvent ->
                fun confusedStopRecording(message: Int, vararg args: String) {
                    recording?.stop()
                    recording?.close()
                    recording = null
                    showToast(message, *args)
                }

                when (recordEvent) {
                    is VideoRecordEvent.Start -> {
                        videoTimerCallback.start()
                        icLaunchCamera.imageTintList = ColorStateList.valueOf(Color.RED)
                    }

                    is VideoRecordEvent.Finalize -> {
                        if (!recordEvent.hasError()) {
                            if (
                                _binding?.vpStoriesCamera?.currentItem ==
                                CameraStoriesAdapter.VIDEO_CAMERA
                            ) {
                                val mediaContent = VideoMedia(
                                    ZERO_LONG, recordEvent.outputResults.outputUri,
                                    EMPTY_STRING, ZERO, EMPTY_STRING, VIDEO_MP4_EXT, duration = ZERO
                                )

                                viewModel.goVideoStoryEditor(
                                    this@CameraFragment, mediaContent,
                                    fromCamera = true
                                )
                            } else {
                                videoTimerCallback.cancel()
                                confusedStopRecording(CoreR.string.video_capture_stopped)
                            }
                        } else {
                            Log.e(
                                this::class.java.simpleName,
                                "confusedStopRecording: ${Log.getStackTraceString(recordEvent.cause)}"
                            )
                            videoTimerCallback.cancel()
                            confusedStopRecording(
                                CoreR.string.video_capture_end_with_error_arg,
                                recordEvent.let {
                                    it.cause?.message ?: it.error.toString()
                                }
                            )
                        }
                        icLaunchCamera.imageTintList = ColorStateList.valueOf(Color.WHITE)
                    }

                }
            }
    }

    private fun getActivityOrExit() = activity.also {
        if (it == null) showErrorAndGoBack()
    }

    override fun onPause() {
        onPageChangeCallback?.let { binding.vpStoriesCamera.unregisterOnPageChangeCallback(it) }
        super.onPause()
    }

    override fun onDestroyView() {
        videoTimerCallback.cancel()
        tabLayoutMediator?.detach()
        tabLayoutMediator = null
        binding.vpStoriesCamera.adapter = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val VIDEO_MAX_DURATION = 15000L
    }
}