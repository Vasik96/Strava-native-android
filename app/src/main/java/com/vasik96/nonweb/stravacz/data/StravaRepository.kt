package com.vasik96.nonweb.stravacz.data

import com.vasik96.nonweb.stravacz.api.StravaApi
import com.vasik96.nonweb.stravacz.api.StravaApiException
import com.vasik96.nonweb.stravacz.api.MealType
import com.vasik96.nonweb.stravacz.api.ApiMenuDay
import com.vasik96.nonweb.stravacz.api.StravaMeal

import android.content.Context
import com.vasik96.nonweb.stravacz.R
import com.vasik96.nonweb.stravacz.api.AccountInfo
import com.vasik96.nonweb.stravacz.api.CanteenInfo
import com.vasik96.nonweb.stravacz.api.CanteenMessage
import com.vasik96.nonweb.stravacz.api.IssuedMeal
import com.vasik96.nonweb.stravacz.api.Statement
import com.vasik96.nonweb.stravacz.api.fetchAccount
import com.vasik96.nonweb.stravacz.api.fetchCanteen
import com.vasik96.nonweb.stravacz.api.fetchIssued
import com.vasik96.nonweb.stravacz.api.fetchMessages
import com.vasik96.nonweb.stravacz.api.fetchStatement
import java.time.LocalDate
import java.time.YearMonth
import java.time.LocalDateTime

/** UI-friendly models; API models stay in StravaApi.kt. */
data class LoginCredentials(val username: String, val password: String, val canteen: String, val remember: Boolean)
data class MealOption(
    val id: String,
    val name: String,
    val variant: String,
    val typeKey: String,
    val price: Double? = null,
    val ordered: Boolean = false,
    val canOrder: Boolean = true,
    val canCancel: Boolean = true,
    val isSoup: Boolean = false,
    val restriction: String = ""
)
data class MenuDay(val date: LocalDate, val deadline: LocalDateTime?, val meals: List<MealOption>, val noSchool: Boolean = false)

class StravaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val api = StravaApi(
        texts = { id, args -> appContext.getString(id, *args) },
        // The server's own messages (e.g. wrong password) in the app's language.
        languageOf = {
            when (appContext.resources.configuration.locales[0].language) {
                "cs" -> "CZ"
                "sk" -> "SK"
                else -> "EN"
            }
        },
    )

    val isLoggedIn: Boolean get() = api.isLoggedIn
    val balance: Double? get() = api.user?.balance
    val currency: String get() = api.user?.currency ?: "Kč"
    val userName: String?
        get() = api.user?.fullName?.takeIf { it.isNotBlank() }
            ?: api.user?.username?.takeIf { it.isNotBlank() }

    suspend fun login(credentials: LoginCredentials) {
        api.login(credentials.username, credentials.password, credentials.canteen)
    }

    /** [fresh] re-reads the saved state from the server (slower, ~2 s); see [StravaApi.fetchMenu]. */
    suspend fun fetchMenu(fresh: Boolean = false): List<MenuDay> = api.fetchMenu(fresh).map(::toMenuDay)

    /**
     * Saves every changed selection in one transaction: old meals are cancelled and new ones ordered
     * with a single `saveOrders`, then the saved state is read back from the server and checked.
     * Returns that verified menu.
     */
    suspend fun saveOrders(original: Map<String, String?>, selected: Map<String, String?>): List<MenuDay> {
        val changes = selected.keys.union(original.keys).filter { selected[it] != original[it] }
        val cancel = changes.mapNotNull { original[it] }
        val order = changes.mapNotNull { selected[it] }
        // key = "date|typeKey"; each id must still be that day's meal of that type.
        val expectedKey = changes.flatMap { key -> listOfNotNull(original[key], selected[key]).map { it to key } }.toMap()
        val verified = api.applyChanges(cancel.map(String::toInt), order.map(String::toInt)) { meals ->
            for ((id, key) in expectedKey) {
                val meal = meals.getValue(id.toInt())
                if ("${meal.date}|${typeKey(meal)}" != key) {
                    throw StravaApiException(appContext.getString(R.string.err_menu_changed))
                }
            }
        }
        return verified.map(::toMenuDay)
    }

    private fun typeKey(meal: StravaMeal) = when (meal.type) {
        MealType.MAIN -> "Jídlo"
        MealType.SOUP -> "Polévka"
        MealType.UNKNOWN -> meal.typeLabel.ifBlank { "Jídlo" }
    }

    private fun toMenuDay(day: ApiMenuDay): MenuDay {
        val meals = day.meals.map { meal ->
            val soup = meal.type == MealType.SOUP || meal.typeLabel.contains("polév", true) || meal.typeLabel.contains("polev", true) || meal.typeLabel.contains("poliev", true)
            MealOption(
                id = meal.id.toString(), name = meal.name,
                variant = meal.variant.ifBlank { meal.typeLabel.ifBlank { "Jídlo" } },
                typeKey = typeKey(meal), price = meal.price,
                ordered = meal.ordered, canOrder = meal.canOrder, canCancel = meal.canCancel,
                isSoup = soup,
                restriction = if (meal.ordered) meal.cancelRestriction else meal.orderRestriction
            )
        }
        return MenuDay(day.date, day.meals.filterNot { it.type == MealType.SOUP }.mapNotNull { it.deadline }.minOrNull()
            ?: day.meals.mapNotNull { it.deadline }.minOrNull(), meals, day.noSchool)
    }

    suspend fun fetchIssued(): List<IssuedMeal> = api.fetchIssued()
    suspend fun fetchCanteen(): CanteenInfo = api.fetchCanteen()
    suspend fun fetchAccount(): AccountInfo = api.fetchAccount()
    suspend fun fetchStatement(month: YearMonth): Statement = api.fetchStatement(month)
    suspend fun fetchMessages(): List<CanteenMessage> = api.fetchMessages()

    suspend fun logout() = api.logout()
}
