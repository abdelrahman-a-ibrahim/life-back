package app.lifeback.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

const val DAY_MS = 86_400_000L

data class AppUsage(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val millis: Long,
    val isSocial: Boolean,
)

data class Report(
    val year: Int,
    val daysElapsed: Int,
    val daysInYear: Int,
    val totalMs: Long,
    val socialMs: Long,
    val dailyAvgMs: Long,
    /** Time inside apps per day, last 7 days. */
    val recentDailyMs: Long,
    /** Time inside apps per day, the 7 days before that. Null when Android didn't keep that history. */
    val prevWeekDailyMs: Long?,
    /** Estimated total screen time since January 1 (see buildReport). Null where it can't be estimated. */
    val screenYearMs: Long?,
    /** Screen-on time per day over the last 7 days, the way Digital Wellbeing counts it
     *  (home screen and lock screen included). Null where Android doesn't provide it. */
    val recentScreenOnMs: Long?,
    /** When this report was read. */
    val scannedAt: Long,
    /** True when the phone's history doesn't reach back to January 1 and the gap is filled from the daily average. */
    val estimated: Boolean,
    val coverageStart: Long,
    /** Average screen time per day in each calendar month; null where the phone kept no history. */
    val monthDailyAvg: List<Long?>,
    /** Months whose numbers come from Android's yearly summary, spread evenly, so they're approximate. */
    val monthEstimated: List<Boolean>,
    val apps: List<AppUsage>,
)

class UsageRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    fun hasUsageAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    /** Opens the system "Usage access" screen, straight to this app where the device supports it. */
    fun openUsageAccessSettings() {
        val direct = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(direct)
        } catch (_: Exception) {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** This app's page in Settings, where "Allow restricted settings" lives on Android 13+. */
    fun openAppInfo() {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Opens the phone's own screen-time app (where app timers live), or Settings if there's none. */
    fun openAppTimers() {
        for (pkg in listOf("com.samsung.android.forest", "com.google.android.apps.wellbeing")) {
            val launch = pm.getLaunchIntentForPackage(pkg) ?: continue
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    suspend fun loadReport(): Report = withContext(Dispatchers.Default) { buildReport() }

    private fun buildReport(): Report {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val jan1 = LocalDate.of(today.year, 1, 1)
        val start = jan1.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = System.currentTimeMillis()
        val daysElapsed = ChronoUnit.DAYS.between(jan1, today).toInt() + 1
        val monthStarts = LongArray(13) { m ->
            jan1.plusMonths(m.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        }

        val usm = context.getSystemService(UsageStatsManager::class.java)
        val allowed = launchablePackages()

        val perPkg = HashMap<String, Double>()
        val months = DoubleArray(12)
        val monthCoverage = LongArray(12)
        val monthEstimated = BooleanArray(12)
        val covered = mutableListOf<LongArray>()

        // Android keeps fine-grained buckets for recent days and coarser ones further back
        // (daily ≈ last week or two, weekly ≈ a month, monthly ≈ 6 months, yearly ≈ years).
        // Walk from finest to coarsest and count every moment of time exactly once: buckets
        // can overlap, even within one interval, so each bucket only adds the part that no
        // earlier bucket has covered yet.
        val intervals = intArrayOf(
            UsageStatsManager.INTERVAL_DAILY,
            UsageStatsManager.INTERVAL_WEEKLY,
            UsageStatsManager.INTERVAL_MONTHLY,
            UsageStatsManager.INTERVAL_YEARLY,
        )
        for (interval in intervals) {
            val list: List<UsageStats> = usm?.queryUsageStats(interval, start, end).orEmpty()
            val buckets = list.groupBy { it.firstTimeStamp to it.lastTimeStamp }
                .entries.sortedBy { it.key.first }
            for ((range, entries) in buckets) {
                val (bucketStart, bucketEnd) = range
                val bucketLen = (bucketEnd - bucketStart).coerceAtLeast(1L)
                val segments = uncovered(maxOf(bucketStart, start), minOf(bucketEnd, end), covered)
                if (segments.isEmpty()) continue

                val pkgTotals = HashMap<String, Long>()
                for (u in entries) {
                    val t = u.totalTimeInForeground
                    if (t > 0 && u.packageName in allowed) pkgTotals.merge(u.packageName, t, Long::plus)
                }
                val bucketTotal = pkgTotals.values.sum()

                for (seg in segments) {
                    val frac = (seg[1] - seg[0]).toDouble() / bucketLen
                    for ((pkg, t) in pkgTotals) perPkg.merge(pkg, t * frac, Double::plus)
                    for (m in 0 until 12) {
                        val overlap = minOf(seg[1], monthStarts[m + 1]) - maxOf(seg[0], monthStarts[m])
                        if (overlap > 0) {
                            months[m] += bucketTotal * overlap.toDouble() / bucketLen
                            monthCoverage[m] += overlap
                            if (interval == UsageStatsManager.INTERVAL_YEARLY) monthEstimated[m] = true
                        }
                    }
                    covered += seg
                }
            }
        }

        val coveredLen = covered.sumOf { it[1] - it[0] }.coerceAtMost(end - start)
        val coverageStart = covered.minOfOrNull { it[0] } ?: end
        val coveredTotal = perPkg.values.sum()
        val coveredDays = (coveredLen.toDouble() / DAY_MS).coerceAtLeast(1.0)
        val dailyAvg = coveredTotal / coveredDays
        val gap = ((end - start) - coveredLen).coerceAtLeast(0L)
        val estimated = gap > DAY_MS && coveredTotal > 0
        val total = if (estimated) coveredTotal + dailyAvg * gap / DAY_MS else coveredTotal
        val scale = if (coveredTotal > 0) total / coveredTotal else 1.0

        val social = perPkg.filterKeys { isSocial(it) }.values.sum() * scale

        val apps = perPkg.entries
            .sortedByDescending { it.value }
            .take(8)
            .map { (pkg, ms) ->
                AppUsage(pkg, labelOf(pkg), iconOf(pkg), (ms * scale).toLong(), isSocial(pkg))
            }

        // Total screen time for the year. Android only keeps screen on/off events for recent days,
        // so the year is estimated: time in apps × (screen time ÷ time in apps over the last 7 days).
        // The ratio is capped so one odd week can't blow the number up.
        val recentApp = appTimePerDay(usm, allowed, end - 7 * DAY_MS, end)
        val screenOn = recentScreenOnAverage(usm, end)
        val ratio = if (screenOn != null && recentApp != null && recentApp > 0) {
            (screenOn.toDouble() / recentApp).coerceIn(1.0, 2.5)
        } else null
        val screenYear = ratio?.let { total * it }

        return Report(
            year = today.year,
            daysElapsed = daysElapsed,
            daysInYear = jan1.lengthOfYear(),
            totalMs = total.toLong(),
            socialMs = social.toLong(),
            dailyAvgMs = dailyAvg.toLong(),
            recentDailyMs = recentApp ?: dailyAvg.toLong(),
            prevWeekDailyMs = appTimePerDay(usm, allowed, end - 14 * DAY_MS, end - 7 * DAY_MS),
            recentScreenOnMs = screenOn,
            screenYearMs = screenYear?.toLong(),
            scannedAt = end,
            estimated = estimated,
            coverageStart = coverageStart,
            monthDailyAvg = List(12) { m ->
                if (monthCoverage[m] >= DAY_MS) (months[m] / (monthCoverage[m].toDouble() / DAY_MS)).toLong() else null
            },
            monthEstimated = monthEstimated.toList(),
            apps = apps,
        )
    }

    /** Screen-on time per day over the last 7 days, from screen on/off events (Android 9+). */
    private fun recentScreenOnAverage(usm: UsageStatsManager?, end: Long): Long? {
        if (usm == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val weekStart = end - 7 * DAY_MS
        val events = usm.queryEvents(weekStart, end) ?: return null
        val e = UsageEvents.Event()
        var onSince: Long? = null
        var firstSeen: Long? = null
        var total = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    if (firstSeen == null) firstSeen = e.timeStamp
                    if (onSince == null) onSince = e.timeStamp
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    if (firstSeen == null) {
                        // Screen was already on when the window started.
                        firstSeen = weekStart
                        onSince = weekStart
                    }
                    onSince?.let { total += e.timeStamp - it }
                    onSince = null
                }
            }
        }
        onSince?.let { total += end - it }
        // If events reach back to (about) the start of the window, the whole week counts,
        // including a quiet stretch before the first screen-on.
        val from = firstSeen?.let { if (it - weekStart < DAY_MS) weekStart else it } ?: return null
        val days = ((end - from).toDouble() / DAY_MS).coerceAtLeast(1.0)
        return (total / days).toLong()
    }

    /**
     * Time inside apps per day in [from, to), from daily buckets. Null when Android kept less than
     * 5 days of daily history for that window, so a comparison would be guesswork.
     */
    private fun appTimePerDay(usm: UsageStatsManager?, allowed: Set<String>, from: Long, to: Long): Long? {
        val covered = mutableListOf<LongArray>()
        var total = 0.0
        val buckets = usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, from, to).orEmpty()
            .groupBy { it.firstTimeStamp to it.lastTimeStamp }
            .entries.sortedBy { it.key.first }
        for ((range, entries) in buckets) {
            val (b, e) = range
            val len = (e - b).coerceAtLeast(1L)
            val sum = entries.filter { it.packageName in allowed }.sumOf { it.totalTimeInForeground }
            for (seg in uncovered(maxOf(b, from), minOf(e, to), covered)) {
                total += sum * (seg[1] - seg[0]).toDouble() / len
                covered += seg
            }
        }
        val days = covered.sumOf { it[1] - it[0] }.toDouble() / DAY_MS
        if (days < 5.0) return null
        return (total / days).toLong()
    }

    /** Parts of [b, e) not already inside any range in [covered]. */
    private fun uncovered(b: Long, e: Long, covered: List<LongArray>): List<LongArray> {
        if (b >= e) return emptyList()
        val out = mutableListOf<LongArray>()
        var cur = b
        for (c in covered.sortedBy { it[0] }) {
            if (c[1] <= cur) continue
            if (c[0] >= e) break
            if (c[0] > cur) out += longArrayOf(cur, c[0])
            cur = maxOf(cur, c[1])
            if (cur >= e) break
        }
        if (cur < e) out += longArrayOf(cur, e)
        return out
    }

    /** Apps a person actually opens: launchable, minus this app and the home screen. */
    private fun launchablePackages(): Set<String> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcher, 0)
        }
        val set = infos.mapTo(HashSet()) { it.activityInfo.packageName }
        set.remove(context.packageName)
        @Suppress("DEPRECATION")
        pm.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName?.let(set::remove)
        return set
    }

    /** Social media and short-video/streaming apps. An explicit list: Android's own app categories
     *  label email, browsers and messengers as "social", which inflates the number. */
    private fun isSocial(pkg: String): Boolean =
        KNOWN_SOCIAL.any { pkg == it || pkg.startsWith("$it.") }

    private fun appInfo(pkg: String): ApplicationInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(pkg, 0)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun labelOf(pkg: String): String =
        appInfo(pkg)?.let { pm.getApplicationLabel(it).toString() } ?: pkg

    private fun iconOf(pkg: String): ImageBitmap? = try {
        pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
    } catch (_: Exception) {
        null
    }

    private companion object {
        val KNOWN_SOCIAL = listOf(
            // Social
            "com.instagram.android", "com.instagram.barcelona", "com.facebook.katana", "com.facebook.lite",
            "com.snapchat.android", "com.twitter.android", "com.reddit.frontpage", "com.pinterest",
            "com.linkedin.android", "com.tumblr", "com.bereal.ft",
            // Short video and streaming
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.google.android.youtube",
            "com.netflix.mediaclient", "net.mbc.shahid", "com.watchit.vod", "tv.twitch.android.app",
            "com.amazon.avod.thirdpartyclient", "com.disney.disneyplus", "com.osn.go",
        )
    }
}
