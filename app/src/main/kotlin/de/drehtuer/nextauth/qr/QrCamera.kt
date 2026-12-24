package de.drehtuer.nextauth.qr

import android.util.Size
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.drehtuer.nextauth.domain.qr.GreyPicture
import de.drehtuer.nextauth.domain.qr.QrCodes
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Enough for the dense codes of a Google export. */
private val PICTURE_SIZE = Size(1280, 960)

/**
 * Shows what the camera at the back sees, and calls [onCodes] on the main thread with the QR codes in each picture. The
 * pictures are not stored.
 */
@Composable
fun QrCamera(codes: QrCodes, onCodes: (List<String>) -> Unit, onFailed: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val currentOnCodes by rememberUpdatedState(onCodes)
    val currentOnFailed by rememberUpdatedState(onFailed)
    var surface by remember { mutableStateOf<SurfaceRequest?>(null) }

    LaunchedEffect(owner) {
        val found = Channel<List<String>>(Channel.CONFLATED)
        launch { for (texts in found) currentOnCodes(texts) }
        val preview = Preview.Builder().build().apply { setSurfaceProvider { surface = it } }
        val analysis = analysis()
        val executor = Executors.newSingleThreadExecutor()
        analysis.setAnalyzer(executor) { image ->
            image.use { found.trySend(codes.read(it.toGreyPicture())) }
        }
        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            try {
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                awaitCancellation()
            } catch (_: IllegalArgumentException) {
                // There is no camera at the back.
                currentOnFailed()
            } finally {
                provider.unbind(preview, analysis)
            }
        } finally {
            analysis.clearAnalyzer()
            executor.shutdown()
        }
    }
    Box(modifier.clipToBounds()) { surface?.let { CameraXViewfinder(it) } }
}

/** Gives the newest picture as soon as the one before was read. */
private fun analysis() = ImageAnalysis.Builder()
    .setResolutionSelector(
        ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(PICTURE_SIZE, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
            )
            .build(),
    )
    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
    .build()

/** The first plane of a camera picture is its brightness. */
private fun ImageProxy.toGreyPicture() = planes[0].run { greyPicture(buffer, width, height, rowStride) }

internal fun greyPicture(brightness: ByteBuffer, width: Int, height: Int, rowStride: Int): GreyPicture {
    val pixels = ByteArray(brightness.remaining())
    brightness.get(pixels)
    return GreyPicture(width, height, pixels, rowStride)
}
