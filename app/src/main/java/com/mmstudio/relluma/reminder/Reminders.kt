package com.mmstudio.relluma.reminder

import com.mmstudio.relluma.i18n.tr

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mmstudio.relluma.R
import com.mmstudio.relluma.RellumaApp
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.ui.MainActivity
import com.mmstudio.relluma.util.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object Reminders {
    const val EXTRA_ID = "reminder_item_id"

    fun schedule(ctx: Context, item: Item) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(ctx, item.id)
        val at = item.reminderAt
        if (at == null) {
            am.cancel(pi)
            return
        }
        // Inexact-while-idle: no special alarm permission needed; may fire a few minutes late in Doze.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maxOf(at, System.currentTimeMillis() + 2_000), pi)
    }

    fun cancel(ctx: Context, id: Long) {
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pending(ctx, id))
    }

    private fun pending(ctx: Context, id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, id.toInt(),
            Intent(ctx, ReminderReceiver::class.java).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun notify(ctx: Context, item: Item) {
        if (!canNotify(ctx)) return
        val open = PendingIntent.getActivity(
            ctx, item.id.toInt(),
            Intent(ctx, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ITEM_ID, item.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = item.summary ?: tr("{0} · saved {1}", item.source.label, Fmt.full(item.savedAt))
        val n = NotificationCompat.Builder(ctx, RellumaApp.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_relluma)
            .setContentTitle(tr("Revisit: {0}", item.displayTitle))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(item.id.toInt(), n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Reminders.EXTRA_ID, -1L)
        if (id < 0) return
        val app = context.applicationContext as RellumaApp
        val result = goAsync()
        app.appScope.launch(Dispatchers.IO) {
            try {
                val item = app.db.get(id) ?: return@launch
                Reminders.notify(app, item)
                app.db.update(item.copy(reminderAt = null))
                app.repo.reload()
            } finally {
                result.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as RellumaApp
        val result = goAsync()
        app.appScope.launch(Dispatchers.IO) {
            try {
                app.db.all().filter { it.reminderAt != null }.forEach { Reminders.schedule(app, it) }
            } finally {
                result.finish()
            }
        }
    }
}
