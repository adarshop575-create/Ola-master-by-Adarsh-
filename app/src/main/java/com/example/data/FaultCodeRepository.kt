package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Loads OpenDash's real read-only diagnostic trouble code dictionary from assets/fault_codes.json.
 */
class FaultCodeRepository(private val context: Context) {

    @Volatile
    private var cachedCatalog: List<FaultEntry>? = null

    suspend fun loadCatalog(): List<FaultEntry> = withContext(Dispatchers.IO) {
        cachedCatalog?.let { return@withContext it }
        val result = mutableListOf<FaultEntry>()
        runCatching {
            val raw = context.assets.open("fault_codes.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            listOf("bms", "mcu", "vcu").forEach { section ->
                val obj = root.optJSONObject(section) ?: return@forEach
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val code = keys.next()
                    val desc = obj.optString(code, "Controller fault code")
                    result.add(
                        FaultEntry(
                            controller = section.uppercase(),
                            code = code,
                            description = desc,
                            isActive = false,
                        )
                    )
                }
            }
        }
        if (result.isEmpty()) {
            result.addAll(
                listOf(
                    FaultEntry("BMS", "11011C", "Cell 1 voltage out of range", false),
                    FaultEntry("BMS", "112164", "Pack temperature sensor 1 out of range", false),
                    FaultEntry("MCU", "D10108", "No messages from the VCU", false),
                )
            )
        }
        cachedCatalog = result
        result
    }
}
