package com.predictengines.app.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.SlipShare
import com.predictengines.app.data.Slips
import com.predictengines.app.data.TopPick
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.viewmodel.AppUiState
import java.io.File

/** Share buttons for one week of one list: its slips as text, or as pictures (3 slips a picture). */
@Composable
internal fun SlipShareRow(listTitle: String, weekTitle: String, slips: List<Slips.Slip>, source: String, state: AppUiState, withText: Boolean = true) {
    val context = LocalContext.current
    fun result(tp: TopPick) = PredictionRecord.markOf(state.marks, tp.leagueId, tp.date, tp.home, tp.away, source, tp.pick.key)?.correct
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (withText) TextButton(onClick = {
            val text = SlipShare.text(listTitle, weekTitle, SlipShare.blocks(slips, ::result))
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Priwin $listTitle slips" + if (weekTitle.isNotBlank()) ": $weekTitle" else "")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(send, "Share slips"))
        }) { Text("Share as text", color = IndigoPrimary) }
        TextButton(onClick = {
            shareImages(context, listTitle, weekTitle, SlipShare.blocks(slips, ::result))
        }) { Text("Share as picture", color = IndigoPrimary) }
    }
}

/** Draws the blocks as pictures and opens the phone's share sheet. */
internal fun shareImages(context: Context, listTitle: String, weekTitle: String, blocks: List<SlipShare.Block>) {
    val uris = try { SlipImages.render(context, listTitle, weekTitle, blocks) } catch (e: Exception) { emptyList() }
    if (uris.isEmpty()) return
    val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
        type = "image/png"
        if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0])
        else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share slip picture"))
}

/** A tracked bet as a picture: its games, results so far, and the stake and odds when they were entered. */
internal fun shareBet(context: Context, bet: com.predictengines.app.data.Bet, marks: Map<String, PredictionRecord>) {
    val p = bet.progress(marks)
    val sub = buildString {
        append(bet.status(marks).label).append(" · ${p.right} right, ${p.wrong} lost, ${p.waiting} to play")
        bet.stake?.let { append(" · Stake ").append(trim(it)) }
        bet.odds?.let { append(" · Odds ").append(trim(it)) }
    }
    val legs = bet.legs.mapIndexed { i, l ->
        SlipShare.LegLine(
            i + 1, "${l.homeDisplay} v ${l.awayDisplay}", l.label,
            l.leagueName + " · " + com.predictengines.app.data.DateUtils.kickoffLabelWithYear(l.date, l.time),
            marks[l.markId(bet.source)]?.correct
        )
    }
    shareImages(context, "My bet", "", listOf(SlipShare.Block(bet.title, sub, legs)))
}

private fun trim(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else v.toString()

/** Draws slips onto PNG files in the cache folder (3 slips a picture, at most 12 pictures) and returns their share links. */
internal object SlipImages {
    private const val W = 1080
    private const val PAD = 48f
    private const val PER_IMAGE = 3
    private const val MAX_IMAGES = 12

    fun render(context: Context, listTitle: String, weekTitle: String, blocks: List<SlipShare.Block>): List<Uri> {
        val dir = File(context.cacheDir, "shared_slips").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val bg = Paint().apply { color = 0xFF14161C.toInt() }
        val card = Paint().apply { color = 0xFF1F2330.toInt(); isAntiAlias = true }
        fun text(size: Float, color: Long, bold: Boolean = false) = Paint().apply {
            this.color = color.toInt(); textSize = size; isAntiAlias = true
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val head = text(52f, 0xFFFFFFFF, true); val sub = text(34f, 0xFF9AA3B5)
        val slipT = text(40f, 0xFFFFFFFF, true); val game = text(36f, 0xFFFFFFFF, true)
        val pick = text(36f, 0xFF4ADE80, true); val meta = text(28f, 0xFF9AA3B5)
        val ok = text(48f, 0xFF4ADE80, true); val bad = text(48f, 0xFFF87171, true)
        fun fit(p: Paint, s: String, width: Float): String {
            val n = p.breakText(s, true, width, null)
            return if (n >= s.length) s else s.take((n - 1).coerceAtLeast(1)) + "…"
        }
        val pages = blocks.chunked(PER_IMAGE).take(MAX_IMAGES)
        val uris = ArrayList<Uri>()
        pages.forEachIndexed { pi, page ->
            val legH = 118f
            val h = 190f + page.sumOf { (130f + it.legs.size * legH + 30f).toDouble() }.toFloat() + 90f
            val bmp = Bitmap.createBitmap(W, h.toInt(), Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawRect(0f, 0f, W.toFloat(), h, bg)
            var y = 84f
            c.drawText(fit(head, (if (com.predictengines.app.BuildConfig.LITE) "Priwin Picks" else "Priwin") + " · $listTitle", W - 2 * PAD), PAD, y, head)
            y += 46f
            val page2 = if (pages.size > 1) " · picture ${pi + 1} of ${pages.size}" else ""
            c.drawText(fit(sub, weekTitle + page2, W - 2 * PAD), PAD, y, sub)
            y += 40f
            page.forEach { b ->
                val top = y
                val bh = 130f + b.legs.size * legH
                c.drawRoundRect(RectF(PAD / 2, top, W - PAD / 2, top + bh), 28f, 28f, card)
                var yy = top + 56f
                c.drawText(fit(slipT, b.title, W - 2 * PAD), PAD, yy, slipT)
                yy += 40f
                c.drawText(fit(sub, b.subtitle, W - 2 * PAD), PAD, yy, sub)
                yy += 20f
                b.legs.forEach { l ->
                    val textW = W - 2 * PAD - 70f
                    c.drawText(fit(game, "${l.n}. ${l.game}", textW), PAD + 8, yy + 46f, game)
                    c.drawText(fit(pick, l.pick, textW), PAD + 8, yy + 86f, pick)
                    c.drawText(fit(meta, l.meta, textW), PAD + 8, yy + 118f - 6f, meta)
                    when (l.mark) {
                        true -> c.drawText("✓", W - PAD - 48f, yy + 70f, ok)
                        false -> c.drawText("✗", W - PAD - 48f, yy + 70f, bad)
                        null -> {}
                    }
                    yy += legH
                }
                y += bh + 30f
            }
            c.drawText(fit(meta, SlipShare.FOOTER, W - 2 * PAD), PAD, h - 36f, meta)
            val f = File(dir, "priwin_slips_${pi + 1}.png")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            uris.add(FileProvider.getUriForFile(context, context.packageName + ".share", f))
        }
        return uris
    }
}
