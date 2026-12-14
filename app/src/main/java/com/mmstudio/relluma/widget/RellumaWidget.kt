package com.mmstudio.relluma.widget

import com.mmstudio.relluma.i18n.tr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mmstudio.relluma.R
import com.mmstudio.relluma.RellumaApp
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.Status
import com.mmstudio.relluma.ui.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** One entry shown on the widget. */
private class WidgetEntry(val title: String, val intent: Intent, val thumb: Bitmap?)

private class WidgetData(val rediscover: WidgetEntry?, val recent: List<WidgetEntry>)

private val Navy = Color(0xFF14213D)
private val Tile = Color(0x1FFFFFFF)
private val Gold = Color(0xFFFAC775)

/**
 * Home-screen widget: Paste link, Search, today's Rediscover pick and the
 * four newest saves. Tapping a save opens it directly (Instagram, YouTube…).
 */
class RellumaWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = withContext(Dispatchers.IO) { load(context) }
        provideContent { Content(context, data) }
    }

    private fun load(context: Context): WidgetData {
        val app = context.applicationContext as RellumaApp
        val items = app.db.all()
        val recent = items.sortedByDescending { it.savedAt }.take(4)
        val pool = items.filter { it.status != Status.DONE }.ifEmpty { items }.sortedBy { it.id }
        val pick = if (pool.isEmpty()) null else pool[Random(LocalDate.now().toEpochDay() * 1_000).nextInt(pool.size)]
        return WidgetData(
            rediscover = pick?.let { entry(context, it, withThumb = true) },
            recent = recent.map { entry(context, it, withThumb = true) },
        )
    }

    private fun entry(context: Context, item: Item, withThumb: Boolean): WidgetEntry {
        val url = item.url
        val intent = if (url != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ITEM_ID, item.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val path = when {
            item.thumbnail?.startsWith("/") == true -> item.thumbnail
            item.isLocalImage -> item.localPath
            else -> null
        }
        return WidgetEntry(item.displayTitle, intent, if (withThumb && path != null) smallBitmap(path) else null)
    }

    /** Decodes a thumbnail at about 160 px so the widget stays light. */
    private fun smallBitmap(path: String): Bitmap? = runCatching {
        if (!File(path).isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 160 && bounds.outHeight / (sample * 2) >= 160) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    @Composable
    private fun Content(context: Context, d: WidgetData) {
        val white = ColorProvider(Color.White)
        val paste = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_PASTE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val search = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_SEARCH)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openApp = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        Column(
            GlanceModifier.fillMaxSize().background(ColorProvider(Navy)).cornerRadius(22.dp).padding(12.dp)
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("Relluma"),
                    style = TextStyle(color = white, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(openApp)),
                )
                Box(
                    GlanceModifier.background(ColorProvider(Tile)).cornerRadius(14.dp)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .clickable(actionStartActivity(paste))
                ) {
                    Text(tr("Paste link"), style = TextStyle(color = white, fontSize = 12.sp))
                }
                Spacer(GlanceModifier.width(10.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_search),
                    contentDescription = tr("Search"),
                    modifier = GlanceModifier.size(22.dp).clickable(actionStartActivity(search)),
                )
            }
            Spacer(GlanceModifier.height(10.dp))

            if (d.rediscover == null) {
                Text(
                    tr("Share links to Relluma and they'll show up here."),
                    style = TextStyle(color = white, fontSize = 13.sp),
                )
                return@Column
            }

            EntryRow(d.rediscover, label = tr("Rediscover"))
            Spacer(GlanceModifier.height(8.dp))
            val rows = d.recent.chunked(2)
            rows.forEachIndexed { i, pair ->
                Row(GlanceModifier.fillMaxWidth()) {
                    pair.forEachIndexed { j, e ->
                        Box(GlanceModifier.defaultWeight()) { EntryTile(e) }
                        if (j == 0 && pair.size == 2) Spacer(GlanceModifier.width(8.dp))
                    }
                    if (pair.size == 1) Box(GlanceModifier.defaultWeight()) { }
                }
                if (i < rows.size - 1) Spacer(GlanceModifier.height(8.dp))
            }
        }
    }

    @Composable
    private fun EntryRow(e: WidgetEntry, label: String) {
        Row(
            GlanceModifier.fillMaxWidth().background(ColorProvider(Tile)).cornerRadius(12.dp).padding(8.dp)
                .clickable(actionStartActivity(e.intent)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            e.thumb?.let {
                Image(
                    provider = ImageProvider(it), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.size(40.dp).cornerRadius(8.dp),
                )
                Spacer(GlanceModifier.width(10.dp))
            }
            Column(GlanceModifier.defaultWeight()) {
                Text(label, style = TextStyle(color = ColorProvider(Gold), fontSize = 11.sp))
                Text(e.title, style = TextStyle(color = ColorProvider(Color.White), fontSize = 13.sp), maxLines = 2)
            }
        }
    }

    @Composable
    private fun EntryTile(e: WidgetEntry) {
        Row(
            GlanceModifier.fillMaxWidth().background(ColorProvider(Tile)).cornerRadius(10.dp).padding(6.dp)
                .clickable(actionStartActivity(e.intent)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            e.thumb?.let {
                Image(
                    provider = ImageProvider(it), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.size(32.dp).cornerRadius(6.dp),
                )
                Spacer(GlanceModifier.width(6.dp))
            }
            Text(e.title, style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp), maxLines = 2)
        }
    }
}

class RellumaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RellumaWidget()
}
