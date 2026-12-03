/*
 * BattleScreens.kt — MatQuest
 *
 * Zindan şifresi (kıtanın sonundaki bilmece kapısı) ve boss savaşı ekranları.
 */
package com.matquest.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.data.trUpper
import com.matquest.app.game.Economy
import com.matquest.app.game.GameEngine
import com.matquest.app.game.HonorLevel
import com.matquest.app.game.Section

// ───────────────────────────── Zindan şifresi

@Composable
fun RiddleScreen(engine: GameEngine) {
    val s = engine.riddle ?: return
    val c = s.continent
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).imePadding()) {
        ScreenHeader("🔐 ${c.gate}", Palette.violet, onClose = { engine.openContinent(c, s.nodeIndex) })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (s.opened) RiddleOpened(engine) else {
                val r = s.riddle ?: return@Column
                // kilit sırası
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    c.riddles.indices.forEach { i ->
                        Text(if (i < s.step) "🔓" else "🔒", fontSize = 34.sp, modifier = Modifier.alpha(if (i == s.step) 1f else 0.6f))
                    }
                }
                Text("KİLİT ${s.step + 1}/${c.riddles.size}", style = Type.mono(12.sp).copy(color = Palette.gold))

                val shake = remember { Animatable(0f) }
                LaunchedEffect(s.wrongShake) {
                    if (s.wrongShake > 0) {
                        for (x in listOf(18f, -16f, 12f, -8f, 4f, 0f)) shake.animateTo(x, tween(45))
                    }
                }
                GlassCard(Modifier.offset(x = shake.value.dp), tint = Palette.violet) {
                    Text(r.story, style = Type.body(14.sp, Palette.dim).copy(fontStyle = FontStyle.Italic))
                    Text(r.q, style = Type.body(18.sp).copy(fontWeight = FontWeight.SemiBold))
                    OutlinedTextField(
                        value = s.input,
                        onValueChange = { v -> s.input = v.filter { it.isDigit() || it == '-' }.take(8) },
                        placeholder = { Text("Şifreyi yaz…") },
                        singleLine = true,
                        textStyle = Type.mono(22.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { engine.tryRiddle() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Palette.violet, unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                            cursorColor = Palette.cyan,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GlassButton("🗝️ Kilidi aç", Modifier.fillMaxWidth(), tint = Palette.violet, prominent = true) { engine.tryRiddle() }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton("💡 İpucu", Modifier.weight(1f), tint = Palette.gold, small = true, enabled = !s.hintShown) { s.hintShown = true }
                    GlassButton("🤔 Çözümü göster", Modifier.weight(1f), tint = Palette.cyan, small = true, enabled = !s.solutionShown) {
                        s.solutionShown = true
                    }
                }
                if (s.hintShown) GlassCard(tint = Palette.gold, padding = 14.dp) { Text("💡 " + r.hint, style = Type.body(15.sp)) }
                if (s.solutionShown) GlassCard(tint = Palette.cyan, padding = 14.dp) {
                    Text(r.sol, style = Type.body(15.sp))
                    Text("Şifre: ${r.a}", style = Type.mono(16.sp, FontWeight.Bold).copy(color = Palette.green))
                }
                Text("İpucu ve çözüm ücretsizdir — kapıda öğrenmek serbest!", style = Type.caption)
            }
        }
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun RiddleOpened(engine: GameEngine) {
    val s = engine.riddle ?: return
    val c = s.continent
    Text("🚪", fontSize = 90.sp, modifier = Modifier.padding(top = 20.dp))
    Text("${c.gate.trUpper()} AÇILDI!", style = Type.mono(22.sp, FontWeight.Black).copy(color = c.accentColor), textAlign = TextAlign.Center)
    Text("Tüm şifreleri çözdün ve zindandan kaçtın. Ama kapının ardında biri seni bekliyor…",
        style = Type.body(15.sp, Palette.dim), textAlign = TextAlign.Center)
    GlassCard(tint = Palette.red) {
        Text("SIRADAKİ: BOSS", style = Type.mono(11.sp).copy(color = Palette.red))
        Text("${c.boss.emoji} ${c.boss.name}", style = Type.title(22.sp))
    }
    GlassButton("⚔️ Savaşa gir", Modifier.fillMaxWidth(), tint = Palette.red, prominent = true) {
        engine.startBoss(c, s.nodeIndex + 1)
    }
    GlassButton("🗺️ Yola dön", Modifier.fillMaxWidth()) { engine.openContinent(c, s.nodeIndex + 1) }
}

// ───────────────────────────── Boss

@Composable
fun BossScreen(engine: GameEngine) {
    val b = engine.boss ?: return
    val c = b.continent
    val q = b.question
    val ok = b.answered && b.chosen == q?.q?.a

    // vuruş animasyonu: boss sarsılır ve hasar yazısı yukarı süzülür
    val wobble = remember { Animatable(0f) }
    val float = remember { Animatable(1f) }
    LaunchedEffect(b.hitCount) {
        if (b.hitCount > 0) {
            float.snapTo(0f)
            for (x in listOf(-14f, 12f, -8f, 5f, 0f)) wobble.animateTo(x, tween(50))
            float.animateTo(1f, tween(800))
        }
    }
    val hurt = remember { Animatable(0f) }
    LaunchedEffect(b.hurtCount) {
        if (b.hurtCount > 0) { hurt.snapTo(1f); hurt.animateTo(0f, tween(600)) }
    }
    val bossScale by animateFloatAsState(if (b.hp <= 0) 0.4f else 1f, spring(), label = "boss")

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader("BOSS · ${c.name.trUpper()}", Palette.red, onClose = { engine.openContinent(c, b.nodeIndex) }) {
            GlassButton("🧪 +1 · ${Economy.POTION_PRICE}🪙", tint = Palette.pink, small = true,
                enabled = !b.potionUsed && b.hearts < b.maxHearts) { engine.drinkPotion() }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    c.boss.emoji, fontSize = 96.sp,
                    modifier = Modifier.offset(x = wobble.value.dp).scale(bossScale),
                )
                if (b.hitCount > 0 && float.value < 1f) {
                    Text(
                        (if (b.lastCrit) "💥 KRİTİK! " else "") + "-${b.lastDamage}",
                        style = Type.mono(if (b.lastCrit) 26.sp else 22.sp, FontWeight.Black)
                            .copy(color = if (b.lastCrit) Palette.gold else Palette.red),
                        modifier = Modifier.graphicsLayer {
                            translationY = -140f * float.value
                            alpha = 1f - float.value
                        },
                    )
                }
            }
            Text(c.boss.name, style = Type.title(20.sp))
            GlowBar(b.hp / b.maxHP.toFloat(), Palette.red, height = 14.dp)
            Text("HP ${b.hp} / ${b.maxHP}", style = Type.mono(13.sp, FontWeight.Bold))
            Text(
                (1..b.maxHearts).joinToString("") { if (it <= b.hearts) "❤️" else "🖤" },
                fontSize = 22.sp,
                modifier = Modifier.graphicsLayer { scaleX = 1f + 0.25f * hurt.value; scaleY = 1f + 0.25f * hurt.value },
            )
            Text("“${b.taunt}”", style = Type.body(14.sp, Color.White.copy(alpha = 0.85f)).copy(fontStyle = FontStyle.Italic))
            Text("🔥 Kombo: ${b.combo}", style = Type.mono(12.sp).copy(color = Palette.orange))

            if (q != null) {
                QuestionCard(q.q, Palette.red, q.difficulty)
                Text("// saldırmak için doğru cevabı seç", style = Type.mono(11.sp).copy(color = Palette.red))
                OptionsList(q.choices, q.q.a, b.chosen, b.answered) { engine.bossPick(it) }
                if (b.answered && !ok) {
                    Text("💢 Boss saldırdı! Doğru cevap: ${q.q.a}", style = Type.title(16.sp).copy(color = Palette.red))
                    if (b.solutionShown) SolutionBox(q.q, Palette.red)
                    else GlassButton("🤔 Anlamadım → Çözümü göster", Modifier.fillMaxWidth(), tint = Palette.violet) {
                        engine.bossShowSolution()
                    }
                }
            }
        }
        if (b.answered && !ok) {
            GlassButton(if (b.hearts <= 0) "Devam (canın bitti)" else "Savaşa devam →",
                Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp),
                tint = Palette.red, prominent = true) { engine.bossContinueAfterWrong() }
        } else Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
