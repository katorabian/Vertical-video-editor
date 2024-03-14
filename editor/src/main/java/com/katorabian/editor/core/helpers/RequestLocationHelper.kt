package com.katorabian.editor.core.helpers

import android.location.LocationManager
import androidx.fragment.app.Fragment
import com.katorabian.editor.core.R
import com.katorabian.editor.common.utils.GetBuildConfig
import com.katorabian.editor.core.utils.other.PermissionGranted
import com.katorabian.editor.core.utils.other.PermissionsExtensions
import com.katorabian.editor.core.utils.other.PermissionsExtensions.createMaterialAlertDialogBuilderWithMoreOptions
import com.katorabian.editor.core.utils.other.PermissionsExtensions.registerMultiplePermissionsLocationWithCancel
import org.koin.java.KoinJavaComponent.inject
import java.lang.ref.WeakReference

class RequestLocationHelper(owner: Fragment) {

    private val fragment: WeakReference<Fragment> = WeakReference(owner)
    private val getBuildConfig: GetBuildConfig by inject(GetBuildConfig::class.java)

    private var onSuccess: () -> Unit = {}
    private var onFailure: () -> Unit = {}

    fun requestPermissions(
        onSuccess: () -> Unit = {},
        onFailure: () -> Unit = {}
    ) {
        this.onSuccess = onSuccess
        this.onFailure = onFailure
        permissionsRequestLauncher?.launch(PermissionsExtensions.getArrayPermissionLocation())
    }

    var permissionLocation: PermissionGranted = PermissionGranted.None
        private set

    private val permissionsRequestLauncher =
        fragment.get()?.registerMultiplePermissionsLocationWithCancel(
            appId = getBuildConfig.getApplicationId(),
            positiveAction = { checkGPS(it) },
            negativeAction = { onFailure() }
        )

    private fun checkGPS(permissionLocation: PermissionGranted) {
        this.permissionLocation = permissionLocation
        val locationManager = fragment.get()?.context?.getSystemService(LocationManager::class.java)
            ?: run {
                onFailure()
                return
            }

        val isGPSEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        if (!isGPSEnabled) {
            fragment.get()?.let {
                it.createMaterialAlertDialogBuilderWithMoreOptions(
                    appId = getBuildConfig.getApplicationId(),
                    messageId = R.string.hint_enable_GPS,
                    actionForNegative = onFailure,
                    negativeButtonText = it.resources.getString(R.string.cancel2)
                )
            }?: run {
                onFailure()
                return
            }
        } else {
            onSuccess()
        }
    }
}