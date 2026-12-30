package com.example.data.hhmis

import java.security.MessageDigest

/**
 * Static contract describing one Ola S1 `com.android.hmiserverapp` build:
 * its enum ordinals (ClientCmd, ServerCmd, VehicleStates, CommandFromVehicle)
 * and Binder transaction codes.
 *
 * Uses static recorded fixtures (no dynamic code loading / PathClassLoader).
 */
class StockContract(
    val name: String,
    val version: String,
    val source: String,
    val checked: Boolean,
    val fallbackFor: String = "",
    val recordedDigest: String = "",
    val commands: List<String>,
    val events: List<String>,
    val states: List<String>,
    val vehicleCommands: List<String>,
    val calls: Map<String, Map<String, Int>>,
) {
    companion object {
        val APP_STATES = listOf(
            "LOCK",
            "ALARM",
            "PASSCODE",
            "PARK",
            "MOTOR_ON",
            "REVERSE",
            "CHARGING",
            "PARK_ASSIST",
        )

        /**
         * Safety blocklist: never sent to HHMIS regardless of caller.
         * Firmware download/install consent always stays with the stock dashboard.
         */
        val NEVER_SENT = setOf(
            "BOOL_INSTALL_ERROR_STAT",
            "VOID_CANCEL_DOWNLOAD",
            "VOID_CHECK_INSTALL_ERROR_STAT",
            "VOID_RETRY_DOWNLOAD",
            "VOID_CHECK_FOR_UPDATE",
        )

        fun identify(
            version: String,
            fixtures: List<StockContract> = StockFixtures.ALL,
        ): StockContract {
            if (version.isNotBlank()) {
                fixtures.firstOrNull { it.version == version }?.let { return it }
                val prefixMatch = fixtures.firstOrNull {
                    it.fallbackFor.isNotEmpty() && version.startsWith(it.fallbackFor)
                }
                if (prefixMatch != null) {
                    return prefixMatch.copy(
                        version = version,
                        checked = prefixMatch.checked && prefixMatch.version == version,
                    )
                }
            }
            val checkedDefault = fixtures.firstOrNull { it.checked } ?: fixtures.first()
            return checkedDefault.copy(
                name = if (version.isBlank()) checkedDefault.name else "${checkedDefault.name} (fallback)",
                version = version.ifBlank { checkedDefault.version },
                source = "assumed",
                checked = false,
            )
        }
    }

    val digest: String by lazy {
        val lines = listOf(
            "commands" to commands,
            "events" to events,
            "states" to states,
            "vehicleCommands" to vehicleCommands,
        ).map { (key, names) -> "$key:${names.joinToString(",")}" } +
            calls.toSortedMap().flatMap { (iface, methods) ->
                methods.toSortedMap().map { (m, code) -> "$iface.$m=$code" }
            }
        MessageDigest.getInstance("SHA-256")
            .digest(lines.joinToString("\n").toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    fun command(name: String): Int? {
        if (name in NEVER_SENT) return null
        return commands.indexOf(name).takeIf { it >= 0 }
    }

    fun event(ordinal: Int): String = events.getOrNull(ordinal) ?: "SERVER_CMD_$ordinal"

    fun appStateName(wire: Int): String? = states.getOrNull(wire)

    fun appVehicleCommandName(wire: Int): String? = vehicleCommands.getOrNull(wire)

    private fun copy(
        name: String = this.name,
        version: String = this.version,
        source: String = this.source,
        checked: Boolean = this.checked,
    ) = StockContract(
        name = name,
        version = version,
        source = source,
        checked = checked,
        fallbackFor = fallbackFor,
        recordedDigest = recordedDigest,
        commands = commands,
        events = events,
        states = states,
        vehicleCommands = vehicleCommands,
        calls = calls,
    )
}
