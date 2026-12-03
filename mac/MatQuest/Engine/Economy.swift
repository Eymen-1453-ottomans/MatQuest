//
//  Economy.swift
//  MatQuest (macOS)
//
//  Oyun ekonomisinin tüm sabitleri tek yerde:
//   • İki para birimi:  XP (seviye / unvan)  ·  Altın 🪙 (harcanabilir)
//   • Altınla alınanlar: İpucu, Adım Adım Rehber, Can İksiri (boss), Seri Koruyucu
//   • 7 günlük ödül takvimi, akademik unvanlar, Teşekkür/Takdir belge dereceleri, görevler
//

import Foundation
import SwiftUI

enum Economy {
    // ── Kazanç
    static func xpForCorrect(difficulty d: Int, retry: Bool) -> Int { retry ? 5 : 8 + 2 * d }
    static func coinsForCorrect(retry: Bool) -> Int { retry ? 1 : 2 }
    static let lessonCoins = 15, lessonXP = 25
    static let levelCoinsFirst = 10, levelCoinsReplay = 3, perfectCoins = 5
    static let levelXPFirst = 20, levelXPReplay = 5, perfectXP = 15
    static let riddleCoins = 20, riddleXP = 30
    static let bossCoins = 100, finalBossCoins = 300
    static let bossXP = 150, finalBossXP = 500

    // ── Harcama (Altın)
    static let hintPrice = 5            // 💡 ipucu (soruyu çözmeden önce)
    static let guidePrice = 15          // 🧭 adım adım rehber (cevaplamadan önce çözüm yolunu açar)
    static let potionPrice = 40         // 🧪 boss savaşında +1 can (savaş başına 1 kez)
    static let freezePrice = 60         // 🧊 seri koruyucu (1 gün kaçırınca seri bozulmaz)
    // Not: Yanlış cevaptan SONRA "Anlamadım → Çözümü göster" her zaman ÜCRETSİZDİR.
    //      Öğrenmek asla parayla kilitlenmez; altın sadece "önceden yardım" içindir.

    // ── Boss
    static let bossHP = 1000, finalBossHP = 3000
    static let bossHearts = 5, finalBossHearts = 7
    static func bossDamage(difficulty d: Int, combo: Int, final: Bool, crit: Bool) -> Int {
        var dmg = 70 + 20 * d + 15 * min(max(combo - 1, 0), 6)
        if final { dmg = Int(Double(dmg) * 1.4) }
        return crit ? dmg * 2 : dmg
    }
    static let critChance = 0.15

    // ── Günlük
    static let dailyGoal = 20

    /// 7 günlük giriş ödülü takvimi (her gün bir sonraki kutu; gün kaçarsa takvim başa döner).
    static let dailyRewards: [(coins: Int, xp: Int)] = [
        (20, 0), (30, 0), (40, 10), (50, 10), (60, 20), (80, 30), (150, 100),
    ]
}

// MARK: - Akademik unvanlar (XP ile)

struct AcademicRank {
    let minXP: Int
    let title: String
    let icon: String

    static let all: [AcademicRank] = [
        .init(minXP: 0,     title: "Hazırlık Öğrencisi",   icon: "pencil"),
        .init(minXP: 400,   title: "Matematik Öğrencisi",  icon: "book"),
        .init(minXP: 1200,  title: "Onur Listesi",         icon: "list.star"),
        .init(minXP: 2500,  title: "Araştırmacı",          icon: "magnifyingglass"),
        .init(minXP: 4500,  title: "Olimpiyat Adayı",      icon: "medal"),
        .init(minXP: 7500,  title: "Akademisyen",          icon: "graduationcap"),
        .init(minXP: 12000, title: "Matematik Profesörü",  icon: "crown"),
    ]

    static func of(xp: Int) -> (rank: AcademicRank, next: AcademicRank?) {
        let i = all.lastIndex { xp >= $0.minXP } ?? 0
        return (all[i], i + 1 < all.count ? all[i + 1] : nil)
    }
    static func level(xp: Int) -> Int { 1 + xp / 250 }
}

// MARK: - Belge dereceleri (okul karnesindeki Teşekkür / Takdir gibi)

