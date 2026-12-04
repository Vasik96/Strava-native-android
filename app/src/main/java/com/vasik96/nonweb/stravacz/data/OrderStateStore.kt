package com.vasik96.nonweb.stravacz.data

import android.content.Context
import org.json.JSONObject

/** Stores the last known local selection of ordered meals to detect external changes. */
class OrderStateStore(context: Context) {
    private companion object {
        // v2 stores stable meal signatures instead of `veta` IDs (which Strava renumbers).
        const val KEY = "saved_orders_v2"
    }

    private val prefs = context.getSharedPreferences("strava_orders_state", Context.MODE_PRIVATE)

    fun saveState(state: Map<String, String?>) {
        val json = JSONObject()
        // Unordered slots are stored as "" so we remember which days were already known.
        state.forEach { (key, mealId) -> json.put(key, mealId ?: "") }
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    fun loadState(): Map<String, String?> {
        val raw = prefs.getString(KEY, null) ?: return emptyMap()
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
    val offered = offeredSignatures(menu)

    return previous.keys.union(current.keys)
        .filter { key ->
            val date = key.substringBefore('|')
            // Day must be known both before and now; otherwise it's a new/removed day, not a change.
            date in comparableDates && date in previousDates
        }
        .filter { previous[it] != current[it] }
        .filter { key ->
            // A cancellation is only real if the previously ordered meal is still offered and is
            // now shown as not ordered. If it vanished from the menu, the server just omitted it.
            val previouslyOrdered = previous[key]
            current[key] != null || previouslyOrdered == null ||
                previouslyOrdered in offered[key].orEmpty()
        }
        .sorted()
        .map { it to current[it] }
}

/**
 * Snapshot of ordered meals keyed by `date|type`. The value is a stable signature of the ordered
 * meal, never its `veta` ID, because Strava.cz renumbers IDs over time (e.g. overnight).
 *
 * The signature is the variant label ("Oběd 1", "Oběd 2", ...) when it uniquely identifies the
 * meal within its group, so even a canteen editing a dish name is not seen as a changed order.
 * Only when variant labels are ambiguous the dish name is added.
 */
fun orderSnapshot(menu: List<MenuDay>): Map<String, String?> =
    mealGroups(menu).mapValues { (_, meals) -> meals.firstOrNull { it.first.ordered }?.second }

/** All meal signatures currently offered per `date|type` key (ordered or not). */
private fun offeredSignatures(menu: List<MenuDay>): Map<String, Set<String>> =
    mealGroups(menu).mapValues { (_, meals) -> meals.map { it.second }.toSet() }

/** Non-soup meals grouped by `date|type`, each paired with its stable signature. */
private fun mealGroups(menu: List<MenuDay>): Map<String, List<Pair<MealOption, String>>> = buildMap {
    menu.forEach { day ->
        day.meals
            .filterNot { it.isSoup }
            .groupBy { it.typeKey }
            .forEach { (type, meals) ->
                val variantsUnique = meals.map { normalize(it.variant) }.distinct().size == meals.size
                put("${day.date}|$type", meals.map { meal ->
                    meal to if (variantsUnique) normalize(meal.variant)
                    else "${normalize(meal.variant)}|${normalize(meal.name)}"
                })
            }
    }
}

private fun normalize(text: String): String =
    text.trim().replace(Regex("\\s+"), " ").lowercase()

/**
 * Detects external changes and confirms them with a second, independent fetch so a single
 * incomplete or glitched server response never produces a notification.
 */
suspend fun confirmedExternalChanges(
    previous: Map<String, String?>,
    menu: List<MenuDay>,
    today: java.time.LocalDate = java.time.LocalDate.now(),
    refetch: suspend () -> List<MenuDay>
): List<Pair<String, String?>> {
    val first = detectExternalChanges(previous, orderSnapshot(menu), menu, today)
    if (first.isEmpty()) return first
    val secondMenu = refetch()
    val second = detectExternalChanges(previous, orderSnapshot(secondMenu), secondMenu, today).toSet()
    return first.filter { it in second }
}
