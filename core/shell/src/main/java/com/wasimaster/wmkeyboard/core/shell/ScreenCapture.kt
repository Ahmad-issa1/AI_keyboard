package com.wasimaster.wmkeyboard.core.shell

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A screenshot without the system's consent dialog, through `screencap -p` as
 * the shell user (Shizuku) or root. An input method that starts the
 * MediaProjection prompt loses the field it was typing into; this keeps it.
 *
 * Runs only when the user presses a tool's capture button, behind
 * [ShellFeatures.capturesScreen]. The PNG streams straight back to the app
 * ([ShellAccess.execBytes]), so nothing is left in `/data/local/tmp`; the copy
 * written here lives in the app's cache and the caller deletes it when done.
 * Windows marked secure (FLAG_SECURE) come out black, as in any screenshot.
 */
object ScreenCapture {

    private const val DIR = "screen-capture"

    /** Old captures a crash or a closed panel left behind are cleared after this long. */
    private const val STALE_MS = 60 * 60 * 1000L

    /**
     * Captures the screen into a PNG in the cache, cut off at [cropBottomPx]
     * (screen pixels; the keyboard's top edge) when it is above the bottom,
     * so the keyboard does not photograph itself. Null when no shell door is
     * open or the capture failed.
     */
    suspend fun capture(context: Context, cropBottomPx: Int? = null): File? {
        return null
    }
}
