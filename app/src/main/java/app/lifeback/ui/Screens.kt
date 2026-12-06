package app.lifeback.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import app.lifeback.R
import app.lifeback.data.AppUsage
import app.lifeback.data.DAY_MS
import app.lifeback.data.Report
import java.text.DateFormat
import java.text.NumberFormat
import java.time.Month
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val HOUR_MS = 3_600_000.0

private fun num(v: Double): String = NumberFormat.getIntegerInstance().format(v.roundToLong())
private fun num1(v: Double): String =
    NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1; minimumFractionDigits = 1 }.format(v)

@Composable
private fun hm(ms: Long): String {
    val totalMin = (ms / 60_000).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h == 0 -> stringResource(R.string.fmt_m, m)
        m == 0 -> stringResource(R.string.fmt_h, h)
        else -> stringResource(R.string.fmt_hm, h, m)
    }
}

@Composable
private fun isArabic(): Boolean = LocalConfiguration.current.locales[0].language == "ar"

private fun switchLanguage(toArabic: Boolean) {
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (toArabic) "ar" else "en"))
}

private val screenPadding = 22.dp

// ---------------------------------------------------------------- Intro

@Composable
fun IntroScreen(showHelp: Boolean, onGrant: () -> Unit, onOpenAppInfo: () -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(insets)
            .padding(horizontal = screenPadding, vertical = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LanguageToggle() }
        if (showHelp) {
            Spacer(Modifier.height(8.dp))
            PermissionHelp(onOpenAppInfo, onGrant)
            Spacer(Modifier.height(28.dp))
        } else {
            Spacer(Modifier.height(12.dp))
            YearGrid(365, 0, 0, 1f, description = "")
            Spacer(Modifier.height(28.dp))
        }
        Text(stringResource(R.string.intro_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.intro_body), style = MaterialTheme.typography.bodyLarge, color = Mute)
        Spacer(Modifier.height(24.dp))
        listOf(R.string.privacy_1, R.string.privacy_2, R.string.privacy_3).forEach {
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 7.dp).size(8.dp).clip(CircleShape).background(Teal))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (!showHelp) {
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(18.dp),
            ) {
                Text(stringResource(R.string.disclosure_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.disclosure_body), style = MaterialTheme.typography.bodyMedium, color = Mute)
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton(stringResource(R.string.grant_button), onGrant)
        }
    }
}

/** Shown when the user came back from Settings without access: usually Android 13+'s "restricted settings". */
@Composable
private fun PermissionHelp(onOpenAppInfo: () -> Unit, onTryAgain: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).padding(18.dp),
    ) {
        Text(stringResource(R.string.help_title), style = MaterialTheme.typography.headlineSmall, color = Coral)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.help_body), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        listOf(R.string.help_step_1, R.string.help_step_2, R.string.help_step_3).forEachIndexed { i, step ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(Teal),
                    contentAlignment = Alignment.Center,
                ) { Text(num((i + 1).toDouble()), color = Bg, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(step), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton(stringResource(R.string.help_open_info), onOpenAppInfo)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onTryAgain,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, Line),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
        ) { Text(stringResource(R.string.help_try_again), fontSize = 16.sp) }
    }
}

@Composable
fun LoadingScreen() {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = Coral)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.loading), color = Mute)
    }
}

@Composable
fun EmptyScreen(onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(screenPadding), verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.empty_body), color = Mute)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(stringResource(R.string.retry), onRetry)
    }
}

// ---------------------------------------------------------------- Report

