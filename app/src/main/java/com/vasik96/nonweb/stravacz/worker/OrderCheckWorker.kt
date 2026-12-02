package com.vasik96.nonweb.stravacz.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vasik96.nonweb.stravacz.MainActivity
import com.vasik96.nonweb.stravacz.R
import com.vasik96.nonweb.stravacz.data.CredentialStore
import com.vasik96.nonweb.stravacz.data.LoginCredentials
import com.vasik96.nonweb.stravacz.data.MenuDay
import com.vasik96.nonweb.stravacz.data.OrderStateStore
import com.vasik96.nonweb.stravacz.data.StravaRepository
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class OrderCheckWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val csLocale = Locale.forLanguageTag("cs-CZ")

    override suspend fun doWork(): Result {
        val credentialStore = CredentialStore(context)
        val savedCredentials = credentialStore.load() ?: return Result.success()

        val repository = StravaRepository()
        try {
            repository.login(
                LoginCredentials(
                    username = savedCredentials.username,
                    password = savedCredentials.password,
                    canteen = savedCredentials.canteen,
                    remember = true
                )
            )

            val freshMenu = repository.fetchMenu()
            val orderStateStore = OrderStateStore(context)
            val previousState = orderStateStore.loadState()
            val currentState = selectionState(freshMenu)

            if (previousState.isNotEmpty()) {
                val externalChanges = mutableListOf<String>()
                val allKeys = previousState.keys.union(currentState.keys)

                allKeys.forEach { key ->
                    val previousMealId = previousState[key]
                    val currentMealId = currentState[key]
                    if (previousMealId != currentMealId) {
                        externalChanges.add(formatChangeDesc(key, currentMealId))
                    }
                }

                if (externalChanges.isNotEmpty()) {
                    sendNotification(
                        title = "Změna v jídelníčku!",
                        message = externalChanges.joinToString("\n")
                    )
                }
            }

            orderStateStore.saveState(currentState)
            checkUpcomingDeadlines(freshMenu)
            return Result.success()
        } catch (_: Exception) {
            return Result.retry()
        }
    }

    /**
     * Reminds the user (once per day) when a day's order deadline closes within the next 24 hours
     * and no meal is ordered for it yet.
     */
    private fun checkUpcomingDeadlines(menu: List<MenuDay>) {
        val prefs = context.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        val notified = prefs.getStringSet(KEY_REMINDED_DATES, emptySet()).orEmpty()
        val now = LocalDateTime.now()

        val dueDays = menu.filter { day ->
            val deadline = day.deadline ?: return@filter false
            val mainMeals = day.meals.filterNot { it.isSoup }
            !day.noSchool &&
                deadline.isAfter(now) &&
                Duration.between(now, deadline) <= Duration.ofHours(24) &&
                mainMeals.isNotEmpty() &&
                mainMeals.none { it.ordered } &&
                mainMeals.any { it.canOrder } &&
                day.date.toString() !in notified
        }

        if (dueDays.isNotEmpty()) {
            val lines = dueDays.map { day ->
                val dayText = day.date
                    .format(DateTimeFormatter.ofPattern("EEEE d. M.", csLocale))
                    .replaceFirstChar { it.uppercase(csLocale) }
                val deadlineText = day.deadline!!
                    .format(DateTimeFormatter.ofPattern("EEEE HH:mm", csLocale))
                "$dayText – objednávka se uzavírá $deadlineText"
            }
            sendNotification(
                title = "Nemáš objednaný oběd!",
                message = lines.joinToString("\n"),
                channelId = "strava_deadline_reminders",
                channelName = "Připomínky uzávěrky objednávek",
                channelDescription = "Upozornění den před uzávěrkou, pokud oběd není objednaný.",
                notificationId = 1002
            )
        }

        // Keep only dates that are still upcoming so the set does not grow forever.
        val today = LocalDate.now()
        val updated = (notified + dueDays.map { it.date.toString() })
            .filter { runCatching { !LocalDate.parse(it).isBefore(today) }.getOrDefault(false) }
            .toSet()
        prefs.edit().putStringSet(KEY_REMINDED_DATES, updated).apply()
    }

    private fun formatChangeDesc(key: String, currentMealId: String?): String {
        val dateStr = key.substringBefore('|')
        val formattedDate = try {
            LocalDate.parse(dateStr)
                .format(DateTimeFormatter.ofPattern("EEEE d. M.", csLocale))
                .replaceFirstChar { it.uppercase(csLocale) }
        } catch (_: Exception) {
            dateStr
        }

        return if (currentMealId == null) {
            "Zaznamenáno odhlášení oběda na $formattedDate (mimo aplikaci)"
        } else {
            "Zaznamenána změna oběda na $formattedDate (mimo aplikaci)"
        }
    }

    private fun selectionState(menu: List<MenuDay>): Map<String, String?> =
        buildMap {
            menu.forEach { day ->
                day.meals
                    .filterNot { it.isSoup }
                    .groupBy { it.typeKey }
                    .forEach { (type, meals) ->
                        put(
                            "${day.date}|$type",
                            meals.firstOrNull { it.ordered }?.id
                        )
                    }
            }
        }

    private fun sendNotification(
        title: String,
        message: String,
        channelId: String = "strava_order_changes",
        channelName: String = "Změny objednávek Strava.cz",
        channelDescription: String = "Upozornění při změně obědu jídelnou nebo z jiného zařízení.",
        notificationId: Int = 1001
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            channelId,
            channelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = channelDescription
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(channel)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    private companion object {
        const val REMINDER_PREFS = "strava_deadline_reminders"
        const val KEY_REMINDED_DATES = "reminded_dates"
    }
}
