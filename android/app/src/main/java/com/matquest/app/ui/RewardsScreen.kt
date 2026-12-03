/*
 * RewardsScreen.kt — MatQuest
 *
 * Ödüller & Görevler: günlük seri, cüzdan ve unvan, 7 günlük giriş ödülü takvimi, altın
 * mağazası, her gün yenilenen günlük görevler, kalıcı görevler ve günlük ödül penceresi.
 */
package com.matquest.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.matquest.app.game.AcademicRank
import com.matquest.app.game.Economy
import com.matquest.app.game.GameEngine
import com.matquest.app.game.Quest
import com.matquest.app.game.Quests

@Composable
fun RewardsScreen(engine: GameEngine) {
    val claimed = engine.claimedQuestIDs
    val quests = engine.allQuests.sortedBy { q ->
        when {
            q.id in claimed -> 2
            engine.value(q) >= q.goal -> 0
            else -> 1
        }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Ödüller & Görevler", style = Type.title(28.sp)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StreakCard(engine, Modifier.weight(1f))
                WalletCard(engine, Modifier.weight(1f))
            }
        }
        item { RewardCalendar(engine) }
        item { ShopCard(engine) }
        item { SectionLabel("Bugünün görevleri · her gün yenilenir", Palette.gold) }
        items(Quests.daily, key = { it.id }) { q ->
            QuestRow(q.icon, q.title, engine.value(q), q.goal, "+${q.coins} 🪙", q.id in engine.profile.dailyClaimed) { engine.claim(q) }
        }
        item { SectionLabel("Görevler") }
        items(quests, key = { it.id }) { q: Quest ->
            QuestRow(q.icon, q.title, engine.value(q), q.goal, "+${q.xp} XP · +${q.coins} 🪙", q.id in claimed) { engine.claim(q) }
        }
    }
}

@Composable
private fun QuestRow(icon: String, title: String, value: Int, goal: Int, reward: String, claimed: Boolean, onClaim: () -> Unit) {
    val ready = value >= goal && !claimed
    Row(
        Modifier.fillMaxWidth().alpha(if (claimed) 0.55f else 1f).glass(if (ready) Palette.gold else null, 18.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 26.sp, modifier = Modifier.width(42.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = Type.title(14.sp))
            GlowBar(value / goal.coerceAtLeast(1).toFloat(), if (value >= goal) Palette.green else Palette.violet, height = 6.dp)
            Text("${minOf(value, goal)}/$goal", style = Type.mono(11.sp).copy(color = Palette.dim))
        }
        Spacer(Modifier.width(10.dp))
        when {
            claimed -> Text("✓ Alındı", style = Type.mono(12.sp).copy(color = Palette.green))
            ready -> GlassButton("Al", tint = Palette.gold, prominent = true, small = true, onClick = onClaim)
            else -> Text(reward, style = Type.mono(11.sp).copy(color = Palette.gold.copy(alpha = 0.85f)), textAlign = TextAlign.End,
                modifier = Modifier.width(96.dp))
        }
    }
}

@Composable
private fun StreakCard(engine: GameEngine, modifier: Modifier) {
    val p = engine.profile
    val today = p.lastActiveDay == GameEngine.day()
    Column(modifier.glass(Palette.orange, 22.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("🔥", fontSize = 34.sp)
        Text("${p.streak} günlük seri", style = Type.title(18.sp))
        Text("En uzun: ${p.bestStreak} · 🧊 ${p.streakFreezes}", style = Type.caption)
        Text(if (today) "Bugün çalıştın ✓" else "Seriyi korumak için bugün 1 soru çöz!",
            style = Type.body(12.sp, if (today) Palette.green else Palette.orange))
    }
}

@Composable
private fun WalletCard(engine: GameEngine, modifier: Modifier) {
    val p = engine.profile
    val (rank, next) = AcademicRank.of(p.xp)
    Column(modifier.glass(Palette.gold, 22.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("⚡ ${p.xp} XP", style = Type.title(18.sp).copy(color = Palette.gold))
        Text("🪙 ${p.coins} altın", style = Type.title(18.sp).copy(color = Palette.gold))
        Text("${rank.icon} ${rank.title}", style = Type.title(13.sp))
        next?.let { Text("Sonraki: ${it.title} (${it.minXP - p.xp} XP)", style = Type.caption) }
    }
}

/** 7 günlük ödül takvimi */
@Composable
fun RewardCalendar(engine: GameEngine) {
    val today = engine.todaysRewardIndex
    val can = engine.canClaimDailyReward
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎁 Günlük Giriş Ödülü", style = Type.title(16.sp), modifier = Modifier.weight(1f))
            if (can) GlassButton("Aç", tint = Palette.gold, prominent = true, small = true) { engine.showDailyReward = true }
            else Text("Yarın yeni kutu ✨", style = Type.caption)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Economy.dailyRewards.forEachIndexed { i, r ->
                val claimedDay = (!can && i <= engine.profile.rewardCycleDay) || (can && i < today)
                val isToday = can && i == today
                Column(
                    Modifier.weight(1f).scale(if (isToday) 1.06f else 1f)
                        .glass(if (isToday) Palette.gold else if (claimedDay) Palette.green else null, 14.dp)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("G${i + 1}", style = Type.mono(9.sp).copy(color = Palette.dim))
                    Text(if (i == 6) "🎁" else if (claimedDay) "✅" else "🪙", fontSize = 20.sp)
                    Text("${r.coins}", style = Type.mono(11.sp).copy(color = Palette.gold))
                }
            }
        }
        Text("Her gün gir, kutunu aç; 7. gün büyük sandık! Bir gün kaçırırsan takvim 1. güne döner.", style = Type.caption)
    }
}

