package app.lifeback.ui

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.LocaleListCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private val screenPadding = 22.dp

// ---------------------------------------------------------------- Intro

@Composable
fun IntroScreen(onGrant: () -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(insets)
            .padding(horizontal = screenPadding, vertical = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LanguageToggle() }
        Spacer(Modifier.height(12.dp))
        YearGrid(daysInYear = 365, daysElapsed = 0, lostDays = 0, progress = 1f)
        Spacer(Modifier.height(28.dp))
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
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Card)
                .padding(18.dp),
        ) {
            Text(stringResource(R.string.disclosure_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.disclosure_body), style = MaterialTheme.typography.bodyMedium, color = Mute)
        }
        Spacer(Modifier.height(24.dp))
        PrimaryButton(stringResource(R.string.grant_button), onGrant)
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
    Column(
        Modifier.fillMaxSize().padding(screenPadding),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.empty_body), color = Mute)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(stringResource(R.string.retry), onRetry)
    }
}

// ---------------------------------------------------------------- Report

@Composable
fun ReportScreen(r: Report, onRescan: () -> Unit) {
    val context = LocalContext.current
    val totalH = r.totalMs / HOUR_MS
    val fullDays = r.totalMs.toDouble() / DAY_MS
    val dailyH = r.dailyAvgMs / HOUR_MS
    val wakingPct = (dailyH / 16.0 * 100).coerceAtMost(100.0)

    val fill = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fill.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) }

    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        contentPadding = PaddingValues(
            start = screenPadding, end = screenPadding,
            top = insets.calculateTopPadding() + 20.dp,
            bottom = insets.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.year_label, r.year), style = MaterialTheme.typography.labelMedium, color = Mute)
                    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(r.scannedAt))
                    Text(stringResource(R.string.scanned_at, time), fontSize = 12.sp, color = Mute)
                }
                OutlinedButton(
                    onClick = onRescan,
                    modifier = Modifier.heightIn(min = 44.dp),
                    border = BorderStroke(1.dp, Line),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
                ) { Text(stringResource(R.string.rescan), fontSize = 14.sp) }
                Spacer(Modifier.width(8.dp))
                LanguageToggle()
            }
            Spacer(Modifier.height(14.dp))
            YearGrid(r.daysInYear, r.daysElapsed, fullDays.roundToInt(), fill.value)
            Spacer(Modifier.height(10.dp))
            Legend()
        }
        item {
            Spacer(Modifier.height(28.dp))
            Text(num(fullDays), style = MaterialTheme.typography.displayLarge, color = Coral)
            Text(stringResource(R.string.hero_label), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.hero_sub, num(totalH), num(wakingPct)),
                style = MaterialTheme.typography.bodyLarge, color = Mute,
            )
        }
        item {
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(hm(r.dailyAvgMs), stringResource(R.string.stat_daily), Modifier.weight(1f))
                Stat(num(r.socialMs / HOUR_MS) + " " + stringResource(R.string.unit_h),
                    stringResource(R.string.stat_social), Modifier.weight(1f), Coral)
                if (r.recentScreenOnMs != null) {
                    Stat(hm(r.recentScreenOnMs), stringResource(R.string.stat_screen_on), Modifier.weight(1f))
                } else {
                    Stat(hm(r.recentDailyMs), stringResource(R.string.stat_recent), Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.stats_note, hm(r.recentDailyMs)),
                style = MaterialTheme.typography.labelMedium, color = Mute,
            )
            if (r.estimated) {
                Spacer(Modifier.height(12.dp))
                val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(r.coverageStart))
                Text(stringResource(R.string.estimated_note, date), style = MaterialTheme.typography.labelMedium, color = Mute)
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
            item { SectionTitle(stringResource(R.string.section_apps)) }
            // Each bar is the app's share of all screen time this year, not of the top app.
            val total = r.totalMs.coerceAtLeast(1)
            items(r.apps.size) { i -> AppRow(r.apps[i], r.apps[i].millis.toFloat() / total) }
        }
        item {
            SectionTitle(stringResource(R.string.section_instead))
            val eq = listOf(
                num(totalH / 1.5) to R.string.eq_dinners,
                num(totalH / 7) to R.string.eq_books,
                num1(totalH / 150) to R.string.eq_languages,
                num(totalH * 5) to R.string.eq_walks,
            )
            eq.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    pair.forEach { (n, label) -> Equivalent(n, stringResource(label), Modifier.weight(1f)) }
                }
            }
        }
        item {
            SectionTitle(stringResource(R.string.section_cut))
            CutCard()
        }
        item {
            Spacer(Modifier.height(24.dp))
            val share = stringResource(R.string.share_text, num(fullDays), num(totalH))
            PrimaryButton(stringResource(R.string.share_button)) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, share)
                context.startActivity(Intent.createChooser(send, null))
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.footnote), style = MaterialTheme.typography.labelMedium, color = Mute)
        }
    }
}

// ---------------------------------------------------------------- Pieces

@Composable
fun YearGrid(daysInYear: Int, daysElapsed: Int, lostDays: Int, progress: Float) {
    val cols = 21
    val rows = ceil(daysInYear / cols.toFloat()).toInt()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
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

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf(
            Coral to R.string.legend_lost,
            CellPast to R.string.legend_elapsed,
            CellFuture to R.string.legend_future,
        ).forEach { (color, label) ->
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.weight(1f, fill = false)) {
                Box(Modifier.padding(top = 3.dp).size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(label), fontSize = 12.sp, color = Mute, maxLines = 2)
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
            .heightIn(min = 84.dp),
    ) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, lineHeight = 15.sp, color = Mute)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(36.dp))
    Text(text, style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun MonthBars(months: List<Long?>, estimated: List<Boolean>) {
    val max = months.maxOf { it ?: 0L }.coerceAtLeast(1L)
    val locale = Locale.getDefault()
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        months.forEachIndexed { m, ms ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    if (ms != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight((ms.toFloat() / max).coerceIn(0.02f, 1f))
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (estimated[m]) Coral.copy(alpha = 0.45f) else Coral),
                        )
                    } else {
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    Month.of(m + 1).getDisplayName(TextStyle.NARROW, locale),
                    fontSize = 12.sp, color = if (ms != null) Mute else Line, maxLines = 1,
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
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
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
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Card)
            .padding(14.dp)
            .heightIn(min = 96.dp),
    ) {
        Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Teal, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CutCard() {
    var cut by rememberSaveable { mutableFloatStateOf(1f) }
    val perYearH = cut * 365.0
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF10302D))
            .padding(18.dp),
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
        Text(stringResource(R.string.cut_detail, num(perYearH / 24), num(perYearH / 1.5)), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Switches the app between Arabic and English. Shows the language you'd switch to. */
@Composable
fun LanguageToggle() {
    val isArabic = LocalConfiguration.current.locales[0].language == "ar"
    OutlinedButton(
        onClick = {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (isArabic) "en" else "ar"))
        },
        modifier = Modifier.heightIn(min = 44.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) { Text(if (isArabic) "English" else "عربي", fontSize = 14.sp) }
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
