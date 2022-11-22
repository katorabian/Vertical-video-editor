package com.katorabian.editor.fragment.story_editor

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCapture.ERROR_FILE_IO
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback
import com.google.android.material.tabs.TabLayoutMediator
import com.katorabian.editor.BuildConfig
import com.katorabian.editor.R
import com.katorabian.editor.common.utils.other.PermissionsExtensions.requestFullMediaPermission
import com.katorabian.editor.databinding.FragmentCameraBinding
import com.katorabian.editor.model.entity.Folder
import com.katorabian.editor.model.entity.PhotoMedia
import com.katorabian.editor.model.entity.VideoMedia
import com.katorabian.editor.core.helpers.PresentationHelpers.safeNavigate
import com.katorabian.editor.core.helpers.UiHelper.showToast
import com.katorabian.editor.presentation.activity.SUFFIX_TEMP
import com.katorabian.editor.adapter.CameraStoriesAdapter
import com.katorabian.editor.presentation.callback.TimeIndicatorCallback
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

class CameraFragment : Fragment() {

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null

    private var folder = Folder.BASE_FOLDER

    private var modeCamera = CameraSelector.DEFAULT_BACK_CAMERA

    private var _binding: FragmentCameraBinding? = null
    private val binding get() = _binding!!


    private val videoTimerCallback by lazy { TimeIndicatorCallback(VIDEO_MAX_DURATION) }
    private val adapter by lazy {
        CameraStoriesAdapter(
            videoTimerCallback,
            ::takePhotoDelegate, ::startRecording, ::endRecording,
            ::goTextStoryEditor
        )
    }


    private var onPageChangeCallback: OnPageChangeCallback? = null

