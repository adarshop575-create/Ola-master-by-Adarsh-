package com.example.data.hhmis

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import kotlin.math.min

enum class HhmisLinkState(val label: String) {
    NOT_INSTALLED("NOT ON DEVICE"),
    BINDING("CONNECTING..."),
    CONNECTED("SCOOTER LIVE"),
    PERMISSION_DENIED("ACCESS DENIED"),
    BIND_FAILED("BIND FAILED"),
    DISCONNECTED("DISCONNECTED"),
}

data class InstalledOlaPackage(
    val packageName: String,
    val label: String,
    val versionName: String,
)

data class HhmisSnapshot(
    val linkState: HhmisLinkState = HhmisLinkState.NOT_INSTALLED,
    val hhmisVersion: String = "",
    val contractName: String = "",
    val contractChecked: Boolean = false,
    val contractSource: String = "",
    val packetsReceived: Long = 0L,
    val lastPacketTimeMs: Long = 0L,
    val lastError: String = "",
    val installedPackages: List<InstalledOlaPackage> = emptyList(),
)

/**
 * Real Binder/AIDL client for Ola S1's `com.android.hmiserverapp.VehicleParserService`.
 *
 * - On an actual Ola S1 head unit (Gen 1/2/3 MoveOS 4/5), binds directly to HHMIS,
 *   registers `HhmisCallback`, streams real VCU/BMS/MCU events, and dispatches safe commands.
 * - On a standard Android phone/emulator where HHMIS is absent, cleanly reports
 *   `HhmisLinkState.NOT_INSTALLED` without crashing or fabricating fake data.
 */
