/*
 * RootScreen.kt — MatQuest
 *
 * Ana iskelet: hareketli sıvı arka plan, üstte cüzdan, ortada etkin ekran, altta cam sekme
 * çubuğu (Harita · Defter · Ödüller · Belgeler · Profil). Oyun ekranlarında (ders, bölüm,
 * şifre, boss) sekme çubuğu gizlenir ki odak soruda kalsın.
 */
package com.matquest.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.R
import com.matquest.app.game.GameEngine
import com.matquest.app.game.Screen
import com.matquest.app.game.Section
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(error: String?) {
    Box(Modifier.fillMaxSize()) {
        LiquidBackground(Palette.home)
        Column(
            Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(painterResource(R.mipmap.ic_launcher), null, Modifier.size(110.dp).clip(CircleShape))
            Text("MATQUEST", style = Type.mono(28.sp, androidx.compose.ui.text.font.FontWeight.Black))
            Text("> 10. sınıf matematik · Maarif Modeli", style = Type.mono(13.sp).copy(color = Palette.cyan))
            if (error == null) CircularProgressIndicator(color = Palette.cyan)
            else Text("Yükleme hatası: $error", style = Type.body(14.sp, Palette.red), textAlign = TextAlign.Center)
        }
    }
}

private val Screen.isPlay: Boolean
    get() = this is Screen.Lesson || this is Screen.Quiz || this is Screen.Riddle || this is Screen.Boss

@Composable
fun RootScreen(engine: GameEngine, onExit: () -> Unit) {
    val screen = engine.screen
    val section = engine.section

    BackHandler { if (!engine.back()) onExit() }

    // Arka plan rengi: haritada ana tema, kıtadayken kıtanın renkleri, boss'ta kırmızı
    val bg = when {
        section != Section.MAP -> Palette.home
        screen is Screen.Boss || screen is Screen.BossResult -> Palette.bossBg
        else -> currentContinent(engine)?.palette ?: Palette.home
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        LiquidBackground(bg)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val play = section == Section.MAP && screen.isPlay
            if (!play) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("MATQUEST", style = Type.mono(16.sp, androidx.compose.ui.text.font.FontWeight.Black), modifier = Modifier.weight(1f))
                    WalletBar(engine)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = section to screen,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screen",
                ) { (sec, scr) ->
                    when (sec) {
                        Section.MAP -> MapSection(engine, scr)
                        Section.NOTEBOOK -> NotebookScreen(engine)
                        Section.REWARDS -> RewardsScreen(engine)
                        Section.CERTIFICATES -> CertificatesScreen(engine)
                        Section.PROFILE -> ProfileScreen(engine)
                    }
                }
            }
            if (!play) TabBar(engine)
            else Spacer(Modifier.navigationBarsPadding())
        }

        // Bildirim
        val toast = engine.toast
        LaunchedEffect(toast?.id) {
            if (toast != null) { delay(2600); if (engine.toast?.id == toast.id) engine.toast = null }
        }
        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp),
        ) {
            toast?.let { ToastView(it.text, it.tone.color()) }
        }

        if (engine.showDailyReward) DailyRewardDialog(engine) { engine.showDailyReward = false }
    }
}

@Composable
private fun MapSection(engine: GameEngine, screen: Screen) {
    when (screen) {
        is Screen.World -> WorldMapScreen(engine)
        is Screen.ContinentPath -> engine.store.continent(screen.id)?.let { ContinentPathScreen(engine, it, screen.highlight) }
        is Screen.Lesson -> LessonScreen(engine)
        is Screen.Quiz -> QuizScreen(engine)
        is Screen.QuizResult -> QuizResultScreen(engine)
        is Screen.Riddle -> RiddleScreen(engine)
        is Screen.Boss -> BossScreen(engine)
        is Screen.BossResult -> BossResultScreen(engine)
    }
}

private fun currentContinent(engine: GameEngine) = when (val s = engine.screen) {
    is Screen.ContinentPath -> engine.store.continent(s.id)
    is Screen.Lesson -> engine.lesson?.continent
    is Screen.Quiz -> engine.quiz?.continent
    is Screen.QuizResult -> engine.quizResult?.continent
    is Screen.Riddle -> engine.riddle?.continent
    else -> null
}

@Composable
private fun TabBar(engine: GameEngine) {
    val badge = engine.claimableCount
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .glass(null, 30.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        Section.entries.forEach { s ->
            val selected = engine.section == s
            Box(
                Modifier
                    .weight(1f)
                    .then(if (selected) Modifier.glass(Palette.cyan, 24.dp) else Modifier)
                    .pressable {
                        if (s == Section.MAP && engine.section == Section.MAP) engine.openWorld()
                        engine.section = s
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.icon, fontSize = 20.sp)
                    Text(
                        s.title,
                        style = Type.mono(10.sp).copy(color = if (selected) Palette.cyan else Palette.dim),
                        maxLines = 1,
                    )
                }
                if (s == Section.REWARDS && badge > 0) {
                    Text(
                        "$badge",
                        style = Type.mono(10.sp).copy(color = Color.Black),
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 6.dp)
                            .clip(CircleShape).background(Palette.gold).padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(0.dp))
}
