/*
 * MapScreens.kt — MatQuest
 *
 * Dünya haritası (kıta kartları + günlük hedef) ve kıta yolu (Duolingo tarzı zikzak düğümler:
 * Ders → Temel/Usta bölümler → Karışık Tekrar → Şifreli Kapı → Boss).
 */
package com.matquest.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.data.Continent
import com.matquest.app.data.NodeKind
import com.matquest.app.data.PathNode
import com.matquest.app.data.Tier
import com.matquest.app.data.accuracy
import com.matquest.app.game.Economy
import com.matquest.app.game.GameEngine
import com.matquest.app.game.HonorLevel
import com.matquest.app.game.Section
import kotlin.math.sin

@Composable
fun WorldMapScreen(engine: GameEngine) {
    val p = engine.profile
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(if (p.name.isBlank()) "Hoş geldin, gezgin!" else "Hoş geldin, ${p.name}!", style = Type.title(26.sp))
                Text("> 10. sınıf matematiği · seviye seviye · sıfırdan", style = Type.mono(12.sp).copy(color = Palette.cyan))
            }
        }
        item { DailyGoalCard(engine) }
        item { SectionLabel("Kıtalar · Maarif Modeli 10. sınıf") }
        items(engine.store.continents, key = { it.id }) { c -> ContinentCard(engine, c) }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun DailyGoalCard(engine: GameEngine) {
    val p = engine.profile
    val d = p.dailySolved
    val ok = d >= Economy.DAILY_GOAL
    GlassCard(tint = if (ok) Palette.green else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎯", fontSize = 30.sp, modifier = Modifier.width(46.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Günlük hedef", style = Type.title(16.sp))
                GlowBar(d / Economy.DAILY_GOAL.toFloat(), if (ok) Palette.green else Palette.violet)
                Text("${minOf(d, Economy.DAILY_GOAL)}/${Economy.DAILY_GOAL} soru" + if (ok) " ✓" else "", style = Type.mono(11.sp).copy(color = Palette.dim))
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🔥", fontSize = 24.sp)
                Text("${p.streak} gün", style = Type.mono(12.sp).copy(color = Palette.orange))
            }
        }
        if (engine.canClaimDailyReward) {
            GlassButton("🎁 Günlük ödülünü aç", tint = Palette.gold, prominent = true, small = true) { engine.showDailyReward = true }
        }
    }
}

@Composable
private fun ContinentCard(engine: GameEngine, c: Continent) {
    val unlocked = engine.isUnlocked(c)
    val p = engine.progress(c.id)
    val total = c.nodes.size
    val cert = engine.certificate(c.id)
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (unlocked) 1f else 0.55f)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(c.palette.map { it.copy(alpha = 0.55f) }))
            .glass(if (p.bossDefeated) Palette.gold else null, 26.dp)
            .pressable { engine.openContinent(c) }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(58.dp).clip(CircleShape).background(c.palette.getOrElse(1) { Color.Gray }.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) { Text(if (unlocked) c.emoji else "🔒", fontSize = 30.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("KITA %02d".format(c.no), style = Type.mono(11.sp).copy(color = c.accentColor))
                    cert?.let { val h = HonorLevel.of(it.honor); Pill(h.icon + " " + h.title.substringBefore(" "), h.color) }
                }
                Text(c.name, style = Type.title(20.sp))
                Text(c.unit, style = Type.body(13.sp, Palette.dim), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(
                when {
                    !unlocked -> "🔒"
                    p.bossDefeated -> "👑"
                    else -> "${p.completedNodes}/$total"
                },
                style = Type.mono(14.sp).copy(color = c.accentColor),
            )
        }
        GlowBar(p.completedNodes / total.toFloat(), c.accentColor, height = 8.dp)
        if (p.correct + p.wrong > 0) {
            Text("İsabet %${p.accuracy} · Boss: ${c.boss.emoji} ${c.boss.name}", style = Type.caption)
        }
    }
}

// ───────────────────────────── Kıta yolu

@Composable
fun ContinentPathScreen(engine: GameEngine, c: Continent, highlight: Int?) {
    val p = engine.progress(c.id)
    val nodes = c.nodes
    val done = p.completedNodes
    val state = rememberLazyListState()
    val focus = (highlight ?: done).coerceIn(0, nodes.lastIndex)
    LaunchedEffect(c.id, focus) { state.animateScrollToItem((focus + 1).coerceAtMost(nodes.size), -300) }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            ScreenHeader("${c.emoji} ${c.name} · ${c.shortUnit}", c.accentColor, onClose = { engine.openWorld() }) {
                if (p.bossDefeated) GlassButton("📜 Belge", tint = Palette.gold, small = true) { engine.section = Section.CERTIFICATES }
            }
        }
        LazyColumn(state = state, contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                GlassCard(Modifier.padding(16.dp), tint = c.accentColor) {
                    Text(c.story, style = Type.body(14.sp))
                    GlowBar(done / nodes.size.toFloat(), c.accentColor, height = 8.dp)
                    Text("$done/${nodes.size} adım · İsabet %${p.accuracy}", style = Type.mono(11.sp).copy(color = Palette.dim))
                }
            }
            itemsIndexed(nodes, key = { _, n -> n.index }) { i, node ->
                val stars = p.stars.getOrElse(i) { 0 }
                PathNodeRow(c, node, done, stars, highlight == i) { engine.tap(c, node) }
            }
        }
    }
}

@Composable
private fun PathNodeRow(c: Continent, node: PathNode, done: Int, stars: Int, highlighted: Boolean, onTap: () -> Unit) {
    val finished = node.index < done
    val current = node.index == done
    val locked = node.index > done
    // zikzak: düğümler sinüs eğrisi üzerinde sağa-sola kayar
    val shift = (sin(node.index * 0.9) * 95).dp
    val pulse = rememberInfiniteTransition(label = "pulse")
    val s by pulse.animateFloat(1f, if (current) 1.08f else 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s")
    val big = node.kind == NodeKind.BOSS
    val size = if (big) 92.dp else 72.dp
    val color = when (node.kind) {
        NodeKind.BOSS -> Palette.red
        NodeKind.RIDDLE -> Palette.violet
        NodeKind.LESSON -> Palette.cyan
        NodeKind.REVIEW -> Palette.orange
        NodeKind.LEVEL -> if (node.tier == Tier.MASTER) Palette.pink else c.accentColor
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .offset(x = shift)
                .scale(s)
                .size(size)
                .alpha(if (locked) 0.45f else 1f)
                .then(
                    if (current || highlighted) Modifier.border(3.dp, color, CircleShape) else Modifier
                )
                .glass(if (locked) null else color, size / 2)
                .pressable(onClick = onTap),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                when {
                    locked -> "🔒"
                    finished && node.kind == NodeKind.LEVEL -> "✓"
                    else -> node.icon
                },
                fontSize = if (big) 40.sp else if (node.icon.length <= 2 && node.icon.first().isDigit()) 24.sp else 30.sp,
                style = Type.title(24.sp),
            )
        }
        Column(Modifier.offset(x = shift).width(220.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (node.kind == NodeKind.LEVEL && stars > 0) {
                Text("★".repeat(stars) + "☆".repeat(3 - stars), style = Type.title(14.sp).copy(color = Palette.gold))
            }
            Text(
                node.title,
                style = Type.body(13.sp, if (locked) Palette.dim else Color.White),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (current) Pill(if (node.kind == NodeKind.BOSS) "SAVAŞ!" else "SIRADAKİ", color)
        }
    }
}
