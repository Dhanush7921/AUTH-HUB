package com.authhub.app.auth

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.authhub.app.AuthHubApp
import com.authhub.app.MainActivity
import com.authhub.app.R
import java.util.concurrent.TimeUnit

/** Polls the identity provider for new sign-ins on the user's account and raises a local notification. */
class LoginAlertWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as AuthHubApp
        val c = app.container
        if (!c.settings.loginAlerts || !c.auth.signedIn) return Result.success()
        val sessions = runCatching { c.auth.sessions() }.getOrElse { return if (it is SessionExpiredException) Result.success() else Result.retry() }
        val known = c.settings.knownSessionIds
        val firstRun = known.isEmpty()
        val fresh = sessions.filter { it.id !in known && !it.current }
        c.settings.knownSessionIds = sessions.map { it.id }.toSet()
        if (!firstRun) fresh.forEach { notify(it) }
        return Result.success()
    }

    private fun notify(s: HubSession) {
        val ctx = applicationContext
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ensureChannel(ctx)
        val pi = PendingIntent.getActivity(ctx, s.id.hashCode(),
            Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "sessions").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(ctx.getString(R.string.alert_new_signin))
            .setContentText(ctx.getString(R.string.alert_new_signin_body, s.browser.ifBlank { "Unknown browser" }, s.os.trim().ifBlank { "unknown device" }, s.ipAddress))
            .setStyle(NotificationCompat.BigTextStyle().bigText(ctx.getString(R.string.alert_new_signin_body, s.browser.ifBlank { "Unknown browser" }, s.os.trim().ifBlank { "unknown device" }, s.ipAddress)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(pi).setAutoCancel(true).build()
        NotificationManagerCompat.from(ctx).notify(s.id.hashCode(), n)
    }

    companion object {
        const val CHANNEL = "login_alerts"
        private const val NAME = "authhub-login-alerts"

        fun ensureChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.channel_login_alerts), NotificationManager.IMPORTANCE_HIGH))
        }

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<LoginAlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun cancel(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork(NAME)
    }
}
