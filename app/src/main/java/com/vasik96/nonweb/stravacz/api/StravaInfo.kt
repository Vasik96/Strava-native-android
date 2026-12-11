package com.vasik96.nonweb.stravacz.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/*
 * Read-only endpoints behind the Issued and Info tabs. Response shapes were captured from a live
 * account (Strava 5.16). The XML-backed ones (platby, historieKlienta) wrap attributes in "$"
 * objects and every child element in an array, and an empty element comes back as [""].
 */

/** One row of `vydej`: a meal that was (or was not) picked up in the canteen. */
data class IssuedMeal(
    val date: LocalDate,
    /** Pick-up time as the canteen sends it, e.g. "12:28". */
    val time: String,
    /** Meal type label, e.g. "Oběd 1". */
    val type: String,
    val name: String,
    val count: String,
    val issued: Boolean,
    /** Handed out by name (without the card): `vydano` 11, the web shows "Vydáno na jméno" and no time. */
    val byName: Boolean = false,
)

data class CanteenInfo(
    val name: String,
    val street: String,
    val zip: String,
    val city: String,
    val email: String,
    val phone: String,
    val web: String,
    val bankAccount: String,
    val latitude: Double?,
    val longitude: Double?,
    val version: String,
)

/** [afterOrders]: what is left once the ordered meals are charged (the balance the menu shows). */
data class AccountBalance(val name: String, val current: Double?, val afterOrders: Double?)

data class AccountInfo(
    val balances: List<AccountBalance>,
    val currency: String,
    val variableSymbol: String,
    val userId: String,
    val fullName: String,
    val className: String,
    val email: String,
)

data class StatementPayment(val date: LocalDate?, val description: String, val amount: Double?)

data class StatementOrder(val description: String, val count: String, val unitPrice: Double?, val total: Double?)

/** `historieKlienta` for one month and one account. */
data class Statement(
    val month: YearMonth,
    /** Months the canteen lets you browse. */
    val firstMonth: YearMonth?,
    val lastMonth: YearMonth?,
    val opening: Double?,
    val closing: Double?,
    val charges: Double?,
    val paymentsTotal: Double?,
    val payments: List<StatementPayment>,
    val orders: List<StatementOrder>,
)

data class CanteenMessage(val title: String, val text: String, val date: String, val unread: Boolean)

suspend fun StravaApi.fetchIssued(): List<IssuedMeal> = withContext(Dispatchers.IO) {
    val response = post("/api/vydej", authenticatedPayload().put("s5url", requireNotNull(s5url)))
    checkApiError(response)
    parseIssued(response)
}

private const val VYDANO_NA_JMENO = 11

internal fun StravaApi.parseIssued(response: JSONObject): List<IssuedMeal> {
    val rows = response.optJSONArray(ARRAY_KEY) ?: JSONArray()
    return rows.objects().mapNotNull { row ->
        IssuedMeal(
            date = parseDate(row.optString("datum")) ?: return@mapNotNull null,
            time = row.optString("cas"),
            type = row.optString("druh"),
            name = row.optString("nazev"),
            count = row.optString("pocet").ifBlank { "1" },
            issued = row.optInt("vydano", 0) > 0,
            byName = row.optInt("vydano", 0) == VYDANO_NA_JMENO,
        )
    }.sortedByDescending { it.date }
}

/** Contact details: `jidelnaS5` (from the canteen's own service) completed by the public `s4Polozky`. */
suspend fun StravaApi.fetchCanteen(): CanteenInfo = withContext(Dispatchers.IO) {
    val number = requireNotNull(canteenNumber)
    coroutineScope {
        val s5 = async {
            val body = JSONObject().put("cislo", number).put("url", requireNotNull(s5url))
                .put("lang", "CZ").put("ignoreCert", "false")
            post("/api/jidelnaS5", body).also(::checkApiError)
        }
        val s4 = async {
            val body = JSONObject().put("cislo", number).put("lang", "CZ").put(
                "polozky",
                "V_NAZEV,V_ULICE,V_MESTO,V_PSC,V_TELEFON,V_UCET,V_EMAIL,V_URL,VERZE,GPSDELKA,GPSSIRKA",
            )
            runCatching { post("/api/s4Polozky", body, allowUnauthenticated = true) }.getOrNull() ?: JSONObject()
        }
        parseCanteen(s5.await(), s4.await())
    }
}

