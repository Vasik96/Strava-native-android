@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.vasik96.nonweb.stravacz.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import com.vasik96.nonweb.stravacz.ui.components.LoadingState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vasik96.nonweb.stravacz.R
import com.vasik96.nonweb.stravacz.api.AccountInfo
import com.vasik96.nonweb.stravacz.api.CanteenInfo
import com.vasik96.nonweb.stravacz.api.CanteenMessage
import com.vasik96.nonweb.stravacz.api.Statement
import com.vasik96.nonweb.stravacz.ui.components.AnimatedText
import com.vasik96.nonweb.stravacz.ui.components.EmptyState
import com.vasik96.nonweb.stravacz.ui.components.IconBadge
import com.vasik96.nonweb.stravacz.ui.components.ScreenScaffold
import com.vasik96.nonweb.stravacz.ui.components.SectionHeader
import com.vasik96.nonweb.stravacz.ui.components.SegmentedGroup
import com.vasik96.nonweb.stravacz.ui.components.itemColors
import java.time.YearMonth

data class InfoState(
    val canteen: Load<CanteenInfo> = Load.Idle,
    val account: Load<AccountInfo> = Load.Idle,
    val statementMonth: YearMonth = YearMonth.now(),
    val statement: Load<Statement> = Load.Idle,
    val messages: Load<List<CanteenMessage>> = Load.Idle,
)

/** One row of a segmented group, so the groups below can be built from plain lists. */
private data class InfoRow(
    val icon: ImageVector,
    val title: String,
    val value: String,
    val onClick: (() -> Unit)? = null,
    val trailing: String? = null,
    val badge: Pair<Color, Color>? = null,
)