@Composable
private fun ShopCard(engine: GameEngine) {
    GlassCard(tint = Palette.cyan) {
        Text("🛒 Altın Mağazası", style = Type.title(16.sp))
        Text("Altını soru çözerek, bölüm bitirerek, şifre kırarak ve boss yenerek kazanırsın. Yanlıştan sonra çözüm her zaman ÜCRETSİZDİR.",
            style = Type.caption)
        InfoRow("💡", "İpucu", "Soruda küçük bir yönlendirme") { ShopPrice("${Economy.HINT_PRICE} 🪙") }
        InfoRow("🧭", "Adım Adım Rehber", "Cevaplamadan önce çözüm yolu (son adım hariç). XP yarıya iner.") { ShopPrice("${Economy.GUIDE_PRICE} 🪙") }
        InfoRow("🧪", "Can İksiri", "Boss savaşında +1 can (savaş başına 1)") { ShopPrice("${Economy.POTION_PRICE} 🪙") }
        InfoRow("🧊", "Seri Koruyucu", "Bir gün kaçırırsan serin bozulmaz (en fazla 2)") {
            GlassButton("${Economy.FREEZE_PRICE} 🪙", tint = Palette.cyan, small = true) { engine.buyStreakFreeze() }
        }
        Text("İpucu, rehber ve iksir soruların / savaşın içinde satın alınır.", style = Type.caption)
    }
}

@Composable
private fun ShopPrice(text: String) = Text(text, style = Type.mono(12.sp).copy(color = Palette.gold))

/** Uygulama açılınca çıkan günlük ödül penceresi */
@Composable
fun DailyRewardDialog(engine: GameEngine, onDismiss: () -> Unit) {
    var opened by remember { mutableStateOf(false) }
    var shownIndex by remember { mutableStateOf<Int?>(null) }
    val i = shownIndex ?: engine.todaysRewardIndex
    val r = Economy.dailyRewards[i]
    val pop by animateFloatAsState(if (opened) 1f else 0f, spring(dampingRatio = 0.4f), label = "pop")

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().glass(Palette.gold, 30.dp).background(Color(0xCC120F2E)).padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("GÜNLÜK ÖDÜL · GÜN ${i + 1}/7", style = Type.mono(12.sp).copy(color = Palette.gold))
            Text(
                if (opened) "🪙" else if (i == 6) "🎁" else "📦",
                fontSize = 86.sp,
                modifier = Modifier.scale(1f + 0.25f * pop).rotate(8f * pop),
            )
            Text(
                if (opened) "+${r.coins} altın" + (if (r.xp > 0) " · +${r.xp} XP" else "") else "Bugünün kutusu seni bekliyor!",
                style = Type.title(22.sp), textAlign = TextAlign.Center,
            )
            Text("🔥 Seri: ${engine.profile.streak} gün — bugün bir soru çözerek devam ettir.",
                style = Type.body(13.sp, Palette.dim), textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            if (opened) {
                GlassButton("Maceraya devam →", Modifier.fillMaxWidth(), tint = Palette.gold, prominent = true, onClick = onDismiss)
            } else {
                GlassButton("Kutuyu aç", Modifier.fillMaxWidth(), tint = Palette.gold, prominent = true) {
                    shownIndex = i
                    opened = true
                    engine.claimDailyReward()
                }
                GlassButton("Sonra", Modifier.fillMaxWidth(), small = true, onClick = onDismiss)
            }
        }
    }
}
