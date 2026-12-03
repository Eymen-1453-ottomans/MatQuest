/*
 * GameEngine.kt — MatQuest
 *
 * Uygulamanın beyni: tüm oyun kuralları burada. Ekranlar (Compose) yalnızca çizer ve kullanıcı
 * hareketini motora iletir. Motor Android'e bağımlı değildir; kayıtları Persistence arayüzüyle
 * gönderir, Compose'un gözlemlenebilir durumunu (mutableStateOf) kullanır.
 *
 * Akış: Dünya Haritası → Kıta yolu → [Ders → Bölümler (Temel/Usta) → Tekrar → Şifreli Kapı → Boss]
 *       Boss yenilince: Kazanım Belgesi (Teşekkür/Takdir) + sonraki kıtanın kilidi açılır.
 *
 * Gözlem düzeni: kalıcı veriler (profil, ilerleme, defter, belgeler) sade nesnelerdir; her
 * değişiklikten sonra save() → `tick` artar. Bu verileri okuyan her erişimci `tick`i de okur,
 * böylece Compose ilgili ekranları yeniden çizer.
 */
package com.matquest.app.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.matquest.app.data.ClaimedQuest
import com.matquest.app.data.ConceptCard
import com.matquest.app.data.ContentStore
import com.matquest.app.data.Continent
import com.matquest.app.data.ContinentProgress
import com.matquest.app.data.EarnedCertificate
import com.matquest.app.data.LearnedConcept
import com.matquest.app.data.LiveQuestion
import com.matquest.app.data.NodeKind
import com.matquest.app.data.PathNode
import com.matquest.app.data.Persistence
import com.matquest.app.data.PlayerProfile
import com.matquest.app.data.Ramp
import com.matquest.app.data.Riddle
import com.matquest.app.data.Snapshot
import com.matquest.app.data.SolvedExample
import com.matquest.app.data.Tier
import com.matquest.app.data.accuracy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

// ───────────────────────────── Yönlendirme

enum class Section(val title: String, val icon: String) {
    MAP("Harita", "🗺️"),
    NOTEBOOK("Defter", "📓"),
    REWARDS("Ödüller", "🎁"),
    CERTIFICATES("Belgeler", "📜"),
    PROFILE("Profil", "👤"),
}

sealed interface Screen {
    data object World : Screen
    data class ContinentPath(val id: String, val highlight: Int? = null) : Screen
    data object Lesson : Screen
    data object Quiz : Screen
    data object QuizResult : Screen
    data object Riddle : Screen
    data object Boss : Screen
    data object BossResult : Screen
}

enum class Tone { NEUTRAL, GOOD, BAD, GOLD, COOL, WARN, PINK }

data class Toast(val text: String, val tone: Tone = Tone.NEUTRAL, val id: Long = System.nanoTime())

// ───────────────────────────── Oturumlar

class LessonSession(val continent: Continent, val nodeIndex: Int) {
    var index by mutableIntStateOf(0)
}

class QuizSession(val continent: Continent, val node: PathNode, val title: String, queue: List<LiveQuestion>) {
    var queue by mutableStateOf(queue)
    val total = queue.size
    var done by mutableIntStateOf(0)
    var mistakes by mutableIntStateOf(0)
    var combo by mutableIntStateOf(0)
    var xp by mutableIntStateOf(0)
    var coins by mutableIntStateOf(0)
    // Mevcut soru
    var answered by mutableStateOf(false)
    var chosen by mutableStateOf<String?>(null)
    var hintShown by mutableStateOf(false)
    var guideShown by mutableStateOf(false)       // 🧭 parayla açılan rehber (cevaptan önce)
    var solutionShown by mutableStateOf(false)    // yanlıştan sonra ücretsiz çözüm
    var lastGain by mutableIntStateOf(0)
    /** Temel bölümlerin başında gösterilen çözümlü örnek */
    var workedExample by mutableStateOf<LiveQuestion?>(null)

