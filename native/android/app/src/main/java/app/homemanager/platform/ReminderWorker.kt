package app.homemanager.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.homemanager.HomeManagerApp
import app.homemanager.MainActivity
import app.homemanager.R
import app.homemanager.data.settings.Lang
import app.homemanager.logic.AssetDateKind
import app.homemanager.logic.Dates
import app.homemanager.logic.Reminders
import app.homemanager.ui.format.Fmt
import java.time.LocalDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * At 9:00 each day: posts one notification listing what reaches a reminder day today
 * (logic/Reminders.kt). Only for Admins who turned reminders on in More › Reminders. Works offline
 * from the data on the phone; nothing is sent anywhere.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? HomeManagerApp ?: return Result.success()
        val container = app.container
        val settings = container.settings.value
        val session = settings.session
        if (!settings.remindersEnabled || session == null || !session.isAdmin) return Result.success()
        // The next one: tomorrow at 9:00 (a late run still keeps the 9:00 rhythm).
        schedule(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        val now = LocalDateTime.now()
        if (now.hour < Reminders.HOUR) return Result.success()
        val today = Dates.todayIso(now.toLocalDate())
        // Once a day, even if the work runs twice (rescheduled after a restart or a settings change).
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(LAST_DAY, null) == today) return Result.success()
        prefs.edit().putString(LAST_DAY, today).apply()
        val reminders = Reminders.due(container.store.data, today)
        if (reminders.isEmpty()) return Result.success()
        // Notifications follow the app's language even below Android 13.
        val ctx = localized(applicationContext, settings.lang)
        post(ctx, reminders, Fmt(settings.lang, ctx.getString(R.string.sar)))
        return Result.success()
    }

    private fun post(ctx: Context, reminders: List<Reminders.Reminder>, fmt: Fmt) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(ctx)
        val lines = reminders.map { line(ctx, it, fmt) }
        val open = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val style = NotificationCompat.InboxStyle()
        lines.take(6).forEach { style.addLine(it) }
        val notification = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(ctx.getString(R.string.needsAttention))
            .setContentText(lines.first())
            .setStyle(style)
            .setNumber(lines.size)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission was taken away between the check and now.
        }
    }

    private fun line(ctx: Context, r: Reminders.Reminder, fmt: Fmt): String {
        val d = r.days
        val r1 = ctx.resources
        val whenText = when (r.kind) {
            Reminders.Kind.salary -> ctx.getString(R.string.alertSalaryBody)
            Reminders.Kind.bill, Reminders.Kind.maintenance -> when {
                d == 0 -> ctx.getString(R.string.dueToday)
                d < 0 -> r1.getQuantityString(R.plurals.overdueDays, -d, fmt.number(-d))
                else -> r1.getQuantityString(R.plurals.dueInDays, d, fmt.number(d))
            }
            Reminders.Kind.subscription -> ctx.getString(R.string.renewsOn, fmt.date(r.date))
            Reminders.Kind.contract -> when {
                d == 0 -> ctx.getString(R.string.expiresToday)
                d < 0 -> r1.getQuantityString(R.plurals.endedDaysAgo, -d, fmt.number(-d))
                else -> r1.getQuantityString(R.plurals.endsInDays, d, fmt.number(d))
            }
            else -> when {
                d == 0 -> ctx.getString(R.string.expiresToday)
                d < 0 -> r1.getQuantityString(R.plurals.expiredDaysAgo, -d, fmt.number(-d))
                else -> r1.getQuantityString(R.plurals.expiresInDays, d, fmt.number(d))
            }
        }
        val what = when (r.kind) {
            Reminders.Kind.iqama -> ctx.getString(R.string.alertIqama)
            Reminders.Kind.passport -> ctx.getString(R.string.alertPassport)
            Reminders.Kind.contract -> ctx.getString(R.string.alertContract)
            Reminders.Kind.salary -> ctx.getString(R.string.alertSalary, fmt.month(r.date.take(7)))
            Reminders.Kind.bill -> ctx.getString(R.string.alertBill, r.subject)
            Reminders.Kind.subscription -> ctx.getString(R.string.alertSubscription)
            Reminders.Kind.maintenance -> ctx.getString(R.string.alertMaintenance)
            Reminders.Kind.assetDate -> ctx.getString(
                when (r.assetDateKind) {
                    AssetDateKind.istimara -> R.string.date_istimara
                    AssetDateKind.insurance -> R.string.date_insurance
                    AssetDateKind.fahas -> R.string.date_fahas
                    AssetDateKind.oil -> R.string.date_oil
                    else -> R.string.date_warranty
                },
            )
        }
        val subject = if (r.kind == Reminders.Kind.bill) "" else "${r.subject} · "
        return "$subject$what: $whenText"
    }

    companion object {
        private const val CHANNEL = "reminders"
        private const val NOTIFICATION_ID = 1001
        private const val WORK = "reminders-9am"
        private const val PREFS = "reminders"
        private const val LAST_DAY = "lastPostedDay"

        /**
         * One run at the next 9:00; each run queues the next one. [policy] KEEP when the app starts or
         * reminders are turned on (a run already queued stays), APPEND_OR_REPLACE from the run itself.
         */
        fun schedule(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(Reminders.delayToNextRun(LocalDateTime.now()), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, request)
        }

        /** Reminders turned off, a staff login, or signed out: nothing more is posted. */
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK)
            context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL) != null) return
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.previewReminders), NotificationManager.IMPORTANCE_DEFAULT))
        }

        fun localized(context: Context, lang: Lang): Context {
            val config = Configuration(context.resources.configuration)
            config.setLocale(Locale.forLanguageTag(lang.name))
            return context.createConfigurationContext(config)
        }
    }
}
