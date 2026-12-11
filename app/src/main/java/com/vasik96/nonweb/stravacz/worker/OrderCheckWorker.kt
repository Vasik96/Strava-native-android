package com.vasik96.nonweb.stravacz.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vasik96.nonweb.stravacz.MainActivity
import com.vasik96.nonweb.stravacz.R
import com.vasik96.nonweb.stravacz.data.CredentialStore
import com.vasik96.nonweb.stravacz.data.LoginCredentials
import com.vasik96.nonweb.stravacz.data.MenuDay
import com.vasik96.nonweb.stravacz.data.OrderStateLock
import com.vasik96.nonweb.stravacz.data.OrderStateStore
import com.vasik96.nonweb.stravacz.data.confirmedExternalChanges
import com.vasik96.nonweb.stravacz.data.orderSnapshot
import com.vasik96.nonweb.stravacz.data.StravaRepository
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class OrderCheckWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val locale: Locale get() = context.resources.configuration.locales[0]

    private fun pattern(id: Int) = DateTimeFormatter.ofPattern(context.getString(id), locale)

    override suspend fun doWork(): Result {
        val credentialStore = CredentialStore(context)
        val savedCredentials = credentialStore.load() ?: return Result.success()

        val repository = StravaRepository(context)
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
            OrderStateLock.mutex.withLock {
                val orderStateStore = OrderStateStore(context)
                val previousState = orderStateStore.loadState()

                if (previousState.isNotEmpty()) {
                    val externalChanges = confirmedExternalChanges(previousState, freshMenu) { repository.fetchMenu(fresh = true) }
                        .map { (key, currentMeal) -> formatChangeDesc(key, currentMeal) }

                    if (externalChanges.isNotEmpty()) {
                        sendNotification(
                            title = context.getString(R.string.menu_changed_title),
                            message = externalChanges.joinToString("\n")
                        )
                    }
                }

                orderStateStore.saveState(orderSnapshot(freshMenu))
            }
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
                    .format(pattern(R.string.format_day_notification))
                    .replaceFirstChar { it.uppercase(locale) }
                val deadlineText = day.deadline!!.format(pattern(R.string.format_weekday_time))
                context.getString(R.string.deadline_line, dayText, deadlineText)
            }
            sendNotification(
                title = context.getString(R.string.no_lunch_title),
                message = lines.joinToString("\n"),
                channelId = "strava_deadline_reminders",
                channelName = context.getString(R.string.channel_deadlines),
                channelDescription = context.getString(R.string.channel_deadlines_desc),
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
                .format(pattern(R.string.format_day_notification))
                .replaceFirstChar { it.uppercase(locale) }
        } catch (_: Exception) {
            dateStr
        }

        return if (currentMealId == null) {
            context.getString(R.string.external_cancel, formattedDate)
        } else {
            context.getString(R.string.external_change, formattedDate)
        }
    }

    private fun sendNotification(
        title: String,
        message: String,
        channelId: String = "strava_order_changes",
        channelName: String = context.getString(R.string.channel_changes),
        channelDescription: String = context.getString(R.string.channel_changes_desc),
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
