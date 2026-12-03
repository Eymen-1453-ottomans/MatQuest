/*
 * PlayScreens.kt — MatQuest
 *
 * Ders (kavram kartları), bölüm (soru-cevap) ve bölüm sonucu ekranları; bunların ortak
 * parçaları: soru kartı, iki yönlü tablo, algoritma kodu, şıklar ve adım adım çözüm kutusu.
 */
package com.matquest.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.data.Continent
import com.matquest.app.data.LiveQuestion
import com.matquest.app.data.Question
import com.matquest.app.data.TwoWayTable
import com.matquest.app.game.Economy
import com.matquest.app.game.GameEngine

// ───────────────────────────── Ortak parçalar

@Composable
fun QuestionCard(q: Question, accent: Color, difficulty: Int? = null, retry: Boolean = false) {
    GlassCard(tint = null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            difficulty?.let { Pill("Zorluk " + "●".repeat(it) + "○".repeat(3 - it), accent) }
            if (retry) Pill("🔁 Tekrar", Palette.orange)
        }
        Text(q.t, style = Type.body(18.sp).copy(fontWeight = FontWeight.SemiBold))
        q.tb?.let { TableView(it, accent) }
        q.code?.let { CodeView(it) }
    }
}

@Composable
fun TableView(tb: TwoWayTable, accent: Color) {
    Column(
        Modifier.horizontalScroll(rememberScrollState()).clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.25f)),
    ) {
        Row {
            tb.head.forEach { h ->
                Text(h, style = Type.mono(13.sp).copy(color = accent), textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 76.dp).background(accent.copy(alpha = 0.18f)).padding(8.dp))
            }
        }
        tb.rows.forEachIndexed { i, row ->
            Row(Modifier.background(if (i % 2 == 0) Color.Transparent else Color.White.copy(alpha = 0.05f))) {
                row.forEachIndexed { j, cell ->
                    Text(cell, style = Type.mono(13.sp, if (j == 0) FontWeight.Bold else FontWeight.Normal),
                        textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 76.dp).padding(8.dp))
                }
            }
        }
    }
}

@Composable
fun CodeView(code: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xE6050A14)).padding(12.dp)
            .horizontalScroll(rememberScrollState()),
    ) {
        Text("▍algoritma", style = Type.mono(11.sp).copy(color = Palette.green))
        code.lines().forEachIndexed { i, line ->
            Row {
                Text("${i + 1}".padStart(2), style = Type.mono(13.sp).copy(color = Color.White.copy(alpha = 0.35f)))
                Spacer(Modifier.width(10.dp))
                Text(line, style = Type.mono(13.sp, FontWeight.Normal).copy(color = hex("#b8ffcf")))
            }
        }
    }
}

/** Dört şık. Cevaplandıktan sonra doğru yeşil, seçilen yanlış kırmızı olur. */
@Composable
fun OptionsList(choices: List<String>, answer: String, chosen: String?, answered: Boolean, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        choices.forEachIndexed { i, ch ->
            val tint = when {
                !answered -> null
                ch == answer -> Palette.green
                ch == chosen -> Palette.red
                else -> null
            }
            Row(
                Modifier.fillMaxWidth().glass(tint, 18.dp).pressable(!answered) { onPick(ch) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(30.dp).glass(null, 15.dp), contentAlignment = Alignment.Center) {
                    Text("ABCD"[i % 4].toString(), style = Type.mono(13.sp))
                }
                Spacer(Modifier.width(12.dp))
                Text(ch, style = Type.body(16.sp), modifier = Modifier.weight(1f))
                if (answered && ch == answer) Text("✓", style = Type.title(18.sp).copy(color = Palette.green))
                if (answered && ch == chosen && ch != answer) Text("✗", style = Type.title(18.sp).copy(color = Palette.red))
            }
        }
    }
}

