//
//  Persistence.swift
//  MatQuest (macOS)
//
//  Yerel (çevrimdışı) kayıt katmanı — SwiftData.
//  Tüm ilerleme cihazda, uygulamanın sandbox klasöründeki SQLite deposunda tutulur;
//  internet ya da hesap gerekmez.
//
//  Şema
//  ─────────────────────────────────────────────────────────────
//  PlayerProfile      (tek kayıt)  isim, XP, altın, seri, günlük ödül, istatistikler
//  ContinentProgress  (kıta başı)  açılan düğüm sayısı, boss yenildi mi, doğru/yanlış (belge notu için)
//  LearnedConcept     (kavram başı) Kavram Defteri'ne eklenen kartlar
//  SolvedExample      (örnek başı) derste görülen çözümlü örnekler (defterde arşivlenir)
//  EarnedCertificate  (kıta başı)  verilen kazanım belgesi + doğrulama kodu
//  ClaimedQuest       (görev başı) ödülü alınmış görevler
//

import Foundation
import SwiftData

@Model
final class PlayerProfile {
    var name: String = ""
    var xp: Int = 0
    var coins: Int = 50                 // başlangıç hediyesi

    // Seri & günlük ödül
    var streak: Int = 0
    var bestStreak: Int = 0
    var lastActiveDay: String = ""      // "2026-12-02"
    var lastRewardDay: String = ""
    var rewardCycleDay: Int = 0         // 0…6 → 7 günlük ödül takvimi
    var streakFreezes: Int = 0          // Seri Koruyucu (mağazadan)

    // Günlük sayaçlar (gün değişince sıfırlanır)
    var dailyDate: String = ""
    var dailySolved: Int = 0
    var dailyLevels: Int = 0
    var dailyBestCombo: Int = 0
    var dailyClaimed: [String] = []
    var goalDays: Int = 0

    // Ömür boyu istatistikler
    var correct: Int = 0
    var wrong: Int = 0
    var bestCombo: Int = 0
    var lessonsDone: Int = 0
    var levelsDone: Int = 0
    var perfectLevels: Int = 0
    var riddlesSolved: Int = 0
    var bossesDefeated: Int = 0
    var flawlessBosses: Int = 0
    var crits: Int = 0
    var hintsBought: Int = 0
    var guidesBought: Int = 0
    var solutionsRead: Int = 0
    var coinsEarned: Int = 0
    var createdAt: Date = Date()

    init() {}
}

@Model
final class ContinentProgress {
    @Attribute(.unique) var continentID: String
    var completedNodes: Int = 0
    var bossDefeated: Bool = false
    var correct: Int = 0
    var wrong: Int = 0
    var stars: [Int] = []               // düğüm başına yıldız (0–3)

    init(continentID: String) { self.continentID = continentID }

    /// Belge notu için isabet yüzdesi (0–100)
    var accuracy: Int {
        let t = correct + wrong
        return t == 0 ? 0 : Int((Double(correct) / Double(t) * 100).rounded())
    }
}

@Model
final class LearnedConcept {
    @Attribute(.unique) var conceptID: String
    var continentID: String
    var learnedAt: Date = Date()

    init(conceptID: String, continentID: String) {
        self.conceptID = conceptID
        self.continentID = continentID
    }
}

@Model
final class SolvedExample {
    @Attribute(.unique) var key: String
    var continentID: String
    var topicTitle: String
    var question: String
    var answer: String
    var steps: [String]
    var savedAt: Date = Date()

    init(key: String, continentID: String, topicTitle: String, question: String, answer: String, steps: [String]) {
        self.key = key
        self.continentID = continentID
        self.topicTitle = topicTitle
        self.question = question
        self.answer = answer
        self.steps = steps
    }
}

@Model
final class EarnedCertificate {
    @Attribute(.unique) var continentID: String
    var studentName: String
    var score: Int                      // isabet yüzdesi
    var honor: String                   // HonorLevel.rawValue
    var verifyCode: String
    var issuedAt: Date

    init(continentID: String, studentName: String, score: Int, honor: String, verifyCode: String, issuedAt: Date) {
        self.continentID = continentID
        self.studentName = studentName
        self.score = score
        self.honor = honor
        self.verifyCode = verifyCode
        self.issuedAt = issuedAt
    }
}

@Model
final class ClaimedQuest {
    @Attribute(.unique) var questID: String
    var claimedAt: Date = Date()
    init(questID: String) { self.questID = questID }
}

enum AppSchema {
    static let models: [any PersistentModel.Type] = [
        PlayerProfile.self, ContinentProgress.self, LearnedConcept.self,
        SolvedExample.self, EarnedCertificate.self, ClaimedQuest.self,
    ]
}
