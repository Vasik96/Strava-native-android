@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.vasik96.nonweb.stravacz

import androidx.compose.foundation.clickable
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import java.net.URLEncoder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.vasik96.nonweb.stravacz.data.OrderStateLock
import com.vasik96.nonweb.stravacz.data.OrderStateStore
import kotlinx.coroutines.sync.withLock
import com.vasik96.nonweb.stravacz.data.confirmedExternalChanges
import com.vasik96.nonweb.stravacz.data.orderSnapshot
import com.vasik96.nonweb.stravacz.worker.OrderCheckWorker
import java.util.concurrent.TimeUnit
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NoMeals
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vasik96.nonweb.stravacz.data.CredentialStore
import com.vasik96.nonweb.stravacz.data.LoginCredentials
import com.vasik96.nonweb.stravacz.data.MenuDay
import com.vasik96.nonweb.stravacz.data.StravaRepository
import com.vasik96.nonweb.stravacz.ui.theme.StravaTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.snapshotFlow
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.collect
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.ui.platform.LocalResources
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.toShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vasik96.nonweb.stravacz.api.IssuedMeal
import com.vasik96.nonweb.stravacz.ui.InfoScreen
import com.vasik96.nonweb.stravacz.ui.InfoState
import com.vasik96.nonweb.stravacz.ui.IssuedScreen
import com.vasik96.nonweb.stravacz.ui.Load
import com.vasik96.nonweb.stravacz.ui.SettingsScreen
import com.vasik96.nonweb.stravacz.ui.appLocale
import com.vasik96.nonweb.stravacz.ui.money
import com.vasik96.nonweb.stravacz.ui.rememberFormatter
import com.vasik96.nonweb.stravacz.ui.reloading
import com.vasik96.nonweb.stravacz.ui.atLeastRefreshTime
import com.vasik96.nonweb.stravacz.ui.theme.AppSurfaces
import com.vasik96.nonweb.stravacz.ui.theme.isDark


// Meal names come from the canteen in Czech, so they are always matched in Czech.
private val CS: Locale = Locale.forLanguageTag("cs-CZ")
private const val LOW_BALANCE_THRESHOLD = 200.0
private const val CURRENCY = "Kč"

private enum class Screen { Loading, Login, Menu }

