//
//  PlayViews.swift
//  MatQuest (macOS)
//
//  Ders (kavram kartları), bölüm (soru) ekranı, "Önce örneği izle", bölüm sonu ekranı
//  ve bunların ortak parçaları: soru kartı (tablo + algoritma kodu), şıklar, çözüm kutusu.
//

import SwiftUI

// MARK: - Ortak parçalar

/// Soru metni + varsa iki yönlü tablo + varsa algoritma kodu
struct QuestionCard: View {
    let q: Question
    var accent: Color
    var size: CGFloat = 22

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(q.t).font(.system(size: size, weight: .bold, design: .rounded)).fixedSize(horizontal: false, vertical: true)
            if let tb = q.tb { TableView(table: tb, accent: accent) }
            if let code = q.code { CodeView(code: code) }
        }
        .glassCard(accent, padding: 22, radius: 26)
    }
}

struct TableView: View {
    let table: TwoWayTable
    let accent: Color

    var body: some View {
        Grid(horizontalSpacing: 4, verticalSpacing: 0) {
            GridRow {
                ForEach(Array(table.head.enumerated()), id: \.offset) { i, h in
                    Text(h).font(.system(size: 13, weight: .bold)).foregroundStyle(accent)
                        .frame(maxWidth: .infinity, minHeight: 34).gridColumnAlignment(i == 0 ? .leading : .center)
                }
            }
            ForEach(Array(table.rows.enumerated()), id: \.offset) { r, row in
                Divider().gridCellUnsizedAxes(.horizontal).opacity(r == table.rows.count - 1 ? 0.6 : 0.25)
                GridRow {
                    ForEach(Array(row.enumerated()), id: \.offset) { i, v in
                        let blank = v == "?" || v == "x"
                        Text(v)
                            .font(i == 0 ? .system(size: 14, weight: .semibold) : Theme.mono(16, blank ? .heavy : .medium))
                            .foregroundStyle(blank ? Theme.gold : .white)
                            .frame(maxWidth: .infinity, minHeight: 36)
                            .background(blank ? Theme.gold.opacity(0.18) : .clear, in: .rect(cornerRadius: 8))
                    }
                }
            }
        }
        .padding(10)
        .liquidGlass(nil, radius: 16)
    }
}

struct CodeView: View {
    let code: String
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("▍algoritma").font(Theme.mono(11)).foregroundStyle(Theme.green)
            ForEach(Array(code.split(separator: "\n", omittingEmptySubsequences: false).enumerated()), id: \.offset) { i, line in
                HStack(alignment: .top, spacing: 12) {
                    Text("\(i + 1)").font(Theme.mono(13)).foregroundStyle(.white.opacity(0.35)).frame(width: 18, alignment: .trailing)
                    Text(String(line)).font(Theme.mono(15, .medium)).foregroundStyle(Color(hex: "#c8ffe9"))
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(hex: "#050812").opacity(0.7), in: .rect(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Theme.green.opacity(0.4)))
    }
}

struct OptionButton: View {
    let letter: String
    let text: String
    let state: OptionState
    let action: () -> Void

    enum OptionState { case idle, correct, wrong, dimmed }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Text(letter).font(Theme.mono(14, .bold)).frame(width: 32, height: 32)
                    .background(.white.opacity(0.14), in: .rect(cornerRadius: 10))
                Text(text).font(.system(size: 18, weight: .semibold)).multilineTextAlignment(.leading)
                Spacer()
                switch state {
                case .correct: Image(systemName: "checkmark.circle.fill").foregroundStyle(Theme.green).font(.title2)
                case .wrong: Image(systemName: "xmark.circle.fill").foregroundStyle(Theme.red).font(.title2)
                default: EmptyView()
                }
            }
            .padding(16)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .liquidGlass(tint, radius: 20, interactive: state == .idle)
        .opacity(state == .dimmed ? 0.45 : 1)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(tint ?? .clear, lineWidth: state == .idle || state == .dimmed ? 0 : 2))
        .disabled(state != .idle)
    }

    private var tint: Color? {
        switch state {
        case .correct: return Theme.green
        case .wrong: return Theme.red
        default: return nil
        }
    }
}

