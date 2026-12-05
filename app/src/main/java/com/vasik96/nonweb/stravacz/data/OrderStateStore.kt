package com.vasik96.nonweb.stravacz.data

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject

/**
 * Process-wide lock for "load state → compare → save state". The UI and the background worker
 * both check for changes; without the lock they could read the same old state and both notify,
 * or the worker could see the user's own in-app save half-way through as an external change.
 */
object OrderStateLock {
    val mutex = Mutex()
}

/** Stores the last known local selection of ordered meals to detect external changes. */
class OrderStateStore(context: Context) {
    private companion object {
        // v3 stores "variant␟name" per slot. Older formats (IDs, single signature) are not
        // comparable and are dropped, so the first check after an update reports nothing.
        const val KEY = "saved_orders_v3"
        val LEGACY_KEYS = listOf("saved_orders", "saved_orders_v2")
    }

    private val prefs = context.getSharedPreferences("strava_orders_state", Context.MODE_PRIVATE).also { p ->
        if (LEGACY_KEYS.any(p::contains)) p.edit().apply { LEGACY_KEYS.forEach(::remove) }.commit()
    }

    fun saveState(state: Map<String, String?>) {
        val json = JSONObject()
        // Unordered slots are stored as "" so we remember which days were already known.
        state.forEach { (key, mealId) -> json.put(key, mealId ?: "") }
        prefs.edit().putString(KEY, json.toString()).commit()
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
 * Returns keys (`date|type`) whose existing order was changed or cancelled outside the app,
 * paired with the current snapshot value (null = cancelled).
 *
 * Not reported:
 * - days that are past, dropped out of the menu, or newly appeared (new week published),
 * - a new order on a slot that had none: canteens auto-order the next week (typically on the
 *   weekend), which v1.0.2 mislabelled as "změna oběda" for every day,
 * - a cancellation when the previously ordered meal is not offered anymore (server omitted it),
 * - a meal whose variant label *or* dish name stayed the same (only one of them was edited).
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
    val offered = offeredSignatures(menu)

    return current.keys
        .filter { key -> key.substringBefore('|') in comparableDates && key in previous }
        .filter { key ->
            val before = previous[key] ?: return@filter false
            val now = current[key]
            if (now != null) !sameMeal(before, now)
            else offered[key].orEmpty().any { sameMeal(before, it) }
        }
        .sorted()
        .map { it to current[it] }
}

/**
 * Snapshot of ordered meals keyed by `date|type`; value is `variant␟name` (normalized), never the
 * `veta` ID, because Strava.cz renumbers IDs. The variant part is left empty when variant labels
 * are not unique within the group, so it can't be used to tell meals apart.
 */
fun orderSnapshot(menu: List<MenuDay>): Map<String, String?> =
    mealGroups(menu).mapValues { (_, meals) -> meals.firstOrNull { it.first.ordered }?.second }

/** Two signatures denote the same meal if the (unique) variant label or the dish name matches. */
internal fun sameMeal(a: String, b: String): Boolean {
    val (variantA, nameA) = a.split(SEP, limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    val (variantB, nameB) = b.split(SEP, limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    return (variantA.isNotEmpty() && variantA == variantB) || (nameA.isNotEmpty() && nameA == nameB)
}

private const val SEP = '\u001F'

/** All meal signatures currently offered per `date|type` key (ordered or not). */
private fun offeredSignatures(menu: List<MenuDay>): Map<String, Set<String>> =
    mealGroups(menu).mapValues { (_, meals) -> meals.map { it.second }.toSet() }

/** Non-soup meals grouped by `date|type`, each paired with its signature. */
private fun mealGroups(menu: List<MenuDay>): Map<String, List<Pair<MealOption, String>>> = buildMap {
    menu.forEach { day ->
        day.meals
            .filterNot { it.isSoup }
            .groupBy { it.typeKey }
            .forEach { (type, meals) ->
                val variantsUnique = meals.map { normalize(it.variant) }.distinct().size == meals.size
                put("${day.date}|$type", meals.map { meal ->
                    val variant = if (variantsUnique) normalize(meal.variant) else ""
                    meal to "$variant$SEP${normalize(meal.name)}"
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
