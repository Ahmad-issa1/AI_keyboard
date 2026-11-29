package com.wasimaster.wmkeyboard.ime.ui

import android.graphics.BitmapFactory
import androidx.compose.material3.CircularProgressIndicator
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Translate
import com.wasimaster.wmkeyboard.core.providers.ProviderTool
import com.wasimaster.wmkeyboard.core.settings.MeteredDecision
import com.wasimaster.wmkeyboard.core.settings.MeteredFeature
import com.wasimaster.wmkeyboard.core.tools.PhotoTranslate
import com.wasimaster.wmkeyboard.core.tools.ToolHttp
import com.wasimaster.wmkeyboard.ime.ProviderPicks
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaActionSound
import android.util.Size
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowColumn
import androidx.compose.foundation.layout.FlowColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.ArrowBack
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Send
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Cameraswitch
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Download
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoLibrary
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Screenshot
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashAuto
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashOff
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ImageSearch
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LocationOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Refresh
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Timer
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.TimerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.compose.runtime.mutableLongStateOf
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.QrCodeScanner
import com.wasimaster.wmkeyboard.ime.scan.barcodeReader
import java.util.concurrent.Executors
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.wasimaster.wmkeyboard.app.GalleryPickActivity
import com.wasimaster.wmkeyboard.ime.files.FilePickRequest
import com.wasimaster.wmkeyboard.ime.files.FilePicks
import com.wasimaster.wmkeyboard.core.location.LocationAccess
import com.wasimaster.wmkeyboard.core.media.gallery.MediaPrep
import com.wasimaster.wmkeyboard.core.settings.ToolbarTool
import com.wasimaster.wmkeyboard.core.util.runCancellable
import com.wasimaster.wmkeyboard.ime.location.LocationStamp
import com.wasimaster.wmkeyboard.ime.location.currentShare
import com.wasimaster.wmkeyboard.ime.FocusRegion
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import com.wasimaster.wmkeyboard.ime.PanelMode
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import com.wasimaster.wmkeyboard.ime.R
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A photo sitting in the confirm step: the file on disk, its preview, and
 * where the visible region sat in panel coordinates so the confirm step
 * can draw it exactly where the viewfinder showed it.
 *
 * Both offsets are null for a whole-frame capture (the full-frame setting):
 * that photo has no viewfinder slice to line up with, so the confirm step
 * fits it into the panel box instead.
 */
data class PhotoCallbacks(
    /** The photo on the clipboard, as a picture. */
    val onCopy: (File) -> Unit = {},
    /** The photo in Pictures/WM Keyboard, whatever Save to the gallery says. */
    val onSave: (File) -> Unit = {},
    /** The Translate tool, opened on this text. */
    val onTranslateText: (String) -> Unit = {},
)

/**
 * Where the panel box sits on screen. The viewfinder overflows the box
 * (width-filling FILL_CENTER spill), so both the capture crop and the
 * overlay positions are computed against the window, not the box.
 */
@Composable
internal fun CameraPanel(
    state: KeyboardUiState,
    onSend: (File, Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onClose: () -> Unit,
    /** The Location tool, for the stamp and the caption (#350). */
    location: LocationCallbacks = LocationCallbacks(),
    photo: PhotoCallbacks = PhotoCallbacks(),
    /**
     * A code was seen in photo mode and its chip tapped (#1156): the camera
     * goes over to the QR mode, which reads it. Null keeps photo mode from
     * watching for codes at all.
     */
    onCodeSpotted: (() -> Unit)? = null,
) {
    // Disabled in custom slim build
}

@Composable
internal fun CameraChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    label: String? = null,
    focused: Boolean = false,
    /** Working on the press (a screen capture under way): a spinner in place of the icon, and taps wait. */
    busy: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .focusRing(focused, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(18.dp).semantics { contentDescription = description },
                color = Color.White,
                strokeWidth = 2.dp,
            )
            return@Box
        }
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            // Flash off → auto → on and the timer's steps cross-fade from
            // one face to the next; the button and its tap stay where they are.
            MotionCrossfade(
                target = CameraChipFace(icon, active, label),
                animate = LocalKbTheme.current.motion.any,
                contentAlignment = Alignment.Center,
                label = "cameraChip",
            ) { face ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        face.icon,
                        contentDescription = description,
                        modifier = Modifier.size(if (face.label == null) 20.dp else 16.dp),
                        tint = if (face.active) Color(0xFFFFD54F) else Color.White,
                    )
                    if (face.label != null) {
                        Text(face.label, color = Color.White, fontSize = 9.sp, lineHeight = 9.sp)
                    }
                }
            }
        }
    }
}

