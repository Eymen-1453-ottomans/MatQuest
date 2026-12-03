/*
 * NotebookScreen.kt — MatQuest
 *
 * Kavram Defteri: derslerde görülen her kavram kartı (tanım + formül + örnek) ve her çözümlü
 * örnek otomatik arşivlenir. Aranabilir; kartlara dokununca açılır; henüz öğrenilmeyenler en
 * sonda kilitli durur. Tüm defter tek dokunuşla PDF olarak kaydedilir.
 */
package com.matquest.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.data.ConceptCard
import com.matquest.app.data.Continent
import com.matquest.app.data.SolvedExample
import com.matquest.app.game.GameEngine
import com.matquest.app.game.Tone
import com.matquest.app.pdf.PdfExport

@Composable
fun NotebookScreen(engine: GameEngine) {
    val ctx = LocalContext.current
    val store = engine.store
    val ids = engine.learnedConceptIDs
    val examples = engine.examples
    var tab by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var open by remember { mutableStateOf(setOf<String>()) }
    fun matches(s: String) = search.isBlank() || s.contains(search.trim(), ignoreCase = true)

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val ok = PdfExport.write(ctx, uri, PdfExport.notebook(ctx, store, engine.profile.name, ids, examples))
            engine.show(if (ok) "📄 Defter kaydedildi." else "PDF yazılamadı.", if (ok) Tone.GOOD else Tone.BAD)
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📓", fontSize = 34.sp, modifier = Modifier.width(50.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Kavram Defteri", style = Type.title(24.sp))
                        Text("// ${ids.size}/${store.totalConcepts} kavram · ${examples.size} örnek",
                            style = Type.mono(11.sp).copy(color = Palette.cyan))
                    }
                }
                GlowBar(ids.size / store.totalConcepts.coerceAtLeast(1).toFloat(), Palette.cyan)
                GlassButton("📄 PDF olarak kaydet", Modifier.fillMaxWidth(), tint = hex("#5b8cff"), prominent = true,
                    enabled = ids.isNotEmpty()) { saver.launch("Kavram Defterim.pdf") }
            }
        }
        item {
            OutlinedTextField(
                search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("🔍 Defterde ara (ör. eğim, EBOB)") }, textStyle = Type.body(15.sp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.cyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f), cursorColor = Palette.cyan),
            )
        }
        item {
            Row(Modifier.fillMaxWidth().glass(null, 50.dp).padding(4.dp)) {
                listOf("Kavramlar (${ids.size})", "Çözümlü Örnekler (${examples.size})").forEachIndexed { i, t ->
                    Text(
                        t,
                        style = Type.title(13.sp).copy(color = if (tab == i) Color.White else Palette.dim),
                        modifier = Modifier.weight(1f)
                            .then(if (tab == i) Modifier.glass(Palette.cyan, 50.dp) else Modifier)
                            .pressable { tab = i }
                            .padding(vertical = 10.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }

        if (tab == 0) {
            if (ids.isEmpty()) item {
                GlassCard { Text("Henüz kavram yok. Haritadan bir kıtanın 📖 dersini aç; her kart buraya otomatik eklenir.", style = Type.body(14.sp, Palette.dim)) }
            }
            store.continents.forEach { c ->
                val got = c.lesson.filter { it.id in ids && matches(it.title + it.body + it.formula) }
                if (got.isNotEmpty()) {
                    item(key = "h_${c.id}") { SectionLabel("${c.emoji} ${c.name} · ${c.shortUnit}", c.accentColor) }
                    items(got, key = { it.id }) { k ->
                        ConceptRow(k, c, k.id in open) { open = if (k.id in open) open - k.id else open + k.id }
                    }
                }
            }
            val locked = store.allConcepts.filter { it.second.id !in ids }
            if (locked.isNotEmpty() && search.isBlank()) {
                item(key = "locked") {
                    var expanded by remember { mutableStateOf(false) }
                    GlassCard(Modifier.alpha(0.85f).pressable { expanded = !expanded }.animateContentSize(), padding = 16.dp) {
                        Text("🔒 Kilitli kavramlar (${locked.size}) — dersleri açtıkça gelir", style = Type.title(15.sp))
                        if (expanded) locked.forEach { (c, k) ->
                            Row {
                                Text("🔒 " + k.title, style = Type.body(14.sp), modifier = Modifier.weight(1f))
                                Text(c.name, style = Type.caption)
                            }
                        }
                    }
                }
            }
        } else {
            if (examples.isEmpty()) item {
                GlassCard { Text("Her konunun 'Temel' bölümü çözümlü bir örnekle başlar; gördüğün örnekler buraya arşivlenir.", style = Type.body(14.sp, Palette.dim)) }
            }
            items(examples.filter { matches(it.question + it.topicTitle) }, key = { it.key }) { e ->
                ExampleRow(e, store.continent(e.continentID), e.key in open) { open = if (e.key in open) open - e.key else open + e.key }
            }
        }
    }
}

@Composable
private fun ConceptRow(k: ConceptCard, c: Continent, isOpen: Boolean, onTap: () -> Unit) {
    GlassCard(Modifier.pressable(onClick = onTap).animateContentSize(), tint = if (isOpen) c.accentColor else null, padding = 16.dp, radius = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(k.title, style = Type.title(16.sp), modifier = Modifier.weight(1f))
            Text("›", style = Type.title(22.sp).copy(color = c.accentColor), modifier = Modifier.rotate(if (isOpen) 90f else 0f))
        }
        if (isOpen) {
            Text(k.body, style = Type.body(15.sp))
            Text(k.formula, style = Type.mono(14.sp, FontWeight.Bold), modifier = Modifier.fillMaxWidth().glass(c.accentColor, 14.dp).padding(12.dp))
            Text("✏️ " + k.example, style = Type.body(14.sp, Palette.green))
        }
    }
}

@Composable
private fun ExampleRow(e: SolvedExample, c: Continent?, isOpen: Boolean, onTap: () -> Unit) {
    val accent = c?.accentColor ?: Palette.cyan
    GlassCard(Modifier.pressable(onClick = onTap).animateContentSize(), padding = 16.dp, radius = 18.dp) {
        Text("${c?.emoji ?: ""} ${e.topicTitle}", style = Type.mono(11.sp).copy(color = accent))
        Text(e.question, style = Type.title(15.sp), maxLines = if (isOpen) Int.MAX_VALUE else 3)
        if (isOpen) {
            e.steps.forEachIndexed { i, s ->
                Row {
                    Text("%02d".format(i + 1), style = Type.mono(11.sp).copy(color = accent), modifier = Modifier.width(28.dp))
                    Text(s, style = Type.body(14.sp))
                }
            }
            Text("✔ Cevap: ${e.answer}", style = Type.title(15.sp).copy(color = Palette.green))
        } else {
            Text("Dokun → adım adım çözüm", style = Type.caption)
        }
    }
}