@Composable
fun InfoScreen(state: InfoState, onRefresh: () -> Unit, onMonth: (YearMonth) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val locale = appLocale()
    val sections = listOf(state.canteen, state.account, state.statement, state.messages)
    // One indicator for the whole screen until every section is there, so nothing jumps around.
    val initial = sections.any { !it.shown }
    val loading = listOf(state.canteen, state.account, state.messages).any { it is Load.Loading }
    // The pull-to-refresh spinner only answers a pull; reloads the app starts itself stay quiet.
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(loading) { if (!loading) pulled = false }
    val refreshing = pulled && loading

    ScreenScaffold(
        title = stringResource(R.string.info_title),
        refreshing = refreshing,
        onRefresh = {
            pulled = true
            onRefresh()
        },
    ) {
        if (initial) {
            item(key = "loading") { LoadingState() }
            return@ScreenScaffold
        }

        // Canteen
        if (state.canteen.shown) item(key = "canteen-header") { SectionHeader(stringResource(R.string.info_canteen)) }
        if (state.canteen.shown) item(key = "canteen") {
            Section(state.canteen) { canteen ->
                val address = listOf(canteen.street, listOf(canteen.zip, canteen.city).filter { it.isNotBlank() }.joinToString(" "))
                    .filter { it.isNotBlank() }.joinToString(", ")
                val rows = buildList {
                    add(InfoRow(Icons.Rounded.Restaurant, canteen.name, canteen.version.takeIf { it.isNotBlank() }?.let { stringResource(R.string.info_system_version, it) }.orEmpty()))
                    if (address.isNotBlank()) add(InfoRow(Icons.Rounded.Place, stringResource(R.string.info_address), address, onClick = {
                        val geo = if (canteen.latitude != null && canteen.longitude != null) {
                            "geo:${canteen.latitude},${canteen.longitude}?q=${Uri.encode("${canteen.latitude},${canteen.longitude}(${canteen.name})")}"
                        } else {
                            "geo:0,0?q=${Uri.encode(address)}"
                        }
                        context.open(Uri.parse(geo))
                    }, trailing = "open"))
                    if (canteen.email.isNotBlank()) add(InfoRow(Icons.Rounded.Email, stringResource(R.string.info_email), canteen.email, onClick = { context.open(Uri.parse("mailto:${canteen.email}")) }))
                    if (canteen.phone.isNotBlank()) add(InfoRow(Icons.Rounded.Call, stringResource(R.string.info_phone), canteen.phone, onClick = { context.open(Uri.parse("tel:${canteen.phone.filterNot { it.isWhitespace() }}")) }))
                    if (canteen.web.isNotBlank()) add(InfoRow(Icons.Rounded.Language, stringResource(R.string.info_web), canteen.web.removePrefix("https://").removePrefix("http://"), onClick = {
                        context.open(Uri.parse(if (canteen.web.startsWith("http")) canteen.web else "https://${canteen.web}"))
                    }, trailing = "open"))
                    if (canteen.bankAccount.isNotBlank()) add(InfoRow(Icons.Rounded.AccountBalance, stringResource(R.string.info_bank_account), canteen.bankAccount))
                }
                Group(rows)
            }
        }

        // Account and payments
        if (state.account.shown) item(key = "account-header") { SectionHeader(stringResource(R.string.info_account)) }
        if (state.account.shown) item(key = "account") {
            Section(state.account) { account ->
                val rows = buildList {
                    account.balances.forEach { balance ->
                        val suffix = if (account.balances.size > 1) " · ${balance.name}" else ""
                        balance.current?.let { add(InfoRow(Icons.Rounded.AccountBalanceWallet, stringResource(R.string.info_current_balance) + suffix, money(it, account.currency))) }
                        balance.afterOrders?.let {
                            add(InfoRow(
                                Icons.Rounded.Savings,
                                stringResource(R.string.info_after_orders) + suffix,
                                stringResource(R.string.info_after_orders_body),
                                trailing = money(it, account.currency),
                                badge = if (it < 0) colors.errorContainer to colors.onErrorContainer else colors.tertiaryContainer to colors.onTertiaryContainer,
                            ))
                        }
                    }
                    if (account.variableSymbol.isNotBlank()) add(InfoRow(Icons.Rounded.Badge, stringResource(R.string.info_variable_symbol), account.variableSymbol))
                    val who = listOf(account.fullName, account.className.takeIf { it.isNotBlank() }?.let { stringResource(R.string.info_class, it) }.orEmpty())
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    add(InfoRow(Icons.Rounded.Person, stringResource(R.string.info_user), listOf(who, account.userId).filter { it.isNotBlank() }.joinToString("\n")))
                }
                Group(rows)
            }
        }

        // Monthly statement
        if (state.statement.shown) item(key = "statement-header") {
            val monthFormat = rememberFormatter(R.string.format_month)
            val statement = state.statement.valueOrNull
            val month = state.statementMonth
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(
                    stringResource(R.string.info_statement),
                    modifier = Modifier.weight(1f),
                    trailing = month.format(monthFormat).capitalized(locale),
                )
                IconButton(
                    onClick = { onMonth(month.minusMonths(1)) },
                    enabled = state.statement !is Load.Loading && (statement?.firstMonth == null || month > statement.firstMonth),
                    shapes = IconButtonDefaults.shapes(),
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.info_previous_month)) }
                IconButton(
                    onClick = { onMonth(month.plusMonths(1)) },
                    enabled = state.statement !is Load.Loading && (statement?.lastMonth == null || month < statement.lastMonth),
                    shapes = IconButtonDefaults.shapes(),
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.info_next_month)) }
            }
        }
        if (state.statement.shown) item(key = "statement") {
            val currency = state.account.valueOrNull?.currency ?: "Kč"
            val dateFormat = rememberFormatter(R.string.format_date)
            // Another month is loading: keep the old one, dimmed, until it arrives.
            val dim by animateFloatAsState(if (state.statement is Load.Loading) 0.4f else 1f, label = "statementAlpha")
            Section(state.statement, Modifier.alpha(dim)) { statement ->
                val rows = buildList {
                    statement.opening?.let { add(InfoRow(Icons.Rounded.AccountBalanceWallet, stringResource(R.string.info_opening_balance), "", trailing = money(it, currency))) }
                    statement.paymentsTotal?.let { add(InfoRow(Icons.Rounded.TrendingUp, stringResource(R.string.info_payments_total), "", trailing = money(it, currency), badge = colors.primaryContainer to colors.onPrimaryContainer)) }
                    statement.charges?.let { add(InfoRow(Icons.Rounded.TrendingDown, stringResource(R.string.info_charges_total), "", trailing = money(it, currency), badge = colors.tertiaryContainer to colors.onTertiaryContainer)) }
                    statement.closing?.let { add(InfoRow(Icons.Rounded.Savings, stringResource(R.string.info_closing_balance), "", trailing = money(it, currency), badge = colors.secondaryContainer to colors.onSecondaryContainer)) }
                }
                Group(rows)

                SectionHeader(stringResource(R.string.info_payments))
                if (statement.payments.isEmpty()) {
                    Group(listOf(InfoRow(Icons.Rounded.Payments, stringResource(R.string.info_no_payments), "", badge = colors.surfaceContainerHighest to colors.onSurfaceVariant)))
                } else {
                    Group(statement.payments.map { payment ->
                        InfoRow(
                            Icons.Rounded.Payments,
                            payment.description,
                            payment.date?.format(dateFormat).orEmpty(),
                            trailing = payment.amount?.let { money(it, currency) },
                        )
                    })
                }

                if (statement.orders.isNotEmpty()) {
                    SectionHeader(stringResource(R.string.info_orders))
                    Group(statement.orders.map { order ->
                        InfoRow(
                            Icons.Rounded.ReceiptLong,
                            order.description,
                            order.unitPrice?.let { stringResource(R.string.info_order_line, order.count, money(it, currency)) } ?: order.count,
                            trailing = order.total?.let { money(it, currency) },
                            badge = colors.secondaryContainer to colors.onSecondaryContainer,
                        )
                    })
                }
            }
        }

        // Messages
        if (state.messages.shown) item(key = "messages-header") { SectionHeader(stringResource(R.string.info_messages)) }
        if (state.messages.shown) item(key = "messages") {
            Section(state.messages) { messages ->
                if (messages.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.Mail,
                        title = stringResource(R.string.info_no_messages),
                        body = stringResource(R.string.info_no_messages_body),
                        modifier = Modifier.padding(vertical = 0.dp),
                    )
                } else {
                    Group(messages.map { message ->
                        InfoRow(
                            if (message.unread) Icons.Rounded.MarkEmailUnread else Icons.Rounded.Mail,
                            message.title.ifBlank { message.date },
                            listOf(message.date.takeIf { message.title.isNotBlank() }.orEmpty(), message.text)
                                .filter { it.isNotBlank() }.joinToString("\n"),
                            badge = if (message.unread) colors.primaryContainer to colors.onPrimaryContainer
                            else colors.surfaceContainerHighest to colors.onSurfaceVariant,
                        )
                    })
                }
            }
        }
    }
}