class HhmisConnection(
    private val context: Context,
    private val onEvent: (key: String, value: Any?) -> Unit,
    private val onSnapshotChanged: (HhmisSnapshot) -> Unit,
) : HhmisListener {

    companion object {
        private const val TAG = "HhmisConnection"
        const val HHMIS_PACKAGE = "com.android.hmiserverapp"
        val COMPONENT = ComponentName(
            HHMIS_PACKAGE,
            "com.android.hmiserverapp.VehicleParserService",
        )
        private val BACKOFF_SECONDS = longArrayOf(2, 4, 8, 16, 30)
        private const val VDP_REBIND_MS = 600L

        val KNOWN_OLA_PACKAGES = listOf(
            "com.android.hmiserverapp" to "HMI Vehicle Server",
            "com.olaelectric.vehicleparser" to "Vehicle Parser (VDP)",
            "com.olaelectric.vehiclestatemanager" to "Vehicle State Manager",
            "com.olaelectric.vehiclerangeservice" to "Range Service",
            "com.olaelectric.hmiclient" to "Stock HMI Client",
            "com.olaelectric.connectivityservice" to "Connectivity Service",
            "com.olaelectric.profilemanagerservice" to "Profile Manager",
            "com.olaelectric.cloudconnectivitymanager" to "Cloud Manager",
            "com.olaelectric.dataaggregator" to "Data Aggregator",
            "com.olaelectric.olaevnavigation" to "Ola Navigation",
        )
    }

    private val main = Handler(Looper.getMainLooper())
    private val callback = HhmisCallback(this)

    @Volatile
    private var proxy: HhmisProxy? = null
    private var binder: IBinder? = null

    @Volatile
    private var contract: StockContract? = null
    private var bound = false
    private var started = false
    private var lost = false
    private var attempt = 0

    private var snapshot = HhmisSnapshot()

    val isConnected: Boolean get() = snapshot.linkState == HhmisLinkState.CONNECTED && proxy?.isAlive == true

    private val rebindRunnable = Runnable { bindInternal() }

    private val deathRecipient = IBinder.DeathRecipient {
        main.post { onLost("HHMIS binder died") }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            val p = HhmisProxy(service)
            try {
                service.linkToDeath(deathRecipient, 0)
            } catch (_: RemoteException) {
                onLost("Remote service already dead")
                return
            }

            binder = service
            proxy = p
            attempt = 0
            lost = false

            val installedVersion = readPackageVersion(HHMIS_PACKAGE)
            val resolvedContract = StockContract.identify(installedVersion)
            contract = resolvedContract

            val registered = runCatching {
                p.addCallback(callback)
                true
            }.getOrElse { e ->
                Log.w(TAG, "addCallback failed: ${e.message}")
                updateSnapshot(
                    snapshot.copy(
                        linkState = HhmisLinkState.BIND_FAILED,
                        lastError = "Callback registration failed: ${e.javaClass.simpleName}",
                    )
                )
                false
            }

            if (registered) {
                updateSnapshot(
                    snapshot.copy(
                        linkState = HhmisLinkState.CONNECTED,
                        hhmisVersion = installedVersion,
                        contractName = resolvedContract.name,
                        contractChecked = resolvedContract.checked,
                        contractSource = resolvedContract.source,
                        lastError = "",
                    )
                )
                onEvent("_connected", true)
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            onLost("Service disconnected")
        }

        override fun onBindingDied(name: ComponentName) {
            onLost("Binding died")
        }

        override fun onNullBinding(name: ComponentName) {
            onLost("Service returned null binding")
        }
    }

    fun start() {
        if (started) return
        started = true
        val installed = scanInstalledOlaPackages()
        val hhmisEntry = installed.firstOrNull { it.packageName == HHMIS_PACKAGE }

        if (hhmisEntry == null) {
            updateSnapshot(
                snapshot.copy(
                    linkState = HhmisLinkState.NOT_INSTALLED,
                    hhmisVersion = "",
                    contractName = "",
                    contractChecked = false,
                    contractSource = "",
                    installedPackages = installed,
                    lastError = "com.android.hmiserverapp not found on this device",
                )
            )
            return
        }

        val resolved = StockContract.identify(hhmisEntry.versionName)
        contract = resolved
        updateSnapshot(
            snapshot.copy(
                linkState = HhmisLinkState.BINDING,
                hhmisVersion = hhmisEntry.versionName,
                contractName = resolved.name,
                contractChecked = resolved.checked,
                contractSource = resolved.source,
                installedPackages = installed,
                lastError = "",
            )
        )
        bindInternal()
    }

    fun retryNow() {
        stop()
        attempt = 0
        start()
    }

    fun stop() {
        started = false
        main.removeCallbacks(rebindRunnable)
        runCatching {
            proxy?.removeCallback(callback)
        }
        dropBinder()
        unbind()
        if (snapshot.linkState == HhmisLinkState.CONNECTED || snapshot.linkState == HhmisLinkState.BINDING) {
            updateSnapshot(snapshot.copy(linkState = HhmisLinkState.DISCONNECTED))
            onEvent("_connected", false)
        }
    }

    private fun bindInternal() {
        if (!started) return
        lost = false
        updateSnapshot(snapshot.copy(linkState = HhmisLinkState.BINDING))

        var errText = ""
        var denied = false
        val ok = try {
            context.bindService(
                Intent().setComponent(COMPONENT),
                connection,
                Context.BIND_AUTO_CREATE,
            )
        } catch (e: SecurityException) {
            denied = true
            errText = e.message ?: "SecurityException binding to HHMIS"
            Log.w(TAG, "Bind refused: $errText")
            false
        } catch (e: Exception) {
            errText = e.message ?: e.javaClass.simpleName
            Log.w(TAG, "Bind failed: $errText")
            false
        }

        bound = ok
        if (!ok) {
            runCatching { context.unbindService(connection) }
            updateSnapshot(
                snapshot.copy(
                    linkState = if (denied) HhmisLinkState.PERMISSION_DENIED else HhmisLinkState.BIND_FAILED,
                    lastError = errText.ifBlank { "bindService returned false" },
                )
            )
            scheduleRebind()
        }
    }

    private fun onLost(reason: String) {
        if (lost) return
        lost = true
        Log.i(TAG, "HHMIS lost: $reason")
        dropBinder()
        unbind()
        updateSnapshot(
            snapshot.copy(
                linkState = HhmisLinkState.DISCONNECTED,
                lastError = reason,
            )
        )
        onEvent("_connected", false)
        scheduleRebind()
    }

    private fun restartForParser() {
        if (!started || lost) return
        lost = true
        dropBinder()
        unbind()
        updateSnapshot(
            snapshot.copy(
                linkState = HhmisLinkState.BINDING,
                lastError = "Rebinding after VDP parser restart",
            )
        )
        onEvent("_connected", false)
        main.removeCallbacks(rebindRunnable)
        main.postDelayed(rebindRunnable, VDP_REBIND_MS)
    }

    private fun scheduleRebind() {
        if (!started) return
        main.removeCallbacks(rebindRunnable)
        val delaySec = BACKOFF_SECONDS[min(attempt, BACKOFF_SECONDS.size - 1)]
        attempt++
        main.postDelayed(rebindRunnable, delaySec * 1000L)
    }

    private fun dropBinder() {
        runCatching { binder?.unlinkToDeath(deathRecipient, 0) }
        binder = null
        proxy = null
    }

    private fun unbind() {
        if (!bound) return
        bound = false
        runCatching { context.unbindService(connection) }
    }

    // --- Safe command methods ---
    fun sendVoidCmd(name: String): Boolean {
        val ordinal = contract?.command(name) ?: return false
        return runCommand { voidCmd(ordinal) }
    }

    fun sendIntCmd(name: String, value: Int): Boolean {
        val ordinal = contract?.command(name) ?: return false
        return runCommand { intCmd(ordinal, value) }
    }

    fun sendBoolCmd(name: String, value: Boolean): Boolean {
        val ordinal = contract?.command(name) ?: return false
        return runCommand { boolCmd(ordinal, value) }
    }

    fun sendStringCmd(name: String, value: String): Boolean {
        val ordinal = contract?.command(name) ?: return false
        return runCommand { stringCmd(ordinal, value) }
    }

    fun sendBrightness(levelPct: Int): Boolean = runCommand {
        updateSystemBrightness(levelPct, persist = true)
    }

    fun sendVolume(levelPct: Int): Boolean = runCommand {
        updateVolume(levelPct)
    }

    fun sendPasscode(code: String, verifyOnly: Boolean = false): Boolean = runCommand {
        onPasscodeEntered(code, verifyOnly)
    }

    private inline fun runCommand(block: HhmisProxy.() -> Unit): Boolean {
        val p = proxy ?: return false
        if (!p.isAlive) return false
        return try {
            p.block()
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "HHMIS command RemoteException: ${e.message}")
            updateSnapshot(snapshot.copy(lastError = "Command failed: ${e.javaClass.simpleName}"))
            false
        } catch (e: RuntimeException) {
            Log.w(TAG, "HHMIS command RuntimeException: ${e.message}")
            updateSnapshot(snapshot.copy(lastError = "Scooter rejected command: ${e.javaClass.simpleName}"))
            false
        }
    }

    // --- HhmisListener callbacks (arriving on Binder thread pool) ---
    override fun onUpdate(ordinal: Int, value: Any?) {
        val activeContract = contract ?: return
        val key = activeContract.event(ordinal)
        val mappedValue: Any? = when {
            value is Int && key == "INT_VEHICLE_STATE" -> activeContract.appStateName(value) ?: "UNKNOWN"
            value is Int && key == "INT_VEHICLE_COMMAND" -> activeContract.appVehicleCommandName(value) ?: ""
            else -> value
        }
        recordPacketAndDispatch(key, mappedValue)
    }

    override fun onPasscodeVerify(success: Boolean, remainingAttempts: Int) {
        recordPacketAndDispatch("_passcode", Pair(success, remainingAttempts))
    }

    override fun onScooterUnlocked() {
        recordPacketAndDispatch("_unlocked", true)
    }

    override fun onVolumeUpdate(level: Int) {
        recordPacketAndDispatch("_volume", level)
    }

    override fun onRangeByMode(eco: Int, normal: Int, sport: Int, hyper: Int) {
        recordPacketAndDispatch("_rangeByMode", listOf(eco, normal, sport, hyper))
    }

    override fun onVdpCallbackMissing() {
        main.post { restartForParser() }
    }

    override fun onHardwareInfo(id: Int, value: String) {
        if (value.isNotBlank()) {
            recordPacketAndDispatch("_hwInfo_$id", value)
        }
    }

    override fun onNotificationPopup(id: Int, type: Int, status: Boolean) {
        recordPacketAndDispatch("_notificationPopup", Triple(id, type, status))
    }

    override fun onSunTimes(sunrise: String, sunset: String) {
        recordPacketAndDispatch("_sunTimes", "$sunrise|$sunset")
    }

    override fun onMotorVolume(level: Int) = Unit
    override fun onChimeVolume(level: Int) = Unit

    private fun recordPacketAndDispatch(key: String, value: Any?) {
        main.post {
            val count = snapshot.packetsReceived + 1L
            val now = System.currentTimeMillis()
            // Throttle snapshot UI refreshes to avoid churn while riding (every packet updates state immediately).
            val shouldEmitSnap = count <= 5L || count % 10L == 0L || now - snapshot.lastPacketTimeMs >= 1000L
            snapshot = snapshot.copy(
                packetsReceived = count,
                lastPacketTimeMs = now,
            )
            if (shouldEmitSnap) {
                onSnapshotChanged(snapshot)
            }
            onEvent(key, value)
        }
    }

    private fun updateSnapshot(next: HhmisSnapshot) {
        snapshot = next
        main.post { onSnapshotChanged(next) }
    }

    private fun scanInstalledOlaPackages(): List<InstalledOlaPackage> {
        val pm = context.packageManager
        return KNOWN_OLA_PACKAGES.mapNotNull { (pkg, label) ->
            try {
                val info = pm.getPackageInfo(pkg, 0)
                InstalledOlaPackage(
                    packageName = pkg,
                    label = label,
                    versionName = info.versionName ?: "installed",
                )
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun readPackageVersion(pkg: String): String {
        return try {
            context.packageManager.getPackageInfo(pkg, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}