internal fun parseCanteen(a: JSONObject, b: JSONObject): CanteenInfo {
        fun first(key: String) = b.optJSONArray(key)?.optString(0).orEmpty().takeUnless { it == "null" }.orEmpty()
        val account = a.optString("KontaktCisloUctu")
        val bank = a.optString("KontaktSmerovyKodBanky")
        return CanteenInfo(
            name = a.optString("KontaktNazevJidelny").ifBlank { first("v_nazev") },
            street = a.optString("KontaktAdresa").ifBlank { first("v_ulice") },
            zip = a.optString("KontaktPSC").ifBlank { first("v_psc") },
            city = a.optString("KontaktMesto").ifBlank { first("v_mesto") },
            email = a.optString("KontaktEMail").ifBlank { first("v_email") },
            phone = a.optString("KontaktTelefon").ifBlank { a.optString("KontaktMobil") }.ifBlank { first("v_telefon") },
            web = a.optString("KontaktWww").ifBlank { first("v_url") },
            bankAccount = when {
                account.isNotBlank() && bank.isNotBlank() -> "$account/$bank"
                account.isNotBlank() -> account
                else -> first("v_ucet")
            },
            latitude = first("gpssirka").toDoubleOrNull(),
            longitude = first("gpsdelka").toDoubleOrNull(),
            version = first("verze"),
        )
}

/**
 * Balances (`platby`) and account details (`nactiVlastnostiPA` without `resetTables`, which only
 * reads the account properties and leaves the order tables alone, ~0.2 s).
 */
suspend fun StravaApi.fetchAccount(): AccountInfo = withContext(Dispatchers.IO) {
    val props = sessionLock.withLock {
        val body = authenticatedPayload().put("url", requireNotNull(s5url))
            .put("getText", true).put("checkVersion", true).put("resetTables", false)
            .put("frontendFunction", "refreshInformations")
        post("/api/nactiVlastnostiPA", body).also(::checkApiError)
    }
    userId = props.optString("id").takeIf { it.isNotBlank() } ?: userId
    val payments = post("/api/platby", authenticatedPayload().put("url", requireNotNull(s5url)))
    checkApiError(payments)
    parseAccount(props, payments)
}

internal fun parseAccount(props: JSONObject, payments: JSONObject): AccountInfo {
    val accounts = payments.optJSONArray("KontoAktualni").attrsList()
    val future = payments.optJSONArray("KontoBudouci").attrsList().associateBy { it.optString("Cislo") }
    return AccountInfo(
        balances = accounts.map { konto ->
            val current = konto.optString("Konto").toMoneyOrNull()
            // KontoBudouci is what the ordered, not yet charged meals will cost (negative).
            val upcoming = future[konto.optString("Cislo")]?.optString("Konto")?.toMoneyOrNull()
            AccountBalance(
                name = konto.optString("Popis"),
                current = current,
                afterOrders = if (current != null && upcoming != null) current + upcoming else null,
            )
        },
        currency = props.optString("mena").ifBlank { "Kč" },
        variableSymbol = props.optString("vs").ifBlank { props.optString("evCislo") },
        userId = props.optString("id"),
        fullName = props.optString("jmeno"),
        className = props.optString("trida"),
        email = props.optString("email"),
    )
}

suspend fun StravaApi.fetchStatement(month: YearMonth): Statement = withContext(Dispatchers.IO) {
    val body = authenticatedPayload().put("url", requireNotNull(s5url)).put("datum", month.atDay(1).toString())
    val response = post("/api/historieKlienta", body)
    checkApiError(response)
    parseStatement(response, month)
}

