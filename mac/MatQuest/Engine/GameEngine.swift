//
//  GameEngine.swift
//  MatQuest (macOS)
//
//  Uygulamanın beyni. Tüm oyun kuralları burada; görünümler (View) sadece çizer ve
//  kullanıcı hareketini motora iletir. SwiftData `ModelContext` üzerinden kalıcı kayıt yapar.
//
//  Akış:  Dünya Haritası → Kıta yolu → [Ders → Bölümler (Temel/Usta) → Tekrar → Şifreli Kapı → Boss]
//         Boss yenilince: Kazanım Belgesi (Teşekkür/Takdir) + sonraki kıtanın kilidi açılır.
//

import Foundation
import Observation
import SwiftData
import SwiftUI

// MARK: - Yönlendirme

enum Section: String, CaseIterable, Identifiable {
    case map, notebook, rewards, certificates, profile
    var id: String { rawValue }
    var title: String {
        switch self {
        case .map: return "Harita"
        case .notebook: return "Kavram Defteri"
        case .rewards: return "Ödüller & Görevler"
        case .certificates: return "Belgeler"
        case .profile: return "Profil"
        }
    }
    var icon: String {
        switch self {
        case .map: return "map"
        case .notebook: return "book.closed"
        case .rewards: return "gift"
        case .certificates: return "rosette"
        case .profile: return "person.crop.circle"
        }
    }
}

enum Screen: Equatable {
    case world
    case continent(String, highlight: Int?)
    case lesson
    case quiz
    case quizResult
    case riddle
    case boss
    case bossResult
}

struct Toast: Identifiable, Equatable {
    let id = UUID()
    let text: String
    var tint: Color = .white
}

// MARK: - Oturumlar

@Observable
final class LessonSession {
    let continent: Continent
    let nodeIndex: Int
    var index = 0
    init(continent: Continent, nodeIndex: Int) { self.continent = continent; self.nodeIndex = nodeIndex }
}

@Observable
final class QuizSession {
    let continent: Continent
    let node: PathNode
    let title: String
    var queue: [LiveQuestion]
    let total: Int
    var done = 0
    var mistakes = 0
    var combo = 0
    var xp = 0
    var coins = 0
    // Mevcut soru durumu
    var answered = false
    var chosen: String?
    var hintShown = false
    var guideShown = false          // 🧭 parayla açılan rehber (cevaptan önce)
    var solutionShown = false       // yanlıştan sonra ücretsiz çözüm
    var lastGain = 0
    /// Temel bölümlerin başında gösterilen çözümlü örnek
    var workedExample: LiveQuestion?

    var current: LiveQuestion? { queue.first }
    var progress: Double { total == 0 ? 0 : Double(done) / Double(total) }

    init(continent: Continent, node: PathNode, title: String, queue: [LiveQuestion]) {
        self.continent = continent
        self.node = node
        self.title = title
        self.queue = queue
        self.total = queue.count
    }
}

struct QuizResult {
    let continent: Continent
    let node: PathNode
    let title: String
    let stars: Int
    let accuracy: Int
    let mistakes: Int
    let xp: Int
    let coins: Int
    let perfect: Bool
    let unlocked: PathNode?
}

@Observable
final class RiddleSession {
    let continent: Continent
    let nodeIndex: Int
    var step = 0
    var input = ""
    var hintShown = false
    var solutionShown = false
    var wrongShake = 0
    var opened = false
    init(continent: Continent, nodeIndex: Int) { self.continent = continent; self.nodeIndex = nodeIndex }
    var riddle: Riddle? { step < continent.riddles.count ? continent.riddles[step] : nil }
}

@Observable
final class BossSession {
    let continent: Continent
    let nodeIndex: Int
    let maxHP: Int
    var hp: Int
    let maxHearts: Int
    var hearts: Int
    var combo = 0
    var question: LiveQuestion?
    var answered = false
    var chosen: String?
    var solutionShown = false
    var potionUsed = false
    var lostHeart = false
    // animasyon tetikleyicileri
    var hitCount = 0
    var lastDamage = 0
    var lastCrit = false
    var hurtCount = 0
    var taunt: String
    let gens: [String]
    var used = Set<String>()