/// Dört şık. Klavyeden 1-4 ile de seçilebilir.
struct OptionsList: View {
    let q: LiveQuestion
    let answered: Bool
    let chosen: String?
    let onPick: (String) -> Void

    var body: some View {
        GlassEffectContainer(spacing: 10) {
            VStack(spacing: 10) {
                ForEach(Array(q.choices.enumerated()), id: \.offset) { i, ch in
                    OptionButton(letter: ["A", "B", "C", "D"][i], text: ch, state: state(ch)) { onPick(ch) }
                        .keyboardShortcut(KeyEquivalent(Character("\(i + 1)")), modifiers: [])
                }
            }
        }
    }

    private func state(_ ch: String) -> OptionButton.OptionState {
        guard answered else { return .idle }
        if ch == q.q.a { return .correct }
        if ch == chosen { return .wrong }
        return .dimmed
    }
}

struct SolutionBox: View {
    let q: Question
    let accent: Color
    var showAnswer = true
    var title = "Adım adım çözüm"

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Label(title, systemImage: "brain.head.profile").font(.headline).foregroundStyle(accent)
            ForEach(Array(q.s.enumerated()), id: \.offset) { i, step in
                HStack(alignment: .top, spacing: 12) {
                    Text(String(format: "%02d", i + 1)).font(Theme.mono(12)).foregroundStyle(accent)
                    Text(step).font(.system(size: 16)).fixedSize(horizontal: false, vertical: true)
                }
                .opacity(showAnswer || i < q.s.count - 1 ? 1 : 0.0)
            }
            if showAnswer {
                Text("✔ Cevap: \(q.a)").font(.system(size: 16, weight: .bold)).foregroundStyle(Theme.green)
            } else {
                Text("Son adımı sen tamamla 👆").font(.callout).foregroundStyle(Theme.gold)
            }
        }
        .glassCard(accent, padding: 18, radius: 20)
    }
}

private func difficultyPill(_ d: Int) -> some View {
    let (t, c): (String, Color) = d == 1 ? ("KOLAY", Theme.green) : (d == 2 ? ("ORTA", Theme.gold) : ("ZOR", Theme.red))
    return Pill(text: t, color: c)
}

// MARK: - Ders

struct LessonView: View {
    @Environment(GameEngine.self) private var engine
    @Bindable var session: LessonSession

    var body: some View {
        let c = session.continent
        let cards = c.lesson
        let card = cards[session.index]
        let last = session.index == cards.count - 1
        ScrollView {
            VStack(spacing: 18) {
                ScreenHeader(title: "📖 Ders · \(c.name)", accent: c.accentColor) { engine.openContinent(c) }
                HStack(spacing: 6) {
                    ForEach(cards.indices, id: \.self) { i in
                        Capsule().fill(i <= session.index ? c.accentColor : .white.opacity(0.25))
                            .frame(width: i == session.index ? 26 : 9, height: 9)
                    }
                }
                .animation(.spring, value: session.index)

                VStack(alignment: .leading, spacing: 16) {
                    HStack {
                        Text("KAVRAM \(session.index + 1)/\(cards.count)").font(Theme.mono(11)).foregroundStyle(c.accentColor)
                        Spacer()
                        Pill(text: "📓 Deftere eklendi", color: Theme.green)
                    }
                    Text(card.title).font(Theme.title(30))
                    Text(card.body).font(.system(size: 18)).foregroundStyle(.white.opacity(0.93))
                        .fixedSize(horizontal: false, vertical: true).lineSpacing(3)
                    VStack(alignment: .leading, spacing: 6) {
                        Text("ƒ formül").font(Theme.mono(11)).foregroundStyle(c.accentColor)
                        Text(card.formula).font(Theme.mono(17, .bold)).textSelection(.enabled)
                    }
                    .glassCard(c.accentColor, padding: 16, radius: 18)
                    VStack(alignment: .leading, spacing: 6) {
                        Label("Örnek", systemImage: "pencil.and.outline").font(.headline).foregroundStyle(Theme.green)
                        Text(card.example).font(.system(size: 17))
                    }
                    .glassCard(Theme.green, padding: 16, radius: 18)
                }
                .glassCard(c.accentColor, padding: 26, radius: 30)
                .id(card.id)
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))

                HStack(spacing: 12) {
                    if session.index > 0 {
                        Button { withAnimation(.smooth) { session.index -= 1 } } label: {
                            Text("← Geri").frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.glass).controlSize(.extraLarge)
                        .keyboardShortcut(.leftArrow, modifiers: [])
                    }
                    Button {
                        if last { engine.finishLesson() } else { withAnimation(.smooth) { session.index += 1 } }
                    } label: {
                        Text(last ? "Dersi Bitir ✓" : "Anladım →").frame(maxWidth: .infinity).fontWeight(.bold)
                    }
                    .buttonStyle(.glassProminent).tint(c.accentColor).controlSize(.extraLarge)
                    .keyboardShortcut(.defaultAction)
                }
            }
            .padding(28)
            .frame(maxWidth: 780)
            .frame(maxWidth: .infinity)
        }
        .onAppear { engine.learn(card, in: c) }
        .onChange(of: session.index) { _, i in engine.learn(cards[i], in: c) }
    }
}

