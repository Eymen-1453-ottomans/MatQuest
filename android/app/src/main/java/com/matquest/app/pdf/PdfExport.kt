/*
 * PdfExport.kt — MatQuest
 *
 * Android'in yerleşik PdfDocument API'siyle vektörel PDF üretir (ek kütüphane yok; QR için
 * yalnızca ZXing çekirdeği):
 *   • certificate() — A4 yatay Kazanım / Teşekkür / Takdir / Yüksek Onur belgesi (QR + kod)
 *   • notebook()    — Kavram Defteri: kapak + kıta kıta kavram kartları + çözümlü örnekler
 * Dosya, kullanıcının "Kaydet" penceresinde seçtiği yere (SAF Uri) yazılır.
 */
package com.matquest.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.matquest.app.R
import com.matquest.app.data.ConceptCard
import com.matquest.app.data.ContentStore
import com.matquest.app.data.Continent
import com.matquest.app.data.EarnedCertificate
import com.matquest.app.data.SolvedExample
import com.matquest.app.data.trUpper
import com.matquest.app.game.CertificateCodes
import com.matquest.app.game.HonorLevel

object PdfExport {
    private const val A4_W = 595
    private const val A4_H = 842
    private val INK = 0xFF1D1640.toInt()
    private val SOFT = 0xFF5B5A73.toInt()

    private fun rgb(hex: String) = (0xFF000000 or hex.removePrefix("#").toLong(16)).toInt()

    private fun paint(size: Float, color: Int = INK, bold: Boolean = false, mono: Boolean = false, serif: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create(
                when { mono -> Typeface.MONOSPACE; serif -> Typeface.SERIF; else -> Typeface.SANS_SERIF },
                if (bold) Typeface.BOLD else Typeface.NORMAL,
            )
        }

    private fun layout(text: String, p: TextPaint, width: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, width).setAlignment(align).setLineSpacing(0f, 1.15f).build()

    private fun Canvas.drawLayout(l: StaticLayout, x: Float, y: Float) {
        save(); translate(x, y); l.draw(this); restore()
    }

    private fun Canvas.centered(text: String, p: TextPaint, cx: Float, y: Float, width: Int): Float {
        val l = layout(text, p, width, Layout.Alignment.ALIGN_CENTER)
        drawLayout(l, cx - width / 2f, y)
        return l.height.toFloat()
    }

    private fun logo(ctx: Context): Bitmap? = runCatching { BitmapFactory.decodeResource(ctx.resources, R.mipmap.ic_launcher) }.getOrNull()