/** What a [CameraChipButton] shows; a change in any of it is a new face to fade to. */
private data class CameraChipFace(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val active: Boolean,
    val label: String?,
)

/** How far the shutter dips under the finger before springing back. */
@Composable
internal fun CaptureActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Boolean,
    focused: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val kb = LocalKbTheme.current
    // White on the accent read badly wherever the accent is light (the
    // default theme's dark mode takes Material's pastel primary): the ink
    // is whichever of white and black stands out more from it.
    val ink = if (accent) inkOn(kb.accent) else Color.White
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (accent) kb.accent else Color.Black.copy(alpha = 0.45f))
            .focusRing(focused, RoundedCornerShape(22.dp))
            .pointerInput(Unit) { detectTapGestures { onClick() } }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = ink)
        Text(
            label,
            color = ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            // Measured after the icon, so it is the label that gives way.
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/** White or black, whichever contrasts more with [fill]. */
private fun inkOn(fill: Color): Color =
    if (contrastRatio(Color.White, fill) >= contrastRatio(Color.Black, fill)) Color.White else Color.Black

/**
 * [CaptureActionButton]s stacked one above another, each as wide as the
 * widest in its column, spilling into another column beside it when the
 * height runs out. A row of pills ran off the side of a phone held upright
 * (Scan again, Copy, Share, Insert) and hid its last action behind a scroll.
 * Needs a bounded height to wrap: give it fillMaxHeight or an aligned slot
 * in a sized Box. Children take [stackWidth] to line up.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CaptureActionStack(
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable FlowColumnScope.() -> Unit,
) {
    FlowColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp, verticalAlignment),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** A [CaptureActionStack] child as wide as the widest in its column. */
@OptIn(ExperimentalLayoutApi::class)
internal fun FlowColumnScope.stackWidth(): Modifier = Modifier.fillMaxColumnWidth()

@Composable
internal fun PanelCenteredMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = LocalKbTheme.current.toolbarIcon,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

internal fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

internal fun ProcessCameraProvider.hasCameraSafe(selector: CameraSelector): Boolean =
    runCatching { hasCamera(selector) }.getOrDefault(false)

/** Suspends over ImageCapture's callback API. */
internal suspend fun ImageCapture.awaitCapture(context: Context): ImageProxy =
    suspendCancellableCoroutine { continuation ->
        takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    // If the capture scope was cancelled (panel closed / keyboard
                    // hidden) while the shot was in flight, the coroutine body that
                    // would close this ImageProxy never runs — close it here so the
                    // bounded capture buffer queue isn't exhausted. This callback
                    // and the scope's cancellation both run on the main executor,
                    // so the isActive check and resume can't race.
                    if (continuation.isActive) {
                        continuation.resume(image)
                    } else {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    if (continuation.isActive) {
                        continuation.cancel(exception)
                    }
                }
            },
        )
    }

/**
 * Crops an upright capture to the part of the viewfinder that was on
 * screen. The preview fills the panel width, overflowing vertically; the
 * visible slice runs from the window top (or the picture's own top) down
 * to the window bottom. Returns the cropped bitmap plus the slice's
 * position and height in panel-local px, for the confirm overlay. Without
 * geometry (never laid out — shouldn't happen) the full frame passes
 * through, centred.
 */
internal fun ImageProxy.toFramedBitmap(mirror: Boolean): Bitmap {
    val source = toBitmap()
    // cropRect is in buffer coordinates (pre-rotation). Fall back to the
    // full frame if it is degenerate or stale for this buffer.
    val rect = android.graphics.Rect(cropRect)
    if (rect.isEmpty || rect.left < 0 || rect.top < 0 ||
        rect.right > source.width || rect.bottom > source.height
    ) {
        rect.set(0, 0, source.width, source.height)
    }
    val rotation = imageInfo.rotationDegrees
    val matrix = Matrix().apply {
        if (rotation != 0) postRotate(rotation.toFloat())
        if (mirror) postScale(-1f, 1f)
    }
    val framed = Bitmap.createBitmap(
        source, rect.left, rect.top, rect.width(), rect.height(), matrix, true,
    )
    if (framed != source) source.recycle()
    return framed
}

/** How long the spotted-code chip stays after the last frame that showed the code (#1156). */
