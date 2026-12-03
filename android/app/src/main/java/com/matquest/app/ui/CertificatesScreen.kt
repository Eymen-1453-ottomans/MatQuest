/*
 * CertificatesScreen.kt — MatQuest
 *
 * Kıta Kazanım Belgeleri: her boss yenilince verilir. Derece kıtadaki isabete göre:
 * Kazanım · Teşekkür (%70–84) · Takdir (%85+) · Yüksek Onur (final). Belgeler A4 PDF olarak
 * (QR + doğrulama kodu) CV / portfolyo için kaydedilebilir. "Belge Doğrula" bir kodun gerçek
 * olup olmadığını kontrol eder — Mac sürümünün belgeleriyle de uyumludur.
 */
package com.matquest.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.data.Continent
import com.matquest.app.data.EarnedCertificate
import com.matquest.app.game.CertificateCodes
import com.matquest.app.game.GameEngine
import com.matquest.app.game.HonorLevel
import com.matquest.app.game.Section
import com.matquest.app.game.Tone
import com.matquest.app.pdf.PdfExport

private data class PendingCert(val cert: EarnedCertificate, val continent: Continent, val mastery: Boolean)

@Composable
fun CertificatesScreen(engine: GameEngine) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<PendingCert?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val p = pending
        if (uri != null && p != null) {
            val ok = PdfExport.write(ctx, uri, PdfExport.certificate(ctx, p.cert, p.continent, p.mastery))
            engine.show(if (ok) "📄 Belge kaydedildi." else "PDF yazılamadı.", if (ok) Tone.GOOD else Tone.BAD)
        }
        pending = null
    }
    fun export(cert: EarnedCertificate, c: Continent, mastery: Boolean) {
        pending = PendingCert(cert, c, mastery)
        val h = HonorLevel.of(cert.honor)
        saver.launch(if (mastery) "MatQuest Ustalık Belgesi.pdf" else "${h.title} - ${c.name}.pdf")
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Belgeler", style = Type.title(28.sp))
                Text("Her kıtanın bossunu yenince kazanım belgesi alırsın. İsabetin yüksekse belge Teşekkür ya da Takdir derecesiyle verilir.",
                    style = Type.body(14.sp, Palette.dim))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HonorLevel.entries.forEach { h ->
                    Column(
                        Modifier.weight(1f).glass(h.color, 16.dp).padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(h.icon, fontSize = 22.sp)
                        Text(h.title.substringBefore(" "), style = Type.title(11.sp), maxLines = 1)
                        Text(h.requirement, style = Type.caption.copy(fontSize = 9.sp), maxLines = 3)
                    }
                }
            }
        }
        if (engine.profile.name.isBlank()) {
            item {
                GlassCard(tint = Palette.gold, padding = 14.dp) {
                    Text("🪪 Belgede adının yazması için Profil'den adını gir.", style = Type.body(14.sp))
                    GlassButton("Profile git", tint = Palette.gold, small = true) { engine.section = Section.PROFILE }
                }
            }
        }
        items(engine.store.continents, key = { it.id }) { c ->
            val cert = engine.certificate(c.id)
            CertRow(c, cert) { cert?.let { export(it, c, false) } }
        }
        val finalCert = engine.certificate("final")
        val fc = engine.store.continent("final")
        if (finalCert != null && fc != null) {
            item {
                GlassButton("👑 10. Sınıf Matematik Ustalık Belgesi (PDF)", Modifier.fillMaxWidth(), tint = Palette.pink, prominent = true) {
                    export(finalCert, fc, true)
                }
            }
        }
        item { VerifyCard(engine) }
    }
}

@Composable
private fun CertRow(c: Continent, cert: EarnedCertificate?, onExport: () -> Unit) {
    val h = cert?.let { HonorLevel.of(it.honor) }
    Row(
        Modifier.fillMaxWidth().alpha(if (cert == null) 0.6f else 1f).glass(h?.color, 20.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(50.dp).clip(CircleShape).background(c.palette.getOrElse(1) { Color.Gray }.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) { Text(c.emoji, fontSize = 26.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.name, style = Type.title(15.sp))
            Text(c.shortUnit, style = Type.caption)
            if (cert != null && h != null) {
                Text("${h.icon} ${h.title} · %${cert.score}", style = Type.mono(11.sp).copy(color = h.color))
                Text(cert.verifyCode, style = Type.mono(10.sp, FontWeight.Normal).copy(color = Palette.dim))
            } else {
                Text("🔒 ${c.boss.emoji} ${c.boss.name}'ı yen", style = Type.caption)
            }
        }
        if (cert != null) GlassButton("PDF", tint = h?.color ?: c.accentColor, prominent = true, small = true, onClick = onExport)
    }
}

@Composable
private fun VerifyCard(engine: GameEngine) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<CertificateCodes.Verification?>(null) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Palette.cyan, unfocusedBorderColor = Color.White.copy(alpha = 0.3f), cursorColor = Palette.cyan,
    )
    GlassCard(tint = Palette.cyan) {
        Text("🛡️ Belge Doğrula", style = Type.title(17.sp))
        Text("Bir belgedeki kodu ve öğrencinin adını gir; belge gerçekse ve değiştirilmemişse GEÇERLİ çıkar.", style = Type.caption)
        OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = Type.mono(14.sp),
            placeholder = { Text("MM10-3-261203-092-7F3A9C") }, colors = colors)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = Type.body(15.sp),
            placeholder = { Text("Öğrenci adı") }, colors = colors)
        GlassButton("Doğrula", Modifier.fillMaxWidth(), tint = Palette.cyan, prominent = true) { result = engine.verify(code, name) }
        result?.let { v ->
            Text((if (v.valid) "✅ " else "⛔ ") + v.message, style = Type.title(15.sp).copy(color = if (v.valid) Palette.green else Palette.red))
            val c = v.continent
            if (v.valid && c != null && v.date != null) {
                Text("${c.emoji} ${c.name} · ${c.shortUnit} · İsabet %${v.score} · ${CertificateCodes.displayDate(v.date.time)}",
                    style = Type.body(13.sp))
            }
        }
    }
}
