package app.lifeback.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Draws the result as a 1080×1350 card (a good size for LinkedIn, Instagram and WhatsApp) and opens
 * the share menu with it. The picture is written to this app's private cache and replaced each time.
 */
fun shareResultCard(
    context: Context,
    hours: String,
    label: String,
    sub: String,
    shareText: String,
    daysElapsed: Int,
    lostDays: Int,
    daysInYear: Int,
    rtl: Boolean,
) {
    val w = 1080
    val h = 1350
    val pad = 90f
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Bg.toArgb())

    // Year calendar, small, at the top.
    val cols = 21
    val cell = (w - 2 * pad) / cols
    val gap = cell * 0.2f
    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    for (i in 0 until daysInYear) {
        val col = i % cols
        val x = if (rtl) w - pad - (col + 1) * cell else pad + col * cell
        val y = pad + (i / cols) * cell
        cellPaint.color = when {
            i < lostDays.coerceAtMost(daysElapsed) -> Coral.toArgb()
            i < daysElapsed -> CellPast.toArgb()
            else -> CellFuture.toArgb()
        }
        c.drawRoundRect(RectF(x + gap / 2, y + gap / 2, x + cell - gap / 2, y + cell - gap / 2), gap, gap, cellPaint)
    }
    val gridBottom = pad + ((daysInYear + cols - 1) / cols) * cell

    val textWidth = (w - 2 * pad).toInt()
    var y = gridBottom + 70f

    fun block(text: String, size: Float, color: Int, bold: Boolean): Float {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, p, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setLineSpacing(0f, 1.1f)
            .build()
        c.save()
        c.translate(pad, y)
        layout.draw(c)
        c.restore()
        return layout.height.toFloat()
    }

    y += block(hours, 210f, Coral.toArgb(), bold = true) + 10f
    y += block(label, 64f, Ink.toArgb(), bold = true) + 26f
    block(sub, 46f, Mute.toArgb(), bold = false)

    // Footer: app name.
    val footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Teal.toArgb()
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val name = "LifeBack"
    val fx = if (rtl) w - pad - footer.measureText(name) else pad
    c.drawText(name, fx, h - pad, footer)

    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "lifeback-result.png")
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()

    val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, shareText)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, null))
}
