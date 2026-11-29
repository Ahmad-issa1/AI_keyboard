package com.wasimaster.wmkeyboard.core.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import androidx.core.content.ContextCompat
import com.wasimaster.wmkeyboard.config.BuildConfig

/**
 * Keyboard features that run through [ShellAccess] (Shizuku or root), beyond
 * the app launcher's window routes, which predate them and keep their own
 * rows.
 *
 * Two gates, both closed by default:
 *
 *  * [offered]: the Google Play build has none of this. Reading another app's
 *    window through `uiautomator` and granting the keyboard its own special
 *    access are the same powers Play refused the accessibility services and
 *    screenshot watcher for (see ChannelFeatures in :app), only reached by a
 *    side door. F-Droid's and GitHub's builds offer them.
 *  * the master switch, [isEnabled]: nothing here runs, and no row but the
 *    switch itself shows, until the user turns it on.
 *
 * Stored in device-protected preferences of their own rather than the
 * settings DataStore, so a settings backup does not carry them: each grant is
 * one device's Shizuku or root, and a restored "on" on a phone without either
 * would be a switch wired to nothing.
 */
object ShellFeatures {

    /** Whether this build has the features at all. */
    val offered: Boolean = !BuildConfig.ENABLE_PLAY_STORE

    private const val PREFS = "shell_features"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_REPLY_SCREEN = "reply_screen"
    private const val KEY_CAPTURE = "screen_capture"

    /** The master switch: "Use Shizuku or root for keyboard features". */
    fun isEnabled(context: Context): Boolean = offered && prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, on: Boolean) {
        // Disabled in custom slim build
    }

    /** The AI reply panel reads the chat on screen as it opens. */
    fun replyReadsScreen(context: Context): Boolean =
        isEnabled(context) && replyReadsScreenSetting(context)

    /** The stored switch alone, for its row while the master switch is off. */
    fun replyReadsScreenSetting(context: Context): Boolean = prefs(context).getBoolean(KEY_REPLY_SCREEN, false)

    fun setReplyReadsScreen(context: Context, on: Boolean) {
        // Disabled in custom slim build
    }

    /**
     * OCR, Translate's photo side and the AI reply panel offer a "Capture
     * screen" button ([ScreenCapture]) that needs no consent dialog.
     */
    fun capturesScreen(context: Context): Boolean = isEnabled(context) && capturesScreenSetting(context)

    fun capturesScreenSetting(context: Context): Boolean = prefs(context).getBoolean(KEY_CAPTURE, false)

    fun setCapturesScreen(context: Context, on: Boolean) {
        // Disabled in custom slim build
    }

    private fun prefs(context: Context) = deviceContext(context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun deviceContext(context: Context): Context =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) context.createDeviceProtectedStorageContext() else context
}

/**
 * One-shot grants the shell can make that an app cannot make for itself.
 * Each returns whether the command succeeded; null when no door is open.
 *
 * None of these hides anything: every grant lands where Android shows it
 * (Settings › Apps, Notification access, Accessibility, the keyboard list),
 * and is taken back there the usual way.
 */
object ShellGrants {

    /**
     * What Android answered to the last grant it refused, in its own words
     * and one line long, or null when it said nothing or the grant worked.
     * The row shows it: "Android refused" alone told nobody why (#1628).
     */
    @Volatile
    var lastRefusal: String? = null
        private set

    /** Runs one grant and keeps what Android said when it failed. */
    private suspend fun grant(context: Context, command: String): Boolean? {
        return null
    }

    /**
     * The line of a failed command's [output] that says why. A failed `pm`
     * or `cmd` prints the exception with its whole trace after it, under a
     * first line that only names the command.
     */
    fun refusalIn(output: String): String? {
        return null
    }

    private const val MAX_REFUSAL = 200

