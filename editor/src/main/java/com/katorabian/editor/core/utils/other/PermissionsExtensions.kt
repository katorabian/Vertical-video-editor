package com.katorabian.editor.common.utils.other

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.katorabian.editor.BuildConfig
import com.katorabian.editor.R

enum class PermissionGranted {
    All, Partail, None
}

object PermissionsExtensions {

    fun checkPhotoCameraPermissionGranted(context: Context): Boolean = kotlin.runCatching {
        val cameraPermission = ActivityCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        cameraPermission
    }.getOrDefault(false)

    fun checkVideoCameraPermissionGranted(context: Context): Boolean = kotlin.runCatching {
        val cameraPermission = checkPhotoCameraPermissionGranted(context)

        val recordAudioPermission = ActivityCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        cameraPermission && recordAudioPermission
    }.getOrDefault(false)

    fun checkStoragePermissionGranted(context: Context): Boolean = kotlin.runCatching {
        val lowerThan33SdkStorage = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        } else true

        val moreThan28SdkStorage = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            ActivityCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        } else true

        val moreThan33SdkStorage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
                &&
            ActivityCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
        } else true

        lowerThan33SdkStorage && moreThan28SdkStorage && moreThan33SdkStorage
    }.getOrDefault(false)

    fun getArrayStorageAndPhotoCameraPermissions(): Array<String> {
        return mutableListOf<String>().apply {
            addAll(getPhotoCameraPermissions())
            addAll(getArrayStoragePermissions())
        }.toTypedArray()
    }

    fun getArrayStorageAndVideoCameraPermissions(): Array<String> {
        return mutableListOf<String>().apply {
            addAll(getVideoCameraPermissions())
            addAll(getArrayStoragePermissions())
        }.toTypedArray()
    }

    fun getArrayStoragePermissions(): Array<String> {
        return mutableListOf<String>().apply {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P)
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
            }
        }.toTypedArray()
    }

    fun getPhotoCameraPermissions(): Array<String> {
        return arrayOf(Manifest.permission.CAMERA)
    }

    fun getVideoCameraPermissions(): Array<String> {
        return arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
    }

    fun getArrayPermissionLocation(): Array<String> {
        return arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    fun AppCompatActivity.requestStorageAndVideoCameraPermission(
        success: () -> Unit,
        partial: (result: Map<String, Boolean>) -> Unit = { failed() },
        failed: () -> Unit
    ) {
        val arrayPermissions = getArrayStorageAndVideoCameraPermissions().toList()
        requestMultiplePermissions(arrayPermissions, success, partial, failed)
    }

    fun Fragment.requestStorageAndVideoCameraPermission(
        success: () -> Unit,
        partial: (result: Map<String, Boolean>) -> Unit = { failed() },
        failed: () -> Unit
    ) {
        val arrayPermissions = getArrayStorageAndVideoCameraPermissions().toList()
        requestMultiplePermissions(arrayPermissions, success, partial, failed)
    }

    fun Fragment.requestStoragePermission(
        success: () -> Unit,
        partial: (result: Map<String, Boolean>) -> Unit = { failed() },
        failed: () -> Unit
    ) {
        val arrayPermissions = getArrayStoragePermissions().toList()
        requestMultiplePermissions(arrayPermissions, success, partial, failed)
    }

    fun Fragment.requestLocationPermission(
        success: () -> Unit,
        partial: (result: Map<String, Boolean>) -> Unit = { failed() },
        failed: () -> Unit
    ) {
        val arrayPermissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        requestMultiplePermissions(arrayPermissions, success, partial, failed)
    }

    fun ActivityResultCaller.createMultiplePermissionsLauncher(
        success: () -> Unit, partial: (result: Map<String, Boolean>) -> Unit = {}, failed: () -> Unit,
        unregisterOnLaunched: Boolean = true
    ): ActivityResultLauncher<Array<String>> {
        var launcher: ActivityResultLauncher<Array<String>>? = null
        launcher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->
            when {
                result.all { it.value } -> {
                    success()
                }

                result.none { it.value } -> {
                    failed()
                }

                result.any { !it.value } -> {
                    partial(result)
                }
            }
            if (unregisterOnLaunched) launcher?.unregister()
        }
        return launcher
    }

    fun ActivityResultCaller.requestMultiplePermissions(
        permissions: List<String>,
        success: () -> Unit, partial: (result: Map<String, Boolean>) -> Unit = {}, failed: () -> Unit
    ) {
        var launcher: ActivityResultLauncher<Array<String>>? = null
        launcher = createMultiplePermissionsLauncher(
            success = success,
            partial = partial,
            failed = failed
        )
        launcher.launch(permissions.toTypedArray())
    }

    fun Fragment.registerMultiplePermissionsCameraStorage(
        action: () -> Unit
    ): ActivityResultLauncher<Array<String>> {
        return registerMultiplePermissions(
            success = { action() },
            partial = { result: Map<String, Boolean> ->
                partialFailedDefault(result,
                    actionAfterNotification = { action() })
            },
            failedAll = {
                failedAllDefault(
                    actionForNegative = { action() }
                )
            }
        )
    }

    fun Fragment.registerMultiplePermissionsLocation(
        action: (PermissionGranted) -> Unit
    ): ActivityResultLauncher<Array<String>> {
        return registerMultiplePermissions(
            success = {
                action(PermissionGranted.All)
            },
            partial = { result: Map<String, Boolean> ->
                partialFailedLocationDefault(result,
                    actionAfterNotification = {
                        action(PermissionGranted.Partail)
                    })
            },
            failedAll = {
                failedAllDefaultLocation(
                    actionForNegative = {
                        action(PermissionGranted.None)
                    }
                )
            }
        )
    }

    fun ActivityResultCaller.registerMultiplePermissions(
        success: () -> Unit, partial: (result: Map<String, Boolean>) -> Unit, failedAll: () -> Unit
    ): ActivityResultLauncher<Array<String>> {
        var launcher: ActivityResultLauncher<Array<String>>? = null
        launcher =
            registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                when {
                    result.all { it.value } -> {
                        success()
                    }

                    result.none { it.value } -> {
                        failedAll()
                    }

                    result.any { !it.value } -> {
                        partial(result)
                    }
                }
            }
        return launcher
    }

    fun ActivityResultCaller.registerPermission(
        success: () -> Unit, failed: () -> Unit
    ): ActivityResultLauncher<String> {
        var launcher: ActivityResultLauncher<String>? = null
        launcher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
                if (isGranted)
                    success()
                else
                    failed()
            }
        return launcher
    }

    fun Fragment.createMaterialAlertDialogBuilder(
        messageId: Int,
        actionForNegative: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context ?: return)
            .setTitle(getString(R.string.notification))
            .setMessage(getString(messageId))
            .setPositiveButton(
                getString(R.string.create_announces_go_settings)
            ) { _, _ ->
                val intent = Intent()
                intent.action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                val uri = Uri.fromParts(
                    "package", BuildConfig.APPLICATION_ID, null
                )
                intent.data = uri
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(intent)
            }
            .setNegativeButton(getString(R.string.create_announces_continue)) { _, _ ->
                kotlin.runCatching {
                    actionForNegative()
                }
            }
            .setOnCancelListener {
                kotlin.runCatching {
                    actionForNegative()
                }
            }
            .show()
    }

    fun Fragment.createMaterialAlertDialogBuilderWithMoreOptions(
        messageId: Int,
        actionForNegative: () -> Unit,
        negativeButtonText: String? = getString(R.string.create_announces_continue),
        additionalForPositive: () -> Unit = {}
    ) {
        MaterialAlertDialogBuilder(context ?: return)
            .setTitle(getString(R.string.notification))
            .setMessage(getString(messageId))
            .setPositiveButton(
                getString(R.string.create_announces_go_settings)
            ) { _, _ ->
                additionalForPositive()

                val intent = Intent()
                intent.action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                val uri = Uri.fromParts(
                    "package", BuildConfig.APPLICATION_ID, null
                )
                intent.data = uri
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(intent)
            }
            .also {
                if (negativeButtonText != null) {
                    it.setNegativeButton(negativeButtonText) { _, _ ->
                        kotlin.runCatching {
                            actionForNegative()
                        }
                    }
                }
            }
            .setOnCancelListener {
                kotlin.runCatching {
                    actionForNegative()
                }
            }
            .show()
    }

    fun AppCompatActivity.createMaterialAlertDialogBuilderWithMoreOptions(
        messageId: Int,
        actionForNegative: () -> Unit,
        negativeButtonText: String? = getString(R.string.create_announces_continue),
        additionalForPositive: () -> Unit = {}
    ) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.notification))
            .setMessage(getString(messageId))
            .setPositiveButton(
                getString(R.string.create_announces_go_settings)
            ) { _, _ ->
                additionalForPositive()

                val intent = Intent()
                intent.action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                val uri = Uri.fromParts(
                    "package", BuildConfig.APPLICATION_ID, null
                )
                intent.data = uri
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(intent)
            }
            .also {
                if (negativeButtonText != null) {
                    it.setNegativeButton(negativeButtonText) { _, _ ->
                        kotlin.runCatching {
                            actionForNegative()
                        }
                    }
                }
            }
            .setOnCancelListener {
                kotlin.runCatching {
                    actionForNegative()
                }
            }
            .show()
    }

    fun Fragment.createMaterialAlertDialogInfo(
        message: String
    ) {
        MaterialAlertDialogBuilder(context ?: return)
            .setTitle(getString(R.string.notification))
            .setMessage(message)
            .show()
    }

    fun Fragment.failedAllDefault(actionForNegative: () -> Unit) {
        createMaterialAlertDialogBuilder(
            messageId = R.string.disabled_permissions_hint,
            actionForNegative = actionForNegative
        )
    }

    fun Fragment.failedAllDefaultLocation(actionForNegative: () -> Unit) {
        createMaterialAlertDialogBuilder(
            messageId = R.string.error_permissions_location,
            actionForNegative = actionForNegative
        )
    }

    fun Fragment.partialFailedDefault(
        result: Map<String, Boolean>,
        actionAfterNotification: () -> Unit
    ) {
        var negative = false
        when {
            result["Manifest.permission.CAMERA"] != true -> {
                createMaterialAlertDialogBuilder(
                    messageId = R.string.information_disable_camera,
                    actionForNegative = { negative = true }
                )
            }

            result["Manifest.permission.READ_EXTERNAL_STORAGE"] != true && (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) -> {
                createMaterialAlertDialogBuilder(
                    messageId = R.string.information_disable_storage_picking,
                    actionForNegative = { negative = true }
                )
            }

            else -> {
                createMaterialAlertDialogBuilder(
                    messageId = R.string.information_noall_permissions,
                    actionForNegative = { negative = true }
                )
            }
        }
        if (negative) {
            actionAfterNotification()
        }
    }

    fun Fragment.partialFailedLocationDefault(
        result: Map<String, Boolean>,
        actionAfterNotification: () -> Unit
    ) {
        if (result["Manifest.permission.ACCESS_FINE_LOCATION"] != true) {
            createMaterialAlertDialogBuilder(
                messageId = R.string.error_permissions_partial_location,
                actionForNegative = actionAfterNotification
            )
        }
    }

    enum class RequiredPermission {
        CAMERA, MICROPHONE, STORAGE,
        STORAGE_AND_CAMERA,
        LOCATION
    }

}