@Composable
fun ReportScreen(r: Report, onRescan: () -> Unit, onSetLimit: () -> Unit) {
    val context = LocalContext.current

    // One headline number: total screen time when it can be estimated, otherwise time in apps.
    val isScreen = r.screenYearMs != null
    val headMs = r.screenYearMs ?: r.totalMs
    val headH = headMs / HOUR_MS
    val perDayMs = headMs / r.daysElapsed.coerceAtLeast(1)
    val wakingPct = (perDayMs / HOUR_MS / 16.0 * 100).coerceAtMost(100.0)
    val lostDays = (headMs.toDouble() / DAY_MS).roundToInt()

    var showInfo by rememberSaveable { mutableStateOf(false) }
    val fill = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fill.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) }

    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        contentPadding = PaddingValues(
            start = screenPadding, end = screenPadding,
            top = insets.calculateTopPadding() + 12.dp,
            bottom = insets.calculateBottomPadding() + 32.dp,
        ),
    ) {
        item { Header(r, onRescan) }
        if (r.estimated) {
            item {
                Spacer(Modifier.height(12.dp))
                val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(r.coverageStart))
                Text(
                    stringResource(R.string.estimated_banner, date),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Coral.copy(alpha = 0.14f)).padding(14.dp),
                )
            }
        }
        // Hero: the number first.
        item {
            Spacer(Modifier.height(20.dp))
            Text(num(headH * fill.value), style = MaterialTheme.typography.displayLarge, color = Coral)
            Text(
                stringResource(if (isScreen) R.string.hero_label_screen else R.string.hero_label_apps),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.hero_minutes, num(headMs / 60_000.0)),
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.hero_context, num1(headH / 160.0), num(wakingPct)),
                style = MaterialTheme.typography.bodyLarge, color = Mute,
            )
            TextButton(onClick = { showInfo = true }, contentPadding = PaddingValues(0.dp)) {
                Text("ⓘ  " + stringResource(R.string.hero_info), color = Teal, fontSize = 15.sp)
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            YearGrid(
                r.daysInYear, r.daysElapsed, lostDays, fill.value,
                description = stringResource(R.string.grid_description, r.year, lostDays, r.daysElapsed),
            )
            Spacer(Modifier.height(10.dp))
            Legend()
        }
        item {
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(hm(perDayMs), stringResource(R.string.stat_per_day), Modifier.weight(1f))
                Stat(
                    num(r.socialMs / HOUR_MS) + " " + stringResource(R.string.unit_h),
                    stringResource(R.string.stat_social), Modifier.weight(1f), Coral,
                )
                TrendStat(r, Modifier.weight(1f))
            }
        }
        item {
            SectionTitle(stringResource(R.string.section_months))
            MonthBars(r.monthDailyAvg, r.monthEstimated)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(if (r.monthEstimated.any { it }) R.string.months_caption_est else R.string.months_caption),
                style = MaterialTheme.typography.labelMedium, color = Mute,
            )
        }
        if (r.apps.isNotEmpty()) {
            item {
                SectionTitle(stringResource(R.string.section_apps))
                Text(stringResource(R.string.apps_caption), style = MaterialTheme.typography.labelMedium, color = Mute)
                Spacer(Modifier.height(4.dp))
            }
            // Each bar is the app's share of all time inside apps, not of the top app.
            val total = r.totalMs.coerceAtLeast(1)
            items(r.apps.size) { i -> AppRow(r.apps[i], r.apps[i].millis.toFloat() / total) }
        }
        item {
            SectionTitle(stringResource(R.string.section_instead))
            val eq = listOf(
                num(headH / 1.5) to R.string.eq_dinners,
                num(headH / 7) to R.string.eq_books,
                num(headH / 32) to R.string.eq_weekends,
                num1(headH / 160) to R.string.eq_work_months,
            )
            eq.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    pair.forEach { (n, label) -> Equivalent(n, stringResource(label), Modifier.weight(1f)) }
                }
            }
        }
        item {
            SectionTitle(stringResource(R.string.section_cut))
            CutCard(onSetLimit)
        }
        item {
            Spacer(Modifier.height(24.dp))
            val hoursText = num(headH)
            val label = stringResource(R.string.share_card_label)
            val sub = stringResource(R.string.share_card_sub, num(headMs / 60_000.0))
            val text = stringResource(R.string.share_text, hoursText)
            val rtl = isArabic()
            PrimaryButton(stringResource(R.string.share_button)) {
                shareResultCard(context, hoursText, label, sub, text, r.daysElapsed, lostDays, r.daysInYear, rtl)
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.privacy_line), style = MaterialTheme.typography.bodyMedium, color = Teal)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.footnote), style = MaterialTheme.typography.labelMedium, color = Mute)
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.ok), color = Teal) } },
            title = { Text(stringResource(R.string.info_title)) },
            text = {
                Text(
                    if (isScreen && r.recentScreenOnMs != null) {
                        stringResource(R.string.info_body_screen, hm(r.recentScreenOnMs), hm(r.recentDailyMs), num(r.totalMs / HOUR_MS))
                    } else {
                        stringResource(R.string.info_body_apps)
                    },
                )
            },
            containerColor = Card,
            titleContentColor = Ink,
            textContentColor = Ink,
        )
    }
}