    /**
     * `pm grant` for this app, in the user it runs in. Without `--user` the
     * grant goes to the phone's main user, so a copy in a work profile or a
     * second user stayed without it while the command reported success.
     */
    private fun pmGrant(context: Context, permission: String): String =
        "pm grant --user ${currentUser()} ${context.packageName} $permission"

    /** The Android user this app runs in. */
    private fun currentUser(): Int = android.os.Process.myUid() / PER_USER_RANGE

    private const val PER_USER_RANGE = 100_000

    /** Enables the keyboard in the system list and makes it the current one. */
    suspend fun makeDefaultKeyboard(context: Context, imeService: String): Boolean? {
        return null
    }

    /**
     * The dangerous permissions the app declares and does not hold yet,
     * by [PackageInfo.requestedPermissions]. Background location is left out:
     * nothing in the keyboard reads location in the background.
     */
    fun missingRuntimePermissions(context: Context): List<String> {
        return emptyList()
    }

    @Suppress("DEPRECATION")
    private fun PermissionInfo.isDangerous(): Boolean {
        return false
    }

    /** What [grantRuntimePermissions] did: [granted] of the [asked] that were missing. */
    data class GrantOutcome(val granted: Int, val asked: Int)

    /**
     * Grants every [missingRuntimePermissions] entry; null with no shell.
     * One that Android refuses (a permission another app defines, installed
     * after the keyboard, cannot be granted) does not stop the rest.
     */
    suspend fun grantRuntimePermissions(context: Context): GrantOutcome? {
        return null
    }

    fun canWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * WRITE_SECURE_SETTINGS, which the launcher's freeform row and others use
     * without a shell after. Read back, because `pm grant` also succeeds
     * where Android then leaves the permission as it was.
     */
    suspend fun grantWriteSecureSettings(context: Context): Boolean? =
        grant(context, pmGrant(context, Manifest.permission.WRITE_SECURE_SETTINGS))
            ?.let { it && canWriteSecureSettings(context) }

    /** Notification access for [listenerService]: one-time codes and media controls. */
    suspend fun allowNotificationListener(context: Context, listenerService: String): Boolean? {
        return null
    }

    private const val SENSITIVE_PERMISSION = "android.permission.RECEIVE_SENSITIVE_NOTIFICATIONS"

    /**
     * The app op of the same name, which is what [allowSensitiveNotifications]
     * allows and what Android reads when the permission is not held. Named
     * outright: Android ties no permission to this op, so asking for it with
     * `permissionToOp` finds nothing, and the row said "Not granted" for ever,
     * however often it had worked (#1628).
     */
    private const val SENSITIVE_OP = "android:receive_sensitive_notifications"

    /**
     * Whether Android 15+ lets the notification listener read one-time codes.
     * Without RECEIVE_SENSITIVE_NOTIFICATIONS (signature|role, so no prompt
     * can grant it) the listener gets "Sensitive notification content hidden"
     * instead of the code. Always true before Android 15.
     */
    fun readsSensitiveNotifications(context: Context): Boolean {
        return false
    }

    /**
     * Allows the app op behind RECEIVE_SENSITIVE_NOTIFICATIONS, then rebinds
     * [listenerService] so the listener is trusted from its next notification
     * on. The rebind's allow_listener always runs, so a failed disallow never
     * leaves notification access off. Read back as well, so the answer is
     * what Android now says rather than that the commands ran.
     */
    suspend fun allowSensitiveNotifications(context: Context, listenerService: String): Boolean? {
        return null
    }

    /**
     * Turns [service] on in Accessibility, keeping every service already on.
     * `settings` writes the list as given, so the current one is read first.
     */
    suspend fun enableAccessibilityService(context: Context, service: String): Boolean? {
        return null
    }

    /** Makes [spellService] the system spell checker, for every app's text fields. */
    suspend fun useSpellChecker(context: Context, spellService: String): Boolean? {
        return null
    }

    /** Whether [spellService] is the system spell checker now. Needs no shell: the setting is readable. */
    fun isSpellChecker(context: Context, spellService: String): Boolean {
        return false
    }
}
