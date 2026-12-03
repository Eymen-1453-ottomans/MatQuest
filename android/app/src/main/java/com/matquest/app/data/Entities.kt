/*
 * Entities.kt — MatQuest
 *
 * Yerel (çevrimdışı) kayıt katmanı — Room (SQLite). İnternet ya da hesap gerekmez.
 *
 *  PlayerProfile      (tek kayıt)  isim, XP, altın, seri, günlük ödül, istatistikler
 *  ContinentProgress  (kıta başı)  açılan düğüm sayısı, boss, doğru/yanlış (belge notu), yıldızlar
 *  LearnedConcept     (kavram başı) Kavram Defteri kartları
 *  SolvedExample      (örnek başı) arşivlenen çözümlü örnekler
 *  EarnedCertificate  (kıta başı)  kazanım belgesi + doğrulama kodu
 *  ClaimedQuest       (görev başı) ödülü alınmış görevler
 *
 * Varlıklar data class'tır; motor bellekteki kopyayı değiştirir, kayıt için copy() ile
 * anlık görüntü alınıp arka planda yazılır (bkz. Repository.kt).
 */
package com.matquest.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "profile")
data class PlayerProfile(
    @PrimaryKey val id: Int = 1,
    var name: String = "",
    var xp: Int = 0,
    var coins: Int = 50,                 // başlangıç hediyesi
    // Seri & günlük ödül
    var streak: Int = 0,
    var bestStreak: Int = 0,
    var lastActiveDay: String = "",      // "2026-12-03"
    var lastRewardDay: String = "",
    var rewardCycleDay: Int = 0,         // 0…6 → 7 günlük ödül takvimi
    var streakFreezes: Int = 0,
    // Günlük sayaçlar
    var dailyDate: String = "",
    var dailySolved: Int = 0,
    var dailyLevels: Int = 0,
    var dailyBestCombo: Int = 0,
    var dailyClaimed: List<String> = emptyList(),
    var goalDays: Int = 0,
    // Ömür boyu istatistikler
    var correct: Int = 0,
    var wrong: Int = 0,
    var bestCombo: Int = 0,
    var lessonsDone: Int = 0,
    var levelsDone: Int = 0,
    var perfectLevels: Int = 0,
    var riddlesSolved: Int = 0,
    var bossesDefeated: Int = 0,
    var flawlessBosses: Int = 0,
    var crits: Int = 0,
    var hintsBought: Int = 0,
    var guidesBought: Int = 0,
    var solutionsRead: Int = 0,
    var coinsEarned: Int = 0,
    var createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "progress")
data class ContinentProgress(
    @PrimaryKey val continentID: String,
    var completedNodes: Int = 0,
    var bossDefeated: Boolean = false,
    var correct: Int = 0,
    var wrong: Int = 0,
    var stars: List<Int> = emptyList(),  // düğüm başına yıldız (0–3)
)

/** Belge notu için isabet yüzdesi (0–100). (Room alan sanmasın diye sınıf dışında.) */
val ContinentProgress.accuracy: Int
    get() {
        val t = correct + wrong
        return if (t == 0) 0 else Math.round(correct * 100.0 / t).toInt()
    }

@Entity(tableName = "concepts")
data class LearnedConcept(
    @PrimaryKey val conceptID: String,
    val continentID: String,
    val learnedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "examples")
data class SolvedExample(
    @PrimaryKey val key: String,
    val continentID: String,
    val topicTitle: String,
    val question: String,
    val answer: String,
    val steps: List<String>,
    val savedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "certificates")
data class EarnedCertificate(
    @PrimaryKey val continentID: String,
    var studentName: String,
    var score: Int,                      // isabet yüzdesi
    var honor: String,                   // HonorLevel.name
    var verifyCode: String,
    val issuedAt: Long,
)

@Entity(tableName = "quests")
data class ClaimedQuest(
    @PrimaryKey val questID: String,
    val claimedAt: Long = System.currentTimeMillis(),
)

// ───────────────────────────── Dönüştürücüler

class Converters {
    private val json = Json
    @TypeConverter fun stringsToText(v: List<String>): String = json.encodeToString(v)
    @TypeConverter fun textToStrings(v: String): List<String> = if (v.isBlank()) emptyList() else json.decodeFromString(v)
    @TypeConverter fun intsToText(v: List<Int>): String = json.encodeToString(v)
    @TypeConverter fun textToInts(v: String): List<Int> = if (v.isBlank()) emptyList() else json.decodeFromString(v)
}

// ───────────────────────────── DAO & veritabanı

@Dao
interface GameDao {
    @Query("SELECT * FROM profile WHERE id = 1") suspend fun profile(): PlayerProfile?
    @Query("SELECT * FROM progress") suspend fun progress(): List<ContinentProgress>
    @Query("SELECT * FROM concepts") suspend fun concepts(): List<LearnedConcept>
    @Query("SELECT * FROM examples ORDER BY savedAt DESC") suspend fun examples(): List<SolvedExample>
    @Query("SELECT * FROM certificates") suspend fun certificates(): List<EarnedCertificate>
    @Query("SELECT * FROM quests") suspend fun quests(): List<ClaimedQuest>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProfile(p: PlayerProfile)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProgress(p: List<ContinentProgress>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putConcept(c: LearnedConcept)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putExample(e: SolvedExample)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putCertificate(c: EarnedCertificate)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putQuest(q: ClaimedQuest)

    @Query("DELETE FROM profile") suspend fun clearProfile()
    @Query("DELETE FROM progress") suspend fun clearProgress()
    @Query("DELETE FROM concepts") suspend fun clearConcepts()
    @Query("DELETE FROM examples") suspend fun clearExamples()
    @Query("DELETE FROM certificates") suspend fun clearCertificates()
    @Query("DELETE FROM quests") suspend fun clearQuests()
}

@Database(
    entities = [PlayerProfile::class, ContinentProgress::class, LearnedConcept::class,
        SolvedExample::class, EarnedCertificate::class, ClaimedQuest::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MatQuestDatabase : RoomDatabase() {
    abstract fun dao(): GameDao

    companion object {
        fun open(context: Context): MatQuestDatabase =
            Room.databaseBuilder(context, MatQuestDatabase::class.java, "matquest.db").build()
    }
}
