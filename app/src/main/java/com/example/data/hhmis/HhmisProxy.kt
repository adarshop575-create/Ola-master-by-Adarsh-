package com.example.data.hhmis

import android.os.IBinder
import android.os.Parcel

/**
 * Hand-rolled Binder proxy for `com.android.hmiserverapp.IClientServiceInterface`.
 *
 * Firmware OTA transactions (TX 8 download, TX 9 install, TX 10 triggerReceviedOnHMI)
 * are deliberately omitted for scooter safety.
 */
class HhmisProxy(private val remote: IBinder) {
    companion object {
        const val DESCRIPTOR = "com.android.hmiserverapp.IClientServiceInterface"
        private const val TX_ADD_CALLBACK = 1
        private const val TX_REMOVE_CALLBACK = 2
        private const val TX_PASSCODE_ENTERED = 3
        private const val TX_SYSTEM_BRIGHTNESS = 4
        private const val TX_POPUP_ACKNOWLEDGED = 7
        private const val TX_UPDATE_VOLUME = 11
        private const val TX_UPDATE_MOTOR_VOLUME = 12
        private const val TX_UPDATE_CHIME_VOLUME = 13
        private const val TX_VOID_CMD = 14
        private const val TX_BOOL_CMD = 15
        private const val TX_INT_CMD = 16
        private const val TX_STRING_CMD = 17
    }

    val isAlive: Boolean get() = remote.isBinderAlive

    fun addCallback(callback: IBinder) = transact(TX_ADD_CALLBACK, oneway = false) {
        writeStrongBinder(callback)
    }

    fun removeCallback(callback: IBinder) = transact(TX_REMOVE_CALLBACK, oneway = false) {
        writeStrongBinder(callback)
    }

    fun onPopUpCommandAcknowledged() = transact(TX_POPUP_ACKNOWLEDGED, oneway = false) {}

    fun voidCmd(cmdOrdinal: Int) = transact(TX_VOID_CMD, oneway = true) {
        writeCmd(cmdOrdinal)
    }

    fun boolCmd(cmdOrdinal: Int, value: Boolean) = transact(TX_BOOL_CMD, oneway = true) {
        writeCmd(cmdOrdinal)
        writeInt(if (value) 1 else 0)
    }

    fun intCmd(cmdOrdinal: Int, value: Int) = transact(TX_INT_CMD, oneway = true) {
        writeCmd(cmdOrdinal)
        writeInt(value)
    }

    fun stringCmd(cmdOrdinal: Int, value: String) = transact(TX_STRING_CMD, oneway = true) {
        writeCmd(cmdOrdinal)
        writeString(value)
    }

    fun updateVolume(level: Int) = transact(TX_UPDATE_VOLUME, oneway = false) {
        writeInt(level.coerceIn(0, 100))
    }

    fun updateMotorVolume(level: Int) = transact(TX_UPDATE_MOTOR_VOLUME, oneway = false) {
        writeInt(level.coerceIn(0, 14))
    }

    fun updateChimeVolume(level: Int) = transact(TX_UPDATE_CHIME_VOLUME, oneway = false) {
        writeInt(level.coerceIn(0, 14))
    }

    fun updateSystemBrightness(level: Int, persist: Boolean) = transact(TX_SYSTEM_BRIGHTNESS, oneway = false) {
        writeInt(level.coerceIn(10, 100))
        writeInt(if (persist) 1 else 0)
    }

    fun onPasscodeEntered(code: String, verifyOnly: Boolean) = transact(TX_PASSCODE_ENTERED, oneway = false) {
        writeString(code)
        writeInt(if (verifyOnly) 1 else 0)
    }

    private fun Parcel.writeCmd(ordinal: Int) {
        writeInt(1)
        writeInt(ordinal)
    }

    private inline fun transact(code: Int, oneway: Boolean, write: Parcel.() -> Unit) {
        val data = Parcel.obtain()
        val reply = if (oneway) null else Parcel.obtain()
        try {
            data.writeInterfaceToken(DESCRIPTOR)
            data.write()
            remote.transact(code, data, reply, if (oneway) IBinder.FLAG_ONEWAY else 0)
            reply?.readException()
        } finally {
            reply?.recycle()
            data.recycle()
        }
    }
}
