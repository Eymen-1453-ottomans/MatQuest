//
//  Content.swift
//  MatQuest (macOS)
//
//  Salt-okunur müfredat içeriği: kıtalar, dersler (kavram kartları), şifreli kapılar,
//  bosslar ve soru bankası. Hepsi uygulama paketindeki JSON dosyalarından yüklenir:
//    • Resources/content.json   → 9 kıta (MEB 10. sınıf Maarif Modeli, 7 tema + hazırlık + final)
//    • Resources/questions.json → 50 konu × 3 zorluk, adım adım çözümlü ~4500 soru
//
//  İçerik JSON'da olduğu için yeni konu/soru eklemek koda dokunmadan yapılabilir;
//  aynı dosyalar ileride Android (Kotlin) sürümünde de birebir kullanılabilir.
//

import Foundation
import SwiftUI

// MARK: - Kıta

struct Continent: Codable, Identifiable, Hashable {
    let id: String
    let no: Int
    let name: String
    let unit: String
    let emoji: String
    let colors: [String]          // arka plan degradesi (koyu → açık)
    let accent: String            // vurgu rengi
    let story: String
    let gate: String              // şifreli kapının adı
    let boss: Boss
    let levels: [Topic]
    let lesson: [ConceptCard]
    let riddles: [Riddle]
    let outcomes: [String]        // belgede yazan kazanımlar
    let single: Bool              // true → konu başına tek bölüm (Hazırlık & Final)

    var isFinal: Bool { id == "final" }
    var accentColor: Color { Color(hex: accent) }
    var palette: [Color] { colors.map { Color(hex: $0) } }
    /// "Tema 4 · Nicelikler ve Değişimler" → "Nicelikler ve Değişimler"
    var shortUnit: String { unit.components(separatedBy: "·").last?.trimmingCharacters(in: .whitespaces) ?? unit }

    static func == (l: Continent, r: Continent) -> Bool { l.id == r.id }
    func hash(into h: inout Hasher) { h.combine(id) }
}

struct Boss: Codable, Hashable {
    let name: String
    let emoji: String
    let taunt: String
}

struct Topic: Codable, Hashable {
    let title: String
    let gens: [String]            // soru bankasındaki konu anahtarları
}

struct ConceptCard: Codable, Identifiable, Hashable {
    let id: String
    let title: String
    let body: String
    let formula: String
    let example: String
}

struct Riddle: Codable, Hashable {
    let story: String
    let q: String
    let a: Int
    let hint: String
    let sol: String
}

// MARK: - Harita düğümü (Duolingo yolu)

enum NodeKind: String, Codable { case lesson, level, review, riddle, boss }
enum Tier: String, Codable { case basic = "Temel", master = "Usta", single = "" }

struct PathNode: Identifiable, Hashable {
    let index: Int
    let kind: NodeKind
    let title: String
    let icon: String
    var topicIndex: Int = 0
    var tier: Tier = .single
    var ramp: [Int] = []          // bölümdeki soruların zorluk sırası

    var id: Int { index }
}

/// Zorluk rampaları — kısa bölümler (5 soru), hiç bilmeyen öğrenciye göre ayarlı.
enum Ramp {
    static let basic  = [1, 1, 1, 2, 2]      // Temel: önce çözümlü örnek + kolay sorular
    static let master = [2, 2, 3, 3, 3]      // Usta
    static let single = [1, 1, 2, 2, 3]      // Hazırlık
    static let final_ = [2, 3, 3, 3, 3, 3]   // Final
    static let review = [1, 2, 2, 3, 3, 3]   // Karışık tekrar
}

extension Continent {
    /// Kıtanın yol düğümleri: Ders → her konu (Temel + Usta) → Karışık Tekrar → Şifreli Kapı → Boss
    var nodes: [PathNode] {
        var out = [PathNode(index: 0, kind: .lesson, title: "Ders: \(shortUnit)", icon: "📖")]
        var k = 0
        for (i, topic) in levels.enumerated() {
            if single {
                k += 1
                out.append(PathNode(index: out.count, kind: .level, title: topic.title, icon: "\(k)",
                                    topicIndex: i, tier: .single, ramp: isFinal ? Ramp.final_ : Ramp.single))
            } else {
                for (tier, ramp) in [(Tier.basic, Ramp.basic), (Tier.master, Ramp.master)] {
                    k += 1
                    out.append(PathNode(index: out.count, kind: .level, title: "\(topic.title) · \(tier.rawValue)",
                                        icon: "\(k)", topicIndex: i, tier: tier, ramp: ramp))
                }
            }
        }
        out.append(PathNode(index: out.count, kind: .review, title: "Karışık Tekrar", icon: "🔁"))
        out.append(PathNode(index: out.count, kind: .riddle, title: gate, icon: "🔐"))
        out.append(PathNode(index: out.count, kind: .boss, title: boss.name, icon: boss.emoji))
        return out
    }
    var allGens: [String] { levels.flatMap(\.gens) }
}