/** Adım adım çözüm. [showAnswer] false ise son adım gizlenir (rehber modu). */
@Composable
fun SolutionBox(q: Question, accent: Color, showAnswer: Boolean = true, title: String = "🧩 Adım adım çözüm") {
    GlassCard(tint = accent, padding = 16.dp) {
        Text(title, style = Type.title(16.sp))
        val steps = if (showAnswer) q.s else q.s.dropLast(1)
        steps.forEachIndexed { i, s ->
            Row {
                Text("%02d".format(i + 1), style = Type.mono(12.sp).copy(color = accent), modifier = Modifier.width(28.dp))
                Text(s, style = Type.body(15.sp))
            }
        }
        if (showAnswer) Text("✔ Cevap: ${q.a}", style = Type.title(16.sp).copy(color = Palette.green))
        else Text("Son adımı sen tamamla 👆", style = Type.body(14.sp, Palette.gold))
    }
}

// ───────────────────────────── Ders

@Composable
fun LessonScreen(engine: GameEngine) {
    val s = engine.lesson ?: return
    val c = s.continent
    val cards = c.lesson
    if (cards.isEmpty()) { LaunchedEffect(Unit) { engine.finishLesson() }; return }
    val card = cards[s.index.coerceIn(0, cards.lastIndex)]
    LaunchedEffect(card.id) { engine.learn(card, c) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader("📖 Ders · ${c.shortUnit}", c.accentColor, onClose = { engine.openContinent(c, s.nodeIndex) })
        Spacer(Modifier.height(10.dp))
        GlowBar((s.index + 1f) / cards.size, c.accentColor)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("KAVRAM ${s.index + 1}/${cards.size}", style = Type.mono(11.sp).copy(color = c.accentColor))
            Text(card.title, style = Type.title(26.sp))
            Text(card.body, style = Type.body(16.sp))
            GlassCard(tint = c.accentColor, padding = 14.dp, radius = 16.dp) {
                Text("ƒ formül", style = Type.mono(11.sp).copy(color = c.accentColor))
                Text(card.formula, style = Type.mono(16.sp, FontWeight.Bold))
            }
            GlassCard(padding = 14.dp, radius = 16.dp) {
                Text("✏️ Örnek", style = Type.title(15.sp).copy(color = Palette.green))
                Text(card.example, style = Type.body(15.sp))
            }
            Text("📓 Bu kart Kavram Defteri'ne eklendi.", style = Type.caption)
        }
        Row(Modifier.navigationBarsPadding().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton("← Geri", Modifier.weight(1f), enabled = s.index > 0) { s.index -= 1 }
            if (s.index < cards.lastIndex) {
                GlassButton("İleri →", Modifier.weight(2f), tint = c.accentColor, prominent = true) { s.index += 1 }
            } else {
                GlassButton("✓ Dersi bitir", Modifier.weight(2f), tint = Palette.green, prominent = true) { engine.finishLesson() }
            }
        }
    }
}

// ───────────────────────────── Bölüm

