package com.vasik96.nonweb.stravacz.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import java.time.format.DateTimeFormatter
import java.util.Locale

/** State of one piece of data loaded on demand. */
sealed interface Load<out T> {
    data object Idle : Load<Nothing>
    /** Loading, still showing [previous] (if any) until the new value arrives. */
    data class Loading<T>(val previous: T? = null) : Load<T>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

val <T> Load<T>.valueOrNull: T?
    get() = when (this) {
        is Load.Ready -> value
        is Load.Loading -> previous
        else -> null
    }

/** The loading state for a reload of this one. */
fun <T> Load<T>.reloading(): Load<T> = Load.Loading(valueOrNull)

/** Minimum time a pull-to-refresh spinner stays: a flash of a spinner looks like nothing happened. */
const val MIN_REFRESH_MS = 500L

/** Runs [block], taking at least [MIN_REFRESH_MS]. */
suspend fun <T> atLeastRefreshTime(block: suspend () -> T): T {
    val start = System.currentTimeMillis()
    val result = runCatching { block() }
    kotlinx.coroutines.delay(MIN_REFRESH_MS - (System.currentTimeMillis() - start))
    return result.getOrThrow()
}

/** The app's current locale (follows the per-app language). */
@Composable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]

/** A date formatter from a pattern string resource, in the app's locale. */
@Composable
fun rememberFormatter(@StringRes pattern: Int): DateTimeFormatter {
    val locale = appLocale()
    val text = stringResource(pattern)
    return remember(text, locale) { DateTimeFormatter.ofPattern(text, locale) }
}

fun formatAmount(value: Double, locale: Locale): String = "%.2f".format(locale, value)

@Composable
fun money(value: Double, currency: String): String =
    stringResource(com.vasik96.nonweb.stravacz.R.string.price, formatAmount(value, appLocale()), currency)

fun String.capitalized(locale: Locale): String = replaceFirstChar { it.titlecase(locale) }