/** Whether a section has something to show: data (also while reloading) or an error. */
private val Load<*>.shown: Boolean get() = valueOrNull != null || this is Load.Failed

/** Shows [content] once [state] is loaded, or the error if it failed. */
@Composable
private fun <T> Section(state: Load<T>, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val value = state.valueOrNull
    androidx.compose.foundation.layout.Column(modifier) {
        when {
            value != null -> content(value)
            state is Load.Failed -> Group(listOf(
                InfoRow(Icons.Rounded.ErrorOutline, stringResource(R.string.load_failed), state.message, badge = colors.errorContainer to colors.onErrorContainer),
            ))
        }
    }
}

@Composable
private fun Group(rows: List<InfoRow>) {
    SegmentedGroup {
        rows.forEachIndexed { index, row ->
            val badge: @Composable () -> Unit = {
                if (row.badge != null) IconBadge(row.icon, containerColor = row.badge.first, contentColor = row.badge.second)
                else IconBadge(row.icon)
            }
            val supporting: (@Composable () -> Unit)? = row.value.takeIf { it.isNotBlank() }?.let { { Text(it) } }
            val trailing: (@Composable () -> Unit)? = when (row.trailing) {
                null -> null
                "open" -> { { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) } }
                else -> { { AnimatedText(row.trailing, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)) } }
            }
            val shapes = ListItemDefaults.segmentedShapes(index, rows.size)
            if (row.onClick != null) {
                SegmentedListItem(
                    onClick = row.onClick,
                    shapes = shapes,
                    colors = itemColors(),
                    leadingContent = badge,
                    supportingContent = supporting,
                    trailingContent = trailing,
                ) { Text(row.title) }
            } else {
                SegmentedListItem(
                    shapes = shapes,
                    colors = itemColors(),
                    leadingContent = badge,
                    supportingContent = supporting,
                    trailingContent = trailing,
                ) { Text(row.title) }
            }
        }
    }
}

private fun Context.open(uri: Uri) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

