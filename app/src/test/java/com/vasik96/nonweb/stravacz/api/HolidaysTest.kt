package com.vasik96.nonweb.stravacz.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HolidaysTest {
    @Test
    fun twoMealsHolidayAsOnTheWeb() {
        val names = listOf("Státní svátek", "nevaří se - Den obnovy samostatného českého státu")
        assertTrue(isDayOff("VP", names))
        assertTrue(isDayOff("", names))
        assertEquals(listOf("Státní svátek", "Den obnovy samostatného českého státu"), holidayLines(names))
    }

    @Test
    fun singleMealWithHolidayName() {
        val names = listOf("nevaří se - svátek Den vzniku samostatného československého státu")
        assertTrue(isDayOff("", names))
        assertEquals(listOf("Svátek Den vzniku samostatného československého státu"), holidayLines(names))
    }

    @Test
    fun onlyNotCooking() {
        val names = listOf("nevaří se", "nevaří se")
        assertTrue(isDayOff("", names))
        assertTrue(holidayLines(names).isEmpty())
    }

    @Test
    fun separatorsAndRepeats() {
        assertEquals(listOf("Vánoční prázdniny"), holidayLines(listOf("Nevaří se: vánoční prázdniny", "NEVAŘÍ SE – Vánoční prázdniny")))
        assertEquals(listOf("Kvůli opravě"), holidayLines(listOf("zavřeno - kvůli opravě")))
    }

    @Test
    fun slovakCanteens() {
        val names = listOf("Štátny sviatok", "nevarí sa - Deň Ústavy Slovenskej republiky")
        assertTrue(isDayOff("", names))
        assertEquals(listOf("Štátny sviatok", "Deň Ústavy Slovenskej republiky"), holidayLines(names))
        assertTrue(holidayLines(listOf("Nevarí sa", "Obed 2")).isEmpty())
        assertFalse(isDayOff("", listOf("Bryndzové halušky", "nevarí sa")))
    }

    @Test
    fun normalDaysStayNormal() {
        assertFalse(isDayOff("", listOf("Svíčková na smetaně, knedlík", "nevaří se")))
        assertFalse(isDayOff("", listOf("Sváteční řízek, bramborový salát")))
        assertFalse(isDayOff("", emptyList()))
        assertFalse(isDayOff("T", listOf("Kuřecí rizoto")))
    }
}