    val current: LiveQuestion? get() = queue.firstOrNull()
    val progress: Float get() = if (total == 0) 0f else done.toFloat() / total
}

data class QuizResult(
    val continent: Continent, val node: PathNode, val title: String,
    val stars: Int, val accuracy: Int, val mistakes: Int, val xp: Int, val coins: Int,
    val perfect: Boolean, val unlocked: PathNode?,
)

class RiddleSession(val continent: Continent, val nodeIndex: Int) {
    var step by mutableIntStateOf(0)
    var input by mutableStateOf("")
    var hintShown by mutableStateOf(false)
    var solutionShown by mutableStateOf(false)
    var wrongShake by mutableIntStateOf(0)
    var opened by mutableStateOf(false)
    val riddle: Riddle? get() = continent.riddles.getOrNull(step)
}

class BossSession(val continent: Continent, val nodeIndex: Int, val gens: List<String>) {
    val maxHP = if (continent.isFinal) Economy.FINAL_BOSS_HP else Economy.BOSS_HP
    var hp by mutableIntStateOf(maxHP)
    val maxHearts = if (continent.isFinal) Economy.FINAL_BOSS_HEARTS else Economy.BOSS_HEARTS
    var hearts by mutableIntStateOf(maxHearts)
    var combo by mutableIntStateOf(0)
    var question by mutableStateOf<LiveQuestion?>(null)
    var answered by mutableStateOf(false)
    var chosen by mutableStateOf<String?>(null)
    var solutionShown by mutableStateOf(false)
    var potionUsed by mutableStateOf(false)
    // animasyon tetikleyicileri
    var hitCount by mutableIntStateOf(0)
    var hurtCount by mutableIntStateOf(0)
    var lastDamage by mutableIntStateOf(0)
    var lastCrit by mutableStateOf(false)
    var taunt by mutableStateOf(continent.boss.taunt)
    val used = mutableSetOf<String>()
}

data class BossResult(
    val continent: Continent, val won: Boolean, val firstWin: Boolean,
    val xp: Int, val coins: Int, val heartsLeft: Int, val hpLeft: Int,
    val certificate: EarnedCertificate?, val nextContinent: Continent?,
)

// ───────────────────────────── Motor

