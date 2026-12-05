package com.shilapi.xcertplay.media

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.content.Context
import android.os.SystemClock

/**
 * Keeps CarPlay music off the head unit's own speaker while the car's Bluetooth audio is still
 * connecting. When the car wakes, the dash and CarPlay are often back a few seconds before the car
 * has connected to the dash as a Bluetooth audio device; music that starts in that gap plays from
 * the dash speaker and then jumps to the car (owner, 5 Nov).
 *
 * So when music starts while it doesn't go to Bluetooth, and the dash is paired with a car audio
 * device (Bluetooth class audio/video, as the Tesla is), music is dropped until the car link is
 * there. It used to give up after 20 s and play on the dash, but in a car the dash speaker can't be
 * heard: on 5 Dec the car's link didn't come back after a sleep and the music went silently to the
 * dash. Now it holds for as long as the dash stays paired with a car (the dash retries the link,
 * CarBluetoothRetry in Binnacle), with a reminder in the log every [REMIND_MS]. A dash that isn't
 * paired with a car never holds; calls and Siri are never held.
 */
internal object CarAudioGate {
    private const val REMIND_MS = 60_000L
    private const val CHECK_EVERY_MS = 250L

    @Volatile private var held = false
    @Volatile private var heldSince = 0L
    @Volatile private var reminded = 0L
    @Volatile private var lastCheck = 0L
    @Volatile private var lastHolding = false
    private var appContext: Context? = null
    /** The session's file log (from the music start), so hold and release lines are kept with it. */
    @Volatile private var fileLog: (String) -> Unit = {}

    /** Music is starting (a new media stream): hold it if the car's audio isn't connected yet. */
    fun onMusicStart(context: Context, log: (String) -> Unit) {
        val app = context.applicationContext
        appContext = app
        fileLog = log
        if (CarLinkVolume.musicGoesToBluetooth(app) || !pairedWithCarAudio()) {
            if (held) CarBluetoothRetry.stop()
            held = false
            return
        }
        heldSince = SystemClock.elapsedRealtime()
        reminded = heldSince
        lastCheck = 0L
        lastHolding = true
        held = true
        log("music held until the car's Bluetooth audio connects")
        CarBluetoothRetry.start(app, log)
    }

    /** True while music should be dropped. Cheap enough for every audio buffer. */
    fun holding(logcat: (String) -> Unit): Boolean {
        if (!held) return false
        val log: (String) -> Unit = { logcat(it); fileLog(it) }
        val now = SystemClock.elapsedRealtime()
        if (now - lastCheck < CHECK_EVERY_MS) return lastHolding
        lastCheck = now
        val app = appContext ?: return false
        val holding = when {
            CarLinkVolume.musicGoesToBluetooth(app) -> {
                log("car Bluetooth audio connected after ${(now - heldSince) / 1000} s; music released")
                false
            }
            !pairedWithCarAudio() -> {
                log("no longer paired with a car; playing on this unit")
                false
            }
            else -> true
        }
        if (!holding) {
            held = false
            CarBluetoothRetry.stop()
        }
        else if (now - reminded >= REMIND_MS) {
            reminded = now
            log("music still held: car Bluetooth audio not connected for ${(now - heldSince) / 1000} s")
        }
        lastHolding = holding
        return holding
    }

    @Suppress("MissingPermission")
    private fun pairedWithCarAudio(): Boolean = runCatching {
        BluetoothAdapter.getDefaultAdapter()?.bondedDevices.orEmpty().any {
            it.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
        }
    }.getOrDefault(false)
}