fun BossResultScreen(engine: GameEngine) {
    val r = engine.bossResult ?: return
    val c = r.continent
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (r.won) {
            Text("👑", fontSize = 86.sp, modifier = Modifier.padding(top = 20.dp))
            Text("ZAFER!", style = Type.mono(34.sp, FontWeight.Black).copy(color = Palette.gold))
            Text("${c.boss.emoji} ${c.boss.name} yenildi!", style = Type.title(22.sp), textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("XP", "+${r.xp}", Palette.gold, Modifier.weight(1f))
                StatTile("Altın", "+${r.coins}", Palette.gold, Modifier.weight(1f))
                StatTile("Can", "${r.heartsLeft}", Palette.pink, Modifier.weight(1f))
            }
            r.certificate?.let { cert ->
                val h = HonorLevel.of(cert.honor)
                GlassCard(tint = h.color) {
                    Text("${h.icon} ${h.title.trUpper()} KAZANDIN", style = Type.mono(13.sp).copy(color = h.color))
                    Text("${c.name} · ${c.shortUnit}", style = Type.title(17.sp))
                    Text("İsabet: %${cert.score} · Kod: ${cert.verifyCode}", style = Type.mono(11.sp).copy(color = Palette.dim))
                    GlassButton("📜 Belgeyi gör / PDF indir", Modifier.fillMaxWidth(), tint = h.color, small = true) {
                        engine.section = Section.CERTIFICATES
                    }
                }
            }
            r.nextContinent?.let { n ->
                GlassCard(tint = n.accentColor) {
                    Text("🔓 YENİ KITA AÇILDI", style = Type.mono(12.sp).copy(color = n.accentColor))
                    Text("${n.emoji} ${n.name}", style = Type.title(22.sp))
                }
                GlassButton("Yeni kıtaya git →", Modifier.fillMaxWidth(), tint = n.accentColor, prominent = true) { engine.openContinent(n) }
            }
            GlassButton("🗺️ Haritaya dön", Modifier.fillMaxWidth()) { engine.openWorld() }
        } else {
            Text("💀", fontSize = 86.sp, modifier = Modifier.padding(top = 20.dp))
            Text("YENİLDİN…", style = Type.mono(30.sp, FontWeight.Black).copy(color = Palette.red))
            Text("${c.boss.name} kazandı ama ilerlemen kaybolmadı. Kalan HP: ${r.hpLeft}",
                style = Type.body(15.sp, Palette.dim), textAlign = TextAlign.Center)
            Text("İpucu: çözümleri oku, Kavram Defteri'ne göz at ve 🧪 Can İksiri ile tekrar dene.", style = Type.caption, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            GlassButton("⚔️ Tekrar savaş", Modifier.fillMaxWidth(), tint = Palette.red, prominent = true) {
                engine.startBoss(c, c.nodes.size - 1)
            }
            GlassButton("🗺️ Yola dön", Modifier.fillMaxWidth()) { engine.openContinent(c) }
        }
    }
}
