package com.vasik96.nonweb.stravacz.data

import android.content.Context
import org.json.JSONObject

/** Stores the last known local selection of ordered meals to detect external changes. */
class OrderStateStore(context: Context) {
    private val prefs = context.getSharedPreferences("strava_orders_state", Context.MODE_PRIVATE)

    fun saveState(state: Map<String, String?>) {
        val json = JSONObject()
        // Unordered slots are stored as "" so we remember which days were already known.
        state.forEach { (key, mealId) -> json.put(key, mealId ?: "") }
        prefs.edit().putString("saved_orders", json.toString()).apply()
    }

    fun loadState(): Map<String, String?> {
        val raw = prefs.getString("saved_orders", null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val map = mutableMapOf<String, String?>()
            json.keys().forEach { key ->
                map[key] = json.optString(key).takeIf { it.isNotBlank() }
            }
            map
        }.getOrDefault(emptyMap())
    }
}

/**
 * Returns keys (`date|type`) whose ordered meal changed between [previous] and [current].
 *
 * Only days that are present in the freshly loaded [menu] (with real meals) and are not in the past
 * are compared. Days that simply dropped out of the menu (past days) or newly appeared ones
 * (a new week being published) are not reported as changes.
 */
fun detectExternalChanges(
    previous: Map<String, String?>,
    current: Map<String, String?>,
    menu: List<MenuDay>,
    today: java.time.LocalDate = java.time.LocalDate.now()
): List<Pair<String, String?>> {
    val comparableDates = menu
        .filter { day -> !day.date.isBefore(today) && day.meals.any { !it.isSoup } }
        .map { it.date.toString() }
        .toSet()
    val previousDates = previous.keys.map { it.substringBefore('|') }.toSet()

    return previous.keys.union(current.keys)
        .filter { key ->
            val date = key.substringBefore('|')
            // Day must be known both before and now; otherwise it's a new/removed day, not a change.
            date in comparableDates && date in previousDates
        }
        .filter { previous[it] != current[it] }
        .sorted()
        .map { it to current[it] }
}