enum HonorLevel: String, CaseIterable, Codable {
    case kazanim = "Kazanım Belgesi"
    case tesekkur = "Teşekkür Belgesi"
    case takdir = "Takdir Belgesi"
    case yuksekOnur = "Yüksek Onur Belgesi"   // sadece final + %85 ve tüm temalarda Takdir

    /// Kıta isabet yüzdesine göre derece.
    static func forScore(_ score: Int) -> HonorLevel {
        switch score {
        case 85...: return .takdir
        case 70..<85: return .tesekkur
        default: return .kazanim
        }
    }

    var color: Color {
        switch self {
        case .kazanim: return Color(hex: "#7cf7ff")
        case .tesekkur: return Color(hex: "#d7dde8")
        case .takdir: return Color(hex: "#ffd166")
        case .yuksekOnur: return Color(hex: "#ff6ad5")
        }
    }
    var icon: String {
        switch self {
        case .kazanim: return "checkmark.seal"
        case .tesekkur: return "rosette"
        case .takdir: return "medal.fill"
        case .yuksekOnur: return "crown.fill"
        }
    }
    var requirement: String {
        switch self {
        case .kazanim: return "Kıtayı bitir"
        case .tesekkur: return "Kıtada %70–84 isabet"
        case .takdir: return "Kıtada %85+ isabet"
        case .yuksekOnur: return "Final %85+ ve tüm temalarda Takdir"
        }
    }
}

// MARK: - Görevler

struct Quest: Identifiable {
    enum Metric {
        case lessons, levels, perfect, correct, bestCombo, riddles, bosses, flawless, concepts, examples
        case solutions, streak, goalDays, xp, crits, coinsEarned, certificates, takdir
        case continent(String)
    }
    let id: String
    let title: String
    let icon: String
    let metric: Metric
    let goal: Int
    let xp: Int
    let coins: Int
}

struct DailyQuest: Identifiable {
    enum Metric { case solved, levels, combo, goal }
    let id: String
    let title: String
    let icon: String
    let metric: Metric
    let goal: Int
    let coins: Int
}

