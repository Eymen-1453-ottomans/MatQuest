/*
 * GameSimulationTest.kt — MatQuest
 *
 * Gerçek içerikle (assets klasöründeki JSON dosyaları) tüm oyunu baştan sona otomatik oynar: dersler, Temel/Usta
 * bölümler (ara ara yanlış cevap → tekrar kuyruğu), zindan şifreleri, 9 boss, belgeler,
 * görevler, isim değişince belge yeniden imzalama, doğrulama ve sıfırlama.
 *   ./gradlew test
 */
package com.matquest.app

import com.matquest.app.data.*
import com.matquest.app.game.*
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

class GameSimulationTest {
    private fun log(s: String) = println(s)

    @Test
    fun certificateSignatureMatchesMacVersion() {
        // Mac sürümü (Swift/CryptoKit) ile aynı imza: iki uygulama birbirinin belgesini doğrular.
        assertEquals("189B57", CertificateCodes.signature("AYŞE Işık İnce", 3, "261203", 92))
    }

    @Test
    fun fullPlaythrough() = runTest(timeout = 10.minutes) {
        val res = "src/main/assets"
        val store = ContentStore(File("$res/content.json").readText(), File("$res/questions.json").readText())
        log("kıta=${store.continents.size} bölüm=${store.totalLevels} kavram=${store.totalConcepts} soru=${store.questionCount}")
        val e = GameEngine(store, Snapshot(null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList()), NoPersistence, this, Random(7))
        check(e.showDailyReward); e.claimDailyReward(); check(!e.canClaimDailyReward)
        e.rename("Ayşe Yılmaz")
        val rnd = Random(3)
        var wrongs = 0
        for (c in store.continents) {
            check(e.isUnlocked(c)) { "kilitli: ${c.id}" }
            e.openContinent(c)
            for (node in c.nodes) {
                e.tap(c, node)
                when (node.kind) {
                    NodeKind.LESSON -> { val s = e.lesson!!; c.lesson.forEach { e.learn(it, c) }; e.finishLesson() }
                    NodeKind.LEVEL, NodeKind.REVIEW -> {
                        val s = e.quiz!!
                        check(s.total == (if (node.kind == NodeKind.LEVEL) node.ramp.size else if (c.isFinal) 6 else 6)) { "soru sayısı ${s.total} ${node.title}" }
                        if (node.tier == Tier.BASIC) { check(s.workedExample != null); e.dismissExample() }
                        var guard = 0
                        while (e.quiz != null) {
                            val q = e.quiz!!.current!!
                            check(q.choices.size == 4 && q.q.a in q.choices) { "şık hatası ${q.q.t}" }
                            if (rnd.nextDouble() < 0.08) { val w = q.choices.first { it != q.q.a }; e.pick(w); e.showSolution(); wrongs++ } else e.pick(q.q.a)
                            e.nextQuestion(); check(++guard < 50)
                        }
                        check(e.quizResult != null)
                    }
                    NodeKind.RIDDLE -> {
                        val s = e.riddle!!
                        s.input = "abc"; e.tryRiddle()
                        while (!s.opened) { s.input = s.riddle!!.a.toString(); e.tryRiddle() }
                    }
                    NodeKind.BOSS -> {
                        var guard = 0
                        while (e.bossResult == null) {
                            val b = e.boss!!; val q = b.question!!
                            if (guard == 2) { e.bossPick(q.choices.first { it != q.q.a }); e.drinkPotion(); e.bossContinueAfterWrong() }
                            else { e.bossPick(q.q.a); advanceUntilIdle() }
                            check(++guard < 200)
                        }
                        val r = e.bossResult!!
                        check(r.won) ; log("  ${c.emoji} ${c.name}: ${c.nodes.size} adım, isabet %${e.progress(c.id).accuracy}, belge=${r.certificate?.honor} ${r.certificate?.verifyCode}")
                    }
                }
            }
            check(e.progress(c.id).completedNodes == c.nodes.size)
        }
        val p = e.profile
        log("XP=${p.xp} altın=${p.coins} kazanılan=${p.coinsEarned} doğru=${p.correct} yanlış=${p.wrong} kombo=${p.bestCombo} boss=${p.bossesDefeated} kritik=${p.crits}")
        log("defter=${e.learnedConceptIDs.size}/${store.totalConcepts} örnek=${e.examples.size} belge=${e.certificates.size} görev hazır=${e.claimableCount}")
        e.allQuests.forEach { e.claim(it) }; Quests.daily.forEach { e.claim(it) }
        log("görevler alındı=${e.claimedQuestIDs.size}/${e.allQuests.size} XP=${e.profile.xp} unvan=${AcademicRank.of(e.profile.xp).first.title}")
        // belge doğrulama
        val cert = e.certificates.first()
        check(e.verify(cert.verifyCode, "Ayşe Yılmaz").valid)
        check(!e.verify(cert.verifyCode, "Ali").valid)
        check(!e.verify("XYZ", "a").valid)
        e.rename("Zeynep"); check(e.verify(e.certificates.first().verifyCode, "zeynep").valid)
        e.resetAll(); check(e.profile.xp == 0 && e.progress("final").completedNodes == 0 && e.certificates.isEmpty())
        log("OK — $wrongs yanlış cevap tekrar kuyruğundan geçti")
    }
}
