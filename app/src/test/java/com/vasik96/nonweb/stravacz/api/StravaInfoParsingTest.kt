package com.vasik96.nonweb.stravacz.api

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Shapes captured from a live account (Strava 5.16), with personal data replaced. */
class StravaInfoParsingTest {
    private val api = StravaApi(texts = { _, _ -> "" })

    @Test
    fun issuedMealsAreParsedNewestFirst() {
        val rows = JSONArray(
            """[
              {"datum":"09.12.2026","cas":"12:28","vydano":1,"nazev":"Rizoto","druh":"Oběd 2","pocet":"1"},
              {"datum":"10.12.2026","cas":"14:19","vydano":1,"nazev":"Sekaná","druh":"Oběd 1","pocet":"1"},
              {"datum":"20.11.2026","cas":"13:27","vydano":11,"nazev":"Řízek","druh":"Oběd 1","pocet":"1"},
              {"datum":"19.11.2026","cas":"","vydano":0,"nazev":"Guláš","druh":"Oběd 1","pocet":"1"}
            ]"""
        )
        val meals = api.parseIssued(JSONObject().put(ARRAY_KEY, rows))
        assertEquals(listOf("Sekaná", "Rizoto", "Řízek", "Guláš"), meals.map { it.name })
        assertEquals(LocalDate.of(2026, 12, 10), meals[0].date)
        assertEquals("14:19", meals[0].time)
        assertEquals("Oběd 1", meals[0].type)
        assertTrue(meals[2].issued)
        assertTrue(meals[2].byName)
        assertFalse(meals[0].byName)
        assertFalse(meals[3].issued)
    }

    @Test
    fun canteenPrefersItsOwnServiceAndFallsBackToPublicData() {
        val s5 = JSONObject(
            """{"KontaktNazevJidelny":"Školní jídelna","KontaktAdresa":"Ulice 1","KontaktPSC":"400 11",
               "KontaktMesto":"Ústí nad Labem","KontaktCisloUctu":"","KontaktSmerovyKodBanky":"",
               "KontaktTelefon":"","KontaktMobil":"","KontaktEMail":"jidelna@example.cz","KontaktWww":""}"""
        )
        val s4 = JSONObject("""{"v_url":["http://example.cz"],"verze":["5.16"],"gpssirka":["50.67"],"gpsdelka":["14.06"],"v_ucet":[""]}""")
        val canteen = parseCanteen(s5, s4)
        assertEquals("Školní jídelna", canteen.name)
        assertEquals("jidelna@example.cz", canteen.email)
        assertEquals("http://example.cz", canteen.web)
        assertEquals("", canteen.phone)
        assertEquals("", canteen.bankAccount)
        assertEquals("5.16", canteen.version)
        assertEquals(50.67, canteen.latitude!!, 0.0)
    }

    @Test
    fun accountJoinsCurrentAndFutureBalances() {
        val props = JSONObject("""{"mena":"Kč","vs":"1234","id":"login","jmeno":"Jan Novák","trida":"2A","email":"a@b.cz"}""")
        val payments = JSONObject(
            """{"KontoAktualni":[{"${'$'}":{"Cislo":"1","Popis":"Stravné","Konto":"572.00"}}],
               "KontoBudouci":[{"${'$'}":{"Cislo":"1","Popis":"Stravné","Konto":"-440.00"}}]}"""
        )
        val account = parseAccount(props, payments)
        assertEquals(1, account.balances.size)
        assertEquals(572.0, account.balances[0].current!!, 0.0)
        assertEquals(132.0, account.balances[0].afterOrders!!, 0.0)
        assertEquals("1234", account.variableSymbol)
        assertEquals("login", account.userId)
    }

    @Test
    fun statementWithPaymentAndOrders() {
        val response = JSONObject(
            """{"HistorieKlienta":{
                "Nastaveni":[{"${'$'}":{"MinDatum":"20260701","MaxDatum":"20270131","DatumOd":"20260901","DatumDo":"20260930"}}],
                "Konta":[{"Konto":[{"${'$'}":{"Konto":"1","Popis":"Stravné"},
                  "Stav":[{"${'$'}":{"PocatecniZustatek":"440.00","KoncovyZustatek":"2376.00","PredpisyCelkem":"-264.00","PlatbyCelkem":"2200.00"}}],
                  "Platby":[{"Platba":[{"${'$'}":{"Datum":"20260922","Popis":"Běžný účet","Castka":"2200.00"}}]}],
                  "Objednavky":[{"${'$'}":{"Predpis":"Stravné"},"Objednavka":[{"${'$'}":{"Popis":"Oběd 1","Pocet":"6","CastkaMJ":"44.00","Castka":"-264.00"}}]}]
                }]}]}}"""
        )
        val statement = parseStatement(response, YearMonth.of(2026, 9))
        assertEquals(YearMonth.of(2026, 9), statement.month)
        assertEquals(YearMonth.of(2026, 7), statement.firstMonth)
        assertEquals(YearMonth.of(2027, 1), statement.lastMonth)
        assertEquals(2376.0, statement.closing!!, 0.0)
        assertEquals(1, statement.payments.size)
        assertEquals(LocalDate.of(2026, 9, 22), statement.payments[0].date)
        assertEquals(2200.0, statement.payments[0].amount!!, 0.0)
        assertEquals("6", statement.orders.single().count)
    }

    @Test
    fun emptyPaymentsElementGivesNoPayments() {
        val response = JSONObject(
            """{"HistorieKlienta":{"Nastaveni":[{"${'$'}":{"DatumOd":"20261201"}}],
                "Konta":[{"Konto":[{"Stav":[{"${'$'}":{"PocatecniZustatek":"968.00"}}],"Platby":[""],"Objednavky":[""]}]}]}}"""
        )
        val statement = parseStatement(response, YearMonth.of(2026, 12))
        assertTrue(statement.payments.isEmpty())
        assertTrue(statement.orders.isEmpty())
        assertNull(statement.closing)
    }

    @Test
    fun messages() {
        assertTrue(parseMessages(JSONObject("""{"state":"success","values":{"Zprava":[]}}""")).isEmpty())
        val one = parseMessages(JSONObject("""{"state":"success","values":{"Zprava":[{"Predmet":"Uzavřeno","Text":"Jídelna nevaří","Datum":"1.1.2027","Precteno":"0"}]}}"""))
        assertEquals("Uzavřeno", one.single().title)
        assertEquals("Jídelna nevaří", one.single().text)
        assertTrue(one.single().unread)
    }
}
