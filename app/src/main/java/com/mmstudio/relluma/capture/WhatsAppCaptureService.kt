package com.mmstudio.relluma.capture

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.mmstudio.relluma.RellumaApp
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.importer.MessageConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Saves links that arrive in WhatsApp notifications.
 * Only messages containing a link are saved; text-only messages are ignored.
 * Note: messages you send yourself don't produce notifications, so for your
 * "Message yourself" chat use Share → Save to Relluma instead.
 */
class WhatsAppCaptureService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName != "com.whatsapp" && sbn.packageName != "com.whatsapp.w4b") return
        val app = application as RellumaApp
        if (!app.prefs.captureEnabled) return
        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = n.extras ?: return
        val chat = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString().orEmpty()
        val filters = app.prefs.captureChats.split(',', '\n').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (filters.isNotEmpty() && filters.none { chat.lowercase().contains(it) }) return

        val msgs = ArrayList<Pair<Long, String>>()
        @Suppress("DEPRECATION")
        val arr = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        arr?.forEach { p ->
            val b = p as? Bundle ?: return@forEach
            val t = b.getCharSequence("text")?.toString()
            if (!t.isNullOrBlank()) msgs.add(b.getLong("time", sbn.postTime) to t)
        }
        if (msgs.isEmpty()) {
            val t = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
            if (!t.isNullOrBlank()) msgs.add(sbn.postTime to t)
        }
        if (msgs.isEmpty()) return

        app.appScope.launch(Dispatchers.IO) {
            lock.withLock {
                val fresh = ArrayList<Item>()
                for ((time, text) in msgs) {
                    val r = MessageConverter.convert(
                        text, time, Item.ORIGIN_NOTIFICATION,
                        extraNote = chat.takeIf { it.isNotBlank() }?.let { "From WhatsApp: $it" },
                    )
                    for (item in r.items) {
                        if (item.url == null) continue
                        // WhatsApp re-posts notifications; skip links already captured around this time.
                        if (app.db.existsNear(item.normUrl, null, time, 120_000)) continue
                        if (fresh.any { it.normUrl == item.normUrl }) continue
                        fresh += item
                    }
                }
                if (fresh.isNotEmpty()) {
                    app.db.insertAll(fresh)
                    app.repo.reload()
                    app.previews.start()
                }
            }
        }
    }

    private companion object {
        val lock = Mutex()
    }
}
