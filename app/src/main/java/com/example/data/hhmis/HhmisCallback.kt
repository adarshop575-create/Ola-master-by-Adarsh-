package com.example.data.hhmis

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.util.Log

interface HhmisListener {
    fun onUpdate(ordinal: Int, value: Any?)
    fun onPasscodeVerify(success: Boolean, remainingAttempts: Int)
    fun onScooterUnlocked()
    fun onVolumeUpdate(level: Int)
    fun onRangeByMode(eco: Int, normal: Int, sport: Int, hyper: Int)
    fun onVdpCallbackMissing()
    fun onHardwareInfo(id: Int, value: String)
    fun onNotificationPopup(id: Int, type: Int, status: Boolean)
    fun onSunTimes(sunrise: String, sunset: String)
    fun onMotorVolume(level: Int)
    fun onChimeVolume(level: Int)
}

/**
 * Server-side Binder receiver for `com.android.hmiserverapp.IClientServiceInterfaceCallback`.
 *
 * Profile detail parcels (TX 4, TX 5) are acknowledged and deliberately unread
 * because they carry sensitive rider credentials/passcodes.
 */
class HhmisCallback(private val listener: HhmisListener) : Binder() {
    companion object {
        const val DESCRIPTOR = "com.android.hmiserverapp.IClientServiceInterfaceCallback"
        private const val TAG = "HhmisCallback"
        private const val TX_PASSCODE_VERIFY = 1
        private const val TX_HARDWARE_INFO = 2
        private const val TX_WIDGET_INFO = 3
        private const val TX_PROFILE_DETAIL = 4
        private const val TX_NEW_PROFILE_DETAIL = 5
        private const val TX_SCOOTER_UNLOCKED = 6
        private const val TX_SUN_TIMES = 8
        private const val TX_VOLUME_UPDATE = 9
        private const val TX_MOTOR_VOLUME = 10
        private const val TX_CHIME_VOLUME = 11
        private const val TX_POPUP_COMMAND = 12
        private const val TX_RANGE_BY_MODE = 13
        private const val TX_NOTIFICATION_POPUP = 14
        private const val TX_VDP_MISSING = 15
        private const val TX_VOID_UPDATE = 16
        private const val TX_BOOL_UPDATE = 17
        private const val TX_INT_UPDATE = 18
        private const val TX_STRING_UPDATE = 19
        private const val TX_FLOAT_UPDATE = 20
    }

    init {
        attachInterface(null, DESCRIPTOR)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code < IBinder.FIRST_CALL_TRANSACTION || code > IBinder.LAST_CALL_TRANSACTION) {
            return super.onTransact(code, data, reply, flags)
        }
        try {
            data.enforceInterface(DESCRIPTOR)
            when (code) {
                TX_PASSCODE_VERIFY -> {
                    val ok = data.readInt() != 0
                    val remaining = data.readInt()
                    listener.onPasscodeVerify(ok, remaining)
                }
                TX_HARDWARE_INFO -> {
                    val id = data.readInt()
                    val value = data.readString() ?: ""
                    listener.onHardwareInfo(id, value)
                }
                TX_WIDGET_INFO, TX_PROFILE_DETAIL, TX_NEW_PROFILE_DETAIL, TX_POPUP_COMMAND -> {
                    // Acknowledge safely without reading sensitive profile/passcode data.
                }
                TX_SCOOTER_UNLOCKED -> listener.onScooterUnlocked()
                TX_SUN_TIMES -> {
                    val sunrise = data.readString() ?: ""
                    val sunset = data.readString() ?: ""
                    listener.onSunTimes(sunrise, sunset)
                }
                TX_VOLUME_UPDATE -> listener.onVolumeUpdate(data.readInt())
                TX_MOTOR_VOLUME -> listener.onMotorVolume(data.readInt())
                TX_CHIME_VOLUME -> listener.onChimeVolume(data.readInt())
                TX_RANGE_BY_MODE -> {
                    val normal = data.readInt()
                    val hyper = data.readInt()
                    val sport = data.readInt()
                    val eco = data.readInt()
                    listener.onRangeByMode(eco = eco, normal = normal, sport = sport, hyper = hyper)
                }
                TX_NOTIFICATION_POPUP -> {
                    val id = data.readInt()
                    val type = data.readInt()
                    val status = data.readInt() != 0
                    listener.onNotificationPopup(id, type, status)
                }
                TX_VDP_MISSING -> listener.onVdpCallbackMissing()
                TX_VOID_UPDATE -> readCmd(data)?.let { listener.onUpdate(it, null) }
                TX_BOOL_UPDATE -> {
                    val cmd = readCmd(data)
                    val v = data.readInt() != 0
                    cmd?.let { listener.onUpdate(it, v) }
                }
                TX_INT_UPDATE -> {
                    val cmd = readCmd(data)
                    val v = data.readInt()
                    cmd?.let { listener.onUpdate(it, v) }
                }
                TX_STRING_UPDATE -> {
                    val cmd = readCmd(data)
                    val v = data.readString() ?: ""
                    cmd?.let { listener.onUpdate(it, v) }
                }
                TX_FLOAT_UPDATE -> {
                    val cmd = readCmd(data)
                    val v = data.readFloat()
                    cmd?.let { listener.onUpdate(it, v) }
                }
                else -> Unit
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Dropped callback tx=$code: ${e.message}")
        }
        reply?.writeNoException()
        return true
    }

    private fun readCmd(data: Parcel): Int? = if (data.readInt() != 0) data.readInt() else null
}