    init(continent: Continent, nodeIndex: Int, gens: [String]) {
        self.continent = continent
        self.nodeIndex = nodeIndex
        self.gens = gens
        let final = continent.isFinal
        maxHP = final ? Economy.finalBossHP : Economy.bossHP
        hp = maxHP
        maxHearts = final ? Economy.finalBossHearts : Economy.bossHearts
        hearts = maxHearts
        taunt = continent.boss.taunt
    }
}

struct BossResult {
    let continent: Continent
    let won: Bool
    let firstWin: Bool
    let xp: Int
    let coins: Int
    let heartsLeft: Int
    let hpLeft: Int
    let certificate: EarnedCertificate?
    let nextContinent: Continent?
}

// MARK: - Motor

@MainActor
@Observable
final class GameEngine {
    let store = ContentStore.shared
    let context: ModelContext
    private(set) var profile: PlayerProfile

    var section: Section = .map
    var screen: Screen = .world
    var toast: Toast?

    var lesson: LessonSession?
    var quiz: QuizSession?
    var quizResult: QuizResult?
    var riddle: RiddleSession?
    var boss: BossSession?
    var bossResult: BossResult?

    /// Uygulama her açıldığında günlük ödül penceresini bir kez göster
    var showDailyReward = false

    init(context: ModelContext) {
        self.context = context
        if let p = try? context.fetch(FetchDescriptor<PlayerProfile>()).first {
            profile = p
        } else {
            let p = PlayerProfile()
            context.insert(p)
            profile = p
        }
        // Her kıta için ilerleme kaydı baştan oluşturulur (görünümler sadece okur).
        for c in store.continents { _ = progress(c.id) }
        rollDay()
        showDailyReward = canClaimDailyReward
        save()
    }

    func save() {
        do { try context.save() } catch { print("Kayıt hatası:", error) }
    }

    func show(_ text: String, tint: Color = .white) {
        toast = Toast(text: text, tint: tint)
    }

    // MARK: Ekonomi

    func earn(xp: Int = 0, coins: Int = 0) {
        profile.xp += xp
        profile.coins += coins
        profile.coinsEarned += coins
    }

    /// Altın harca. Yetmiyorsa uyarı gösterir ve false döner.
    @discardableResult
    func spend(_ amount: Int, for what: String) -> Bool {
        guard profile.coins >= amount else {
            show("🪙 Yetersiz altın! \(what) için \(amount) altın gerekiyor. Soru çözerek altın kazan.", tint: .orange)
            return false
        }
        profile.coins -= amount
        save()
        return true
    }

    // MARK: Gün / seri / günlük ödül

