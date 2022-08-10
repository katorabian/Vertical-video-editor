package com.katorabian.editor.core.utils.other

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.content.Context
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.katorabian.editor.R

enum class PermissionGranted {
    All, Partail, None
}

object PermissionsExtensions {

    fun getArrayStoragePermissions(): Array<String> {
        val list = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list += Manifest.permission.READ_MEDIA_IMAGES
            list += Manifest.permission.READ_MEDIA_VIDEO
        } else {
            list += Manifest.permission.READ_EXTERNAL_STORAGE
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                list += Manifest.permission.WRITE_EXTERNAL_STORAGE
            }
        }
        return list.toTypedArray()
    }

    fun getArrayStorageAndVideoCameraPermissions(): Array<String> {
        return (getArrayStoragePermissions().toList() + listOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )).toTypedArray()
    }

    fun getArrayPermissionLocation(): Array<String> {
        return arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    fun checkStoragePermissionGranted(context: android.content.Context): Boolean {
        return getArrayStoragePermissions().all {
            ActivityCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun checkPhotoCameraPermissionGranted(context: Context): Boolean = kotlin.runCatching {
        ActivityCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun checkVideoCameraPermissionGranted(context: Context): Boolean = kotlin.runCatching {
        val cameraPermission = checkPhotoCameraPermissionGranted(context)
        val recordAudioPermission = ActivityCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        cameraPermission && recordAudioPermission
    }.getOrDefault(false)

    enum class RequiredPermission {
        CAMERA, MICROPHONE, STORAGE,
        STORAGE_AND_CAMERA,
        LOCATION
    }

    fun Fragment.requestStorageAndVideoCameraPermission(
        success: () -> Unit,
        failed: () -> Unit,
        partial: (result: Map<String, Boolean>) -> Unit = { failed() }
    ) {
        requestMultiplePermissions(getArrayStorageAndVideoCameraPermissions().toList(), success, partial, failed)
    }

    fun Fragment.requestStoragePermission(
        success: () -> Unit,
        failed: () -> Unit,
        partial: (result: Map<String, Boolean>) -> Unit = { failed() }
    ) {
        requestMultiplePermissions(getArrayStoragePermissions().toList(), success, partial, failed)
    }

    fun ActivityResultCaller.createMultiplePermissionsLauncher(
        success: () -> Unit,
        partial: (result: Map<String, Boolean>) -> Unit = {},
        failed: () -> Unit,
        unregisterOnLaunched: Boolean = true
    ): ActivityResultLauncher<Array<String>> {
        return registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            when {
                result.all { it.value } -> success()
                result.none { it.value } -> failed()
                else -> partial(result)
            }
        }
    }

    fun Fragment.registerMultiplePermissionsLocationWithCancel(
        appId: String,
        positiveAction: (PermissionGranted) -> Unit,
        negativeAction: (PermissionGranted) -> Unit
    ): ActivityResultLauncher<Array<String>> {
        return registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            when {
                result.all { it.value } -> positiveAction(PermissionGranted.All)
                result.any { it.value } -> positiveAction(PermissionGranted.Partail)
                else -> negativeAction(PermissionGranted.None)
            }
        }
    }

    fun Fragment.createMaterialAlertDialogBuilderWithMoreOptions(
        appId: String,
        messageId: Int,
        actionForNegative: () -> Unit,
        negativeButtonText: String? = getString(R.string.cancel2),
        additionalForPositive: () -> Unit = {}
    ) {
        (activity as? AppCompatActivity)?.let { act ->
            MaterialAlertDialogBuilder(act)
                .setTitle(getString(R.string.notification))
                .setMessage(getString(messageId))
                .setPositiveButton(getString(R.string.save)) { _, _ ->
                    additionalForPositive()
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", appId, null)
                    }
                    startActivity(intent)
                }
                .setNegativeButton(negativeButtonText) { _, _ -> actionForNegative() }
                .show()
        }
    }

    private fun Fragment.requestMultiplePermissions(
        permissions: List<String>,
        success: () -> Unit,
        partial: (Map<String, Boolean>) -> Unit,
        failed: () -> Unit
    ) {
        val missing = permissions.filter {
            ActivityCompat.checkSelfPermission(requireContext(), it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            success()
            return
        }
        val launcher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->
            when {
                result.all { it.value } && missing.size == permissions.size -> success()
                permissions.all {
                    ActivityCompat.checkSelfPermission(requireContext(), it) == PackageManager.PERMISSION_GRANTED
                } -> success()
                result.none { it.value } -> failed()
                else -> partial(result)
            }
        }
        launcher.launch(missing.toTypedArray())
    }
}