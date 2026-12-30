package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

data class ScannedBtDevice(
    val name: String,
    val address: String,
    val isBonded: Boolean,
    val isLikelyOla: Boolean,
)

data class BluetoothScanState(
    val adapterAvailable: Boolean = false,
    val adapterEnabled: Boolean = false,
    val hasPermission: Boolean = false,
    val isScanning: Boolean = false,
    val statusText: String = "Tap Scan to find paired or nearby Ola S1 Bluetooth devices",
    val devices: List<ScannedBtDevice> = emptyList(),
)

/**
 * Real Android Bluetooth paired-device reader & nearby scanner (zero mock devices).
 * Uses `BluetoothManager` safely on phones and scooter head units.
 */
class RealBluetoothHelper(
    private val context: Context,
    private val onStateChanged: (BluetoothScanState) -> Unit,
) {
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = btManager?.adapter

    private val discoveredMap = LinkedHashMap<String, ScannedBtDevice>()
    private var receiverRegistered = false
    private var state = BluetoothScanState()

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            emptyArray()
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                hasConnectPermission()
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    if (!hasConnectPermission()) return
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    device?.let { addDevice(it, isBonded = it.bondState == BluetoothDevice.BOND_BONDED) }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    emitState(
                        state.copy(
                            isScanning = false,
                            statusText = if (discoveredMap.isEmpty()) {
                                "No Bluetooth devices found nearby"
                            } else {
                                "Found ${discoveredMap.size} Bluetooth device(s)"
                            },
                            devices = sortedDevices(),
                        )
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val btAdapter = adapter
        if (btAdapter == null) {
            emitState(
                BluetoothScanState(
                    adapterAvailable = false,
                    adapterEnabled = false,
                    hasPermission = hasConnectPermission(),
                    statusText = "No Bluetooth hardware on this device",
                )
            )
            return
        }
        val perm = hasConnectPermission()
        val enabled = runCatching { btAdapter.isEnabled }.getOrDefault(false)
        if (!perm) {
            emitState(
                BluetoothScanState(
                    adapterAvailable = true,
                    adapterEnabled = enabled,
                    hasPermission = false,
                    statusText = "Allow Nearby Devices / Bluetooth permission to view paired devices",
                )
            )
            return
        }
        if (!enabled) {
            emitState(
                BluetoothScanState(
                    adapterAvailable = true,
                    adapterEnabled = false,
                    hasPermission = true,
                    statusText = "Bluetooth is OFF. Turn it on to connect to Ola S1.",
                )
            )
            return
        }

        discoveredMap.clear()
        runCatching {
            btAdapter.bondedDevices?.forEach { device ->
                addDevice(device, isBonded = true, emitNow = false)
            }
        }
        emitState(
            BluetoothScanState(
                adapterAvailable = true,
                adapterEnabled = true,
                hasPermission = true,
                isScanning = false,
                statusText = if (discoveredMap.isEmpty()) {
                    "No paired devices yet. Tap Scan Nearby or Open Bluetooth Settings."
                } else {
                    "${discoveredMap.size} paired device(s) loaded"
                },
                devices = sortedDevices(),
            )
        )
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshPairedDevices()
        val btAdapter = adapter ?: return
        if (!hasScanPermission()) {
            emitState(
                state.copy(
                    hasPermission = false,
                    statusText = "Allow Bluetooth scan permission to search nearby devices",
                )
            )
            return
        }
        if (!runCatching { btAdapter.isEnabled }.getOrDefault(false)) return

        registerReceiverIfNeeded()
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            val started = btAdapter.startDiscovery()
            emitState(
                state.copy(
                    isScanning = started,
                    statusText = if (started) "Scanning for nearby Ola S1 devices..." else "Could not start Bluetooth scan",
                    devices = sortedDevices(),
                )
            )
        }.onFailure {
            emitState(
                state.copy(
                    isScanning = false,
                    statusText = "Bluetooth scan unavailable: ${it.javaClass.simpleName}",
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        runCatching {
            if (hasScanPermission() && adapter?.isDiscovering == true) {
                adapter.cancelDiscovery()
            }
        }
        unregisterReceiverIfNeeded()
        if (state.isScanning) {
            emitState(state.copy(isScanning = false))
        }
    }

    fun openBluetoothSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    @SuppressLint("MissingPermission")
    private fun addDevice(device: BluetoothDevice, isBonded: Boolean, emitNow: Boolean = true) {
        val address = device.address ?: return
        val rawName = runCatching { device.name }.getOrNull()?.trim().orEmpty()
        val displayName = rawName.ifBlank { "Unnamed device" }
        val lower = displayName.lowercase()
        val likelyOla = "ola" in lower || "moveos" in lower || "s1 pro" in lower || "s1 air" in lower || "s1 x" in lower || "s1" == lower
        discoveredMap[address] = ScannedBtDevice(
            name = displayName,
            address = address,
            isBonded = isBonded || discoveredMap[address]?.isBonded == true,
            isLikelyOla = likelyOla,
        )
        if (emitNow) {
            emitState(state.copy(devices = sortedDevices()))
        }
    }

    private fun sortedDevices(): List<ScannedBtDevice> {
        return discoveredMap.values.sortedWith(
            compareByDescending<ScannedBtDevice> { it.isLikelyOla }
                .thenByDescending { it.isBonded }
                .thenBy { it.name.lowercase() }
        )
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        runCatching {
            ContextCompat.registerReceiver(context, discoveryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            receiverRegistered = true
        }
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(discoveryReceiver) }
        receiverRegistered = false
    }

    private fun emitState(next: BluetoothScanState) {
        state = next
        onStateChanged(next)
    }
}
