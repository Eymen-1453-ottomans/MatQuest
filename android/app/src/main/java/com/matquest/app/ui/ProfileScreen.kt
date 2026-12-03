/*
 * ProfileScreen.kt — MatQuest
 *
 * Profil: isim (belgelere yazılır), akademik unvan merdiveni, istatistikler, sıfırlama.
 */
package com.matquest.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.game.AcademicRank
import com.matquest.app.game.GameEngine
import com.matquest.app.game.Tone

@Composable
fun ProfileScreen(engine: GameEngine) {
    val p = engine.profile
    val (rank, _) = AcademicRank.of(p.xp)
    val total = p.correct + p.wrong
    var name by remember { mutableStateOf(p.name) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Profil", style = Type.title(28.sp))
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🧑‍🎓", fontSize = 44.sp, modifier = Modifier.width(62.dp))
                Column {
                    Text(rank.icon + " " + rank.title, style = Type.title(17.sp))
                    Text("> Lv.${AcademicRank.level(p.xp)} · ${p.xp} XP", style = Type.mono(12.sp).copy(color = Palette.cyan))
                }
            }
            OutlinedTextField(
                name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Adın Soyadın (belgelerde yazar)") }, textStyle = Type.body(17.sp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.cyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f), cursorColor = Palette.cyan),
            )
            GlassButton("Kaydet", Modifier.fillMaxWidth(), tint = Palette.cyan, prominent = true, enabled = name.trim() != p.name) {
                engine.rename(name)
                engine.show("✓ İsim kaydedildi, belgeler yeni isimle güncellendi.", Tone.GOOD)
            }
        }

        SectionLabel("İstatistikler")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Doğru", "${p.correct}", Palette.green, Modifier.weight(1f))
            StatTile("İsabet", "%${if (total == 0) 0 else p.correct * 100 / total}", Palette.cyan, Modifier.weight(1f))
            StatTile("En iyi seri", "${p.bestCombo}", Palette.orange, Modifier.weight(1f))
            StatTile("Gün serisi", "${p.bestStreak}", Palette.orange, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Bölüm", "${p.levelsDone}", Palette.gold, Modifier.weight(1f))
            StatTile("Hatasız", "${p.perfectLevels}", Palette.gold, Modifier.weight(1f))
            StatTile("Boss", "${p.bossesDefeated}", Palette.red, Modifier.weight(1f))
            StatTile("Altın", "${p.coinsEarned}", Palette.gold, Modifier.weight(1f))
        }

        SectionLabel("Akademik unvanlar (XP ile)")
        GlassCard {
            AcademicRank.all.forEach { a ->
                val reached = p.xp >= a.minXP
                Row(Modifier.alpha(if (reached) 1f else 0.5f), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.icon, fontSize = 20.sp, modifier = Modifier.width(34.dp))
                    Text(a.title, style = Type.body(15.sp).copy(fontWeight = if (a == rank) FontWeight.Bold else FontWeight.Normal),
                        modifier = Modifier.weight(1f))
                    Text("${a.minXP} XP", style = Type.mono(11.sp).copy(color = Palette.dim))
                    if (reached) Text("  ✓", style = Type.title(14.sp).copy(color = Palette.green))
                }
            }
        }

        SectionLabel("Uygulama hakkında", Palette.violet)
        GlassCard {
            Text("MatQuest · 10. sınıf matematik (Maarif Modeli). ${engine.store.continents.size} kıta, " +
                "${engine.store.totalLevels} bölüm, ${engine.store.questionCount} adım adım çözümlü soru. " +
                "Tüm ilerleme bu cihazda saklanır; internet gerekmez.", style = Type.body(13.sp, Palette.dim))
        }

        SectionLabel("Tehlikeli bölge", Palette.red)
        GlassButton("🗑️ Tüm ilerlemeyi sıfırla", Modifier.fillMaxWidth(), tint = Palette.red) { confirmReset = true }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Her şey silinsin mi?") },
            text = { Text("Tüm ilerleme, altın, belgeler ve Kavram Defteri silinir. Bu geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; engine.resetAll(); name = "" }) {
                    Text("Evet, sıfırla", color = Palette.red)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Vazgeç") } },
        )
    }
}