enum Quests {
    @MainActor static var all: [Quest] {
        let store = ContentStore.shared
        var q: [Quest] = [
            .init(id: "first_lesson", title: "İlk dersini bitir", icon: "📖", metric: .lessons, goal: 1, xp: 20, coins: 10),
            .init(id: "lessons5", title: "5 kıtanın dersini bitir", icon: "📚", metric: .lessons, goal: 5, xp: 80, coins: 40),
            .init(id: "lv1", title: "İlk bölümünü bitir", icon: "🌱", metric: .levels, goal: 1, xp: 15, coins: 10),
            .init(id: "lv10", title: "10 bölüm tamamla", icon: "⭐", metric: .levels, goal: 10, xp: 80, coins: 40),
            .init(id: "lv30", title: "30 bölüm tamamla", icon: "🌟", metric: .levels, goal: 30, xp: 250, coins: 100),
            .init(id: "lv60", title: "60 bölüm tamamla", icon: "💫", metric: .levels, goal: 60, xp: 450, coins: 180),
            .init(id: "lvall", title: "TÜM bölümleri bitir (\(store.totalLevels))", icon: "🌌", metric: .levels, goal: store.totalLevels, xp: 800, coins: 400),
            .init(id: "perfect1", title: "Hatasız bir bölüm bitir", icon: "💯", metric: .perfect, goal: 1, xp: 40, coins: 20),
            .init(id: "perfect10", title: "10 hatasız bölüm", icon: "🎯", metric: .perfect, goal: 10, xp: 200, coins: 80),
            .init(id: "perfect25", title: "25 hatasız bölüm", icon: "🏅", metric: .perfect, goal: 25, xp: 400, coins: 150),
            .init(id: "combo5", title: "Üst üste 5 doğru", icon: "🔥", metric: .bestCombo, goal: 5, xp: 30, coins: 15),
            .init(id: "combo15", title: "Üst üste 15 doğru", icon: "☄️", metric: .bestCombo, goal: 15, xp: 150, coins: 60),
            .init(id: "combo30", title: "Üst üste 30 doğru", icon: "🪐", metric: .bestCombo, goal: 30, xp: 350, coins: 150),
            .init(id: "correct100", title: "100 doğru cevap", icon: "✅", metric: .correct, goal: 100, xp: 100, coins: 50),
            .init(id: "correct500", title: "500 doğru cevap", icon: "🏹", metric: .correct, goal: 500, xp: 400, coins: 150),
            .init(id: "correct1000", title: "1000 doğru cevap", icon: "🏆", metric: .correct, goal: 1000, xp: 800, coins: 300),
            .init(id: "riddle1", title: "İlk zindan şifresini kır", icon: "🔐", metric: .riddles, goal: 1, xp: 30, coins: 15),
            .init(id: "riddleall", title: "TÜM şifreleri kır (18)", icon: "🗝️", metric: .riddles, goal: 18, xp: 300, coins: 120),
            .init(id: "boss1", title: "İlk bossunu yen", icon: "⚔️", metric: .bosses, goal: 1, xp: 100, coins: 50),
            .init(id: "boss5", title: "5 boss yen", icon: "🛡️", metric: .bosses, goal: 5, xp: 300, coins: 120),
            .init(id: "flawless", title: "Bir bossu can kaybetmeden yen", icon: "🦾", metric: .flawless, goal: 1, xp: 150, coins: 60),
            .init(id: "notes20", title: "Defterde 20 kavram", icon: "📓", metric: .concepts, goal: 20, xp: 80, coins: 30),
            .init(id: "notesall", title: "Kavram Defteri'ni tamamla (\(store.totalConcepts))", icon: "📒", metric: .concepts, goal: store.totalConcepts, xp: 400, coins: 150),
            .init(id: "examples20", title: "20 çözümlü örnek arşivle", icon: "🗂️", metric: .examples, goal: 20, xp: 100, coins: 40),
            .init(id: "learn10", title: "10 çözümü sonuna kadar oku", icon: "🧠", metric: .solutions, goal: 10, xp: 60, coins: 25),
            .init(id: "streak3", title: "3 gün seri", icon: "📅", metric: .streak, goal: 3, xp: 60, coins: 30),
            .init(id: "streak7", title: "7 gün seri", icon: "🗓️", metric: .streak, goal: 7, xp: 200, coins: 80),
            .init(id: "streak30", title: "30 gün seri — efsane!", icon: "🔥", metric: .streak, goal: 30, xp: 1000, coins: 400),
            .init(id: "goal5", title: "5 gün günlük hedefi tuttur", icon: "🎯", metric: .goalDays, goal: 5, xp: 150, coins: 60),
            .init(id: "xp5000", title: "5000 XP topla", icon: "⚡", metric: .xp, goal: 5000, xp: 300, coins: 100),
            .init(id: "crit10", title: "Bosslara 10 kritik vuruş", icon: "💥", metric: .crits, goal: 10, xp: 120, coins: 50),
            .init(id: "rich", title: "Toplam 1000 altın kazan", icon: "🪙", metric: .coinsEarned, goal: 1000, xp: 150, coins: 0),
            .init(id: "cert3", title: "3 kazanım belgesi al", icon: "📜", metric: .certificates, goal: 3, xp: 150, coins: 60),
            .init(id: "takdir1", title: "İlk Takdir Belgeni al", icon: "🥇", metric: .takdir, goal: 1, xp: 200, coins: 80),
            .init(id: "takdir7", title: "7 temada Takdir al", icon: "👑", metric: .takdir, goal: 7, xp: 1000, coins: 400),
        ]
        q += store.continents.map {
            Quest(id: "cont_\($0.id)", title: "\($0.name) fethedildi", icon: $0.emoji, metric: .continent($0.id),
                  goal: 1, xp: $0.isFinal ? 300 : 100, coins: $0.isFinal ? 200 : 50)
        }
        return q
    }

    static let daily: [DailyQuest] = [
        .init(id: "d_solve10", title: "Bugün 10 soru çöz", icon: "✏️", metric: .solved, goal: 10, coins: 15),
        .init(id: "d_level2", title: "Bugün 2 bölüm bitir", icon: "⭐", metric: .levels, goal: 2, coins: 20),
        .init(id: "d_combo5", title: "Bugün üst üste 5 doğru yap", icon: "🔥", metric: .combo, goal: 5, coins: 20),
        .init(id: "d_goal", title: "Günlük hedefi tamamla (\(Economy.dailyGoal) soru)", icon: "🎯", metric: .goal, goal: Economy.dailyGoal, coins: 30),
    ]
}