// MARK: - Soru

struct TwoWayTable: Codable, Hashable {
    let head: [String]
    let rows: [[String]]
}

/// Soru bankasındaki bir soru. Kısa anahtarlar JSON boyutunu küçük tutmak içindir.
struct Question: Codable, Hashable, Identifiable {
    let t: String                 // soru metni
    let a: String                 // doğru cevap
    let c: [String]               // 4 şık
    let s: [String]               // adım adım çözüm
    let h: String                 // ipucu
    let tb: TwoWayTable?          // iki yönlü tablo (istatistik / olasılık)
    let code: String?             // algoritma kodu (Tema 5)

    var id: String { t + (code ?? "") + (tb?.rows.description ?? "") }
    var text: String { t }
    var answer: String { a }
    var steps: [String] { s }
    var hint: String { h }
}

/// Oturum içinde kullanılan soru örneği (şıklar karıştırılmış, zorluk ve tekrar bilgisiyle).
struct LiveQuestion: Identifiable, Hashable {
    let id = UUID()
    let q: Question
    let gen: String
    let difficulty: Int
    var choices: [String]
    var isRetry = false
}

// MARK: - İçerik deposu

@MainActor
final class ContentStore {
    static let shared = ContentStore()

    let continents: [Continent]
    private let bank: [String: [String: [Question]]]

    private init() {
        struct Root: Codable { let continents: [Continent] }
        continents = Self.load(Root.self, "content")?.continents ?? []
        bank = Self.load([String: [String: [Question]]].self, "questions") ?? [:]
    }

    private static func load<T: Decodable>(_ type: T.Type, _ name: String) -> T? {
        guard let url = Bundle.main.url(forResource: name, withExtension: "json"),
              let data = try? Data(contentsOf: url) else {
            assertionFailure("\(name).json pakette bulunamadı")
            return nil
        }
        do { return try JSONDecoder().decode(T.self, from: data) }
        catch { assertionFailure("\(name).json çözümlenemedi: \(error)"); return nil }
    }

    func continent(_ id: String) -> Continent? { continents.first { $0.id == id } }

    var allConcepts: [(Continent, ConceptCard)] {
        continents.flatMap { c in c.lesson.map { (c, $0) } }
    }
    var totalConcepts: Int { continents.reduce(0) { $0 + $1.lesson.count } }
    var totalLevels: Int { continents.reduce(0) { $0 + $1.nodes.filter { $0.kind == .level }.count } }

    /// Konudan (gen) istenen zorlukta, `avoid` içinde olmayan rastgele bir soru.
    func question(gen: String, difficulty d: Int, avoid: Set<String> = []) -> LiveQuestion? {
        guard let pool = bank[gen]?[String(d)] ?? bank[gen]?["2"], !pool.isEmpty else { return nil }
        let fresh = pool.filter { !avoid.contains($0.id) }
        let q = (fresh.isEmpty ? pool : fresh).randomElement()!
        return LiveQuestion(q: q, gen: gen, difficulty: d, choices: q.c.shuffled())
    }

    /// Bir bölüm için soru listesi: rampadaki her zorluk için bir soru.
    func quiz(gens: [String], ramp: [Int], mixAll: Bool) -> [LiveQuestion] {
        var used = Set<String>(), out: [LiveQuestion] = []
        var pool = gens.shuffled()
        for d in ramp {
            if pool.isEmpty { pool = gens.shuffled() }
            let g = mixAll ? pool.removeLast() : gens.randomElement()!
            if let q = question(gen: g, difficulty: d, avoid: used) {
                used.insert(q.q.id)
                out.append(q)
            }
        }
        return out
    }
}

// MARK: - Renk yardımcısı

extension Color {
    init(hex: String) {
        var s = hex.trimmingCharacters(in: .whitespaces)
        if s.hasPrefix("#") { s.removeFirst() }
        var v: UInt64 = 0
        Scanner(string: s).scanHexInt64(&v)
        self.init(.sRGB,
                  red: Double((v >> 16) & 0xFF) / 255,
                  green: Double((v >> 8) & 0xFF) / 255,
                  blue: Double(v & 0xFF) / 255,
                  opacity: 1)
    }
}

extension String {
    /// Türkçe büyük harf: i → İ, ı → I
    var trUpper: String { uppercased(with: Locale(identifier: "tr_TR")) }
}
