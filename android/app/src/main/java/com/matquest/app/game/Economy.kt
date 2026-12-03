/*
 * Economy.kt — MatQuest
 *
 * Oyun ekonomisinin tüm sabitleri tek yerde (Mac sürümüyle aynı denge):
 *  • İki para birimi: XP (seviye / unvan) · Altın 🪙 (harcanabilir)
 *  • Altınla alınanlar: İpucu, Adım Adım Rehber, Can İksiri (boss), Seri Koruyucu
 *  • 7 günlük ödül takvimi, akademik unvanlar, Teşekkür/Takdir belge dereceleri, görevler
 */
package com.matquest.app.game

import com.matquest.app.data.ContentStore

object Economy {
    // ── Kazanç
    fun xpForCorrect(difficulty: Int, retry: Boolean) = if (retry) 5 else 8 + 2 * difficulty
    fun coinsForCorrect(retry: Boolean) = if (retry) 1 else 2
    const val LESSON_COINS = 15
    const val LESSON_XP = 25
    const val LEVEL_COINS_FIRST = 10
    const val LEVEL_COINS_REPLAY = 3
    const val PERFECT_COINS = 5
    const val LEVEL_XP_FIRST = 20
    const val LEVEL_XP_REPLAY = 5
    const val PERFECT_XP = 15
    const val RIDDLE_COINS = 20
    const val RIDDLE_XP = 30
    const val BOSS_COINS = 100
    const val FINAL_BOSS_COINS = 300
    const val BOSS_XP = 150
    const val FINAL_BOSS_XP = 500

    // ── Harcama (Altın). Not: yanlış cevaptan SONRA çözüm her zaman ÜCRETSİZDİR.
    const val HINT_PRICE = 5        // 💡 ipucu
    const val GUIDE_PRICE = 15      // 🧭 adım adım rehber (cevaplamadan önce; XP yarıya iner)
    const val POTION_PRICE = 40     // 🧪 boss savaşında +1 can (savaş başına 1)
    const val FREEZE_PRICE = 60     // 🧊 seri koruyucu

    // ── Boss
    const val BOSS_HP = 1000
    const val FINAL_BOSS_HP = 3000
    const val BOSS_HEARTS = 5
    const val FINAL_BOSS_HEARTS = 7
    const val CRIT_CHANCE = 0.15
    fun bossDamage(difficulty: Int, combo: Int, final: Boolean, crit: Boolean): Int {
        var dmg = 70 + 20 * difficulty + 15 * (combo - 1).coerceIn(0, 6)
        if (final) dmg = (dmg * 1.4).toInt()
        return if (crit) dmg * 2 else dmg
    }

    // ── Günlük
    const val DAILY_GOAL = 20

    data class DailyReward(val coins: Int, val xp: Int)

    /** 7 günlük giriş ödülü takvimi (gün kaçarsa takvim başa döner). */
    val dailyRewards = listOf(
        DailyReward(20, 0), DailyReward(30, 0), DailyReward(40, 10), DailyReward(50, 10),
        DailyReward(60, 20), DailyReward(80, 30), DailyReward(150, 100),
    )
}

// ───────────────────────────── Akademik unvanlar (XP ile)

data class AcademicRank(val minXP: Int, val title: String, val icon: String) {
    companion object {
        val all = listOf(
            AcademicRank(0, "Hazırlık Öğrencisi", "✏️"),
            AcademicRank(400, "Matematik Öğrencisi", "📘"),
            AcademicRank(1200, "Onur Listesi", "📋"),
            AcademicRank(2500, "Araştırmacı", "🔬"),
            AcademicRank(4500, "Olimpiyat Adayı", "🏅"),
            AcademicRank(7500, "Akademisyen", "🎓"),
            AcademicRank(12000, "Matematik Profesörü", "👑"),
        )

        fun of(xp: Int): Pair<AcademicRank, AcademicRank?> {
            val i = all.indexOfLast { xp >= it.minXP }.coerceAtLeast(0)
            return all[i] to all.getOrNull(i + 1)
        }

        fun level(xp: Int) = 1 + xp / 250
    }
}

// ───────────────────────────── Belge dereceleri (karnedeki Teşekkür / Takdir gibi)

enum class HonorLevel(val title: String, val hex: String, val icon: String, val requirement: String) {
    KAZANIM("Kazanım Belgesi", "#7cf7ff", "✅", "Kıtayı bitir"),
    TESEKKUR("Teşekkür Belgesi", "#d7dde8", "🎖️", "Kıtada %70–84 isabet"),
    TAKDIR("Takdir Belgesi", "#ffd166", "🥇", "Kıtada %85+ isabet"),
    YUKSEK_ONUR("Yüksek Onur Belgesi", "#ff6ad5", "👑", "Final %85+ ve tüm temalarda Takdir");

    companion object {
        fun forScore(score: Int) = when {
            score >= 85 -> TAKDIR
            score >= 70 -> TESEKKUR
            else -> KAZANIM
        }

        fun of(name: String) = entries.firstOrNull { it.name == name } ?: KAZANIM
    }
}

// ───────────────────────────── Görevler

sealed interface Metric {
    data object Lessons : Metric
    data object Levels : Metric
    data object Perfect : Metric
    data object Correct : Metric
    data object BestCombo : Metric
    data object Riddles : Metric
    data object Bosses : Metric
    data object Flawless : Metric
    data object Concepts : Metric
    data object Examples : Metric
    data object Solutions : Metric
    data object Streak : Metric
    data object GoalDays : Metric
    data object Xp : Metric
    data object Crits : Metric
    data object CoinsEarned : Metric
    data object Certificates : Metric
    data object Takdir : Metric
    data class Conquer(val continentID: String) : Metric
}

