@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmstudio.relluma.data.Status
import com.mmstudio.relluma.i18n.I18n
import com.mmstudio.relluma.util.Fmt
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Numbers about everything saved: totals, sources, months, tags and habits.
 * Every bar, month, tag and card opens Home showing just those items.
 */
@Composable
fun DashboardScreen(vm: MainViewModel) {
    val items by vm.repo.items.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    BackHandler { vm.back() }

    val stats = remember(items, ui.tagInfos, ui.collections.size, year) {
        Dashboard.compute(items, ui.tagInfos, ui.collections.size, year)
    }
    val period = stats.from?.let { f -> DateRange(stats.year.toString(), f, stats.to ?: Long.MAX_VALUE) }

    fun open(f: Filters) = vm.showFromDashboard(f.copy(dateRange = f.dateRange ?: period))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Dashboard"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
                },
                actions = { YearPicker(year, stats.years) { year = it } },
            )
        },
    ) { padding ->
        if (items.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Insights, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Text(tr("Your numbers show up here"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("Save a few links, photos or notes and come back."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return@Scaffold
        }

        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroCard(stats) { open(Filters()) }

            // Four small numbers
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(Icons.Filled.WatchLater, tr("Watch later"), stats.watchLater.toString(), null, Modifier.weight(1f)) {
                    open(Filters(status = Status.WATCH_LATER))
                }
                val pct = if (stats.total == 0) 0 else Math.round(stats.finished * 100f / stats.total)
                MetricCard(Icons.Filled.DoneAll, tr("Watched or done"), stats.finished.toString(), "$pct%", Modifier.weight(1f)) {
                    open(Filters(finished = true))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(Icons.AutoMirrored.Filled.Label, tr("Tags"), stats.tagsUsed.toString(), null, Modifier.weight(1f)) {
                    vm.openTags()
                }
                MetricCard(Icons.Filled.CollectionsBookmark, tr("Collections"), stats.collections.toString(), null, Modifier.weight(1f)) {
                    vm.openCollections()
                }
            }

            if (stats.sources.isNotEmpty()) {
                DashPanel(tr("By source")) {
                    val max = stats.sources.first().count.coerceAtLeast(1)
                    stats.sources.forEach { s ->
                        SourceBar(s, max) { open(Filters(sources = setOf(s.source))) }
                    }
                }
            }

            DashPanel(tr("Saved per month")) {
                MonthChart(stats) { m ->
                    vm.showFromDashboard(Filters(dateRange = DateRange(Fmt.month(m.from), m.from, m.to)))
                }
                stats.busiest?.let { b ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("Busiest: {0} · {1}", monthName(b.from, short = false), b.count),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (stats.topTags.isNotEmpty()) {
                DashPanel(tr("Top tags"), action = { TextButton(onClick = vm::openTags) { Text(tr("See all")) } }) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        stats.topTags.take(12).forEach { t ->
                            TagStat(t) { open(Filters(tag = t.name)) }
                        }
                    }
                }
            }

            if (stats.watchLater + stats.finished > 0 || stats.streak > 0 || stats.bestStreak > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProgressCard(stats, Modifier.weight(1f)) {
                        if (stats.watchLater > 0) vm.openQueue() else open(Filters(finished = true))
                    }
                    StreakCard(stats, Modifier.weight(1f))
                }
            }

            insightText(stats)?.let { text ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lightbulb, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun YearPicker(year: Int?, years: List<Int>, onPick: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(end = 8.dp)) {
        AssistChip(
            onClick = { open = true },
            label = { Text(year?.toString() ?: tr("All time")) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(tr("All time")) },
                trailingIcon = { if (year == null) Icon(Icons.Filled.Check, null) },
                onClick = { onPick(null); open = false },
            )
            years.forEach { y ->
                DropdownMenuItem(
                    text = { Text(y.toString()) },
                    trailingIcon = { if (y == year) Icon(Icons.Filled.Check, null) },
                    onClick = { onPick(y); open = false },
                )
            }
        }
    }
}

@Composable
private fun DashCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, modifier = modifier) { content() }
    } else {
        Surface(shape = shape, color = color, modifier = modifier) { content() }
    }
}

