package com.vasik96.nonweb.stravacz.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OrderChangeDetectionTest {

    private val today = LocalDate.of(2026, 12, 4)

    private fun day(date: LocalDate, orderedVariant: Int?, idBase: Int, names: List<String> = listOf("Svíčková", "Rizoto")) =
        MenuDay(
            date = date,
            deadline = null,
            meals = listOf(MealOption("${idBase}0", "Polévka", "Polévka", "Polévka", isSoup = true)) +
                names.mapIndexed { i, name ->
                    MealOption(
                        id = "${idBase + i + 1}",
                        name = name,
                        variant = "Oběd ${i + 1}",
                        typeKey = "Jídlo",
                        ordered = orderedVariant == i + 1
                    )
                }
        )

    private fun changes(before: List<MenuDay>, after: List<MenuDay>) =
        detectExternalChanges(orderSnapshot(before), orderSnapshot(after), after, today)

    @Test
    fun renumberedIdsAreNotAChange() {
        // Screenshot scenario: same orders, Strava renumbered every `veta` overnight.
        val before = (0..5L).map { day(today.plusDays(it), 1, idBase = 100 + it.toInt() * 10) }
        val after = (0..5L).map { day(today.plusDays(it), 1, idBase = 900 + it.toInt() * 10) }
        assertTrue(changes(before, after).isEmpty())
    }

    @Test
    fun pastDaysDroppingOutIsNotAChange() {
        val before = (-3..1L).map { day(today.plusDays(it), 1, idBase = 100) }
        val after = (0..1L).map { day(today.plusDays(it), 1, idBase = 100) }
        assertTrue(changes(before, after).isEmpty())
    }

    @Test
    fun newWeekAppearingIsNotAChange() {
        val before = (0..1L).map { day(today.plusDays(it), 1, idBase = 100) }
        val after = (0..8L).map { day(today.plusDays(it), if (it < 2) 1 else null, idBase = 500) }
        assertTrue(changes(before, after).isEmpty())
    }

    @Test
    fun renamedDishIsNotAChange() {
        val before = listOf(day(today, 1, 100, listOf("Svíčková", "Rizoto")))
        val after = listOf(day(today, 1, 100, listOf("Svíčková na smetaně", "Rizoto")))
        assertTrue(changes(before, after).isEmpty())
    }

    @Test
    fun realSwitchIsDetected() {
        val before = listOf(day(today, 1, 100))
        val after = listOf(day(today, 2, 700))
        assertEquals(listOf("$today|Jídlo"), changes(before, after).map { it.first })
    }

    @Test
    fun realCancelIsDetected() {
        val before = listOf(day(today.plusDays(1), 1, 100))
        val after = listOf(day(today.plusDays(1), null, 100))
        assertEquals(listOf("${today.plusDays(1)}|Jídlo" to null), changes(before, after))
    }

    @Test
    fun newOrderOnPreviouslyEmptyDayIsNotReported() {
        // Screenshot 5. 12. (v1.0.2): the canteen auto-ordered next week on Saturday and every day
        // was reported as "Zaznamenána změna oběda".
        val before = (2..6L).map { day(today.plusDays(it), null, idBase = 100 + it.toInt() * 10) }
        val after = (2..6L).map { day(today.plusDays(it), 1, idBase = 900 + it.toInt() * 10) }
        assertTrue(changes(before, after).isEmpty())
    }

    @Test
    fun renamedVariantLabelWithSameDishIsNotAChange() {
        val before = listOf(day(today, 1, 100))
        val after = listOf(day(today, 1, 100).let { d ->
            d.copy(meals = d.meals.map { if (it.isSoup) it else it.copy(variant = "Menu " + it.variant.last()) })
        })
        assertTrue(changes(before, after).isEmpty())
    }

    @Test
    fun switchIsDetectedWhenVariantLabelsAreAmbiguous() {
        fun ambiguous(ordered: Int) = day(today, ordered, 100).let { d ->
            d.copy(meals = d.meals.map { if (it.isSoup) it else it.copy(variant = "Oběd") })
        }
        assertEquals(1, changes(listOf(ambiguous(1)), listOf(ambiguous(2))).size)
    }

    @Test
    fun formatFromPreviousVersionIsNotComparedAgainstNewOne() {
        // Old v2 value ("oběd 1") vs new "oběd 1␟svíčková" still matches by variant -> no change.
        val previous = mapOf("$today|Jídlo" to "oběd 1")
        val after = listOf(day(today, 1, 100))
        assertTrue(detectExternalChanges(previous, orderSnapshot(after), after, today).isEmpty())
    }

    @Test
    fun transientGlitchIsNotConfirmed() = runBlocking {
        val good = listOf(day(today, 1, 100))
        val glitched = listOf(day(today, null, 100))
        val result = confirmedExternalChanges(orderSnapshot(good), glitched, today) { good }
        assertTrue(result.isEmpty())
    }

    @Test
    fun persistentChangeIsConfirmed() = runBlocking {
        val before = listOf(day(today, 1, 100))
        val after = listOf(day(today, 2, 100))
        val result = confirmedExternalChanges(orderSnapshot(before), after, today) { after }
        assertEquals(1, result.size)
    }

    @Test
    fun yesterdayScenarioRenumberedPlusDroppedDayIsNotAChange() {
        // v1.0 scenario from 3. 12.: IDs renumbered (looked like "změna") and a past day
        // dropped out of the menu (looked like "odhlášení").
        val before = (-1..4L).map { day(today.plusDays(it), 1, idBase = 100 + it.toInt() * 10) }
        val after = (0..4L).map { day(today.plusDays(it), 1, idBase = 900 + it.toInt() * 10) }
        assertTrue(changes(before, after).isEmpty())
    }

    @Test
    fun orderedMealMissingFromMenuIsNotACancel() {
        // Server omits the ordered meal row (e.g. after the deadline) but still returns the day.
        val before = listOf(day(today, 1, 100, listOf("Svíčková", "Rizoto")))
        val omitted = day(today, null, 100, listOf("Svíčková", "Rizoto")).let { d ->
            d.copy(meals = d.meals.filterNot { it.variant == "Oběd 1" })
        }
        assertTrue(changes(before, listOf(omitted)).isEmpty())
    }
}