    private fun qr(text: String, size: Int): Array<BooleanArray>? = runCatching {
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.CHARACTER_SET to "UTF-8"))
        Array(m.height) { y -> BooleanArray(m.width) { x -> m.get(x, y) } }
    }.getOrNull()

    private fun Canvas.drawQr(text: String, x: Float, y: Float, size: Float) {
        val grid = qr(text, 33) ?: return
        val n = grid.size
        val cell = size / n
        val p = Paint().apply { color = INK }
        for (r in 0 until n) for (c in 0 until n) if (grid[r][c]) {
            drawRect(x + c * cell, y + r * cell, x + (c + 1) * cell + 0.3f, y + (r + 1) * cell + 0.3f, p)
        }
    }

    fun write(ctx: Context, uri: Uri, doc: PdfDocument): Boolean = try {
        ctx.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) }
        true
    } catch (e: Exception) {
        false
    } finally {
        doc.close()
    }

    // ───────────────────────────── Belge (A4 yatay)

    fun certificate(ctx: Context, cert: EarnedCertificate, c: Continent, mastery: Boolean = false): PdfDocument {
        val w = A4_H
        val h = A4_W
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        val cv = page.canvas
        val honor = HonorLevel.of(cert.honor)
        val accent = rgb(c.accent)
        val honorPrint = when (honor) {
            HonorLevel.KAZANIM -> accent
            HonorLevel.TESEKKUR -> rgb("#8a94a6")
            HonorLevel.TAKDIR -> rgb("#c99a1d")
            HonorLevel.YUKSEK_ONUR -> rgb("#c2187a")
        }
        val c2 = rgb(c.colors.getOrElse(2) { c.accent })
        val c1 = rgb(c.colors.getOrElse(1) { c.accent })

        cv.drawColor(0xFFFFFFFF.toInt())
        // köşe süsleri
        fun glow(cx: Float, cy: Float, r: Float, col: Int) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = RadialGradient(cx, cy, r, (col and 0x00FFFFFF) or 0x33000000, col and 0x00FFFFFF, Shader.TileMode.CLAMP)
            cv.drawCircle(cx, cy, r, p)
        }
        glow(w - 60f, 40f, 240f, c2)
        glow(60f, h - 30f, 220f, accent)
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; this.color = INK }
        cv.drawRoundRect(RectF(22f, 22f, w - 22f, h - 22f), 16f, 16f, frame)
        frame.strokeWidth = 1f; frame.color = honorPrint
        cv.drawRoundRect(RectF(30f, 30f, w - 30f, h - 30f), 12f, 12f, frame)

        // başlık
        var y = 52f
        logo(ctx)?.let { cv.drawBitmap(Bitmap.createScaledBitmap(it, 44, 44, true), w / 2f - 120f, y, null) }
        cv.drawText("MATQUEST", w / 2f - 66f, y + 20f, paint(13f, INK, bold = true, mono = true))
        cv.drawText("10. Sınıf Matematik · Maarif Modeli", w / 2f - 66f, y + 36f, paint(10f, SOFT))
        y += 66f

        val title = if (mastery) "10. SINIF MATEMATİK USTALIK BELGESİ" else honor.title.trUpper()
        y += cv.centered(title, paint(28f, INK, bold = true, serif = true), w / 2f, y, 700)
        if (!mastery && honor != HonorLevel.KAZANIM) {
            y += cv.centered("Kazanım Belgesi · ${honor.title.substringBefore(" ")} derecesiyle", paint(11f, SOFT), w / 2f, y + 2f, 500)
        }
        y += 12f
        y += cv.centered("Bu belge", paint(12f, SOFT), w / 2f, y, 300)
        y += cv.centered(cert.studentName, paint(28f, c1, bold = true, serif = true), w / 2f, y + 2f, 600) + 4f
        cv.drawLine(w / 2f - 160f, y, w / 2f + 160f, y, Paint().apply { this.color = 0x551D1640 })
        y += 8f
        val sentence = if (mastery)
            "adlı öğrencinin MatQuest'teki tüm kıtaları tamamlayıp Sonsuzluk Lordu'nu yenerek 10. sınıf matematiğinin yedi temasındaki kazanımları başarıyla edindiğini belgeler."
        else
            "adlı öğrencinin ${c.no}. kıta '${c.name}' (${c.shortUnit}) bölümlerini tamamlayıp '${c.boss.name}' adlı bossu yenerek aşağıdaki kazanımları edindiğini belgeler."
        y += cv.centered(sentence, paint(12f), w / 2f, y, 600) + 8f

        val op = paint(10f)
        for (o in c.outcomes.take(6)) {
            val l = layout("✓  $o", op, 560)
            cv.drawLayout(l, w / 2f - 280f, y)
            y += l.height + 2f
        }

        // alt bilgi
        val base = h - 120f
        cv.drawText("Veriliş tarihi", 70f, base, paint(9f, SOFT))
        cv.drawText(CertificateCodes.displayDate(cert.issuedAt), 70f, base + 16f, paint(12f, INK, bold = true))
        cv.drawText("İsabet oranı", 70f, base + 36f, paint(9f, SOFT))
        cv.drawText("%${cert.score}", 70f, base + 52f, paint(12f, INK, bold = true))

        cv.centered(honor.icon, paint(30f, honorPrint), w / 2f, base - 6f, 120)
        cv.centered(honor.requirement, paint(8f, SOFT), w / 2f, base + 36f, 220)

        val codeP = paint(11f, INK, bold = true, mono = true)
        val right = w - 70f - 66f - 10f
        val tw = codeP.measureText(cert.verifyCode)
        cv.drawText("Doğrulama kodu", right - paint(9f).measureText("Doğrulama kodu"), base + 8f, paint(9f, SOFT))
        cv.drawText(cert.verifyCode, right - tw, base + 24f, codeP)
        val hint = "Uygulamada: Belgeler → Belge Doğrula"
        cv.drawText(hint, right - paint(8f).measureText(hint), base + 38f, paint(8f, SOFT))
        cv.drawQr("${cert.verifyCode}|${cert.studentName}", w - 70f - 62f, base - 8f, 62f)

        cv.centered(
            "Bu belge MatQuest uygulamasında tamamlanan çalışmayı gösterir; MEB tarafından verilmiş resmî bir belge değildir.",
            paint(7.5f, SOFT), w / 2f, h - 46f, 700,
        )
        doc.finishPage(page)
        return doc
    }

    // ───────────────────────────── Kavram Defteri (A4 dikey, akışlı sayfalama)

    private class Flow(val doc: PdfDocument) {
        var no = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        val margin = 36f
        val bottom = A4_H - 40f
        val canvas: Canvas get() = page!!.canvas

        fun newPage(header: (Canvas) -> Float) {
            finish()
            no++
            page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, no).create())
            canvas.drawColor(0xFFFFFFFF.toInt())
            y = header(canvas)
        }

        fun finish() {
            page?.let { p ->
                val f = paint(8f, SOFT, mono = true)
                val t = "MatQuest · Kavram Defteri · sayfa $no"
                p.canvas.drawText(t, (A4_W - f.measureText(t)) / 2f, A4_H - 18f, f)
                doc.finishPage(p)
            }
            page = null
        }
    }

    fun notebook(ctx: Context, store: ContentStore, name: String, learned: Set<String>, examples: List<SolvedExample>): PdfDocument {
        val doc = PdfDocument()
        // Kapak
        run {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, 0).create())
            val cv = page.canvas
            val bg = Paint().apply {
                shader = LinearGradient(0f, 0f, A4_W.toFloat(), A4_H.toFloat(),
                    intArrayOf(rgb("#06122e"), rgb("#3b1d8f"), rgb("#14c8d4")), null, Shader.TileMode.CLAMP)
            }
            cv.drawRect(0f, 0f, A4_W.toFloat(), A4_H.toFloat(), bg)
            logo(ctx)?.let { cv.drawBitmap(Bitmap.createScaledBitmap(it, 170, 170, true), A4_W / 2f - 85f, 220f, null) }
            var y = 420f
            y += cv.centered("KAVRAM DEFTERİM", paint(32f, 0xFFFFFFFF.toInt(), bold = true, mono = true), A4_W / 2f, y, 520)
            y += cv.centered("> MatQuest · 10. Sınıf · Maarif Modeli", paint(13f, rgb("#7cf7ff"), mono = true), A4_W / 2f, y + 6f, 520)
            y += 50f
            y += cv.centered(name.ifBlank { "Öğrenci" }, paint(24f, 0xFFFFFFFF.toInt(), bold = true), A4_W / 2f, y, 520)
            cv.centered(
                "${learned.size}/${store.totalConcepts} kavram · ${examples.size} çözümlü örnek · ${CertificateCodes.displayDate(System.currentTimeMillis())}",
                paint(11f, 0xCCFFFFFF.toInt()), A4_W / 2f, y + 8f, 520,
            )
            doc.finishPage(page)
        }

        val flow = Flow(doc)
        val cw = (A4_W - 2 * flow.margin).toInt()
        for (c in store.continents) {
            val cards = c.lesson.filter { it.id in learned }
            val ex = examples.filter { it.continentID == c.id }
            if (cards.isEmpty() && ex.isEmpty()) continue
            val header: (Canvas) -> Float = { cv ->
                cv.drawRect(0f, 0f, A4_W.toFloat(), 64f, Paint().apply { this.color = rgb(c.colors.getOrElse(1) { c.accent }) })
                cv.drawText("%02d · %s".format(c.no, c.name.trUpper()), flow.margin, 30f, paint(16f, 0xFFFFFFFF.toInt(), bold = true, mono = true))
                cv.drawText(c.unit, flow.margin, 48f, paint(9.5f, 0xDDFFFFFF.toInt()))
                84f
            }
            flow.newPage(header)
            for (k in cards) cardBlock(flow, k, c, cw, header)
            if (ex.isNotEmpty()) {
                ensure(flow, 30f, header)
                flow.canvas.drawText("✎ ÇÖZÜMLÜ ÖRNEKLER", flow.margin, flow.y + 12f, paint(11f, rgb(c.accent), bold = true, mono = true))
                flow.y += 24f
                for (e in ex) exampleBlock(flow, e, c, cw, header)
            }
        }
        flow.finish()
        return doc
    }

    private fun ensure(flow: Flow, height: Float, header: (Canvas) -> Float) {
        if (flow.y + height > flow.bottom) flow.newPage(header)
    }

    private fun cardBlock(flow: Flow, k: ConceptCard, c: Continent, cw: Int, header: (Canvas) -> Float) {
        val title = layout(k.title, paint(13f, INK, bold = true), cw - 12)
        val body = layout(k.body, paint(10f, SOFT), cw)
        val formula = layout("ƒ  " + k.formula, paint(9.5f, rgb("#28145a"), mono = true), cw - 16)
        val example = layout("Örnek: " + k.example, paint(9.5f, rgb("#146e5a")), cw)
        val total = title.height + body.height + formula.height + example.height + 40f
        ensure(flow, total, header)
        val cv = flow.canvas
        val x = flow.margin
        cv.drawRect(x, flow.y + 2f, x + 4f, flow.y + title.height - 2f, Paint().apply { this.color = rgb(c.accent) })
        cv.drawLayout(title, x + 10f, flow.y); flow.y += title.height + 4f
        cv.drawLayout(body, x, flow.y); flow.y += body.height + 6f
        val box = RectF(x, flow.y, x + cw, flow.y + formula.height + 14f)
        cv.drawRoundRect(box, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = rgb("#f0eefc") })
        cv.drawRoundRect(box, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; this.color = rgb(c.accent) })
        cv.drawLayout(formula, x + 8f, flow.y + 7f); flow.y += formula.height + 20f
        cv.drawLayout(example, x, flow.y); flow.y += example.height + 18f
    }

    private fun exampleBlock(flow: Flow, e: SolvedExample, c: Continent, cw: Int, header: (Canvas) -> Float) {
        val inner = cw - 20
        val topic = layout(e.topicTitle, paint(8.5f, rgb(c.colors.getOrElse(1) { c.accent }), bold = true, mono = true), inner)
        val q = layout(e.question, paint(10.5f, INK, bold = true), inner)
        val steps = e.steps.mapIndexed { i, s -> layout("${i + 1}. $s", paint(9.5f, SOFT), inner) }
        val ans = layout("Cevap: ${e.answer}", paint(10f, rgb("#146e5a"), bold = true), inner)
        val total = topic.height + q.height + steps.sumOf { it.height } + ans.height + 34f
        ensure(flow, total, header)
        val cv = flow.canvas
        val x = flow.margin
        cv.drawRoundRect(RectF(x, flow.y, x + cw, flow.y + total - 10f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = rgb("#f6f5fb") })
        var y = flow.y + 10f
        cv.drawLayout(topic, x + 10f, y); y += topic.height + 3f
        cv.drawLayout(q, x + 10f, y); y += q.height + 4f
        for (s in steps) { cv.drawLayout(s, x + 10f, y); y += s.height + 1f }
        cv.drawLayout(ans, x + 10f, y + 3f)
        flow.y += total
    }
}