@Composable
private fun HeroCard(s: DashboardStats, onClick: () -> Unit) {
    DashCard(Modifier.fillMaxWidth(), onClick) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "%,d".format(Locale.ENGLISH, s.total),
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                if (s.year == null) tr("items saved") else tr("items saved in {0}", s.year),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(6.dp))
            val change = s.monthChange
            val line = when {
                change == null -> tr("{0} this month", s.thisMonth)
                change >= 0 -> tr("{0} this month · +{1}% vs {2}", s.thisMonth, change, monthName(s.currentMonth.minusMonths(1)))
                else -> tr("{0} this month · {1}% vs {2}", s.thisMonth, change, monthName(s.currentMonth.minusMonths(1)))
            }
            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    extra: String?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    DashCard(modifier, onClick) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                if (extra != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        extra,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DashPanel(title: String, action: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    DashCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                action?.invoke()
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SourceBar(s: SourceStat, max: Int, onClick: () -> Unit) {
    val color = s.source.color()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(s.source.icon(), null, Modifier.size(18.dp), tint = color)
        Spacer(Modifier.width(8.dp))
        Text(s.source.label, Modifier.width(84.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        Box(
            Modifier.weight(1f).height(12.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
        ) {
            Box(
                Modifier.fillMaxWidth((s.count.toFloat() / max).coerceIn(0.03f, 1f)).fillMaxHeight()
                    .background(color, RoundedCornerShape(6.dp))
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(s.count.toString(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(40.dp))
    }
}

@Composable
private fun MonthChart(s: DashboardStats, onMonth: (MonthStat) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val max = (s.months.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.Bottom) {
        s.months.forEach { m ->
            val isCurrent = m.month == s.currentMonth
            val isBusiest = m == s.busiest
            val color = when {
                isCurrent -> primary
                isBusiest -> primary.copy(alpha = 0.85f)
                else -> primary.copy(alpha = 0.40f)
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = m.count > 0) { onMonth(m) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (isBusiest || isCurrent) {
                            Text(m.count.toString(), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val frac = m.count.toFloat() / max
                        Box(
                            Modifier.fillMaxWidth(0.62f)
                                .height((110 * frac).coerceAtLeast(if (m.count > 0) 4f else 2f).dp)
                                .background(
                                    if (m.count > 0) color else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                )
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    monthName(m.from).take(3),
                    fontSize = 10.sp,
                    maxLines = 1,
                    color = if (isCurrent) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun TagStat(t: TagInfo, onClick: () -> Unit) {
    val color = Color(t.color)
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("#${t.name}", color = color, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(6.dp))
            Text(t.count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProgressCard(s: DashboardStats, modifier: Modifier, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    DashCard(modifier, onClick) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 9.dp.toPx()
                    drawArc(track, 0f, 360f, false, style = Stroke(w))
                    drawArc(primary, -90f, 3.6f * s.listDonePercent, false, style = Stroke(w, cap = StrokeCap.Round))
                }
                Text("${s.listDonePercent}%", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr("of your watch list is done"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun StreakCard(s: DashboardStats, modifier: Modifier) {
    DashCard(modifier) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.LocalFireDepartment, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (s.streak == 1) tr("1 day saving streak") else tr("{0} days saving streak", s.streak),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
            )
            Text(
                tr("Best: {0} days", s.bestStreak),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One or two sentences about saving habits, or null when there's too little to say. */
private fun insightText(s: DashboardStats): String? {
    val parts = mutableListOf<String>()
    val day = s.busiestDay
    val hour = s.busiestHour
    if (day != null && hour != null) {
        val dayName = day.getDisplayName(TextStyle.FULL, I18n.locale)
        val time = LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern("h a", I18n.locale))
        parts += tr("You save most on {0} around {1}.", dayName, time)
    }
    s.oldestWatchLater?.let { at ->
        val days = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - at)
        when {
            days >= 60 -> parts += tr("Your oldest Watch later item is {0} months old.", days / 30)
            days >= 14 -> parts += tr("Your oldest Watch later item is {0} days old.", days)
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
}

private fun monthName(ms: Long, short: Boolean = true): String =
    DateTimeFormatter.ofPattern(if (short) "MMM" else "MMMM", I18n.locale)
        .format(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()))

private fun monthName(m: java.time.YearMonth): String =
    DateTimeFormatter.ofPattern("MMM", I18n.locale).format(m)