// MARK: - Bölüm

struct QuizView: View {
    @Environment(GameEngine.self) private var engine
    @Bindable var session: QuizSession

    var body: some View {
        let c = session.continent
        ScrollView {
            VStack(spacing: 16) {
                if let ex = session.workedExample {
                    workedExample(ex, c: c)
                } else if let q = session.current {
                    question(q, c: c)
                }
            }
            .padding(28)
            .frame(maxWidth: 780)
            .frame(maxWidth: .infinity)
        }
    }

    // "👀 Önce örneği izle"
    @ViewBuilder
    private func workedExample(_ ex: LiveQuestion, c: Continent) -> some View {
        ScreenHeader(title: "// \(session.title)", accent: c.accentColor) { engine.openContinent(c) }
        VStack(alignment: .leading, spacing: 4) {
            Text("👀 Önce örneği izle").font(Theme.title(24))
            Text("Bu konudaki sorular böyle çözülür. Adımları oku, sonra sıra sende! (Örnek, Kavram Defteri'ne arşivlendi.)")
                .foregroundStyle(.white.opacity(0.85))
        }
        .glassCard(Theme.gold)
        QuestionCard(q: ex.q, accent: c.accentColor, size: 20)
        if !ex.q.h.isEmpty {
            Label(ex.q.h, systemImage: "lightbulb.fill").foregroundStyle(Theme.gold).glassCard(Theme.gold, padding: 14, radius: 16)
        }
        SolutionBox(q: ex.q, accent: c.accentColor)
        Button { withAnimation(.smooth) { engine.dismissExample() } } label: {
            Text("✍️ Şimdi sen dene →").frame(maxWidth: .infinity).fontWeight(.bold)
        }
        .buttonStyle(.glassProminent).tint(c.accentColor).controlSize(.extraLarge)
        .keyboardShortcut(.defaultAction)
    }