/** Bottom navigation destinations. */
private enum class Tab(@StringRes val label: Int, val selectedIcon: ImageVector, val icon: ImageVector) {
    Menu(R.string.nav_menu, Icons.Rounded.RestaurantMenu, Icons.Outlined.RestaurantMenu),
    Issued(R.string.nav_issued, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck),
    Info(R.string.nav_info, Icons.Rounded.Info, Icons.Outlined.Info),
    Settings(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

/** Fade-through with a slight zoom, as in HaierAC: incoming grows in from 92 %, outgoing zooms past 104 %. */
private fun tabTransform(back: Boolean): ContentTransform {
    val enter = fadeIn(tween(250)) + scaleIn(tween(300), initialScale = if (back) 1.04f else 0.92f)
    val exit = fadeOut(tween(150)) + scaleOut(tween(300), targetScale = if (back) 0.9f else 1.04f, transformOrigin = TransformOrigin.Center)
    return enter togetherWith exit
}

/** Výběr jídel jednoho dne. Díky @Immutable + equals může DayCard přeskočit rekompozici. */
@Immutable
private data class DaySelection(val values: Map<String, String?>)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by app.settings.state.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            StravaTheme(themeMode = s.themeMode, dynamicColor = s.dynamicColor) {
                // System bar icons follow the app theme, not the system one.
                val dark = s.themeMode.isDark()
                LaunchedEffect(dark) {
                    val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                StravaApp()
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StravaApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    // Texts for callbacks; the activity is recreated when the app language changes.
    val resources = LocalResources.current
    val repository = remember { StravaRepository(context) }
    val credentialStore = remember {
        CredentialStore(context.applicationContext)
    }
    val orderStateStore = remember {
        OrderStateStore(context.applicationContext)
    }
    val scope = rememberCoroutineScope()

    var loggedIn by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var canteen by remember { mutableStateOf("") }

    // Jméno uživatele získané z API
    var userName by remember { mutableStateOf<String?>(null) }

    var rememberLogin by remember { mutableStateOf(true) }
    var passwordVisible by remember { mutableStateOf(false) }

    var days by remember { mutableStateOf<List<MenuDay>>(emptyList()) }
    var balance by remember { mutableStateOf<Double?>(null) }

    var selected by remember {
        mutableStateOf<Map<String, String?>>(emptyMap())
    }
    var original by remember {
        mutableStateOf<Map<String, String?>>(emptyMap())
    }

    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val dirty = selected != original

    // Stabilní lambda, aby se karty dnů zbytečně nerekomponovaly.
    val onSelectMeal = remember {
        { key: String, id: String? -> selected = selected + (key to id) }
    }

    fun dayKey(day: MenuDay, type: String) = "${day.date}|$type"

    fun selectionState(menu: List<MenuDay>): Map<String, String?> =
        buildMap {
            menu.forEach { day ->
                day.meals
                    .filterNot { it.isSoup }
                    .groupBy { it.typeKey }
                    .forEach { (type, meals) ->
                        put(
                            dayKey(day, type),
                            meals.firstOrNull { it.ordered }?.id
                        )
                    }
            }
        }

    fun formatChangeNotificationDesc(key: String, currentMealId: String?): String {
        val dateStr = key.substringBefore('|')
        val locale = resources.configuration.locales[0]
        val formattedDate = try {
            LocalDate.parse(dateStr)
                .format(DateTimeFormatter.ofPattern(resources.getString(R.string.format_day_notification), locale))
                .replaceFirstChar { it.uppercase(locale) }
        } catch (_: Exception) {
            dateStr
        }

        return if (currentMealId == null) {
            resources.getString(R.string.external_cancel, formattedDate)
        } else {
            resources.getString(R.string.external_change, formattedDate)
        }
    }

    fun sendExternalNotification(ctx: Context, title: String, message: String) {
        val notificationManager =
            ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = "strava_order_changes"
        val channel = NotificationChannel(
            channelId,
            resources.getString(R.string.channel_changes),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = resources.getString(R.string.channel_changes_desc)
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(channel)

        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            ctx,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(ctx, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(1001, notification)
    }

    /** [fresh] is for the refresh button: after login the session already holds the saved state. */
    fun refreshMenu(fresh: Boolean = false) {
        scope.launch {
            loading = true
            error = null

            try {
                val result = repository.fetchMenu(fresh)
                days = result

                val state = selectionState(result)
                selected = state
                original = state

                OrderStateLock.mutex.withLock {
                    val previousState = orderStateStore.loadState()
                    if (previousState.isNotEmpty()) {
                        val externalChanges = confirmedExternalChanges(previousState, result) { repository.fetchMenu(fresh = true) }
                            .map { (key, currentMeal) -> formatChangeNotificationDesc(key, currentMeal) }

                        if (externalChanges.isNotEmpty()) {
                            val notifText = externalChanges.joinToString("\n")
                            message = resources.getString(R.string.menu_changed_message, notifText)
                            sendExternalNotification(context, resources.getString(R.string.menu_changed_title), notifText)
                        }
                    }

                    orderStateStore.saveState(orderSnapshot(result))
                }

                balance = repository.balance

                // Aktualizace jména z API
                userName = repository.userName
            } catch (e: Exception) {
                error = e.message
                    ?: resources.getString(R.string.menu_load_failed)
            } finally {
                loading = false
            }
        }
    }

    fun doLogin() {
        scope.launch {
            loading = true
            error = null

            try {
                repository.login(
                    LoginCredentials(
                        username.trim(),
                        password,
                        canteen.trim(),
                        rememberLogin
                    )
                )

                // Načtení jména uživatele po přihlášení
                userName = repository.userName

                loggedIn = true

                if (rememberLogin) {
                    credentialStore.save(
                        username.trim(),
                        password,
                        canteen.trim()
                    )
                } else {
                    credentialStore.clear()
                }

                refreshMenu()
            } catch (e: Exception) {
                error = e.message ?: resources.getString(R.string.login_failed)
                loading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<OrderCheckWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            "OrderCheckWorker",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )

        val saved = credentialStore.load()

        if (saved != null) {
            username = saved.username
            password = saved.password
            canteen = saved.canteen

            try {
                repository.login(
                    LoginCredentials(
                        saved.username,
                        saved.password,
                        saved.canteen,
                        true
                    )
                )

                // Načtení jména i při automatickém přihlášení
                userName = repository.userName

                loggedIn = true
                refreshMenu()
            } catch (e: Exception) {
                credentialStore.clear()
                error = e.message
                    ?: resources.getString(R.string.auto_login_failed)
                loading = false
            }
        } else {
            loading = false
        }
    }

    // Issued and Info tabs: loaded when first opened, reloaded by pull to refresh.
    var tab by rememberSaveable { mutableStateOf(Tab.Menu) }
    var issued by remember { mutableStateOf<Load<List<IssuedMeal>>>(Load.Idle) }
    var info by remember { mutableStateOf(InfoState()) }

    fun failure(e: Exception) = e.message ?: resources.getString(R.string.err_unknown)

    fun loadIssued() {
        issued = issued.reloading()
        scope.launch {
            issued = try { Load.Ready(atLeastRefreshTime { repository.fetchIssued() }) } catch (e: Exception) { Load.Failed(failure(e)) }
        }
    }

    fun loadStatement(month: java.time.YearMonth) {
        info = info.copy(statementMonth = month, statement = info.statement.reloading())
        scope.launch {
            val result = try { Load.Ready(atLeastRefreshTime { repository.fetchStatement(month) }) } catch (e: Exception) { Load.Failed(failure(e)) }
            // Ignore an answer for a month the user already left.
            if (info.statementMonth == month) info = info.copy(statement = result)
        }
    }

    fun loadInfo() {
        info = info.copy(canteen = info.canteen.reloading(), account = info.account.reloading(), messages = info.messages.reloading())
        scope.launch {
            val result = try { Load.Ready(atLeastRefreshTime { repository.fetchCanteen() }) } catch (e: Exception) { Load.Failed(failure(e)) }
            info = info.copy(canteen = result)
        }
        scope.launch {
            val account = try { Load.Ready(atLeastRefreshTime { repository.fetchAccount() }) } catch (e: Exception) { Load.Failed(failure(e)) }
            info = info.copy(account = account)
            // Messages need the login id that the account details carry.
            val messages = try { Load.Ready(repository.fetchMessages()) } catch (e: Exception) { Load.Failed(failure(e)) }
            info = info.copy(messages = messages)
        }
        loadStatement(info.statementMonth)
    }

    LaunchedEffect(tab, loggedIn) {
        if (!loggedIn) return@LaunchedEffect
        if (tab == Tab.Issued && issued == Load.Idle) loadIssued()
        if (tab == Tab.Info && info.canteen == Load.Idle) loadInfo()
    }

    fun signOut() {
        scope.launch {
            loading = true
            runCatching { repository.logout() }

            credentialStore.clear()
            loggedIn = false
            userName = null
            days = emptyList()
            selected = emptyMap()
            original = emptyMap()
            balance = null
            password = ""
            issued = Load.Idle
            info = InfoState()
            tab = Tab.Menu
            loading = false
        }
    }

    fun saveChanges() {
        scope.launch {
            loading = true
            error = null

            try {
                // Locked so the worker can't report our own save as an external change.
                val refreshed = OrderStateLock.mutex.withLock {
                    repository.saveOrders(original, selected).also {
                        orderStateStore.saveState(orderSnapshot(it))
                    }
                }

                message = resources.getString(R.string.changes_saved)

                days = refreshed

                val state = selectionState(refreshed)

                selected = state
                original = state
                balance = repository.balance
                userName = repository.userName
                // Balance and statement changed with the order.
                if (info.account != Load.Idle) loadInfo()
            } catch (e: Exception) {
                error = e.message ?: resources.getString(R.string.save_failed)
            } finally {
                loading = false
            }
        }
    }

    val screen = when {
        loggedIn -> Screen.Menu
        loading -> Screen.Loading
        else -> Screen.Login
    }

    // Plynulý přechod mezi přihlášením, načítáním a aplikací.
    AnimatedContent(
        targetState = screen == Screen.Menu,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            fadeIn(tween(durationMillis = 320, delayMillis = 90)) togetherWith
                    fadeOut(tween(durationMillis = 180))
        },
        label = "signedIn"
    ) { signedIn ->
        if (!signedIn) {
            Scaffold(
                topBar = { StravaTopBar(subtitle = stringResource(R.string.subtitle_login)) }
            ) { padding ->
                AnimatedContent(
                    targetState = screen,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    transitionSpec = {
                        fadeIn(tween(durationMillis = 320, delayMillis = 90)) togetherWith
                                fadeOut(tween(durationMillis = 180))
                    },
                    label = "screen"
                ) { target ->
                    when (target) {
                        Screen.Loading, Screen.Menu -> LoadingScreen()

                        Screen.Login -> LoginScreen(
                            username,
                            { username = it },
                            password,
                            { password = it },
                            canteen,
                            { canteen = it },
                            rememberLogin,
                            { rememberLogin = it },
                            passwordVisible,
                            { passwordVisible = it },
                            loading,
                            error,
                            { doLogin() }
                        )
                    }
                }
            }
        } else {
            // Predictive back from another tab returns to the menu.
            BackHandler(enabled = tab != Tab.Menu) { tab = Tab.Menu }

            Scaffold(
                contentWindowInsets = WindowInsets(0),
                containerColor = AppSurfaces.background,
                bottomBar = {
                    Column {
                        AnimatedVisibility(
                            visible = tab == Tab.Menu && dirty,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            SaveBar(
                                loading = loading,
                                onDiscard = { selected = original },
                                onSave = { saveChanges() }
                            )
                        }
                        NavigationBar {
                            Tab.entries.forEach { destination ->
                                val isSelected = destination == tab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { if (!isSelected) tab = destination },
                                    icon = {
                                        Icon(if (isSelected) destination.selectedIcon else destination.icon, contentDescription = null)
                                    },
                                    label = { Text(stringResource(destination.label)) }
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier
                        .padding(padding)
                        .consumeWindowInsets(WindowInsets.navigationBars),
                    transitionSpec = { tabTransform(back = targetState.ordinal < initialState.ordinal) },
                    label = "tab"
                ) { destination ->
                    when (destination) {
                        Tab.Menu -> Scaffold(
                            contentWindowInsets = WindowInsets(0),
                            topBar = {
                                StravaTopBar(subtitle = stringResource(R.string.subtitle_menu)) {
                                    IconButton(
                                        shapes = IconButtonDefaults.shapes(),
                                        onClick = { refreshMenu(fresh = true) },
                                        enabled = !loading
                                    ) {
                                        Icon(Icons.Default.Refresh, stringResource(R.string.refresh))
                                    }
                                }
                            }
                        ) { inner ->
                            Box(Modifier.padding(inner)) {
                                MenuScreen(
                                    days = days,
                                    selected = selected,
                                    loading = loading,
                                    balance = balance,
                                    error = error,
                                    message = message,
                                    userName = userName,
                                    onSelect = onSelectMeal,
                                    onDismissMessage = { message = null },
                                    onRetry = { refreshMenu() }
                                )
                            }
                        }

                        Tab.Issued -> IssuedScreen(state = issued, onRefresh = { loadIssued() })

                        Tab.Info -> InfoScreen(
                            state = info,
                            onRefresh = { loadInfo() },
                            onMonth = { loadStatement(it) }
                        )

                        Tab.Settings -> SettingsScreen(
                            accountName = userName.orEmpty(),
                            accountDetail = listOf(username, canteen).filter { it.isNotBlank() }.joinToString(" · "),
                            onSignOut = { signOut() },
                            snackbarHost = {}
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StravaTopBar(subtitle: String, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(
                    "Strava.cz",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        navigationIcon = {
            Surface(
                Modifier
                    .padding(start = 12.dp, end = 8.dp)
                    .size(42.dp),
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Restaurant,
                        null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        },
        actions = actions
    )
}

/** Discard / save bar above the navigation bar while the selection has unsaved changes. */
@Composable
private fun SaveBar(loading: Boolean, onDiscard: () -> Unit, onSave: () -> Unit) {
    Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                shapes = ButtonDefaults.shapes(),
                onClick = onDiscard,
                enabled = !loading,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.discard))
            }

            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = onSave,
                enabled = !loading,
                modifier = Modifier.weight(1.4f)
            ) {
                Icon(Icons.Default.CheckCircle, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.save_changes))
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize()) {
        // Logo a text nahoře (hodnotu top = 56.dp si klidně uprav).
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-144).dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                Modifier.size(92.dp),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Restaurant,
                        null,
                        Modifier.size(46.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                stringResource(R.string.slogan),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        // Indikátor přesně uprostřed obrazovky. a dolu
        WavyCircularIndicator(
            Modifier
                .align(Alignment.Center)
                .offset(y = 128.dp)
                .size(48.dp),
            thickness = 7.dp,
        )
    }
}

/** Nekonečně animovaný vlnitý indikátor načítání. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WavyCircularIndicator(
    modifier: Modifier = Modifier,
    thickness: Dp = 4.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val px = with(LocalDensity.current) { thickness.toPx() }
    val stroke = Stroke(width = px, cap = StrokeCap.Round)
    CircularWavyProgressIndicator(
        modifier = modifier,
        color = color,
        trackColor = color.copy(alpha = 0.25f),
        stroke = stroke,
        trackStroke = stroke,
    )
}


@Composable
private fun LoginScreen(
    username: String,
    onUsername: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    canteen: String,
    onCanteen: (String) -> Unit,
    remember: Boolean,
    onRemember: (Boolean) -> Unit,
    passwordVisible: Boolean,
    onPasswordVisible: (Boolean) -> Unit,
    loading: Boolean,
    error: String?,
    onLogin: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(28.dp))

        Surface(
            Modifier.size(100.dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Restaurant,
                    null,
                    Modifier.size(50.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            stringResource(R.string.slogan),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        AnimatedVisibility(
            visible = !loading,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.login_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        val textFieldColors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        )

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        ) {
            Column(
                Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextField(
                    username,
                    onUsername,
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.username)) },
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    singleLine = true,
                    colors = textFieldColors
                )

                TextField(
                    password,
                    onPassword,
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password)) },
                    leadingIcon = { Icon(Icons.Default.Lock, null) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        TextButton(
                            shapes = ButtonDefaults.shapes(),
                            onClick = {
                                onPasswordVisible(!passwordVisible)
                            }
                        ) {
                            Text(
                                if (passwordVisible) stringResource(R.string.hide)
                                else stringResource(R.string.show)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password
                    ),
                    colors = textFieldColors
                )

                TextField(
                    canteen,
                    onCanteen,
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.canteen_number)) },
                    leadingIcon = {
                        Icon(Icons.Default.Restaurant, null)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    colors = textFieldColors
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(remember, onRemember)

                    Column {
                        Text(
                            stringResource(R.string.remember_login),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            stringResource(R.string.remember_login_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FadingVisibility(value = error) { ErrorCard(it) }

                Button(
                    shapes = ButtonDefaults.shapes(),
                    onClick = onLogin,
                    enabled = !loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Crossfade(targetState = loading, label = "loginButton") { isLoading ->
                        if (isLoading) {
                            WavyCircularIndicator(
                                Modifier.size(24.dp),
                                thickness = 3.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CloudSync, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.sign_in))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MenuScreen(
    days: List<MenuDay>,
    selected: Map<String, String?>,
    loading: Boolean,
    balance: Double?,
    error: String?,
    message: String?,
    userName: String?,
    onSelect: (String, String?) -> Unit,
    onDismissMessage: () -> Unit,
    onRetry: () -> Unit
) {
    val snackbar = remember { SnackbarHostState() }

    val visibleDays = remember(days) {
        days.filterIndexed { index, day ->
            if (hasRealMeals(day)) {
                true
            } else {
                val isHoliday = day.noSchool || day.meals.any { meal ->
                    isHolidayMeal(meal.name)
                }

                val previousDayHasRealMeals =
                    index > 0 && hasRealMeals(days[index - 1])

                isHoliday && (previousDayHasRealMeals || holidayLines(day).isNotEmpty())
            }
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val currentWeekStart = remember {
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    val nextWeekFirstDayIndex = remember(visibleDays, currentWeekStart) {
        visibleDays.indexOfFirst { day ->
            val dayWeekStart = day.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            dayWeekStart > currentWeekStart
        }
    }

    val hasNextWeek = nextWeekFirstDayIndex >= 0
    val extraHeaderCount = 1 + if (error != null) 1 else 0
    val nextWeekItemIndex = if (hasNextWeek) nextWeekFirstDayIndex + extraHeaderCount else Int.MAX_VALUE

    // Tlačítko "Tento týden" je aktivní, pokud jsme odskrolovaní dolů z úplného vrcholu
    val isTentoTydenEnabled by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }

    // Tlačítko "Další týden" je aktivní, pokud existuje další týden a ještě k němu nejsme odskrolovaní
    val isDalsiTydenEnabled by remember(listState, hasNextWeek, nextWeekItemIndex) {
        derivedStateOf { hasNextWeek && listState.firstVisibleItemIndex < nextWeekItemIndex }
    }

    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onDismissMessage()
        }
    }

    Scaffold(
        // Vnější Scaffold již řeší systémové insets.
        // Zabráníme jejich druhému přičtení uvnitř MenuScreen.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(
            0, 0, 0, 0
        ),
        snackbarHost = {
            SnackbarHost(snackbar)
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            // Přepínání jídelníčků po týdnech.
            AnimatedVisibility(
                visible = visibleDays.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        shapes = ButtonDefaults.shapes(),
                        onClick = {
                            scope.launch { listState.animateScrollToItem(0) }
                        },
                        enabled = isTentoTydenEnabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.this_week))
                    }

                    Button(
                        shapes = ButtonDefaults.shapes(),
                        onClick = {
                            if (hasNextWeek) {
                                scope.launch { listState.animateScrollToItem(nextWeekItemIndex) }
                            }
                        },
                        enabled = isDalsiTydenEnabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.next_week))
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement =
                        Arrangement.spacedBy(14.dp)
                ) {
                    item(
                        key = "header",
                        contentType = "header"
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        userName
                                            ?.takeIf { it.isNotBlank() }
                                            ?: stringResource(R.string.welcome),
                                        style = MaterialTheme
                                            .typography.titleMedium,
                                        color = MaterialTheme
                                            .colorScheme.onPrimaryContainer
                                    )

                                    Text(
                                        stringResource(R.string.menu_title),
                                        style = MaterialTheme
                                            .typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme
                                            .colorScheme.onPrimaryContainer
                                    )

                                    Spacer(
                                        Modifier.height(8.dp)
                                    )

                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Savings,
                                            contentDescription = null
                                        )

                                        Spacer(
                                            Modifier.width(8.dp)
                                        )

                                        val balanceText = balance?.let {
                                            stringResource(R.string.balance, money(it, CURRENCY))
                                        } ?: stringResource(R.string.balance_unavailable)
                                        AnimatedContent(
                                            targetState = balanceText,
                                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                                            label = "balance"
                                        ) { text -> Text(text) }
                                    }

                                    AnimatedVisibility(
                                        visible = balance != null && balance < LOW_BALANCE_THRESHOLD,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
                                        Column {
                                            Spacer(Modifier.height(10.dp))
                                            LowBalanceBadge()
                                        }
                                    }
                                }

                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                    }

                    if (error != null) {
                        item(
                            key = "error",
                            contentType = "error"
                        ) {
                            Box(Modifier.animateItem()) { ErrorCard(error, onRetry) }
                        }
                    }

                    if (days.isEmpty() && !loading) {
                        item(
                            key = "empty",
                            contentType = "empty"
                        ) {
                            Text(
                                stringResource(R.string.menu_empty),
                                style = MaterialTheme
                                    .typography.titleLarge,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }

                    items(
                        items = visibleDays,
                        key = { day -> day.date.toString() },
                        contentType = { "day" }
                    ) { day ->
                        val daySelection = remember(selected, day.date) {
                            val prefix = "${day.date}|"

                            DaySelection(
                                selected.filterKeys { key ->
                                    key.startsWith(prefix)
                                }
                            )
                        }

                        Box(Modifier.animateItem()) {
                            DayCard(
                                day = day,
                                selection = daySelection,
                                onSelect = onSelect
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = loading,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    val thickness = with(LocalDensity.current) { 8.dp.toPx() }
                    val stroke = Stroke(width = thickness, cap = StrokeCap.Round)

                    LinearWavyProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp),
                        stroke = stroke,
                        trackStroke = stroke,
                        amplitude = 0.7f,
                        wavelength = 40.dp
                    )
                }
            }
        }
    }
}


private fun isPlaceholderMeal(name: String): Boolean {
    val normalized = name.trim().lowercase(CS)

    return normalized.matches(
        Regex("""^(oběd|obed|polévka|polevka|polievka|jedlo)\s*\d*$""")
    ) || normalized.isBlank()
}

private fun isHolidayMeal(name: String): Boolean {
    val normalized = name.lowercase(CS)

    return normalized.contains("nevaří se") ||
            normalized.contains("nevarí se") ||
            normalized.contains("nevaříme") ||
            normalized.contains("nevarime") ||
            normalized.contains("zavřeno") ||
            normalized.contains("zavreno") ||
            normalized.contains("svátek") ||
            normalized.contains("svatek") ||
            // Slovak canteens
            normalized.contains("nevarí sa") ||
            normalized.contains("nevari sa") ||
            normalized.contains("zatvorené") ||
            normalized.contains("sviatok")
}

/** What the canteen wrote for a day off; see [com.vasik96.nonweb.stravacz.api.holidayLines]. */
private fun holidayLines(day: MenuDay): List<String> =
    com.vasik96.nonweb.stravacz.api.holidayLines(day.meals.filterNot { it.isSoup }.map { it.name })

/** Day card for a holiday or a day the canteen does not cook: the day and its text, nothing to order. */
@Composable
private fun HolidayCard(dateLabel: String, lines: List<String>) {
    val colors = MaterialTheme.colorScheme
    val festive = lines.any { it.contains("svátek", true) || it.contains("svatek", true) }
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colors.surfaceContainerHighest),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(colors.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (festive) Icons.Rounded.Celebration else Icons.Rounded.EventBusy,
                    contentDescription = null,
                    tint = colors.onTertiaryContainer
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = lines.firstOrNull() ?: stringResource(R.string.no_cooking),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.tertiary
                )
                lines.drop(1).forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
                if (lines.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.no_cooking),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun hasRealMeals(day: MenuDay): Boolean {
    return !day.noSchool && day.meals.any { meal ->
        !meal.isSoup &&
                !isHolidayMeal(meal.name) &&
                !isPlaceholderMeal(meal.name)
    }
}

@Composable
private fun DayCard(
    day: MenuDay,
    selection: DaySelection,
    onSelect: (String, String?) -> Unit
) {
    var imageQuery by remember { mutableStateOf<String?>(null) }



    val locale = appLocale()
    val dayFormat = rememberFormatter(R.string.format_day_full)
    val deadlineFormat = rememberFormatter(R.string.format_deadline)
    val dateLabel = remember(day.date, dayFormat) {
        day.date.format(dayFormat).replaceFirstChar { it.uppercase(locale) }
    }

    // Holidays and days off: no meals to pick, just what the canteen wrote for the day.
    if (day.noSchool) {
        HolidayCard(dateLabel, holidayLines(day))
        return
    }

    // Odstraní prázdné názvy jídel a sekce bez jídel.
    val groups = remember(day) {
        day.meals
            .filterNot { it.isSoup }
            .filterNot { isPlaceholderMeal(it.name) }
            .filterNot { isHolidayMeal(it.name) }
            .groupBy { it.typeKey }
            .filterValues { it.isNotEmpty() }
    }

    val soups = remember(day) {
        day.meals.filter {
            it.isSoup &&
                    !isPlaceholderMeal(it.name) &&
                    !isHolidayMeal(it.name)
        }
    }


    // Pokud po filtrování nezůstalo žádné jídlo, karta se nezobrazí.
    if (groups.isEmpty() && soups.isEmpty()) return

    val hasLunch = groups.keys.any { type ->
        selection.values["${day.date}|$type"] != null
    }

    val deadline = day.deadline
    val deadlineText = remember(deadline, deadlineFormat) {
        deadline?.format(deadlineFormat)
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hlavička dne
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    if (deadline != null && deadlineText != null) {
                        val passed = deadline.isBefore(LocalDateTime.now())

                        Text(
                            text = stringResource(
                                if (passed) R.string.deadline_passed else R.string.order_until,
                                deadlineText
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (passed) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                val selectedDayMeals = groups.mapNotNull { (type, meals) ->
                    val key = "${day.date}|$type"
                    if (selection.values[key] == null) null
                    else meals.firstOrNull { it.ordered }
                }
                // Ikona je aktivní jen tehdy, když lze zrušit všechny vybrané obědy dne.
                val canCancelDay = selectedDayMeals.isNotEmpty() &&
                        selectedDayMeals.all { orderedMeal ->
                            orderedMeal == null || orderedMeal.canCancel
                        }
                IconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = {
                        groups.forEach { (type, meals) ->
                            val orderedMeal = meals.firstOrNull { it.ordered }
                            val key = "${day.date}|$type"
                            if (selection.values[key] != null &&
                                (orderedMeal == null || orderedMeal.canCancel)
                            ) {
                                onSelect(key, null)
                            }
                        }
                    },
                    enabled = canCancelDay
                ) {
                    Icon(
                        Icons.Default.NoMeals,
                        contentDescription = stringResource(R.string.cancel_day),
                        tint = if (canCancelDay) MaterialTheme.colorScheme.error
                        else Color.LightGray.copy(alpha = 0.35f)
                    )
                }
            }

            // Polévky
            soups.forEach { soup ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (hasLunch) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.Close
                        },
                        contentDescription = null,
                        tint = if (hasLunch) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    )

                    Spacer(Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(soup.name)

                        Text(
                            text = if (hasLunch) {
                                stringResource(R.string.soup_with_lunch)
                            } else {
                                stringResource(R.string.soup_no_lunch)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { imageQuery = "Polévka ${soup.name}" }) {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = stringResource(R.string.show_soup_images, soup.name)
                        )
                    }
                }
            }

            // Jednotlivé typy obědů
            groups.forEach { (type, meals) ->
                HorizontalDivider()

                Text(
                    text = when (type) {
                        "Jídlo" -> stringResource(R.string.meal_group_main)
                        "Polévka" -> stringResource(R.string.meal_group_soup)
                        else -> type
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                val key = "${day.date}|$type"
                val current = selection.values[key]
                val ordered = meals.firstOrNull { it.ordered }
                val canChange = ordered == null || ordered.canCancel

                meals.forEach { meal ->
                    val enabled = canChange &&
                            (meal.id == ordered?.id || meal.canOrder)
                    val price = meal.price?.let { money(it, CURRENCY) }
                    val cannotChange = stringResource(R.string.cannot_change)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = current == meal.id,
                            onClick = {
                                if (enabled) {
                                    onSelect(key, if (current == meal.id) null else meal.id)
                                }
                            },
                            enabled = enabled
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = enabled) {
                                    onSelect(key, if (current == meal.id) null else meal.id)
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = meal.name,
                                style = MaterialTheme.typography.bodyLarge
                            )

                            Text(
                                text = buildString {
                                    append(meal.variant)

                                    meal.price?.let {
                                        append(" · $price")
                                    }

                                    if (!enabled) {
                                        append(
                                            " · ${
                                                meal.restriction.ifBlank {
                                                    cannotChange
                                                }
                                            }"
                                        )
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            shapes = IconButtonDefaults.shapes(),
                            onClick = { imageQuery = meal.name }
                        ) {
                            Icon(
                                Icons.Default.Image,
                                contentDescription = stringResource(R.string.show_meal_images, meal.name)
                            )
                        }

                    }
                }
            }
        }
    }

    // Dialog s výsledky Google Obrázků
    imageQuery?.let { mealName ->
        val query = URLEncoder.encode(mealName, "UTF-8")
        val imageUrl = "https://www.google.com/search?tbm=isch&q=$query"

        AlertDialog(
            onDismissRequest = {
                imageQuery = null
            },
            title = {
                Text(
                    text = stringResource(R.string.images_title, mealName),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(480.dp),
                    factory = { context ->
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setCookie("https://www.google.com", "SOCS=CAESHAgBEhJib3FfaWRlbnRpdHlmcm9udGVuZHVpc2VydmVyXzIwMjMwMzA3LjA2X3AxGgJjcyACGgYIgI_qnwY; Domain=.google.com; Path=/; Secure")
                        cookieManager.setCookie("https://google.com", "SOCS=CAESHAgBEhJib3FfaWRlbnRpdHlmcm9udGVuZHVpc2VydmVyXzIwMjMwMzA3LjA2X3AxGgJjcyACGgYIgI_qnwY; Domain=.google.com; Path=/; Secure")
                        cookieManager.setCookie("https://www.google.cz", "SOCS=CAESHAgBEhJib3FfaWRlbnRpdHlmcm9udGVuZHVpc2VydmVyXzIwMjMwMzA3LjA2X3AxGgJjcyACGgYIgI_qnwY; Domain=.google.cz; Path=/; Secure")
                        cookieManager.flush()

                        WebView(context).apply {
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    view?.evaluateJavascript(
                                        """
                                        (function() {
                                            var style = document.createElement('style');
                                            style.innerHTML = 'div[role="dialog"], c-wiz[role="dialog"], form[action*="consent"], #lb, div[aria-modal="true"], .fc-consent-root { display: none !important; } html, body { overflow: auto !important; position: static !important; }';
                                            (document.head || document.documentElement).appendChild(style);
                                            
                                            var btns = document.querySelectorAll('button, form button, input[type="submit"]');
                                            for (var i = 0; i < btns.length; i++) {
                                                var txt = (btns[i].innerText || btns[i].value || '').toLowerCase();
                                                if (txt.includes('přijmout') || txt.includes('accept') || txt.includes('souhlas') || txt.includes('agree')) {
                                                    btns[i].click();
                                                    break;
                                                }
                                            }
                                        })();
                                        """.trimIndent(),
                                        null
                                    )
                                }
                            }
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            loadUrl(imageUrl)
                        }
                    },
                    update = { webView ->
                        if (webView.url != imageUrl) {
                            webView.loadUrl(imageUrl)
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        imageQuery = null
                    }
                ) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}


@Composable
private fun ErrorCard(
    text: String,
    onRetry: (() -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text,
                color = MaterialTheme.colorScheme.onErrorContainer
            )

            if (onRetry != null) {
                Spacer(Modifier.height(8.dp))

                TextButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) {
                    Text(stringResource(R.string.retry))
                }
            }
        }
    }
}


/** M3 Expressive styled pill warning that the account balance is running low. */
@Composable
private fun LowBalanceBadge() {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.low_balance),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}


/** Fades content in/out while keeping the last non-null value visible during the exit animation. */
@Composable
private fun <T : Any> FadingVisibility(value: T?, content: @Composable (T) -> Unit) {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    AnimatedVisibility(
        visible = value != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        last?.let { content(it) }
    }
}