@Composable
fun QuizScreen(engine: GameEngine) {
    val s = engine.quiz ?: return
    val c = s.continent
    val ex = s.workedExample
    if (ex != null) { WorkedExample(engine, c, ex); return }
    val q = s.current ?: return
    val ok = s.chosen == q.q.a

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader(s.title, c.accentColor, onClose = { engine.openContinent(c, s.node.index) }) {
            Text("🔥${s.combo}", style = Type.mono(14.sp).copy(color = Palette.orange))
        }
        Spacer(Modifier.height(10.dp))
        GlowBar(s.progress, c.accentColor)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            QuestionCard(q.q, c.accentColor, q.difficulty, q.isRetry)

            if (!s.answered) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(if (s.hintShown) "💡 İpucu açık" else "💡 İpucu · ${Economy.HINT_PRICE}🪙",
                        Modifier.weight(1f), tint = Palette.gold, small = true, enabled = !s.hintShown) { engine.buyHint() }
                    GlassButton(if (s.guideShown) "🧭 Rehber açık" else "🧭 Rehber · ${Economy.GUIDE_PRICE}🪙",
                        Modifier.weight(1f), tint = Palette.cyan, small = true, enabled = !s.guideShown) { engine.buyGuide() }
                }
            }
            AnimatedVisibility(s.hintShown) {
                GlassCard(tint = Palette.gold, padding = 14.dp, radius = 16.dp) {
                    Text("💡 " + q.q.h, style = Type.body(15.sp))
                }
            }
            if (s.guideShown && !s.answered) {
                SolutionBox(q.q, c.accentColor, showAnswer = false, title = "🧭 Rehber (XP yarıya iner)")
            }

            OptionsList(q.choices, q.q.a, s.chosen, s.answered) { engine.pick(it) }

            if (s.answered) {
                GlassCard(tint = if (ok) Palette.green else Palette.red, padding = 14.dp) {
                    Text(
                        if (ok) "✅ Doğru! +${s.lastGain} XP" else "❌ Yanlış. Doğru cevap: ${q.q.a}",
                        style = Type.title(17.sp),
                    )
                    if (!ok) Text("Sorun değil! Çözümü oku — bu soru birazdan tekrar gelecek. 💪", style = Type.body(14.sp))
                }
                if (!ok || s.solutionShown) {
                    if (s.solutionShown) SolutionBox(q.q, c.accentColor)
                    else GlassButton("🤔 Anlamadım → Çözümü göster (ücretsiz)", Modifier.fillMaxWidth(), tint = Palette.violet) {
                        engine.showSolution()
                    }
                } else {
                    GlassButton("Çözümü yine de gör", Modifier.fillMaxWidth(), small = true) { engine.showSolution() }
                }
            }
        }
        if (s.answered) {
            GlassButton("Devam →", Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp),
                tint = if (ok) Palette.green else c.accentColor, prominent = true) { engine.nextQuestion() }
        } else Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun WorkedExample(engine: GameEngine, c: Continent, ex: LiveQuestion) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader("Çözümlü örnek", c.accentColor, onClose = { engine.dismissExample() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("👀 Önce örneği izle", style = Type.title(26.sp))
            Text("Bu konudaki sorular böyle çözülür. Adımları oku, sonra sıra sende! (Örnek, Kavram Defteri'ne arşivlendi.)",
                style = Type.body(14.sp, Palette.dim))
            QuestionCard(ex.q, c.accentColor)
            SolutionBox(ex.q, c.accentColor)
        }
        GlassButton("✍️ Şimdi sen dene →", Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp),
            tint = c.accentColor, prominent = true) { engine.dismissExample() }
    }
}

@Composable
fun QuizResultScreen(engine: GameEngine) {
    val r = engine.quizResult ?: return
    val c = r.continent
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("BÖLÜM TAMAMLANDI", style = Type.mono(14.sp).copy(color = c.accentColor), modifier = Modifier.padding(top = 30.dp))
        Text(r.title, style = Type.title(20.sp), textAlign = TextAlign.Center)
        Text("★".repeat(r.stars) + "☆".repeat(3 - r.stars), fontSize = 54.sp, color = Palette.gold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("İsabet", "%${r.accuracy}", Palette.cyan, Modifier.weight(1f))
            StatTile("XP", "+${r.xp}", Palette.gold, Modifier.weight(1f))
            StatTile("Altın", "+${r.coins}", Palette.gold, Modifier.weight(1f))
        }
        if (r.perfect) {
            Pill("💯 HATASIZ! +${Economy.PERFECT_XP} XP · +${Economy.PERFECT_COINS} 🪙 bonus", Palette.green)
        } else {
            Text("${r.mistakes} yanlış — yanlışlar tekrar sorularak pekiştirildi.", style = Type.caption)
        }
        r.unlocked?.let { n ->
            GlassCard(tint = c.accentColor) {
                Text("🔓 Yeni adım açıldı", style = Type.mono(12.sp).copy(color = c.accentColor))
                Text("${n.icon}  ${n.title}", style = Type.title(20.sp))
            }
        }
        Spacer(Modifier.height(8.dp))
        r.unlocked?.let { n ->
            GlassButton("Hemen devam et →", Modifier.fillMaxWidth(), tint = c.accentColor, prominent = true) { engine.tap(c, n) }
        }
        GlassButton("🗺️ Yola dön", Modifier.fillMaxWidth()) { engine.openContinent(c, r.node.index + 1) }
    }
}