    @ViewBuilder
    private func question(_ q: LiveQuestion, c: Continent) -> some View {
        HStack(spacing: 12) {
            Button { engine.openContinent(c) } label: { Image(systemName: "xmark").font(.headline) }
                .buttonStyle(.glass).keyboardShortcut(.cancelAction)
            GlowBar(value: session.progress, color: c.accentColor, height: 12)
            Pill(text: "🔥 \(session.combo)", color: Theme.orange)
        }
        HStack(spacing: 8) {
            Text("// \(session.title)").font(Theme.mono(12)).foregroundStyle(c.accentColor).lineLimit(1)
            Spacer()
            if q.isRetry { Pill(text: "TEKRAR", color: Theme.gold) }
            difficultyPill(q.difficulty)
        }
        QuestionCard(q: q.q, accent: c.accentColor)

        // Altınla yardım (cevaplamadan önce)
        if !session.answered {
            HStack(spacing: 10) {
                if session.hintShown {
                    Label(q.q.h, systemImage: "lightbulb.fill").foregroundStyle(Theme.gold)
                        .glassCard(Theme.gold, padding: 12, radius: 16)
                } else if !q.q.h.isEmpty {
                    Button { engine.buyHint() } label: { Label("İpucu · \(Economy.hintPrice) 🪙", systemImage: "lightbulb") }
                        .buttonStyle(.glass).tint(Theme.gold)
                }
                if !session.guideShown {
                    Button { engine.buyGuide() } label: { Label("Adım adım rehber · \(Economy.guidePrice) 🪙", systemImage: "map") }
                        .buttonStyle(.glass)
                }
                Spacer()
            }
            if session.guideShown {
                SolutionBox(q: q.q, accent: Theme.gold, showAnswer: false, title: "🧭 Rehber (XP yarıya iner)")
            }
        }

        OptionsList(q: q, answered: session.answered, chosen: session.chosen) { engine.pick($0) }

        if session.answered {
            let ok = session.chosen == q.q.a
            VStack(alignment: .leading, spacing: 4) {
                Text(ok ? "✔ Doğru!  " + (session.lastGain > 0 ? "+\(session.lastGain) XP · +\(Economy.coinsForCorrect(retry: q.isRetry)) 🪙" : "")
                        : "✘ Olmadı. Doğru cevap: \(q.q.a)")
                    .font(.system(size: 18, weight: .bold)).foregroundStyle(ok ? Theme.green : Theme.red)
                if !ok { Text("Sorun değil! Çözümü oku — bu soru birazdan tekrar gelecek. 💪").font(.callout) }
            }
            .glassCard(ok ? Theme.green : Theme.red, padding: 16, radius: 18)

            if session.solutionShown || session.guideShown {
                SolutionBox(q: q.q, accent: c.accentColor)
            } else {
                Button { engine.showSolution() } label: {
                    Label(ok ? "Çözümü gör" : "Anlamadım — Çözümü Göster (ücretsiz)", systemImage: "questionmark.bubble")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.glass).tint(Theme.gold).controlSize(.large)
            }
            Button { withAnimation(.smooth) { engine.nextQuestion() } } label: {
                Text("Devam →").frame(maxWidth: .infinity).fontWeight(.bold)
            }
            .buttonStyle(.glassProminent).tint(ok ? Theme.green : c.accentColor).controlSize(.extraLarge)
            .keyboardShortcut(.defaultAction)
        }
    }
}

// MARK: - Bölüm sonu

struct QuizResultView: View {
    @Environment(GameEngine.self) private var engine
    let result: QuizResult

    var body: some View {
        let c = result.continent
        ScrollView {
            VStack(spacing: 18) {
                Text("BÖLÜM TAMAMLANDI").font(Theme.mono(14)).foregroundStyle(c.accentColor).padding(.top, 30)
                Text(String(repeating: "⭐", count: result.stars) + String(repeating: "☆", count: 3 - result.stars))
                    .font(.system(size: 54))
                Text(result.title).font(Theme.title(24)).multilineTextAlignment(.center)
                GlassEffectContainer(spacing: 10) {
                    HStack(spacing: 10) {
                        StatTile(label: "XP", value: "+\(result.xp)", color: Theme.gold)
                        StatTile(label: "Altın", value: "+\(result.coins) 🪙", color: Theme.gold)
                        StatTile(label: "Doğruluk", value: "%\(result.accuracy)", color: Theme.green)
                        StatTile(label: "Hata", value: "\(result.mistakes)", color: Theme.red)
                    }
                }
                if result.perfect {
                    Text("💯 HATASIZ! +\(Economy.perfectXP) XP · +\(Economy.perfectCoins) 🪙 bonus")
                        .font(.headline).foregroundStyle(Theme.gold).glassCard(Theme.gold, padding: 14)
                }
                if let n = result.unlocked {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("🔓 Yeni bölüm açıldı").font(Theme.mono(12)).foregroundStyle(c.accentColor)
                        Text("\(n.icon)  \(n.title)").font(Theme.title(20))
                    }
                    .glassCard(c.accentColor)
                }
                Button { engine.openContinent(c, highlight: result.node.index + 1) } label: {
                    Label("Haritaya Dön", systemImage: "map").frame(maxWidth: .infinity).fontWeight(.bold)
                }
                .buttonStyle(.glassProminent).tint(c.accentColor).controlSize(.extraLarge)
                .keyboardShortcut(.defaultAction)
            }
            .padding(28)
            .frame(maxWidth: 680)
            .frame(maxWidth: .infinity)
        }
    }
}