internal fun parseStatement(response: JSONObject, month: YearMonth): Statement {
    val history = response.optJSONObject("HistorieKlienta") ?: JSONObject()
    val settings = history.optJSONArray("Nastaveni").attrsList().firstOrNull() ?: JSONObject()
    val konto = history.optJSONArray("Konta").objects().firstOrNull()
        ?.optJSONArray("Konto").objects().firstOrNull() ?: JSONObject()
    val state = konto.optJSONArray("Stav").attrsList().firstOrNull() ?: JSONObject()
    val payments = konto.optJSONArray("Platby").objects()
        .flatMap { it.optJSONArray("Platba").attrsList() }
        .map {
            StatementPayment(
                date = parseCompactDate(it.optString("Datum")),
                description = it.optString("Popis"),
                amount = it.optString("Castka").toMoneyOrNull(),
            )
        }
    val orders = konto.optJSONArray("Objednavky").objects()
        .flatMap { it.optJSONArray("Objednavka").attrsList() }
        .map {
            StatementOrder(
                description = it.optString("Popis"),
                count = it.optString("Pocet"),
                unitPrice = it.optString("CastkaMJ").toMoneyOrNull(),
                total = it.optString("Castka").toMoneyOrNull(),
            )
        }
    return Statement(
        month = parseCompactDate(settings.optString("DatumOd"))?.let(YearMonth::from) ?: month,
        firstMonth = parseCompactDate(settings.optString("MinDatum"))?.let(YearMonth::from),
        lastMonth = parseCompactDate(settings.optString("MaxDatum"))?.let(YearMonth::from),
        opening = state.optString("PocatecniZustatek").toMoneyOrNull(),
        closing = state.optString("KoncovyZustatek").toMoneyOrNull(),
        charges = state.optString("PredpisyCelkem").toMoneyOrNull(),
        paymentsTotal = state.optString("PlatbyCelkem").toMoneyOrNull(),
        payments = payments,
        orders = orders,
    )
}

/**
 * Messages from the canteen (`messagesGetList`). This endpoint takes the login id instead of the
 * session. No account we could test had a message, so the fields of one are read leniently.
 */
suspend fun StravaApi.fetchMessages(): List<CanteenMessage> = withContext(Dispatchers.IO) {
    val id = userId ?: fetchAccount().userId
    val body = JSONObject().put("sid", "").put("idO", "").put("idJ", requireNotNull(canteenNumber))
        .put("idU", id).put("typZpravy", "")
    val response = post("/api/messagesGetList", body)
    checkApiError(response)
    parseMessages(response)
}

internal fun parseMessages(response: JSONObject): List<CanteenMessage> {
    val list = response.optJSONObject("values")?.opt("Zprava")
    val items = when (list) {
        is JSONArray -> list.objects()
        is JSONObject -> listOf(list)
        else -> emptyList()
    }
    return items.map { raw ->
        val item = raw.optJSONObject("$") ?: raw
        fun pick(vararg names: String): String {
            val keys = item.keys().asSequence().toList()
            for (name in names) {
                val key = keys.firstOrNull { it.contains(name, ignoreCase = true) } ?: continue
                val value = item.opt(key)
                if (value is String && value.isNotBlank()) return value
                if (value is Number) return value.toString()
            }
            return ""
        }
        val read = pick("precten", "read")
        CanteenMessage(
            title = pick("predmet", "nadpis", "titul", "subject", "title"),
            text = pick("text", "obsah", "zprava", "body", "message"),
            date = pick("datum", "cas", "date", "time"),
            unread = read == "0" || read.equals("false", true),
        )
    }
}

private fun JSONArray?.objects(): List<JSONObject> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { optJSONObject(it) }
}

/** The "$" attribute objects of an XML element array; [""] (an empty element) gives nothing. */
private fun JSONArray?.attrsList(): List<JSONObject> = objects().mapNotNull { it.optJSONObject("$") }

private val COMPACT_DATE = DateTimeFormatter.BASIC_ISO_DATE

private fun parseCompactDate(value: String): LocalDate? = try {
    if (value.length >= 8) LocalDate.parse(value.take(8), COMPACT_DATE) else null
} catch (_: DateTimeParseException) {
    null
}