data class Quest(
    val id: String, val title: String, val icon: String,
    val metric: Metric, val goal: Int, val xp: Int, val coins: Int,
)

enum class DailyMetric { SOLVED, LEVELS, COMBO, GOAL }

data class DailyQuest(val id: String, val title: String, val icon: String, val metric: DailyMetric, val goal: Int, val coins: Int)

object Quests {
    fun all(store: ContentStore): List<Quest> {
        val q = mutableListOf(
            Quest("first_lesson", "İlk dersini bitir", "📖", Metric.Lessons, 1, 20, 10),
            Quest("lessons5", "5 kıtanın dersini bitir", "📚", Metric.Lessons, 5, 80, 40),
            Quest("lv1", "İlk bölümünü bitir", "🌱", Metric.Levels, 1, 15, 10),
            Quest("lv10", "10 bölüm tamamla", "⭐", Metric.Levels, 10, 80, 40),
            Quest("lv30", "30 bölüm tamamla", "🌟", Metric.Levels, 30, 250, 100),
            Quest("lv60", "60 bölüm tamamla", "💫", Metric.Levels, 60, 450, 180),
            Quest("lvall", "TÜM bölümleri bitir (${store.totalLevels})", "🌌", Metric.Levels, store.totalLevels, 800, 400),
            Quest("perfect1", "Hatasız bir bölüm bitir", "💯", Metric.Perfect, 1, 40, 20),
            Quest("perfect10", "10 hatasız bölüm", "🎯", Metric.Perfect, 10, 200, 80),
            Quest("perfect25", "25 hatasız bölüm", "🏅", Metric.Perfect, 25, 400, 150),
            Quest("combo5", "Üst üste 5 doğru", "🔥", Metric.BestCombo, 5, 30, 15),
            Quest("combo15", "Üst üste 15 doğru", "☄️", Metric.BestCombo, 15, 150, 60),
            Quest("combo30", "Üst üste 30 doğru", "🪐", Metric.BestCombo, 30, 350, 150),
            Quest("correct100", "100 doğru cevap", "✅", Metric.Correct, 100, 100, 50),
            Quest("correct500", "500 doğru cevap", "🏹", Metric.Correct, 500, 400, 150),
            Quest("correct1000", "1000 doğru cevap", "🏆", Metric.Correct, 1000, 800, 300),
            Quest("riddle1", "İlk zindan şifresini kır", "🔐", Metric.Riddles, 1, 30, 15),
            Quest("riddleall", "TÜM şifreleri kır (18)", "🗝️", Metric.Riddles, 18, 300, 120),
            Quest("boss1", "İlk bossunu yen", "⚔️", Metric.Bosses, 1, 100, 50),
            Quest("boss5", "5 boss yen", "🛡️", Metric.Bosses, 5, 300, 120),
            Quest("flawless", "Bir bossu can kaybetmeden yen", "🦾", Metric.Flawless, 1, 150, 60),
            Quest("notes20", "Defterde 20 kavram", "📓", Metric.Concepts, 20, 80, 30),
            Quest("notesall", "Kavram Defteri'ni tamamla (${store.totalConcepts})", "📒", Metric.Concepts, store.totalConcepts, 400, 150),
            Quest("examples20", "20 çözümlü örnek arşivle", "🗂️", Metric.Examples, 20, 100, 40),
            Quest("learn10", "10 çözümü sonuna kadar oku", "🧠", Metric.Solutions, 10, 60, 25),
            Quest("streak3", "3 gün seri", "📅", Metric.Streak, 3, 60, 30),
            Quest("streak7", "7 gün seri", "🗓️", Metric.Streak, 7, 200, 80),
            Quest("streak30", "30 gün seri — efsane!", "🔥", Metric.Streak, 30, 1000, 400),
            Quest("goal5", "5 gün günlük hedefi tuttur", "🎯", Metric.GoalDays, 5, 150, 60),
            Quest("xp5000", "5000 XP topla", "⚡", Metric.Xp, 5000, 300, 100),
            Quest("crit10", "Bosslara 10 kritik vuruş", "💥", Metric.Crits, 10, 120, 50),
            Quest("rich", "Toplam 1000 altın kazan", "🪙", Metric.CoinsEarned, 1000, 150, 0),
            Quest("cert3", "3 kazanım belgesi al", "📜", Metric.Certificates, 3, 150, 60),
            Quest("takdir1", "İlk Takdir Belgeni al", "🥇", Metric.Takdir, 1, 200, 80),
            Quest("takdir7", "7 temada Takdir al", "👑", Metric.Takdir, 7, 1000, 400),
        )
        q += store.continents.map {
            Quest("cont_${it.id}", "${it.name} fethedildi", it.emoji, Metric.Conquer(it.id), 1,
                if (it.isFinal) 300 else 100, if (it.isFinal) 200 else 50)
        }
        return q
    }

    val daily = listOf(
        DailyQuest("d_solve10", "Bugün 10 soru çöz", "✏️", DailyMetric.SOLVED, 10, 15),
        DailyQuest("d_level2", "Bugün 2 bölüm bitir", "⭐", DailyMetric.LEVELS, 2, 20),
        DailyQuest("d_combo5", "Bugün üst üste 5 doğru yap", "🔥", DailyMetric.COMBO, 5, 20),
        DailyQuest("d_goal", "Günlük hedefi tamamla (${Economy.DAILY_GOAL} soru)", "🎯", DailyMetric.GOAL, Economy.DAILY_GOAL, 30),
    )
}