class GameEngine(
    val store: ContentStore,
    snapshot: Snapshot,
    private val db: Persistence,
    private val scope: CoroutineScope,
    private val random: Random = Random.Default,
) {
    // Kalıcı veriler (bellekteki kopya) — okuma her zaman `tick` üzerinden gözlenir.
    private var tick by mutableIntStateOf(0)
    private fun <T> observed(v: T): T { if (tick < 0) error("tick"); return v }

    private var _profile: PlayerProfile = snapshot.profile ?: PlayerProfile()
    private val _progress = snapshot.progress.associateBy { it.continentID }.toMutableMap()
    private val _learned = snapshot.concepts.map { it.conceptID }.toMutableSet()
    private val _examples = snapshot.examples.sortedByDescending { it.savedAt }.toMutableList()
    private val _certs = snapshot.certificates.associateBy { it.continentID }.toMutableMap()
    private val _claimed = snapshot.quests.map { it.questID }.toMutableSet()

    val profile: PlayerProfile get() = observed(_profile)
    val learnedConceptIDs: Set<String> get() = observed(_learned)
    val examples: List<SolvedExample> get() = observed(_examples)
    val certificates: List<EarnedCertificate> get() = observed(_certs.values.toList())
    val claimedQuestIDs: Set<String> get() = observed(_claimed)
    val allQuests: List<Quest> by lazy { Quests.all(store) }

    // Gezinme ve oturumlar
    var section by mutableStateOf(Section.MAP)
    var screen by mutableStateOf<Screen>(Screen.World)
    var toast by mutableStateOf<Toast?>(null)
    var lesson by mutableStateOf<LessonSession?>(null)
    var quiz by mutableStateOf<QuizSession?>(null)
    var quizResult by mutableStateOf<QuizResult?>(null)
    var riddle by mutableStateOf<RiddleSession?>(null)
    var boss by mutableStateOf<BossSession?>(null)
    var bossResult by mutableStateOf<BossResult?>(null)
    /** Uygulama açılınca günlük ödül penceresi bir kez gösterilir. */
    var showDailyReward by mutableStateOf(false)

    init {
        store.continents.forEach { progress(it.id) }   // her kıtanın ilerleme kaydı baştan var
        rollDay()
        showDailyReward = canClaimDailyReward
        save()
    }

    fun save() {
        tick++
        db.saveProfile(_profile.copy())
        db.saveProgress(_progress.values.map { it.copy() })
    }

    fun show(text: String, tone: Tone = Tone.NEUTRAL) { toast = Toast(text, tone) }

    // ── Ekonomi

    fun earn(xp: Int = 0, coins: Int = 0) {
        _profile.xp += xp
        _profile.coins += coins
        _profile.coinsEarned += coins
    }

    /** Altın harca; yetmiyorsa uyarır ve false döner. */
    fun spend(amount: Int, what: String): Boolean {
        if (_profile.coins < amount) {
            show("🪙 Yetersiz altın! $what için $amount altın gerekiyor. Soru çözerek altın kazan.", Tone.WARN)
            return false
        }
        _profile.coins -= amount
        save()
        return true
    }

    // ── Gün / seri / günlük ödül

    companion object {
        fun day(offset: Long = 0): String = LocalDate.now().plusDays(offset).toString()   // yyyy-MM-dd
    }

    /** Gün değiştiyse günlük sayaçları sıfırla; seri kaçtıysa (koruyucu yoksa) sıfırla. */
    fun rollDay() {
        val p = _profile
        val today = day()
        if (p.dailyDate != today) {
            p.dailyDate = today
            p.dailySolved = 0
            p.dailyLevels = 0
            p.dailyBestCombo = 0
            p.dailyClaimed = emptyList()
        }
        val last = p.lastActiveDay
        if (last.isNotEmpty() && last != today && last != day(-1)) {
            if (p.streakFreezes > 0 && last == day(-2)) {
                p.streakFreezes -= 1
                p.lastActiveDay = day(-1)               // kaçan gün koruyucuyla kapatıldı
                show("🧊 Seri Koruyucu kullanıldı, serin bozulmadı!", Tone.COOL)
            } else {
                p.streak = 0
            }
        }
    }

    /** Bugünün ilk sorusu çözülünce seri bir artar. */
    private fun markActive() {
        rollDay()
        val p = _profile
        val today = day()
        if (p.lastActiveDay == today) return
        p.streak = if (p.lastActiveDay == day(-1)) p.streak + 1 else 1
        p.bestStreak = maxOf(p.bestStreak, p.streak)
        p.lastActiveDay = today
        show("🔥 Seri: ${p.streak} gün!", Tone.WARN)
    }

    val canClaimDailyReward: Boolean get() = profile.lastRewardDay != day()

    /** Bugün açılacak kutunun takvim günü (0…6) */
    val todaysRewardIndex: Int
        get() = if (profile.lastRewardDay == day(-1)) (profile.rewardCycleDay + 1) % 7 else 0

    fun claimDailyReward() {
        if (!canClaimDailyReward) return
        val i = todaysRewardIndex
        val r = Economy.dailyRewards[i]
        _profile.rewardCycleDay = i
        _profile.lastRewardDay = day()
        earn(r.xp, r.coins)
        save()
        show("🎁 Günlük ödül: +${r.coins} altın" + (if (r.xp > 0) " · +${r.xp} XP" else ""), Tone.GOLD)
    }

    fun buyStreakFreeze() {
        if (_profile.streakFreezes >= 2) { show("🧊 En fazla 2 Seri Koruyucu taşıyabilirsin."); return }
        if (spend(Economy.FREEZE_PRICE, "Seri Koruyucu")) {
            _profile.streakFreezes += 1
            save()
            show("🧊 Seri Koruyucu alındı.", Tone.COOL)
        }
    }

    // ── İlerleme sorguları

    fun progress(cid: String): ContinentProgress = observed(_progress.getOrPut(cid) { ContinentProgress(cid) })

    fun isUnlocked(c: Continent): Boolean {
        if (c.no <= 1) return true                          // Hazırlık ve 1. tema baştan açık
        val prev = store.continents.firstOrNull { it.no == c.no - 1 } ?: return true
        return progress(prev.id).bossDefeated
    }

    fun certificate(cid: String): EarnedCertificate? = observed(_certs[cid])

    // ── Gezinme

    fun openWorld() { section = Section.MAP; screen = Screen.World; clearSessions() }

    fun openContinent(c: Continent, highlight: Int? = null) {
        if (!isUnlocked(c)) { show("🔒 Önce önceki kıtanın bossunu yenmelisin!"); return }
        clearSessions()
        section = Section.MAP
        screen = Screen.ContinentPath(c.id, highlight)
    }

    private fun clearSessions() { lesson = null; quiz = null; riddle = null; boss = null }

    /** Geri tuşu: oyun ekranlarından bir üst seviyeye döner. false → uygulama kapanabilir. */
    fun back(): Boolean {
        when (screen) {
            is Screen.World -> return if (section != Section.MAP) { section = Section.MAP; true } else false
            is Screen.ContinentPath -> openWorld()
            is Screen.Lesson -> lesson?.let { openContinent(it.continent, it.nodeIndex) } ?: openWorld()
            is Screen.Quiz -> quiz?.let { openContinent(it.continent, it.node.index) } ?: openWorld()
            is Screen.QuizResult -> quizResult?.let { openContinent(it.continent, it.node.index + 1) } ?: openWorld()
            is Screen.Riddle -> riddle?.let { openContinent(it.continent, it.nodeIndex) } ?: openWorld()
            is Screen.Boss -> boss?.let { openContinent(it.continent, it.nodeIndex) } ?: openWorld()
            is Screen.BossResult -> bossResult?.let { openContinent(it.continent) } ?: openWorld()
        }
        return true
    }

    fun tap(c: Continent, node: PathNode) {
        if (node.index > progress(c.id).completedNodes) { show("🔒 Bu bölüm kilitli. Önce sıradakini bitir!"); return }
        when (node.kind) {
            NodeKind.LESSON -> { lesson = LessonSession(c, node.index); screen = Screen.Lesson }
            NodeKind.LEVEL, NodeKind.REVIEW -> startQuiz(c, node)
            NodeKind.RIDDLE -> { riddle = RiddleSession(c, node.index); screen = Screen.Riddle }
            NodeKind.BOSS -> startBoss(c, node.index)
        }
    }

    /** Düğümü tamamla; sıradaki ilk kez açıldıysa true. */
    private fun complete(cid: String, node: Int): Boolean {
        val p = progress(cid)
        val first = node == p.completedNodes
        if (first) p.completedNodes = node + 1
        save()
        return first
    }

    // ── Ders

    /** Kavram kartı ekranda görüldüğü an deftere eklenir. */
    fun learn(card: ConceptCard, c: Continent) {
        if (!_learned.add(card.id)) return
        db.saveConcept(LearnedConcept(card.id, c.id))
        save()
    }

    fun finishLesson() {
        val s = lesson ?: return
        if (complete(s.continent.id, s.nodeIndex)) {
            _profile.lessonsDone += 1
            earn(Economy.LESSON_XP, Economy.LESSON_COINS)
            show("📖 Ders bitti! Kavramlar defterde. +${Economy.LESSON_XP} XP · +${Economy.LESSON_COINS} 🪙", Tone.GOOD)
        }
        save()
        openContinent(s.continent, s.nodeIndex + 1)
    }

    // ── Bölüm (quiz)

    fun startQuiz(c: Continent, node: PathNode) {
        val gens: List<String>
        val ramp: List<Int>
        val title: String
        if (node.kind == NodeKind.LEVEL) {
            gens = c.levels[node.topicIndex].gens
            ramp = node.ramp
            title = "Bölüm ${node.icon} · ${node.title}"
        } else {
            gens = c.allGens
            ramp = if (c.isFinal) Ramp.FINAL else Ramp.REVIEW
            title = "Karışık Tekrar"
        }
        val q = store.quiz(gens, ramp, mixAll = node.kind == NodeKind.REVIEW || c.isFinal)
        val s = QuizSession(c, node, title, q)
        if (node.tier == Tier.BASIC) {
            gens.firstOrNull()?.let { store.question(it, 1) }?.let { ex ->
                s.workedExample = ex
                archive(ex, c, c.levels[node.topicIndex].title)
            }
        }
        quiz = s
        screen = Screen.Quiz
    }

    /** Çözümlü örneği Kavram Defteri'ne arşivle. */
    fun archive(q: LiveQuestion, c: Continent, topic: String) {
        val key = q.q.key
        if (_examples.any { it.key == key }) return
        val text = q.q.t + (q.q.code?.let { "\n$it" } ?: "")
        val e = SolvedExample(key, c.id, topic, text, q.q.a, q.q.s)
        _examples.add(0, e)
        db.saveExample(e)
        save()
    }

    fun dismissExample() { quiz?.workedExample = null }

    fun buyHint() {
        val s = quiz ?: return
        if (s.hintShown) return
        if (spend(Economy.HINT_PRICE, "İpucu")) { s.hintShown = true; _profile.hintsBought += 1; save() }
    }

    fun buyGuide() {
        val s = quiz ?: return
        if (s.guideShown || s.answered) return
        if (spend(Economy.GUIDE_PRICE, "Adım Adım Rehber")) { s.guideShown = true; _profile.guidesBought += 1; save() }
    }

    fun showSolution() {
        val s = quiz ?: return
        if (s.solutionShown) return
        s.solutionShown = true
        _profile.solutionsRead += 1
        save()
    }

    private fun recordAnswer(ok: Boolean, cid: String) {
        markActive()
        _profile.dailySolved += 1
        if (_profile.dailySolved == Economy.DAILY_GOAL) {
            _profile.goalDays += 1
            show("🎯 Günlük hedef tamam! Harikasın.", Tone.GOOD)
        }
        val p = progress(cid)
        if (ok) { _profile.correct += 1; p.correct += 1 } else { _profile.wrong += 1; p.wrong += 1 }
    }

    private fun bumpCombo(combo: Int) {
        _profile.bestCombo = maxOf(_profile.bestCombo, combo)
        _profile.dailyBestCombo = maxOf(_profile.dailyBestCombo, combo)
    }

    fun pick(choice: String) {
        val s = quiz ?: return
        val q = s.current ?: return
        if (s.answered) return
        s.answered = true
        s.chosen = choice
        val ok = choice == q.q.a
        recordAnswer(ok, s.continent.id)
        if (ok) {
            // Rehber kullanıldıysa XP yarıya iner, seri artmaz
            var xp = Economy.xpForCorrect(q.difficulty, q.isRetry)
            if (s.guideShown) xp /= 2 else { s.combo += 1; bumpCombo(s.combo) }
            val coins = Economy.coinsForCorrect(q.isRetry)
            earn(xp, coins)
            s.xp += xp
            s.coins += coins
            s.lastGain = xp
        } else {
            s.combo = 0
            s.mistakes += 1
            s.lastGain = 0
        }
        save()
    }

    fun nextQuestion() {
        val s = quiz ?: return
        if (!s.answered || s.queue.isEmpty()) return
        val q = s.queue.first()
        var rest = s.queue.drop(1)
        if (s.chosen == q.q.a) {
            s.done += 1
        } else {
            // yanlış soru sona tekrar eklenir (şıklar karıştırılarak)
            rest = rest + q.copy(isRetry = true, choices = q.choices.shuffled(), uid = LiveQuestion.nextUid())
        }
        s.queue = rest
        s.answered = false
        s.chosen = null
        s.hintShown = false
        s.guideShown = false
        s.solutionShown = false
        s.lastGain = 0
        if (rest.isEmpty()) finishQuiz()
    }

    private fun finishQuiz() {
        val s = quiz ?: return
        val c = s.continent
        val stars = when { s.mistakes == 0 -> 3; s.mistakes <= 2 -> 2; else -> 1 }
        val p = progress(c.id)
        val list = p.stars.toMutableList()
        while (list.size <= s.node.index) list += 0
        list[s.node.index] = maxOf(list[s.node.index], stars)
        p.stars = list
        val first = complete(c.id, s.node.index)
        var xp = if (first) Economy.LEVEL_XP_FIRST else Economy.LEVEL_XP_REPLAY
        var coins = if (first) Economy.LEVEL_COINS_FIRST else Economy.LEVEL_COINS_REPLAY
        if (s.mistakes == 0) {
            xp += Economy.PERFECT_XP
            coins += Economy.PERFECT_COINS
            _profile.perfectLevels += 1
        }
        if (first) _profile.levelsDone += 1
        if (s.node.kind == NodeKind.LEVEL) _profile.dailyLevels += 1
        earn(xp, coins)
        save()
        val next = c.nodes.getOrNull(s.node.index + 1)
        val acc = Math.round(s.total * 100.0 / (s.total + s.mistakes).coerceAtLeast(1)).toInt()
        quizResult = QuizResult(c, s.node, s.title, stars, acc, s.mistakes, s.xp + xp, s.coins + coins,
            s.mistakes == 0, if (first) next else null)
        quiz = null
        screen = Screen.QuizResult
    }

    // ── Zindan şifresi

    fun tryRiddle() {
        val s = riddle ?: return
        val r = s.riddle ?: return
        val v = s.input.trim().toIntOrNull()
        if (v == null) { show("Şifre bir sayı olmalı 🔢"); return }
        if (v == r.a) {
            _profile.riddlesSolved += 1
            markActive()
            earn(Economy.RIDDLE_XP, Economy.RIDDLE_COINS)
            show("🔓 Kilit açıldı! +${Economy.RIDDLE_XP} XP · +${Economy.RIDDLE_COINS} 🪙", Tone.GOOD)
            s.step += 1
            s.input = ""
            s.hintShown = false
            s.solutionShown = false
            if (s.riddle == null) {
                s.opened = true
                complete(s.continent.id, s.nodeIndex)
            }
            save()
        } else {
            s.wrongShake += 1
            show("❌ Yanlış şifre. İpucuna bakmayı dene!", Tone.BAD)
        }
    }

    // ── Boss

    fun startBoss(c: Continent, nodeIndex: Int) {
        val gens = if (c.isFinal) store.continents.filter { it.no in 1..7 }.flatMap { it.allGens } else c.allGens
        boss = BossSession(c, nodeIndex, gens)
        bossResult = null
        screen = Screen.Boss
        nextBossQuestion()
    }

    fun nextBossQuestion() {
        val b = boss ?: return
        val ds = when {
            b.continent.isFinal -> listOf(3)
            b.continent.id == "hazirlik" -> listOf(1, 2, 3)
            else -> listOf(2, 2, 3)
        }
        store.question(b.gens.random(random), ds.random(random), b.used)?.let {
            b.used += it.q.key
            b.question = it
        }
        b.answered = false
        b.chosen = null
        b.solutionShown = false
    }

    fun bossPick(choice: String) {
        val b = boss ?: return
        val q = b.question ?: return
        if (b.answered) return
        b.answered = true
        b.chosen = choice
        val ok = choice == q.q.a
        recordAnswer(ok, b.continent.id)
        if (ok) {
            b.combo += 1
            bumpCombo(b.combo)
            val crit = random.nextDouble() < Economy.CRIT_CHANCE
            val dmg = Economy.bossDamage(q.difficulty, b.combo, b.continent.isFinal, crit)
            if (crit) _profile.crits += 1
            earn(Economy.xpForCorrect(q.difficulty, false), Economy.coinsForCorrect(false))
            b.hp = (b.hp - dmg).coerceAtLeast(0)
            b.lastDamage = dmg
            b.lastCrit = crit
            b.hitCount += 1
            b.taunt = listOf("Ahh! Bu acıttı!", "Şanslı vuruş…", "Nasıl bildin bunu?!",
                "Formülleri biliyorsun demek…", "Dur bakalım, daha bitmedi!").random(random)
            save()
            scope.launch {
                delay(900)
                if (boss !== b) return@launch
                if (b.hp <= 0) bossWin() else nextBossQuestion()
            }
        } else {
            b.combo = 0
            b.hearts -= 1
            b.hurtCount += 1
            b.taunt = listOf("Hahaha! Yanlış!", "Bu kadar mı?", "Bir can daha gitti!").random(random)
            save()
        }
    }

    fun bossShowSolution() {
        val b = boss ?: return
        if (b.solutionShown) return
        b.solutionShown = true
        _profile.solutionsRead += 1
        save()
    }

    fun bossContinueAfterWrong() {
        val b = boss ?: return
        if (b.hearts <= 0) bossLose() else nextBossQuestion()
    }

    fun drinkPotion() {
        val b = boss ?: return
        if (b.potionUsed || b.hearts >= b.maxHearts) {
            show("🧪 Can iksiri savaş başına 1 kez ve canın eksikken içilir.")
            return
        }
        if (spend(Economy.POTION_PRICE, "Can İksiri")) {
            b.potionUsed = true
            b.hearts += 1
            show("🧪 +1 can!", Tone.PINK)
        }
    }

    private fun bossLose() {
        val b = boss ?: return
        bossResult = BossResult(b.continent, false, false, 0, 0, 0, b.hp, null, null)
        screen = Screen.BossResult
    }

    private fun bossWin() {
        val b = boss ?: return
        val c = b.continent
        val p = progress(c.id)
        val first = !p.bossDefeated
        complete(c.id, b.nodeIndex)
        p.bossDefeated = true
        val xp = if (first) (if (c.isFinal) Economy.FINAL_BOSS_XP else Economy.BOSS_XP) else 40
        val coins = if (first) (if (c.isFinal) Economy.FINAL_BOSS_COINS else Economy.BOSS_COINS) else 15
        if (first) _profile.bossesDefeated += 1
        if (b.hearts == b.maxHearts && !b.potionUsed) _profile.flawlessBosses += 1
        earn(xp, coins)
        val cert = issueCertificate(c)
        save()
        val next = store.continents.firstOrNull { it.no == c.no + 1 }
        bossResult = BossResult(c, true, first, xp, coins, b.hearts, 0, cert, if (first) next else null)
        screen = Screen.BossResult
    }

    // ── Belgeler

    private val studentName: String get() = _profile.name.ifBlank { "Öğrenci" }

    /** Boss yenilince belge verilir; tekrar oynanıp not yükselirse belge güncellenir. */
    fun issueCertificate(c: Continent): EarnedCertificate {
        val score = progress(c.id).accuracy
        var honor = HonorLevel.forScore(score)
        if (c.isFinal && honor == HonorLevel.TAKDIR) {
            val themes = store.continents.filter { it.no in 1..7 }
            if (themes.all { _certs[it.id]?.honor == HonorLevel.TAKDIR.name }) honor = HonorLevel.YUKSEK_ONUR
        }
        val name = studentName
        val old = _certs[c.id]
        if (old != null) {
            if (score > old.score || old.studentName != name) {
                old.score = maxOf(score, old.score)
                old.honor = (if (honor == HonorLevel.YUKSEK_ONUR) honor else HonorLevel.forScore(old.score)).name
                old.studentName = name
                old.verifyCode = CertificateCodes.code(name, c, old.score, old.issuedAt)
                db.saveCertificate(old.copy())
            }
            return old
        }
        val now = System.currentTimeMillis()
        val cert = EarnedCertificate(c.id, name, score, honor.name, CertificateCodes.code(name, c, score, now), now)
        _certs[c.id] = cert
        db.saveCertificate(cert.copy())
        return cert
    }

    /** İsim değişince var olan belgeler yeni isimle yeniden imzalanır. */
    fun rename(name: String) {
        _profile.name = name.trim()
        for (cert in _certs.values) {
            val c = store.continent(cert.continentID) ?: continue
            cert.studentName = studentName
            cert.verifyCode = CertificateCodes.code(cert.studentName, c, cert.score, cert.issuedAt)
            db.saveCertificate(cert.copy())
        }
        save()
    }

    fun verify(code: String, name: String) = CertificateCodes.verify(code, name, store.continents)

    // ── Görevler

    fun value(q: Quest): Int {
        val p = profile
        return when (val m = q.metric) {
            Metric.Lessons -> p.lessonsDone
            Metric.Levels -> p.levelsDone
            Metric.Perfect -> p.perfectLevels
            Metric.Correct -> p.correct
            Metric.BestCombo -> p.bestCombo
            Metric.Riddles -> p.riddlesSolved
            Metric.Bosses -> p.bossesDefeated
            Metric.Flawless -> p.flawlessBosses
            Metric.Concepts -> learnedConceptIDs.size
            Metric.Examples -> examples.size
            Metric.Solutions -> p.solutionsRead
            Metric.Streak -> p.bestStreak
            Metric.GoalDays -> p.goalDays
            Metric.Xp -> p.xp
            Metric.Crits -> p.crits
            Metric.CoinsEarned -> p.coinsEarned
            Metric.Certificates -> certificates.size
            Metric.Takdir -> certificates.count {
                it.honor == HonorLevel.TAKDIR.name || it.honor == HonorLevel.YUKSEK_ONUR.name
            }
            is Metric.Conquer -> if (progress(m.continentID).bossDefeated) 1 else 0
        }
    }

    fun value(q: DailyQuest): Int = when (q.metric) {
        DailyMetric.SOLVED, DailyMetric.GOAL -> profile.dailySolved
        DailyMetric.LEVELS -> profile.dailyLevels
        DailyMetric.COMBO -> profile.dailyBestCombo
    }

    val claimableCount: Int
        get() {
            val claimed = claimedQuestIDs
            val a = allQuests.count { value(it) >= it.goal && it.id !in claimed }
            val b = Quests.daily.count { value(it) >= it.goal && it.id !in profile.dailyClaimed }
            return a + b + if (canClaimDailyReward) 1 else 0
        }

    fun claim(q: Quest) {
        if (value(q) < q.goal || q.id in _claimed) return
        _claimed += q.id
        db.saveQuest(ClaimedQuest(q.id))
        earn(q.xp, q.coins)
        save()
        show("${q.icon} Görev ödülü: +${q.xp} XP · +${q.coins} 🪙", Tone.GOLD)
    }

    fun claim(q: DailyQuest) {
        rollDay()
        if (value(q) < q.goal || q.id in _profile.dailyClaimed) return
        _profile.dailyClaimed = _profile.dailyClaimed + q.id
        earn(coins = q.coins)
        save()
        show("${q.icon} Günlük görev: +${q.coins} 🪙", Tone.GOLD)
    }

    // ── Sıfırlama (Profil → Tehlikeli bölge)

    fun resetAll() {
        db.clearAll()
        _profile = PlayerProfile()
        _progress.clear()
        _learned.clear()
        _examples.clear()
        _certs.clear()
        _claimed.clear()
        store.continents.forEach { progress(it.id) }
        rollDay()
        save()
        openWorld()
        show("Tüm ilerleme sıfırlandı.")
    }
}
