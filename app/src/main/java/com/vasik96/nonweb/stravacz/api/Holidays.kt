package com.vasik96.nonweb.stravacz.api

import java.util.Locale

/*
 * Days the canteen does not cook. Canteens (Czech and Slovak) write them in different ways, e.g.
 *   Oběd 1 "Státní svátek" + Oběd 2 "nevaří se - Den obnovy samostatného českého státu"
 *   one meal "nevaří se - svátek Den vzniku samostatného československého státu"
 *   "nevaří se" for every meal
 * Strava marks most of them with omezeniObj.den = "VP", but not all canteens or versions do.
 */

private val CS: Locale = Locale.forLanguageTag("cs-CZ")

/** "nevaří se", "zavřeno"… at the start of a meal name, with the separator after it. */
private val NOT_COOKING_PREFIX = Regex(
    """^\s*(nevaří\s+se|nevarí\s+se|nevari\s+se|nevaříme|nevarime|zavřeno|zavreno|nevarí\s+sa|nevari\s+sa|nevaríme|zatvorené|zatvorene)\s*[-–—:,.]*\s*""",
    RegexOption.IGNORE_CASE,
)

private val HOLIDAY_START = Regex(
    """^\s*(státní\s+svátek|statni\s+svatek|svátek|svatek|štátny\s+sviatok|statny\s+sviatok|sviatok|prázdniny|prazdniny)\b""",
    RegexOption.IGNORE_CASE,
)

/** Generic slot labels ("Oběd 2") that are not real text. */
private val SLOT_LABEL = Regex("""^(oběd|obed|polévka|polevka|polievka|jídlo|jidlo|jedlo)\s*\d*$""", RegexOption.IGNORE_CASE)

/** Whether a meal name only says that the canteen does not cook (or that it is a holiday). */
fun isNotCookingName(name: String): Boolean =
    NOT_COOKING_PREFIX.containsMatchIn(name) || HOLIDAY_START.containsMatchIn(name)

/**
 * A day off: the day code says so ("VP"), or every main meal of the day says the canteen does not
 * cook. A single real meal next to a "nevaří se" one keeps the day a normal day.
 */
fun isDayOff(dayCode: String, mainMealNames: List<String>): Boolean =
    dayCode == "VP" || (mainMealNames.isNotEmpty() && mainMealNames.all(::isNotCookingName))

/**
 * What the canteen wrote for a day off, without the "nevaří se -" part, capitalized and without
 * repeats: ["Státní svátek", "Den obnovy samostatného českého státu"], ["Svátek Den vzniku…"].
 * Empty when the day only says "nevaří se".
 */
fun holidayLines(mainMealNames: List<String>): List<String> =
    mainMealNames
        .map { it.replace(NOT_COOKING_PREFIX, "").trim().trimStart('-', '–', '—', ':', ',', '.').trim() }
        .filter { it.isNotBlank() && !SLOT_LABEL.matches(it) }
        .map { line -> line.replaceFirstChar { it.titlecase(CS) } }
        .distinctBy { it.lowercase(CS) }