@Composable
private fun Header(r: Report, onRescan: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val arabic = isArabic()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.year_label, r.year), style = MaterialTheme.typography.labelMedium, color = Mute)
            val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(r.scannedAt))
            Text(stringResource(R.string.scanned_at, time), fontSize = 12.sp, color = Mute)
        }
        TextButton(onClick = onRescan, modifier = Modifier.heightIn(min = 44.dp)) {
            Text("↻ " + stringResource(R.string.rescan), color = Ink, fontSize = 14.sp)
        }
        val moreLabel = stringResource(R.string.more_options)
        Box {
            TextButton(
                onClick = { menu = true },
                modifier = Modifier.size(44.dp).semantics { contentDescription = moreLabel },
                contentPadding = PaddingValues(0.dp),
            ) { Text("⋮", color = Ink, fontSize = 22.sp) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.switch_language)) },
                    onClick = { menu = false; switchLanguage(toArabic = !arabic) },
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Pieces

@Composable
fun YearGrid(daysInYear: Int, daysElapsed: Int, lostDays: Int, progress: Float, description: String) {
    val cols = 21
    val rows = ceil(daysInYear / cols.toFloat()).toInt()
    BoxWithConstraints(Modifier.fillMaxWidth().semantics { if (description.isNotEmpty()) contentDescription = description }) {
        val cell = maxWidth / cols
        Canvas(Modifier.fillMaxWidth().height(cell * rows)) {
            val c = size.width / cols
            val gap = c * 0.2f
            val radius = CornerRadius(c * 0.2f)
            val shownLost = (lostDays.coerceAtMost(daysElapsed) * progress).roundToInt()
            val rtl = layoutDirection == LayoutDirection.Rtl
            for (i in 0 until daysInYear) {
                val col = i % cols
                val x = if (rtl) size.width - (col + 1) * c else col * c
                val y = (i / cols) * c
                val color = when {
                    i < shownLost -> Coral
                    i < daysElapsed -> CellPast
                    else -> CellFuture
                }
                drawRoundRect(color, Offset(x + gap / 2, y + gap / 2), Size(c - gap, c - gap), radius)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            Coral to R.string.legend_lost,
            CellPast to R.string.legend_elapsed,
            CellFuture to R.string.legend_future,
        ).forEach { (color, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(label), fontSize = 12.sp, color = Mute, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, color: Color = Ink) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Card)
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .heightIn(min = 96.dp),
    ) {
        Text(value, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 2)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, lineHeight = 15.sp, color = Mute)
    }
}

/** This week vs last week (time in apps). Falls back to the plain 7-day average when there's no prior week. */
@Composable
private fun TrendStat(r: Report, modifier: Modifier) {
    val prev = r.prevWeekDailyMs
    if (prev == null || prev <= 0) {
        Stat(hm(r.recentDailyMs), stringResource(R.string.stat_recent), modifier)
        return
    }
    val change = (r.recentDailyMs - prev).toDouble() / prev
    val pct = NumberFormat.getPercentInstance().format(abs(change))
    val down = change < 0
    Stat(
        (if (down) "↓ " else "↑ ") + pct,
        stringResource(R.string.stat_trend_label),
        modifier,
        if (down) Teal else Coral,
    )
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(36.dp))
    Text(text, style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(10.dp))
}

private data class MonthGroup(val first: Int, val last: Int, val avg: Long?, val estimated: Boolean)

/** Months estimated from Android's yearly summary are identical by construction, so they're merged into one dashed bar. */
private fun groupMonths(months: List<Long?>, estimated: List<Boolean>): List<MonthGroup> {
    val out = mutableListOf<MonthGroup>()
    var m = 0
    while (m < 12) {
        if (estimated[m] && months[m] != null) {
            var end = m
            while (end + 1 < 12 && estimated[end + 1] && months[end + 1] != null) end++
            val avg = (m..end).map { months[it]!! }.average().toLong()
            out += MonthGroup(m, end, avg, true)
            m = end + 1
        } else {
            out += MonthGroup(m, m, months[m], false)
            m++
        }
    }
    return out
}

