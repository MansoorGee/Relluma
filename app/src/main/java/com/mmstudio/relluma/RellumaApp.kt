package com.mmstudio.relluma

import com.mmstudio.relluma.i18n.tr

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import java.io.File
import com.mmstudio.relluma.data.Prefs
import com.mmstudio.relluma.i18n.I18n
import com.mmstudio.relluma.data.Repository
import com.mmstudio.relluma.data.RellumaDb
import com.mmstudio.relluma.preview.PreviewQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.glance.appwidget.updateAll
import com.mmstudio.relluma.backup.AutoBackup
import com.mmstudio.relluma.widget.RellumaWidget

class RellumaApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var db: RellumaDb
        private set
    lateinit var repo: Repository
        private set
    lateinit var prefs: Prefs
        private set
    lateinit var previews: PreviewQueue
        private set

    override fun onCreate() {
        super.onCreate()
        migrateLegacyFiles()
        db = RellumaDb(this)
        prefs = Prefs(this)
        I18n.init(this, prefs.language)
        repo = Repository(this, db)
        previews = PreviewQueue(this, db, repo, appScope)

        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, tr("Reminders"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = tr("Reminders to revisit saved items")
            }
        )
        repo.onChanged = { refreshWidget() }
        appScope.launch {
            db.repairMissingThumbs()
            repo.reload()
        }
        AutoBackup.schedule(this)
    }

    /**
     * Earlier builds named the database "trove.db" and settings "trove_prefs".
     * Move them to the Relluma names once, so nothing already saved is lost.
     */
    private fun migrateLegacyFiles() {
        runCatching {
            val old = getDatabasePath("trove.db")
            val new = getDatabasePath("relluma.db")
            if (old.exists() && !new.exists()) {
                for (suffix in listOf("", "-journal", "-wal", "-shm")) {
                    val f = File(old.path + suffix)
                    if (f.exists()) f.renameTo(File(new.path + suffix))
                }
            }
        }
        runCatching {
            val oldFile = File(applicationInfo.dataDir, "shared_prefs/trove_prefs.xml")
            if (oldFile.exists()) {
                val oldSp = getSharedPreferences("trove_prefs", MODE_PRIVATE)
                val newSp = getSharedPreferences("relluma_prefs", MODE_PRIVATE)
                if (newSp.all.isEmpty()) {
                    val e = newSp.edit()
                    oldSp.all.forEach { (k, v) ->
                        when (v) {
                            is String -> e.putString(k, v)
                            is Boolean -> e.putBoolean(k, v)
                            is Int -> e.putInt(k, v)
                            is Long -> e.putLong(k, v)
                            is Float -> e.putFloat(k, v)
                        }
                    }
                    e.commit()
                }
                deleteSharedPreferences("trove_prefs")
            }
        }
    }

    private var widgetJob: Job? = null

    /** Updates the home-screen widget, at most once every couple of seconds. */
    private fun refreshWidget() {
        widgetJob?.cancel()
        widgetJob = appScope.launch {
            delay(2_000)
            runCatching { RellumaWidget().updateAll(this@RellumaApp) }
        }
    }

    companion object {
        const val CHANNEL_REMINDERS = "reminders"
    }
}