    static let dayFormatter: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.calendar = Calendar(identifier: .gregorian)
        f.timeZone = .current
        f.dateFormat = "yyyy-MM-dd"
        return f
    }()

    static func day(_ offset: Int = 0) -> String {
        let d = Calendar.current.date(byAdding: .day, value: offset, to: Date()) ?? Date()
        return dayFormatter.string(from: d)
    }

    /// Gün değiştiyse günlük sayaçları sıfırla; seri 1 günden fazla kaçtıysa (koruyucu yoksa) sıfırla.
    func rollDay() {
        let today = Self.day()
        if profile.dailyDate != today {
            profile.dailyDate = today
            profile.dailySolved = 0
            profile.dailyLevels = 0
            profile.dailyBestCombo = 0
            profile.dailyClaimed = []
        }
        let last = profile.lastActiveDay
        if !last.isEmpty, last != today, last != Self.day(-1) {
            if profile.streakFreezes > 0, last == Self.day(-2) {
                profile.streakFreezes -= 1
                profile.lastActiveDay = Self.day(-1)          // kaçan gün koruyucuyla kapatıldı
                show("🧊 Seri Koruyucu kullanıldı, serin bozulmadı!", tint: .cyan)
            } else {
                profile.streak = 0
            }
        }
    }

    /// Bugün ilk soru çözüldüğünde seri bir artar.
    private func markActive() {
        rollDay()
        let today = Self.day()
        guard profile.lastActiveDay != today else { return }
        profile.streak = profile.lastActiveDay == Self.day(-1) ? profile.streak + 1 : 1
        profile.bestStreak = max(profile.bestStreak, profile.streak)
        profile.lastActiveDay = today
        show("🔥 Seri: \(profile.streak) gün!", tint: .orange)
    }

    var canClaimDailyReward: Bool { profile.lastRewardDay != Self.day() }

    /// Bugün açılacak kutunun takvim günü (0…6)
    var todaysRewardIndex: Int {
        profile.lastRewardDay == Self.day(-1) ? (profile.rewardCycleDay + 1) % 7 : 0
    }

    func claimDailyReward() {
        guard canClaimDailyReward else { return }
        let i = todaysRewardIndex
        let r = Economy.dailyRewards[i]
        profile.rewardCycleDay = i
        profile.lastRewardDay = Self.day()
        earn(xp: r.xp, coins: r.coins)
        save()
        show("🎁 Günlük ödül: +\(r.coins) altın" + (r.xp > 0 ? " · +\(r.xp) XP" : ""), tint: .yellow)
    }

    func buyStreakFreeze() {
        guard profile.streakFreezes < 2 else { show("🧊 En fazla 2 Seri Koruyucu taşıyabilirsin."); return }
        if spend(Economy.freezePrice, for: "Seri Koruyucu") {
            profile.streakFreezes += 1
            save()
            show("🧊 Seri Koruyucu alındı.", tint: .cyan)
        }
    }

    // MARK: İlerleme sorguları

    func progress(_ cid: String) -> ContinentProgress {
        let d = FetchDescriptor<ContinentProgress>(predicate: #Predicate { $0.continentID == cid })
        if let p = try? context.fetch(d).first { return p }
        let p = ContinentProgress(continentID: cid)
        context.insert(p)
        return p
    }

    func isUnlocked(_ c: Continent) -> Bool {
        if c.no <= 1 { return true }                         // Hazırlık ve 1. tema baştan açık
        guard let prev = store.continents.first(where: { $0.no == c.no - 1 }) else { return true }
        return progress(prev.id).bossDefeated
    }

    var learnedConceptIDs: Set<String> {
        Set(((try? context.fetch(FetchDescriptor<LearnedConcept>())) ?? []).map(\.conceptID))
    }
    var examples: [SolvedExample] {
        (try? context.fetch(FetchDescriptor<SolvedExample>(sortBy: [SortDescriptor(\.savedAt, order: .reverse)]))) ?? []
    }
    var certificates: [EarnedCertificate] {
        (try? context.fetch(FetchDescriptor<EarnedCertificate>())) ?? []
    }
    func certificate(_ cid: String) -> EarnedCertificate? { certificates.first { $0.continentID == cid } }
    var claimedQuestIDs: Set<String> {
        Set(((try? context.fetch(FetchDescriptor<ClaimedQuest>())) ?? []).map(\.questID))
    }

    // MARK: Navigasyon

    func openWorld() { section = .map; screen = .world; clearSessions() }

    func openContinent(_ c: Continent, highlight: Int? = nil) {
        guard isUnlocked(c) else {
            show("🔒 Önce önceki kıtanın bossunu yenmelisin!")
            return
        }
        clearSessions()
        section = .map
        screen = .continent(c.id, highlight: highlight)
    }

    private func clearSessions() { lesson = nil; quiz = nil; riddle = nil; boss = nil }

    func tap(_ c: Continent, node: PathNode) {
        let done = progress(c.id).completedNodes
        guard node.index <= done else {
            show("🔒 Bu bölüm kilitli. Önce sıradakini bitir!")
            return
        }
        switch node.kind {
        case .lesson: lesson = LessonSession(continent: c, nodeIndex: node.index); screen = .lesson
        case .level, .review: startQuiz(c, node: node)
        case .riddle: riddle = RiddleSession(continent: c, nodeIndex: node.index); screen = .riddle
        case .boss: startBoss(c, nodeIndex: node.index)
        }
    }

    /// Düğümü tamamla; sıradaki ilk kez açıldıysa true.
    @discardableResult
    private func complete(_ cid: String, node: Int) -> Bool {
        let p = progress(cid)
        if node == p.completedNodes {
            p.completedNodes = node + 1
            save()
            return true
        }
        save()
        return false
    }

    // MARK: Ders

    /// Kavram kartı ekranda görüldüğü an deftere eklenir.
    func learn(_ card: ConceptCard, in c: Continent) {
        guard !learnedConceptIDs.contains(card.id) else { return }
        context.insert(LearnedConcept(conceptID: card.id, continentID: c.id))
        save()
    }

    func finishLesson() {
        guard let s = lesson else { return }
        if complete(s.continent.id, node: s.nodeIndex) {
            profile.lessonsDone += 1
            earn(xp: Economy.lessonXP, coins: Economy.lessonCoins)
            show("📖 Ders bitti! Kavramlar defterde. +\(Economy.lessonXP) XP · +\(Economy.lessonCoins) 🪙", tint: .green)
        }
        save()
        openContinent(s.continent, highlight: s.nodeIndex + 1)
    }

    // MARK: Bölüm (quiz)

    func startQuiz(_ c: Continent, node: PathNode) {
        let gens: [String]
        let ramp: [Int]
        let title: String
        if node.kind == .level {
            gens = c.levels[node.topicIndex].gens
            ramp = node.ramp
            title = "Bölüm \(node.icon) · \(node.title)"
        } else {
            gens = c.allGens
            ramp = c.isFinal ? Ramp.final_ : Ramp.review
            title = "Karışık Tekrar"
        }
        let q = store.quiz(gens: gens, ramp: ramp, mixAll: node.kind == .review || c.isFinal)
        let s = QuizSession(continent: c, node: node, title: title, queue: q)
        if node.tier == .basic, let g = gens.first, let ex = store.question(gen: g, difficulty: 1) {
            s.workedExample = ex
            archive(ex, continent: c, topic: c.levels[node.topicIndex].title)
        }
        quiz = s
        screen = .quiz
    }

    /// Çözümlü örneği Kavram Defteri'ne arşivle.
    func archive(_ q: LiveQuestion, continent c: Continent, topic: String) {
        let key = q.q.id
        let d = FetchDescriptor<SolvedExample>(predicate: #Predicate { $0.key == key })
        if ((try? context.fetchCount(d)) ?? 0) > 0 { return }
        var text = q.q.t
        if let code = q.q.code { text += "\n" + code }
        context.insert(SolvedExample(key: key, continentID: c.id, topicTitle: topic, question: text,
                                     answer: q.q.a, steps: q.q.s))
        save()
    }

    func dismissExample() { quiz?.workedExample = nil }

    func buyHint() {
        guard let s = quiz, !s.hintShown else { return }
        if spend(Economy.hintPrice, for: "İpucu") { s.hintShown = true; profile.hintsBought += 1; save() }
    }

    func buyGuide() {
        guard let s = quiz, !s.guideShown, !s.answered else { return }
        if spend(Economy.guidePrice, for: "Adım Adım Rehber") { s.guideShown = true; profile.guidesBought += 1; save() }
    }

    func showSolution() {
        guard let s = quiz, !s.solutionShown else { return }
        s.solutionShown = true
        profile.solutionsRead += 1
        save()
    }

    private func recordAnswer(correct ok: Bool, cid: String) {
        markActive()
        profile.dailySolved += 1
        if profile.dailySolved == Economy.dailyGoal {
            profile.goalDays += 1
            show("🎯 Günlük hedef tamam! Harikasın.", tint: .green)
        }
        let p = progress(cid)
        if ok { profile.correct += 1; p.correct += 1 } else { profile.wrong += 1; p.wrong += 1 }
    }

    private func bumpCombo(_ combo: Int) {
        profile.bestCombo = max(profile.bestCombo, combo)
        profile.dailyBestCombo = max(profile.dailyBestCombo, combo)
    }

    func pick(_ choice: String) {
        guard let s = quiz, !s.answered, let q = s.current else { return }
        s.answered = true
        s.chosen = choice
        let ok = choice == q.q.a
        recordAnswer(correct: ok, cid: s.continent.id)
        if ok {
            // Rehber (parayla çözüm yolu) kullanıldıysa XP yarıya iner, seri artmaz
            var xp = Economy.xpForCorrect(difficulty: q.difficulty, retry: q.isRetry)
            if s.guideShown { xp /= 2 } else { s.combo += 1; bumpCombo(s.combo) }
            let coins = Economy.coinsForCorrect(retry: q.isRetry)
            earn(xp: xp, coins: coins)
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

    func nextQuestion() {
        guard let s = quiz, s.answered, !s.queue.isEmpty else { return }
        var q = s.queue.removeFirst()
        if s.chosen == q.q.a {
            s.done += 1
        } else {
            // yanlış soru sona tekrar eklenir (şıklar karıştırılarak)
            q.isRetry = true
            q.choices.shuffle()
            s.queue.append(q)
        }
        s.answered = false
        s.chosen = nil
        s.hintShown = false
        s.guideShown = false
        s.solutionShown = false
        s.lastGain = 0
        if s.queue.isEmpty { finishQuiz() }
    }

    private func finishQuiz() {
        guard let s = quiz else { return }
        let c = s.continent
        let stars = s.mistakes == 0 ? 3 : (s.mistakes <= 2 ? 2 : 1)
        let p = progress(c.id)
        if p.stars.count <= s.node.index { p.stars += Array(repeating: 0, count: s.node.index + 1 - p.stars.count) }
        p.stars[s.node.index] = max(p.stars[s.node.index], stars)
        let first = complete(c.id, node: s.node.index)
        var xp = first ? Economy.levelXPFirst : Economy.levelXPReplay
        var coins = first ? Economy.levelCoinsFirst : Economy.levelCoinsReplay
        if s.mistakes == 0 {
            xp += Economy.perfectXP
            coins += Economy.perfectCoins
            profile.perfectLevels += 1
        }
        if first { profile.levelsDone += 1 }
        if s.node.kind == .level { profile.dailyLevels += 1 }
        earn(xp: xp, coins: coins)
        save()
        let nodes = c.nodes
        let next = s.node.index + 1 < nodes.count ? nodes[s.node.index + 1] : nil
        let acc = Int((Double(s.total) / Double(s.total + s.mistakes) * 100).rounded())
        quizResult = QuizResult(continent: c, node: s.node, title: s.title, stars: stars, accuracy: acc, mistakes: s.mistakes,
                                xp: s.xp + xp, coins: s.coins + coins, perfect: s.mistakes == 0, unlocked: first ? next : nil)
        quiz = nil
        screen = .quizResult
    }

    // MARK: Zindan şifresi

    func tryRiddle() {
        guard let s = riddle, let r = s.riddle else { return }
        let typed = s.input.trimmingCharacters(in: .whitespaces)
        guard let v = Int(typed) else {
            show("Şifre bir sayı olmalı 🔢")
            return
        }
        if v == r.a {
            profile.riddlesSolved += 1
            markActive()
            earn(xp: Economy.riddleXP, coins: Economy.riddleCoins)
            show("🔓 Kilit açıldı! +\(Economy.riddleXP) XP · +\(Economy.riddleCoins) 🪙", tint: .green)
            s.step += 1
            s.input = ""
            s.hintShown = false
            s.solutionShown = false
            if s.riddle == nil {
                s.opened = true
                complete(s.continent.id, node: s.nodeIndex)
            }
            save()
        } else {
            s.wrongShake += 1
            show("❌ Yanlış şifre. İpucuna bakmayı dene!", tint: .red)
        }
    }

    // MARK: Boss

    func startBoss(_ c: Continent, nodeIndex: Int) {
        let gens = c.isFinal
            ? store.continents.filter { $0.no >= 1 && $0.no <= 7 }.flatMap(\.allGens)
            : c.allGens
        let b = BossSession(continent: c, nodeIndex: nodeIndex, gens: gens)
        boss = b
        bossResult = nil
        screen = .boss
        nextBossQuestion()
    }

    func nextBossQuestion() {
        guard let b = boss else { return }
        let ds = b.continent.isFinal ? [3] : (b.continent.id == "hazirlik" ? [1, 2, 3] : [2, 2, 3])
        if let g = b.gens.randomElement(), let q = store.question(gen: g, difficulty: ds.randomElement()!, avoid: b.used) {
            b.used.insert(q.q.id)
            b.question = q
        }
        b.answered = false
        b.chosen = nil
        b.solutionShown = false
    }

    func bossPick(_ choice: String) {
        guard let b = boss, !b.answered, let q = b.question else { return }
        b.answered = true
        b.chosen = choice
        let ok = choice == q.q.a
        recordAnswer(correct: ok, cid: b.continent.id)
        if ok {
            b.combo += 1
            bumpCombo(b.combo)
            let crit = Double.random(in: 0..<1) < Economy.critChance
            let dmg = Economy.bossDamage(difficulty: q.difficulty, combo: b.combo, final: b.continent.isFinal, crit: crit)
            if crit { profile.crits += 1 }
            earn(xp: Economy.xpForCorrect(difficulty: q.difficulty, retry: false), coins: Economy.coinsForCorrect(retry: false))
            b.hp = max(0, b.hp - dmg)
            b.lastDamage = dmg
            b.lastCrit = crit
            b.hitCount += 1
            b.taunt = ["Ahh! Bu acıttı!", "Şanslı vuruş…", "Nasıl bildin bunu?!", "Formülleri biliyorsun demek…",
                       "Dur bakalım, daha bitmedi!"].randomElement()!
            save()
            Task { @MainActor in
                try? await Task.sleep(for: .milliseconds(900))
                guard self.boss === b else { return }
                if b.hp <= 0 { self.bossWin() } else { self.nextBossQuestion() }
            }
        } else {
            b.combo = 0
            b.hearts -= 1
            b.lostHeart = true
            b.hurtCount += 1
            b.taunt = ["Hahaha! Yanlış!", "Bu kadar mı?", "Bir can daha gitti!"].randomElement()!
            save()
        }
    }

    func bossShowSolution() {
        guard let b = boss, !b.solutionShown else { return }
        b.solutionShown = true
        profile.solutionsRead += 1
        save()
    }

    func bossContinueAfterWrong() {
        guard let b = boss else { return }
        if b.hearts <= 0 { bossLose() } else { nextBossQuestion() }
    }

    func drinkPotion() {
        guard let b = boss, !b.potionUsed, b.hearts < b.maxHearts else {
            show("🧪 Can iksiri savaş başına 1 kez ve canın eksikken içilir.")
            return
        }
        if spend(Economy.potionPrice, for: "Can İksiri") {
            b.potionUsed = true
            b.hearts += 1
            show("🧪 +1 can!", tint: .pink)
        }
    }

    private func bossLose() {
        guard let b = boss else { return }
        bossResult = BossResult(continent: b.continent, won: false, firstWin: false, xp: 0, coins: 0, heartsLeft: 0,
                                hpLeft: b.hp, certificate: nil, nextContinent: nil)
        screen = .bossResult
    }

    private func bossWin() {
        guard let b = boss else { return }
        let c = b.continent
        let p = progress(c.id)
        let first = !p.bossDefeated
        complete(c.id, node: b.nodeIndex)
        p.bossDefeated = true
        let xp = first ? (c.isFinal ? Economy.finalBossXP : Economy.bossXP) : 40
        let coins = first ? (c.isFinal ? Economy.finalBossCoins : Economy.bossCoins) : 15
        if first { profile.bossesDefeated += 1 }
        if b.hearts == b.maxHearts && !b.potionUsed { profile.flawlessBosses += 1 }
        earn(xp: xp, coins: coins)
        let cert = issueCertificate(for: c)
        save()
        let next = store.continents.first { $0.no == c.no + 1 }
        bossResult = BossResult(continent: c, won: true, firstWin: first, xp: xp, coins: coins, heartsLeft: b.hearts,
                                hpLeft: 0, certificate: cert, nextContinent: first ? next : nil)
        screen = .bossResult
    }

    // MARK: Belgeler

    /// Boss yenilince belge verilir; tekrar oynanıp not yükselirse belge güncellenir.
    @discardableResult
    func issueCertificate(for c: Continent) -> EarnedCertificate {
        let score = progress(c.id).accuracy
        var honor = HonorLevel.forScore(score)
        if c.isFinal, honor == .takdir {
            let themes = store.continents.filter { $0.no >= 1 && $0.no <= 7 }
            let allTakdir = themes.allSatisfy { certificate($0.id)?.honor == HonorLevel.takdir.rawValue }
            if allTakdir { honor = .yuksekOnur }
        }
        let name = profile.name.isEmpty ? "Öğrenci" : profile.name
        if let old = certificate(c.id) {
            if score > old.score || old.studentName != name {
                old.score = max(score, old.score)
                old.honor = honor.rawValue
                old.studentName = name
                old.verifyCode = CertificateService.code(name: name, continent: c, score: old.score, date: old.issuedAt)
            }
            return old
        }
        let now = Date()
        let cert = EarnedCertificate(continentID: c.id, studentName: name, score: score, honor: honor.rawValue,
                                     verifyCode: CertificateService.code(name: name, continent: c, score: score, date: now),
                                     issuedAt: now)
        context.insert(cert)
        return cert
    }

    /// İsim değişince var olan belgeler yeni isimle yeniden imzalanır.
    func rename(_ name: String) {
        profile.name = name.trimmingCharacters(in: .whitespaces)
        for cert in certificates {
            guard let c = store.continent(cert.continentID) else { continue }
            cert.studentName = profile.name.isEmpty ? "Öğrenci" : profile.name
            cert.verifyCode = CertificateService.code(name: cert.studentName, continent: c, score: cert.score, date: cert.issuedAt)
        }
        save()
    }

    // MARK: Görevler

    func value(of q: Quest) -> Int {
        let p = profile
        switch q.metric {
        case .lessons: return p.lessonsDone
        case .levels: return p.levelsDone
        case .perfect: return p.perfectLevels
        case .correct: return p.correct
        case .bestCombo: return p.bestCombo
        case .riddles: return p.riddlesSolved
        case .bosses: return p.bossesDefeated
        case .flawless: return p.flawlessBosses
        case .concepts: return learnedConceptIDs.count
        case .examples: return examples.count
        case .solutions: return p.solutionsRead
        case .streak: return p.bestStreak
        case .goalDays: return p.goalDays
        case .xp: return p.xp
        case .crits: return p.crits
        case .coinsEarned: return p.coinsEarned
        case .certificates: return certificates.count
        case .takdir: return certificates.filter { $0.honor == HonorLevel.takdir.rawValue || $0.honor == HonorLevel.yuksekOnur.rawValue }.count
        case .continent(let id): return progress(id).bossDefeated ? 1 : 0
        }
    }

    func value(of q: DailyQuest) -> Int {
        switch q.metric {
        case .solved, .goal: return profile.dailySolved
        case .levels: return profile.dailyLevels
        case .combo: return profile.dailyBestCombo
        }
    }

    var claimableCount: Int {
        let claimed = claimedQuestIDs
        let a = Quests.all.filter { value(of: $0) >= $0.goal && !claimed.contains($0.id) }.count
        let b = Quests.daily.filter { value(of: $0) >= $0.goal && !profile.dailyClaimed.contains($0.id) }.count
        return a + b + (canClaimDailyReward ? 1 : 0)
    }

    func claim(_ q: Quest) {
        guard value(of: q) >= q.goal, !claimedQuestIDs.contains(q.id) else { return }
        context.insert(ClaimedQuest(questID: q.id))
        earn(xp: q.xp, coins: q.coins)
        save()
        show("\(q.icon) Görev ödülü: +\(q.xp) XP · +\(q.coins) 🪙", tint: .yellow)
    }

    func claim(_ q: DailyQuest) {
        rollDay()
        guard value(of: q) >= q.goal, !profile.dailyClaimed.contains(q.id) else { return }
        profile.dailyClaimed.append(q.id)
        earn(coins: q.coins)
        save()
        show("\(q.icon) Günlük görev: +\(q.coins) 🪙", tint: .yellow)
    }

    // MARK: Sıfırlama (Profil → Tehlikeli bölge)

    func resetAll() {
        try? context.delete(model: ContinentProgress.self)
        try? context.delete(model: LearnedConcept.self)
        try? context.delete(model: SolvedExample.self)
        try? context.delete(model: EarnedCertificate.self)
        try? context.delete(model: ClaimedQuest.self)
        context.delete(profile)
        let p = PlayerProfile()
        context.insert(p)
        profile = p
        save()
        for c in store.continents { _ = progress(c.id) }
        section = .map
        save()
        openWorld()
        show("Tüm ilerleme sıfırlandı.")
    }
}
