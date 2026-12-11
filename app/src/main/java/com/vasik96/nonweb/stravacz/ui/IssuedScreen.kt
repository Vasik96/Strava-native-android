@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.vasik96.nonweb.stravacz.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.NoMeals
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.vasik96.nonweb.stravacz.R
import com.vasik96.nonweb.stravacz.api.IssuedMeal
import com.vasik96.nonweb.stravacz.ui.components.EmptyState
import com.vasik96.nonweb.stravacz.ui.components.IconBadge
import com.vasik96.nonweb.stravacz.ui.components.LoadingState
import com.vasik96.nonweb.stravacz.ui.components.ScreenScaffold
import com.vasik96.nonweb.stravacz.ui.components.SectionHeader
import com.vasik96.nonweb.stravacz.ui.components.SegmentedGroup
import com.vasik96.nonweb.stravacz.ui.components.itemColors
import java.time.YearMonth

/** Meals picked up in the canteen (`vydej`), newest first, grouped by month. */
@Composable
fun IssuedScreen(state: Load<List<IssuedMeal>>, onRefresh: () -> Unit) {
    val locale = appLocale()
    val monthFormat = rememberFormatter(R.string.format_month)
    val dayFormat = rememberFormatter(R.string.format_day_short)
    val colors = MaterialTheme.colorScheme
    val meals = state.valueOrNull
    val months = remember(meals) { meals.orEmpty().groupBy { YearMonth.from(it.date) }.toList() }

    // The pull-to-refresh spinner only answers a pull.
    val loading = state is Load.Loading
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(loading) { if (!loading) pulled = false }

    ScreenScaffold(
        title = stringResource(R.string.issued_title),
        refreshing = pulled && loading,
        onRefresh = {
            pulled = true
            onRefresh()
        },
    ) {
        when {
            state is Load.Failed && meals == null -> item(key = "error") {
                EmptyState(
                    icon = Icons.Rounded.ErrorOutline,
                    title = stringResource(R.string.load_failed),
                    body = state.message,
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                    action = {
                        Button(onClick = onRefresh, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.retry)) }
                    },
                )
            }
            meals == null -> item(key = "loading") { LoadingState() }
            meals.isEmpty() -> item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.NoMeals,
                    title = stringResource(R.string.issued_empty_title),
                    body = stringResource(R.string.issued_empty_body),
                )
            }
            else -> months.forEach { (month, rows) ->
                item(key = "month-$month") {
                    SectionHeader(
                        text = month.format(monthFormat).capitalized(locale),
                        trailing = rows.size.toString(),
                    )
                }
                item(key = "list-$month") {
                    SegmentedGroup {
                        rows.forEachIndexed { index, meal ->
                            SegmentedListItem(
                                shapes = ListItemDefaults.segmentedShapes(index, rows.size),
                                colors = itemColors(),
                                leadingContent = {
                                    if (meal.byName) {
                                        IconBadge(
                                            Icons.Rounded.Badge,
                                            containerColor = colors.errorContainer,
                                            contentColor = colors.onErrorContainer,
                                        )
                                    } else if (meal.issued) {
                                        IconBadge(Icons.Rounded.CheckCircle)
                                    } else {
                                        IconBadge(
                                            Icons.Rounded.HourglassEmpty,
                                            containerColor = colors.surfaceContainerHighest,
                                            contentColor = colors.onSurfaceVariant,
                                        )
                                    }
                                },
                                overlineContent = {
                                    Text(listOf(meal.date.format(dayFormat).capitalized(locale), meal.type).filter { it.isNotBlank() }.joinToString(" · "))
                                },
                                supportingContent = {
                                    Text(
                                        when {
                                            meal.byName -> stringResource(R.string.issued_by_name)
                                            meal.issued -> stringResource(R.string.issued_at, meal.time)
                                            else -> stringResource(R.string.not_issued)
                                        },
                                        color = if (meal.byName) colors.error else androidx.compose.ui.graphics.Color.Unspecified,
                                    )
                                },
                                trailingContent = if (meal.count != "1") {
                                    { Text(stringResource(R.string.issued_count, meal.count)) }
                                } else null,
                            ) { Text(meal.name) }
                        }
                    }
                }
            }
        }
    }
}
