package com.infinovus.gameds.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.OrientationEventListener
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.infinovus.gameds.data.model.ConsoleRole

actual fun createPlatformNetworkDriver(): PlatformNetworkDriver {
    return AndroidNetworkDriver(AndroidAppContext.requireContext())
}

actual fun createPlatformTelemetryDriver(): PlatformTelemetryDriver {
    return AndroidTelemetryDriver(AndroidAppContext.requireContext())
}

actual val isCameraQrScannerSupported: Boolean = true

@Composable
actual fun rememberRolePermissionLauncher(
    role: ConsoleRole,
    onResult: (granted: Boolean) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val requiredPermissions = remember(role) {
        AndroidNetworkDriver.requiredPermissionsForRole(role)
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = requiredPermissions.all { perm ->
            grants[perm] == true ||
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        currentOnResult(allGranted)
    }

    return remember(context, requiredPermissions, launcher) {
        {
            val alreadyGranted = requiredPermissions.all { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
            if (alreadyGranted) {
                currentOnResult(true)
            } else {
                launcher.launch(requiredPermissions.toTypedArray())
            }
        }
    }
}

@Composable
actual fun PlatformQrCameraScanner(
    modifier: Modifier,
    onQrCodeDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentCallback by rememberUpdatedState(onQrCodeDetected)
    var hasDispatched by remember { mutableStateOf(false) }

    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    DisposableEffect(lifecycleOwner, cameraController, barcodeScanner) {
        cameraController.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(
                listOf(barcodeScanner),
                ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor,
            ) { result ->
                if (hasDispatched) return@MlKitAnalyzer
                val barcodes = result?.getValue(barcodeScanner).orEmpty()
                val matched = barcodes
                    .mapNotNull { it.rawValue?.trim() }
                    .firstOrNull { it.startsWith("gameds://pair?", ignoreCase = true) }
                if (matched != null) {
                    hasDispatched = true
                    currentCallback(matched)
                }
            },
        )
        cameraController.bindToLifecycle(lifecycleOwner)
        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
            barcodeScanner.close()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                controller = cameraController
            }
        },
    )
}

@Composable
actual fun PlatformKeepScreenOn(enabled: Boolean) {
    val context = LocalContext.current
    DisposableEffect(context, enabled) {
        val window = context.findActivity()?.window
        if (enabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
actual fun PlatformOrientationController(preference: ScreenOrientationPreference) {
    val context = LocalContext.current
    DisposableEffect(context, preference) {
        val activity = context.findActivity()
        var sensorUnlockListener: OrientationEventListener? = null

        if (activity != null) {
            when (preference) {
                ScreenOrientationPreference.AUTO_SENSOR -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                }

                ScreenOrientationPreference.LANDSCAPE -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    // Once the user physically rotates the device to landscape, re-enable FULL_USER
                    // so subsequent physical rotations back to portrait also work seamlessly.
                    val listener = object : OrientationEventListener(activity) {
                        override fun onOrientationChanged(orientation: Int) {
                            if (orientation == ORIENTATION_UNKNOWN) return
                            val isPhysicalLandscape = orientation in 65..115 || orientation in 245..295
                            if (isPhysicalLandscape) {
                                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                                disable()
                            }
                        }
                    }
                    if (listener.canDetectOrientation()) {
                        listener.enable()
                        sensorUnlockListener = listener
                    }
                }

                ScreenOrientationPreference.PORTRAIT -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
                    val listener = object : OrientationEventListener(activity) {
                        override fun onOrientationChanged(orientation: Int) {
                            if (orientation == ORIENTATION_UNKNOWN) return
                            val isPhysicalPortrait = orientation <= 25 || orientation >= 335 || orientation in 155..205
                            if (isPhysicalPortrait) {
                                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                                disable()
                            }
                        }
                    }
                    if (listener.canDetectOrientation()) {
                        listener.enable()
                        sensorUnlockListener = listener
                    }
                }
            }
        }

        onDispose {
            sensorUnlockListener?.disable()
        }
    }
}

@Composable
actual fun PlatformSystemBarAppearance(isLightBackground: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = isLightBackground
            insetsController.isAppearanceLightNavigationBars = isLightBackground
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
