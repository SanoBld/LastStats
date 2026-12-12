@file:OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)

package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.QuartzCore.CATransaction
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

actual object QrCamera {
    actual val supported: Boolean = true
}

/** Keeps the camera layer the same size as the view. */
private class PreviewView(private val preview: AVCaptureVideoPreviewLayer) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        preview.setFrame(bounds)
        CATransaction.commit()
    }
}

private class QrMetadataDelegate(private val onCode: (String) -> Unit) :
    NSObject(), AVCaptureMetadataOutputObjectsDelegateProtocol {
    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection,
    ) {
        for (item in didOutputMetadataObjects) {
            val code = item as? AVMetadataMachineReadableCodeObject ?: continue
            val text = code.stringValue
            if (!text.isNullOrEmpty()) {
                onCode(text)
                return
            }
        }
    }
}

@Composable
actual fun QrCameraView(
    modifier: Modifier,
    onCode: (String) -> Unit,
    onStatus: (QrCameraStatus) -> Unit,
) {
    val currentOnCode by rememberUpdatedState(onCode)
    val currentOnStatus by rememberUpdatedState(onStatus)
    val session = remember { AVCaptureSession() }
    val delegate = remember { QrMetadataDelegate { currentOnCode(it) } }
    val previewLayer = remember { AVCaptureVideoPreviewLayer.layerWithSession(session) }

    LaunchedEffect(Unit) {
        val status = AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)
        val allowed = when (status) {
            AVAuthorizationStatusAuthorized -> true
            AVAuthorizationStatusNotDetermined -> suspendCancellableCoroutine { cont ->
                AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { ok -> cont.resume(ok) }
            }
            else -> false
        }
        if (!allowed) {
            currentOnStatus(QrCameraStatus.PermissionDenied)
            return@LaunchedEffect
        }
        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
        val input = if (device == null) null else AVCaptureDeviceInput.deviceInputWithDevice(device, null)
        val output = AVCaptureMetadataOutput()
        if (input == null || !session.canAddInput(input) || !session.canAddOutput(output)) {
            currentOnStatus(QrCameraStatus.Failed)
            return@LaunchedEffect
        }
        session.addInput(input)
        session.addOutput(output)
        output.setMetadataObjectsDelegate(delegate, dispatch_get_main_queue())
        output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
        withContext(Dispatchers.Default) { session.startRunning() }
        currentOnStatus(QrCameraStatus.Ready)
    }

    DisposableEffect(Unit) {
        onDispose {
            if (session.isRunning()) session.stopRunning()
        }
    }

    UIKitView(
        factory = {
            previewLayer.videoGravity = AVLayerVideoGravityResizeAspectFill
            val view = PreviewView(previewLayer)
            view.layer.addSublayer(previewLayer)
            view
        },
        modifier = modifier,
    )
}
