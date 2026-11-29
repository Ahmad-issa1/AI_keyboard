package com.wasimaster.wmkeyboard.core.clock

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Vibrator
import com.wasimaster.wmkeyboard.core.debug.DebugLog
import com.wasimaster.wmkeyboard.core.notify.NotificationIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Starts the ringing, by the service when Android allows, by a loud notification when not. */
object ClockRinger {

    fun start(context: Context) {
        // Disabled in custom slim build
    }
}

/**
 * Rings: plays the sound, vibrates, keeps the ring notification up, and stops
 * the moment nothing is left ringing.
 *
 * The one piece of this app that runs as a foreground service, and only while
 * something rings: an alarm whose sound depends on the process staying alive
 * would fall silent the first time Android tidied memory at 6 a.m. It gives up
 * by itself after the auto-silence time, logging the ring as missed, so a
 * phone left at home does not ring all day.
 */
class ClockRingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var started = false
    private var fadeStep = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val store = ClockStore.get(this)
        val ringing = store.data.ringing
        val notification = ClockNotifications.ringNotification(this, ringing, loud = false)
        val foreground = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationIds.CLOCK_RING, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED,
                )
            } else {
                startForeground(NotificationIds.CLOCK_RING, notification)
            }
        }
        if (foreground.isFailure) {
            DebugLog.w("Clock", "startForeground refused: ${foreground.exceptionOrNull()?.javaClass?.simpleName}")
            ClockNotifications.postFallbackRing(this, ringing)
            stopSelf()
            return START_NOT_STICKY
        }
        if (ringing.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!started) {
            started = true
            begin(ringing)
            scope.launch {
                store.state.map { it.ringing }.distinctUntilChanged().collect { now ->
                    if (now.isEmpty()) {
                        stopSelf()
                    } else {
                        runCatching {
                            androidx.core.app.NotificationManagerCompat.from(this@ClockRingService)
                                .notify(NotificationIds.CLOCK_RING, ClockNotifications.ringNotification(this@ClockRingService, now, loud = false))
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun begin(ringing: List<Ringing>) {
        // Disabled in custom slim build
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { vibrator?.cancel() }
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        ClockNotifications.cancelRing(this)
        super.onDestroy()
    }

    companion object {
        /** On 0.6 s, off 0.4 s, from the start. */
        val VIBRATION = longArrayOf(0, 600, 400)

        private const val MIN_VOLUME = 0.05f
        private const val FADE_TICK_MS = 250
    }
}