    private val args by navArgs<CameraFragmentArgs>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        folder = args.folder ?: Folder.BASE_FOLDER
    }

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
        binding.navigateUp.setOnClickListener { findNavController().popBackStack() }

        requestFullMediaPermission(
            success = {
                startCamera(modeCamera)
            },
            failed = {
                showToast(getString(R.string.error_permission))
                findNavController().popBackStack()
            }
        )

        binding.icModeCamera.setOnClickListener {
            modeCamera = if (modeCamera == CameraSelector.DEFAULT_BACK_CAMERA)
                CameraSelector.DEFAULT_FRONT_CAMERA
            else
                CameraSelector.DEFAULT_BACK_CAMERA
            startCamera(modeCamera)
        }
        binding.ivGoGallery.setOnClickListener { findNavController().popBackStack() }
        bindViewPager()
    }

    override fun onResume() {
        super.onResume()
        if (onPageChangeCallback == null) onPageChangeCallback = object : OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                if (position != CameraStoriesAdapter.VIDEO_CAMERA) endRecording()
            }
        }
        onPageChangeCallback?.let { binding.vpStoriesCamera.registerOnPageChangeCallback(it) }
    }

    private fun bindViewPager() {
        binding.apply {
            vpStoriesCamera.adapter = adapter

            if (!BuildConfig.TEXT_STORIES)
                binding.tlStoriesCamera.removeTab(binding.tlStoriesCamera.getTabAt(1) ?: return)

            TabLayoutMediator(tlStoriesCamera, vpStoriesCamera) { tab, position ->
                if (BuildConfig.TEXT_STORIES)
                    when (position) {
                        CameraStoriesAdapter.PHOTO_CAMERA -> tab.text = getString(R.string.photo)
                        CameraStoriesAdapter.TEXT_EDITOR -> tab.text =
                            getString(R.string.text_adjective)

                        CameraStoriesAdapter.VIDEO_CAMERA -> tab.text = getString(R.string.video)
                    }
                else
                    when (position) {
                        CameraStoriesAdapter.PHOTO_CAMERA -> tab.text = getString(R.string.photo)
                        CameraStoriesAdapter.VIDEO_CAMERA -> tab.text = getString(R.string.video)
                    }
            }.attach()
            if (BuildConfig.TEXT_STORIES)
                tlStoriesCamera.getTabAt(CameraStoriesAdapter.TEXT_EDITOR)?.view?.setOnClickListener {
                    goTextStoryEditor()
                }
        }
    }

    private fun goTextStoryEditor() {
        findNavController().safeNavigate(
            CameraFragmentDirections.actionCameraFragmentToTextStoryEditorFragment()
        )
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

    private fun startCamera(cameraSelector: CameraSelector) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireActivity())

        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.viewFinder.surfaceProvider)
                }

            imageCapture = ImageCapture.Builder().build()

            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(
                        Quality.HIGHEST,
                        FallbackStrategy.higherQualityOrLowerThan(Quality.SD)
                    )
                )
                .build()
            videoCapture = VideoCapture.withOutput(recorder)

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    viewLifecycleOwner, cameraSelector, preview, imageCapture, videoCapture
                )
            } catch (exc: Exception) {
                showToast(getString(R.string.error_camera))
            }

        }, ContextCompat.getMainExecutor(requireActivity()))
    }

    private fun takePhoto(retry: Boolean = false) {
        val imageCapture = imageCapture ?: return

//        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
//            .format(System.currentTimeMillis())
//        val contentValues = ContentValues().apply {
//            put(MediaStore.Images.Media.DISPLAY_NAME, name)
//            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
//            if (!retry) {
//                put(MediaStore.Images.Media.BUCKET_ID, folder.id)
//                put(MediaStore.Images.Media.BUCKET_DISPLAY_NAME, folder.name)
//            } else {
//                if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
//                    put(
//                        MediaStore.Images.Media.RELATIVE_PATH,
//                        "Pictures/${getString(R.string.app_name)}"
//                    )
//                }
//            }
//        }

//        val outputOptions = ImageCapture.OutputFileOptions
//            .Builder(
//                requireActivity().contentResolver ?: return,
//                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
//                contentValues
//            ).build()

        val outputOptions = ImageCapture.OutputFileOptions
            .Builder(
                File(
                    context?.filesDir?.path + SUFFIX_TEMP, "tempCameraShot.jpg"
                ).also {
                    it.parentFile?.mkdirs()
                    it.deleteOnExit()
                }
            ).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(requireActivity()),
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exc: ImageCaptureException) {
                    if (exc.imageCaptureError == ERROR_FILE_IO) {
                        showToast(getString(R.string.error_save_photo_in_video_folder))
                        if (!retry)
                            takePhoto(true)
                    } else {
                        showToast(getString(R.string.error_save_photo))
                    }
                }

                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    if (retry)
                        showToast(
                            getString(
                                R.string.save_photo_default_folder,
                                getString(R.string.app_name)
                            )
                        )

                    val mediaContent = PhotoMedia(0L, output.savedUri ?: return, "", 0, "")

                    findNavController().safeNavigate(
                        CameraFragmentDirections.actionCameraFragmentToImageStoryEditorFragment(
                            mediaContent
                        )
                    )
                }
            }
        )
    }

    private fun takeVideo(icLaunchCamera: ImageView) {
        val videoCapture = this.videoCapture ?: return

        // create and start a new recording session
//        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
//            .format(System.currentTimeMillis())
//        val contentValues = ContentValues().apply {
//            put(MediaStore.Video.Media.DISPLAY_NAME, name)
//            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
//            put(MediaStore.Video.Media.BUCKET_ID, folder.id)
//            put(MediaStore.Video.Media.BUCKET_DISPLAY_NAME, folder.name)
//        }

//        val mediaStoreOutputOptions = MediaStoreOutputOptions
//            .Builder(requireActivity().contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
//            .setContentValues(contentValues)
//            .build()

        val outputOptions = FileOutputOptions
            .Builder(
                File(
                    context?.filesDir?.path + SUFFIX_TEMP, "tempCameraShot.mp4"
                ).also {
                    it.parentFile?.mkdirs()
                    it.deleteOnExit()
                }
            ).build()
        recording = videoCapture.output.prepareRecording(requireActivity(), outputOptions)
            .apply {
                if (PermissionChecker.checkSelfPermission(
                        requireActivity(),
                        Manifest.permission.RECORD_AUDIO
                    ) ==
                    PermissionChecker.PERMISSION_GRANTED
                ) {
                    withAudioEnabled()
                }
            }
            .start(ContextCompat.getMainExecutor(requireActivity())) { recordEvent ->
                fun confusedStopRecording(message: Int, vararg args: String) {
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
                                    0L, recordEvent.outputResults.outputUri,
                                    "", 0, "", 0
                                )

                                findNavController().safeNavigate(
                                    CameraFragmentDirections.actionCameraFragmentToVideoStoryEditorFragment(
                                        mediaContent
                                    )
                                )
                            } else {
                                videoTimerCallback.cancel()
                                confusedStopRecording(R.string.video_capture_stopped)
                            }
                        } else {
                            Log.e(
                                this::class.java.simpleName,
                                "confusedStopRecording: ${Log.getStackTraceString(recordEvent.cause)}"
                            )
                            videoTimerCallback.cancel()
                            confusedStopRecording(
                                R.string.video_capture_end_with_error_arg,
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

    override fun onPause() {
        super.onPause()
        onPageChangeCallback?.let { binding.vpStoriesCamera.unregisterOnPageChangeCallback(it) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val FILENAME_FORMAT = "yyyy-MM-dd-HH-mm-ss-SSS"
        private const val VIDEO_MAX_DURATION = 15000L
    }
}