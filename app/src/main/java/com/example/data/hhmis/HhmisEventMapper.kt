package com.example.data.hhmis

import com.example.data.CruiseMode
import com.example.data.DriveMode
import com.example.data.FaultEntry
import com.example.data.HeadlampMode
import com.example.data.SafetyAlertType
import com.example.data.TurnSignal
import com.example.data.VehicleState
import com.example.data.VehicleTelemetry
import kotlin.math.max

/**
 * Pure mapper converting real Ola S1 HHMIS `ServerCmd` callbacks into [VehicleTelemetry].
 * Mirrors the verified signal definitions from `abhijithvijayan/opendash`.
 */
object HhmisEventMapper {

    private val leadingNumber = Regex("-?\\d+(\\.\\d+)?")

    fun applyEvent(current: VehicleTelemetry, key: String, raw: Any?): VehicleTelemetry {
        return when (key) {
            "INT_VEHICLE_SPEED" -> {
                val speed = asInt(raw)?.coerceIn(0, 199) ?: return current
                current.copy(
                    speedKmh = speed.toFloat(),
                    topSpeedSeenKmh = max(current.topSpeedSeenKmh, speed),
                )
            }
            "INT_BATTERY_SOC" -> {
                val soc = asInt(raw)?.coerceIn(0, 100) ?: return current
                current.copy(socPct = soc.toFloat())
            }
            "FLOAT_BATTERY_OVERALL_SOC" -> {
                val soc = asFloat(raw)?.coerceIn(0f, 100f) ?: return current
                current.copy(socPct = soc)
            }
            "INT_VEHICLE_RANGE" -> {
                val range = asInt(raw)?.coerceAtLeast(0) ?: return current
                current.copy(trueRangeKm = range, stockRangeKm = range)
            }
            "INT_VEHICLE_ODO" -> {
                // Odometer never decreases; ignore sporadic 0 frames sent while locked/sleeping.
                val odo = asInt(raw) ?: return current
                if (odo <= 0 || odo < current.odometerKm.toInt()) current
                else current.copy(odometerKm = odo.toFloat())
            }
            "INT_VEHICLE_DIRECTION" -> {
                val dir = asInt(raw) ?: return current
                current.copy(reverseActive = dir == 0)
            }
            "INT_VEHICLE_MOTOR_RPM" -> {
                // HHMIS divides motor RPM by 100 before sending.
                val hundreds = asInt(raw) ?: return current
                current.copy(motorRpm = (hundreds * 100).coerceAtLeast(0))
            }
            "FLOAT_VEHICLE_TORQUE" -> {
                val torque = asFloat(raw) ?: return current
                current.copy(torqueNm = torque)
            }
            "FLOAT_VEHICLE_VOLTAGE" -> {
                val volts = asFloat(raw)?.coerceAtLeast(0f) ?: return current
                val kw = (volts * current.packCurrentA) / 1000f
                current.copy(packVoltageV = volts, powerKw = kw)
            }
            "FLOAT_VEHICLE_CURRENT" -> {
                val amps = asFloat(raw) ?: return current
                val kw = (current.packVoltageV * amps) / 1000f
                current.copy(packCurrentA = amps, powerKw = kw)
            }
            "FLOAT_MOTOR_TEMPERATURE" -> {
                val temp = asFloat(raw) ?: return current
                current.copy(motorTempC = temp)
            }
            "FLOAT_BATTERY_EFF_TEMP" -> {
                val temp = asFloat(raw) ?: return current
                current.copy(batteryEffTempC = temp)
            }
            "FLOAT_BATTERY_MIN_TEMP" -> {
                val temp = asFloat(raw) ?: return current
                current.copy(batteryMinTempC = temp)
            }
            "FLOAT_BATTERY_MAX_TEMP" -> {
                val temp = asFloat(raw) ?: return current
                current.copy(batteryMaxTempC = temp)
            }
            "STR_VEHICLE_DRIVE_MODE" -> {
                val modeName = raw?.toString()?.uppercase() ?: return current
                val mode = when {
                    "HYPER" in modeName -> DriveMode.HYPER
                    "SPORT" in modeName -> DriveMode.SPORT
                    "ECO" in modeName -> DriveMode.ECO
                    "CUSTOM" in modeName || "DIY" in modeName -> DriveMode.DIY
                    else -> DriveMode.NORMAL
                }
                current.copy(driveMode = mode)
            }
            "STR_VEHICLE_DISTANCE_COVERED_BY_ALL_USERS" -> {
                val meters = parseLeadingFloat(raw) ?: return current
                current.copy(tripBKm = meters.coerceAtLeast(0f) / 1000f)
            }
            "STR_VEHICLE_DISTANCE_COVERED_BY_INDIVIDUAL_USER" -> {
                val meters = parseLeadingFloat(raw) ?: return current
                current.copy(tripAKm = meters.coerceIn(0f, 999_999f) / 1000f)
            }
            "STR_RIDE_EFFICIENCY_UPDATED_FOR_THE_DAY" -> {
                val eff = parseLeadingFloat(raw) ?: return current
                current.copy(avgEfficiencyWhKm = eff.coerceAtLeast(0f))
            }
            "STR_VEHICLE_TOP_SPEED" -> {
                val top = parseLeadingFloat(raw)?.toInt() ?: return current
                current.copy(topSpeedSeenKmh = max(current.topSpeedSeenKmh, top.coerceAtLeast(0)))
            }
            "STR_PROFILE_SCOOTER_NAME" -> {
                val name = raw?.toString()?.trim().orEmpty()
                if (name.isEmpty()) current else current.copy(scooterName = name)
            }
            "BOOL_PACK_SOH_STAT" -> {
                val faultFlag = asBool(raw) ?: return current
                current.copy(batteryHealthGood = !faultFlag)
            }
            "BOOL_LEFT_INDICATOR_STATUS" -> {
                val leftOn = asBool(raw) ?: return current
                val nextSignal = when {
                    current.turnSignal == TurnSignal.HAZARD -> TurnSignal.HAZARD
                    leftOn -> TurnSignal.LEFT
                    current.turnSignal == TurnSignal.LEFT -> TurnSignal.OFF
                    else -> current.turnSignal
                }
                current.copy(turnSignal = nextSignal)
            }
            "BOOL_RIGHT_INDICATOR_STATUS" -> {
                val rightOn = asBool(raw) ?: return current
                val nextSignal = when {
                    current.turnSignal == TurnSignal.HAZARD -> TurnSignal.HAZARD
                    rightOn -> TurnSignal.RIGHT
                    current.turnSignal == TurnSignal.RIGHT -> TurnSignal.OFF
                    else -> current.turnSignal
                }
                current.copy(turnSignal = nextSignal)
            }
            "BOOL_HAZARD_LIGHT_PERSIST_TOGGLE_STAT" -> {
                val hazard = asBool(raw) ?: return current
                current.copy(turnSignal = if (hazard) TurnSignal.HAZARD else TurnSignal.OFF)
            }
            "BOOL_HIGH_BEAM_STATUS" -> {
                val high = asBool(raw) ?: return current
                current.copy(
                    headlampMode = when {
                        high -> HeadlampMode.HIGH
                        current.headlampMode == HeadlampMode.HIGH -> HeadlampMode.LOW
                        else -> current.headlampMode
                    }
                )
            }
            "BOOL_LOW_BEAM_STATUS" -> {
                val low = asBool(raw) ?: return current
                current.copy(
                    headlampMode = when {
                        low && current.headlampMode != HeadlampMode.HIGH -> HeadlampMode.LOW
                        !low && current.headlampMode == HeadlampMode.LOW -> HeadlampMode.OFF
                        else -> current.headlampMode
                    }
                )
            }
            "BOOL_SIDE_STAND_ICON_STATUS" -> {
                val down = asBool(raw) ?: return current
                current.copy(
                    sideStandDown = down,
                    safetyAlert = if (down) SafetyAlertType.SIDE_STAND
                    else if (current.safetyAlert == SafetyAlertType.SIDE_STAND) null
                    else current.safetyAlert,
                )
            }
            "INT_VEHICLE_TRUNK_STATUS" -> when (asInt(raw)) {
                2 -> current.copy(trunkOpen = true)
                3 -> current.copy(trunkOpen = false)
                else -> current
            }
            "INT_VEHICLE_ESCL_STATUS" -> when (asInt(raw)) {
                0, 1 -> current.copy(locked = false)
                3 -> current.copy(locked = true)
                else -> current
            }
            "INT_VEHICLE_STATE" -> {
                val stateName = raw?.toString() ?: return current
                when (stateName) {
                    "LOCK", "ALARM", "PASSCODE" -> current.copy(
                        locked = true,
                        vehicleState = VehicleState.PARKED,
                    )
                    "PARK", "PARK_ASSIST" -> current.copy(
                        locked = false,
                        vehicleState = VehicleState.PARKED,
                    )
                    "MOTOR_ON" -> current.copy(
                        locked = false,
                        vehicleState = VehicleState.RIDING,
                    )
                    "REVERSE" -> current.copy(
                        locked = false,
                        reverseActive = true,
                        vehicleState = VehicleState.RIDING,
                    )
                    "CHARGING" -> current.copy(
                        isCharging = true,
                        vehicleState = VehicleState.CHARGING,
                    )
                    else -> current
                }
            }
            "INT_VEHICLE_CRUISE_MODE_STATUS" -> when (asInt(raw)) {
                1 -> current.copy(
                    cruiseMode = CruiseMode.ACTIVE,
                    cruiseSetKmh = if (current.cruiseMode == CruiseMode.ACTIVE) current.cruiseSetKmh else current.speedKmh.toInt(),
                )
                0 -> current.copy(cruiseMode = CruiseMode.STANDBY, cruiseSetKmh = 0)
                else -> current.copy(cruiseMode = CruiseMode.OFF, cruiseSetKmh = 0)
            }
            "BOOL_CRUISE_CONTROL_STATUS" -> {
                val active = asBool(raw) ?: return current
                current.copy(
                    cruiseMode = if (active) CruiseMode.ACTIVE else CruiseMode.OFF,
                    cruiseSetKmh = if (active) current.speedKmh.toInt() else 0,
                )
            }
            "INT_HILL_HOLD_STATUS" -> {
                val v = asInt(raw) ?: return current
                current.copy(hillHoldActive = v == 1 || v == 2 || v == 3)
            }
            "INT_CHARGE_STATUS" -> when (asInt(raw)) {
                1 -> current.copy(isCharging = true, chargeStatusLabel = "Charging")
                2 -> current.copy(isCharging = true, chargeStatusLabel = "Complete — safe to unplug")
                3 -> current.copy(isCharging = true, chargeStatusLabel = "Charging paused / fault")
                0 -> current.copy(isCharging = false, chargeStatusLabel = "Unplugged", chargingPowerKw = 0f)
                else -> current
            }
            "INT_BATTERY_TIME_TO_FULL_CHARGE_UPDATE" -> {
                val mins = asInt(raw)?.coerceAtLeast(0) ?: return current
                current.copy(minutesToFullCharge = mins)
            }
            "INT_VEHICLE_BRIGHTNESS" -> {
                val pct = asInt(raw)?.coerceIn(10, 100) ?: return current
                current.copy(brightnessPct = pct)
            }
            "_volume" -> {
                val pct = asInt(raw)?.coerceIn(0, 100) ?: return current
                current.copy(volumePct = pct)
            }
            "INT_FALL_DETECTION_ALERT" -> when (asInt(raw)) {
                1 -> current.copy(safetyAlert = SafetyAlertType.FALL_DETECTED)
                else -> if (current.safetyAlert == SafetyAlertType.FALL_DETECTED) current.copy(safetyAlert = null) else current
            }
            "BOOL_ACCIDENT_SEVERITY_STAT" -> {
                if (asBool(raw) == true) current.copy(safetyAlert = SafetyAlertType.FALL_DETECTED) else current
            }
            "INT_THERMAL_RUNAWAY" -> {
                val code = asInt(raw) ?: return current
                if (code > 0) {
                    val entry = FaultEntry("BMS", "THERMAL_RUNAWAY", "Critical pack thermal warning ($code)", true)
                    current.copy(
                        safetyAlert = SafetyAlertType.FALL_DETECTED,
                        activeFaults = (current.activeFaults.filterNot { it.code == entry.code } + entry),
                    )
                } else current
            }
            "INT_VEHICLE_COMMAND" -> {
                val cmdName = raw?.toString().orEmpty()
                if (cmdName.isBlank() || cmdName == "NO_COMMAND") return current
                when {
                    cmdName == "SIDE_STAND_OPEN" || cmdName == "CLOSE_SIDE_STAND_TO_DRIVE" -> {
                        current.copy(sideStandDown = true, safetyAlert = SafetyAlertType.SIDE_STAND)
                    }
                    cmdName == "VEHICLE_FALL_DETECTED" || cmdName == "Accident_Detected" -> {
                        current.copy(safetyAlert = SafetyAlertType.FALL_DETECTED)
                    }
                    cmdName == "VEHICLE_FALL_RECOVERED" -> {
                        if (current.safetyAlert == SafetyAlertType.FALL_DETECTED) current.copy(safetyAlert = null) else current
                    }
                    cmdName.contains("ERROR") || cmdName.contains("FAULT") || cmdName.contains("FAIL") -> {
                        val fault = FaultEntry(
                            controller = when {
                                cmdName.contains("MCU") -> "MCU"
                                cmdName.contains("BATT") || cmdName.contains("BMS") || cmdName.contains("CELL") -> "BMS"
                                else -> "VCU"
                            },
                            code = cmdName,
                            description = cmdName.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                            isActive = true,
                        )
                        val next = (current.activeFaults.filterNot { it.code == cmdName } + fault).takeLast(12)
                        current.copy(activeFaults = next)
                    }
                    cmdName.endsWith("_CLEAR") -> {
                        val base = cmdName.removeSuffix("_CLEAR")
                        current.copy(activeFaults = current.activeFaults.filterNot { it.code.startsWith(base) })
                    }
                    else -> current
                }
            }
            else -> {
                if (key.startsWith("_hwInfo_")) {
                    val value = raw?.toString()?.trim().orEmpty()
                    val id = key.removePrefix("_hwInfo_").toIntOrNull()
                    if (id != null && value.isNotEmpty()) {
                        current.copy(hardwareInfo = current.hardwareInfo + (id to value))
                    } else current
                } else current
            }
        }
    }

    private fun asInt(raw: Any?): Int? = when (raw) {
        is Int -> raw
        is Number -> raw.toInt()
        is String -> raw.trim().toIntOrNull()
        else -> null
    }

    private fun asFloat(raw: Any?): Float? = when (raw) {
        is Float -> if (raw.isFinite()) raw else null
        is Double -> if (raw.isFinite()) raw.toFloat() else null
        is Number -> raw.toFloat().takeIf { it.isFinite() }
        is String -> raw.trim().toFloatOrNull()
        else -> null
    }

    private fun asBool(raw: Any?): Boolean? = when (raw) {
        is Boolean -> raw
        is Int -> raw != 0
        is String -> raw.equals("true", ignoreCase = true) || raw == "1"
        else -> null
    }

    private fun parseLeadingFloat(raw: Any?): Float? {
        if (raw is Number) return raw.toFloat().takeIf { it.isFinite() }
        val text = raw?.toString() ?: return null
        val match = leadingNumber.find(text) ?: return null
        return match.value.toFloatOrNull()
    }
}
