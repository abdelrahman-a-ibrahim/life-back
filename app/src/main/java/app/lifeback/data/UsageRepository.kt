package app.lifeback.data

import android.app.AppOpsManager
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
    /** True when the phone's history doesn't reach back to January 1 and the gap is filled from the daily average. */
    val estimated: Boolean,
    val coverageStart: Long,
    /** Screen time per calendar month; null where the phone kept no history for that month. */
    val months: List<Long?>,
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
        val covered = mutableListOf<LongArray>()

        // Android keeps fine-grained buckets for recent days and coarser ones further back
        // (daily ≈ last week or two, weekly ≈ a month, monthly ≈ 6 months, yearly ≈ years).
        // Walk from finest to coarsest and only count time not already covered by a finer bucket.
        val intervals = intArrayOf(
            UsageStatsManager.INTERVAL_DAILY,
            UsageStatsManager.INTERVAL_WEEKLY,
            UsageStatsManager.INTERVAL_MONTHLY,
            UsageStatsManager.INTERVAL_YEARLY,
        )
        for (interval in intervals) {
            val list: List<UsageStats> = usm?.queryUsageStats(interval, start, end).orEmpty()
            val newlyCovered = mutableListOf<LongArray>()
            for ((range, entries) in list.groupBy { it.firstTimeStamp to it.lastTimeStamp }) {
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
                        }
                    }
                    newlyCovered += seg
                }
            }
            covered += newlyCovered
        }

        val coveredLen = covered.sumOf { it[1] - it[0] }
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

        return Report(
            year = today.year,
            daysElapsed = daysElapsed,
            daysInYear = jan1.lengthOfYear(),
            totalMs = total.toLong(),
            socialMs = social.toLong(),
            dailyAvgMs = dailyAvg.toLong(),
            estimated = estimated,
            coverageStart = coverageStart,
            months = List(12) { m -> if (monthCoverage[m] >= DAY_MS) months[m].toLong() else null },
            apps = apps,
        )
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

    private val socialCache = HashMap<String, Boolean>()

    private fun isSocial(pkg: String): Boolean = socialCache.getOrPut(pkg) {
        if (KNOWN_SOCIAL.any { pkg == it || pkg.startsWith("$it.") }) return@getOrPut true
        val info = appInfo(pkg) ?: return@getOrPut false
        info.category == ApplicationInfo.CATEGORY_SOCIAL || info.category == ApplicationInfo.CATEGORY_VIDEO
    }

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
            "com.instagram.android", "com.instagram.barcelona", "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill", "com.facebook.katana", "com.facebook.lite",
            "com.snapchat.android", "com.google.android.youtube", "com.twitter.android",
            "com.reddit.frontpage", "com.pinterest", "com.linkedin.android", "tv.twitch.android.app",
        )
    }
}