@Composable
private fun MonthBars(months: List<Long?>, estimated: List<Boolean>) {
    val groups = remember(months, estimated) { groupMonths(months, estimated) }
    val max = groups.maxOf { it.avg ?: 0L }.coerceAtLeast(1L)
    val locale = Locale.getDefault()
    val arabic = isArabic()
    fun short(m: Int) = if (arabic) num((m + 1).toDouble()) else Month.of(m + 1).getDisplayName(TextStyle.SHORT, locale)
    fun full(g: MonthGroup) = if (g.first == g.last) Month.of(g.first + 1).getDisplayName(TextStyle.FULL, locale)
    else Month.of(g.first + 1).getDisplayName(TextStyle.FULL, locale) + "–" + Month.of(g.last + 1).getDisplayName(TextStyle.FULL, locale)

    var selected by rememberSaveable { mutableIntStateOf(groups.indexOfLast { it.avg != null }) }
    val sel = groups.getOrNull(selected)?.takeIf { it.avg != null }
    Text(
        if (sel != null) stringResource(R.string.month_value, full(sel), hm(sel.avg!!)) +
            (if (sel.estimated) " (" + stringResource(R.string.months_estimated) + ")" else "") else " ",
        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        groups.forEachIndexed { i, g ->
            val isSel = i == selected
            Column(
                Modifier
                    .weight((g.last - g.first + 1).toFloat())
                    .fillMaxHeight()
                    .clickable(enabled = g.avg != null) { selected = i },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    if (g.avg != null) {
                        val frac = (g.avg.toFloat() / max).coerceIn(0.02f, 1f)
                        val base = if (isSel) Coral else Coral.copy(alpha = 0.6f)
                        if (g.estimated) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(base.copy(alpha = 0.22f))
                                    .drawBehind {
                                        drawRoundRect(
                                            color = base,
                                            cornerRadius = CornerRadius(4.dp.toPx()),
                                            style = Stroke(
                                                width = 1.5.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                                            ),
                                        )
                                    },
                            )
                        } else {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(base),
                            )
                        }
                    } else {
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (g.first == g.last) short(g.first) else short(g.first) + "–" + short(g.last),
                    fontSize = 11.sp, color = if (g.avg != null) (if (isSel) Ink else Mute) else Line, maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AppRow(app: AppUsage, fraction: Float) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (app.icon != null) {
            Image(app.icon, contentDescription = null, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
        } else {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Card))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                if (app.isSocial) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.social_chip),
                        fontSize = 11.sp, color = Coral, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Coral.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(
                    num(app.millis / HOUR_MS) + " " + stringResource(R.string.unit_h) + " · " +
                        NumberFormat.getPercentInstance().format(fraction.toDouble()),
                    style = MaterialTheme.typography.bodyMedium, color = Mute, maxLines = 1,
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(CellFuture)) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceIn(0.01f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (app.isSocial) Coral else Mute),
                )
            }
        }
    }
}

@Composable
private fun Equivalent(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Card).padding(14.dp).heightIn(min = 96.dp),
    ) {
        Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Teal, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CutCard(onSetLimit: () -> Unit) {
    var cut by rememberSaveable { mutableFloatStateOf(1f) }
    val perYearH = cut * 365.0
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF10302D)).padding(18.dp),
    ) {
        Text(stringResource(R.string.cut_label, hm((cut * HOUR_MS).toLong())), style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = cut,
            onValueChange = { cut = it },
            valueRange = 0.25f..4f,
            steps = 14,
            colors = SliderDefaults.colors(thumbColor = Teal, activeTrackColor = Teal, inactiveTrackColor = Line),
        )
        Text(stringResource(R.string.cut_result, num(perYearH)), fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = Teal)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.cut_detail, num(perYearH / 32), num(perYearH / 1.5)), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = onSetLimit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Teal),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Teal),
        ) { Text(stringResource(R.string.set_limit), fontSize = 15.sp) }
    }
}

/** Arabic / English switch for the intro screen. Shows the language you'd switch to. */
@Composable
fun LanguageToggle() {
    val arabic = isArabic()
    OutlinedButton(
        onClick = { switchLanguage(toArabic = !arabic) },
        modifier = Modifier.heightIn(min = 44.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) { Text(stringResource(R.string.switch_language), fontSize = 14.sp) }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}
