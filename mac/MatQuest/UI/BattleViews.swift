//
//  BattleViews.swift
//  MatQuest (macOS)
//
//  Zindan Şifresi (bilmece → şifreyi yaz → kapı açılır) ve Boss savaşı
//  (1000 HP, her doğru cevap darbe, seri büyüdükçe darbe büyür, %15 kritik, yanlışta can gider).
//

import SwiftUI

// MARK: - Zindan şifresi

struct RiddleView: View {
    @Environment(GameEngine.self) private var engine
    @Bindable var session: RiddleSession
    @FocusState private var focused: Bool

    var body: some View {
        let c = session.continent
        ScrollView {
            VStack(spacing: 18) {
                ScreenHeader(title: "🔐 \(c.gate)", accent: c.accentColor) { engine.openContinent(c) }
                if session.opened { opened(c) } else if let r = session.riddle { riddle(r, c: c) }
            }
            .padding(28)
            .frame(maxWidth: 720)
            .frame(maxWidth: .infinity)
        }
    }

    @ViewBuilder
    private func riddle(_ r: Riddle, c: Continent) -> some View {
        HStack(spacing: 18) {
            ForEach(0..<c.riddles.count, id: \.self) { i in
                Image(systemName: i < session.step ? "lock.open.fill" : "lock.fill")
                    .font(.system(size: 30))
                    .foregroundStyle(i < session.step ? Theme.green : (i == session.step ? Theme.gold : .white.opacity(0.4)))
                    .symbolEffect(.bounce, value: session.step)
            }
        }
        .padding(.vertical, 6)
        Text("KİLİT \(session.step + 1)/\(c.riddles.count)").font(Theme.mono(12)).foregroundStyle(Theme.gold)

        VStack(alignment: .leading, spacing: 14) {
            Text(r.story).font(.system(size: 16).italic()).foregroundStyle(.white.opacity(0.9))
            Text(r.q).font(Theme.title(24)).fixedSize(horizontal: false, vertical: true)
        }
        .glassCard(c.accentColor, padding: 24, radius: 28)

        HStack(spacing: 12) {
            Image(systemName: "key.fill").foregroundStyle(Theme.gold)
            TextField("Şifreyi yaz…", text: $session.input)
                .textFieldStyle(.plain)
                .font(Theme.mono(26, .bold))
                .focused($focused)
                .onSubmit { engine.tryRiddle() }
        }
        .padding(18)
        .liquidGlass(Theme.gold, radius: 20)
        .modifier(Shake(animatableData: CGFloat(session.wrongShake)))
        .animation(.default, value: session.wrongShake)
        .onAppear { focused = true }

        Button { engine.tryRiddle() } label: {
            Label("Kilidi Aç", systemImage: "lock.open").frame(maxWidth: .infinity).fontWeight(.bold)
        }
        .buttonStyle(.glassProminent).tint(Theme.gold).controlSize(.extraLarge)

        HStack(spacing: 10) {
            Button { session.hintShown = true } label: { Label("İpucu", systemImage: "lightbulb") }
                .buttonStyle(.glass).disabled(session.hintShown)
            Button { session.solutionShown = true } label: { Label("Anlamadım — Çözümü Göster", systemImage: "questionmark.bubble") }
                .buttonStyle(.glass).disabled(session.solutionShown)
        }
        if session.hintShown {
            Label(r.hint, systemImage: "lightbulb.fill").foregroundStyle(Theme.gold).glassCard(Theme.gold, padding: 14, radius: 16)
        }
        if session.solutionShown {
            VStack(alignment: .leading, spacing: 6) {
                Label("Çözüm", systemImage: "brain.head.profile").font(.headline).foregroundStyle(c.accentColor)
                Text(r.sol).font(.system(size: 16))
                Text("Şifre: \(r.a)").font(Theme.mono(16, .bold)).foregroundStyle(Theme.green)
            }
            .glassCard(c.accentColor, padding: 16, radius: 18)
        }
    }

    @ViewBuilder
    private func opened(_ c: Continent) -> some View {
        Text("🚪").font(.system(size: 90)).padding(.top, 20)
        Text("\(c.gate.trUpper) AÇILDI!").font(Theme.mono(24, .heavy)).foregroundStyle(c.accentColor)
        Text("Tüm şifreleri çözdün ve zindandan kaçtın. Ama kapının ardında biri seni bekliyor…")
            .multilineTextAlignment(.center).foregroundStyle(.white.opacity(0.9))
        HStack(spacing: 16) {
            Text(c.boss.emoji).font(.system(size: 46))
            VStack(alignment: .leading) {
                Text("SIRADAKİ: BOSS").font(Theme.mono(11)).foregroundStyle(Theme.red)
                Text(c.boss.name).font(Theme.title(22))
            }
            Spacer()
        }
        .glassCard(Theme.red)
        Button { engine.openContinent(c, highlight: session.nodeIndex + 1) } label: {
            Label("Haritaya Dön", systemImage: "map").frame(maxWidth: .infinity).fontWeight(.bold)
        }
        .buttonStyle(.glassProminent).tint(c.accentColor).controlSize(.extraLarge)
        .keyboardShortcut(.defaultAction)
    }
}

/// Yanlış şifrede sallanma efekti
struct Shake: GeometryEffect {
    var animatableData: CGFloat
    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: 10 * sin(animatableData * .pi * 4), y: 0))
    }
}

// MARK: - Boss

struct BossView: View {
    @Environment(GameEngine.self) private var engine
    @Bindable var session: BossSession
    @State private var dmgFloat = false

    var body: some View {
        let b = session
        let c = b.continent
        ScrollView {
            VStack(spacing: 16) {
                ScreenHeader(title: "⚔️ BOSS SAVAŞI", accent: Theme.red,
                             trailing: AnyView(Text(String(repeating: "❤️", count: max(0, b.hearts)) +
                                                    String(repeating: "🖤", count: max(0, b.maxHearts - b.hearts))).font(.title3))) {
                    engine.openContinent(c)
                }
                bossCard(b, c: c)
                if let q = b.question { questionArea(q, b: b, c: c) }
            }
            .padding(28)
            .frame(maxWidth: 780)
            .frame(maxWidth: .infinity)
        }
        .onChange(of: b.hitCount) { _, _ in
            dmgFloat = false
            withAnimation(.easeOut(duration: 0.9)) { dmgFloat = true }
        }
    }

    private func bossCard(_ b: BossSession, c: Continent) -> some View {
        VStack(spacing: 10) {
            HStack {
                Text("BOSS · \(c.name.trUpper)").font(Theme.mono(11)).foregroundStyle(Theme.red)
                Spacer()
                Pill(text: "🔥 x\(b.combo)", color: Theme.orange)
                if !b.potionUsed && b.hearts < b.maxHearts {
                    Button { engine.drinkPotion() } label: { Text("🧪 +1 can · \(Economy.potionPrice) 🪙") }
                        .buttonStyle(.glass).tint(Theme.pink)
                }
            }
            ZStack {
                Text(c.boss.emoji)
                    .font(.system(size: 110))
                    .phaseAnimator([0.0, 1.0, 0.0], trigger: b.hitCount) { v, p in
                        v.scaleEffect(1 - 0.15 * p).rotationEffect(.degrees(6 * p))
                    }
                    .phaseAnimator([0.0, 1.0, 0.0], trigger: b.hurtCount) { v, p in
                        v.scaleEffect(1 + 0.22 * p)
                    }
                if b.hitCount > 0 {
                    Text((b.lastCrit ? "💥 KRİTİK! " : "") + "−\(b.lastDamage)")
                        .font(Theme.mono(b.lastCrit ? 34 : 28, .heavy))
                        .foregroundStyle(b.lastCrit ? Theme.pink : Theme.gold)
                        .shadow(color: .black.opacity(0.6), radius: 6)
                        .offset(y: dmgFloat ? -80 : -10)
                        .opacity(dmgFloat ? 0 : 1)
                }
            }
            .frame(height: 150)
            Text(c.boss.name).font(Theme.title(26))
            GlowBar(value: Double(b.hp) / Double(b.maxHP), color: Theme.red, height: 16)
            Text("HP \(b.hp) / \(b.maxHP)").font(Theme.mono(13, .bold)).contentTransition(.numericText())
                .animation(.default, value: b.hp)
            Text("“\(b.taunt)”").font(.system(size: 14).italic()).foregroundStyle(.white.opacity(0.85))
        }
        .glassCard(Theme.red, padding: 20, radius: 30)
    }

    @ViewBuilder
    private func questionArea(_ q: LiveQuestion, b: BossSession, c: Continent) -> some View {
        HStack {
            Text("// saldırmak için doğru cevabı seç (1–4)").font(Theme.mono(11)).foregroundStyle(Theme.red)
            Spacer()
            difficulty(q.difficulty)
        }
        QuestionCard(q: q.q, accent: Theme.red, size: 20)
        OptionsList(q: q, answered: b.answered, chosen: b.chosen) { engine.bossPick($0) }
        if b.answered && b.chosen != q.q.a {
            Text("💢 Boss saldırdı! Doğru cevap: \(q.q.a)").font(.headline).foregroundStyle(Theme.red)
                .glassCard(Theme.red, padding: 14, radius: 18)
            if b.solutionShown {
                SolutionBox(q: q.q, accent: c.accentColor)
            } else {
                Button { engine.bossShowSolution() } label: {
                    Label("Anlamadım — Çözümü Göster", systemImage: "questionmark.bubble").frame(maxWidth: .infinity)
                }
                .buttonStyle(.glass).tint(Theme.gold).controlSize(.large)
            }
            Button { engine.bossContinueAfterWrong() } label: {
                Text(b.hearts <= 0 ? "Savaşı bitir" : "Savaşa Devam ⚔️").frame(maxWidth: .infinity).fontWeight(.bold)
            }
            .buttonStyle(.glassProminent).tint(Theme.red).controlSize(.extraLarge)
            .keyboardShortcut(.defaultAction)
        }
    }

    private func difficulty(_ d: Int) -> some View {
        Pill(text: d == 1 ? "KOLAY" : (d == 2 ? "ORTA" : "ZOR"), color: d == 1 ? Theme.green : (d == 2 ? Theme.gold : Theme.red))
    }
}

// MARK: - Boss sonucu

struct BossResultView: View {
    @Environment(GameEngine.self) private var engine
    let result: BossResult

    var body: some View {
        let c = result.continent
        ScrollView {
            VStack(spacing: 18) {
                if result.won { victory(c) } else { defeat(c) }
            }
            .padding(28)
            .frame(maxWidth: 700)
            .frame(maxWidth: .infinity)
        }
    }

    @ViewBuilder
    private func victory(_ c: Continent) -> some View {
        Text("👑").font(.system(size: 86)).padding(.top, 20)
        Text("ZAFER!").font(Theme.mono(34, .heavy)).foregroundStyle(Theme.gold)
        Text("\(c.boss.emoji) \(c.boss.name) yenildi!").font(Theme.title(22))
        GlassEffectContainer(spacing: 10) {
            HStack(spacing: 10) {
                StatTile(label: "XP", value: "+\(result.xp)", color: Theme.gold)
                StatTile(label: "Altın", value: "+\(result.coins) 🪙", color: Theme.gold)
                StatTile(label: "Kalan can", value: "\(result.heartsLeft)", color: Theme.red)
            }
        }
        if let cert = result.certificate, let h = HonorLevel(rawValue: cert.honor) {
            HStack(spacing: 16) {
                Image(systemName: h.icon).font(.system(size: 38)).foregroundStyle(h.color)
                VStack(alignment: .leading, spacing: 4) {
                    Text("\(h.rawValue.trUpper) KAZANDIN").font(Theme.mono(13)).foregroundStyle(h.color)
                    Text("\(c.name) · \(c.shortUnit)").font(.headline)
                    Text("İsabet: %\(cert.score) · Kod: \(cert.verifyCode)").font(Theme.mono(11)).foregroundStyle(.secondary)
                }
                Spacer()
            }
            .glassCard(h.color)
            Button { engine.section = .certificates } label: {
                Label("Belgeyi gör ve PDF olarak indir", systemImage: "doc.richtext").frame(maxWidth: .infinity)
            }
            .buttonStyle(.glassProminent).tint(h.color).controlSize(.large)
        }
        if let n = result.nextContinent {
            VStack(alignment: .leading, spacing: 4) {
                Text("🔓 YENİ KITA AÇILDI").font(Theme.mono(12)).foregroundStyle(n.accentColor)
                Text("\(n.emoji) \(n.name)").font(Theme.title(22))
                Text(n.unit).font(.callout).foregroundStyle(.secondary)
            }
            .glassCard(n.accentColor)
        }
        Button { engine.openWorld() } label: {
            Label("Dünya Haritasına Dön", systemImage: "globe.europe.africa").frame(maxWidth: .infinity).fontWeight(.bold)
        }
        .buttonStyle(.glassProminent).tint(c.accentColor).controlSize(.extraLarge)
        .keyboardShortcut(.defaultAction)
    }

    @ViewBuilder
    private func defeat(_ c: Continent) -> some View {
        Text("💀").font(.system(size: 86)).padding(.top, 20)
        Text("YENİLDİN…").font(Theme.mono(30, .heavy)).foregroundStyle(Theme.red)
        Text("\(c.boss.name) kazandı ama ilerlemen kaybolmadı. Kalan HP: \(result.hpLeft)")
            .multilineTextAlignment(.center)
        Label("Taktik: Önce 'Karışık Tekrar' bölümünü yeniden oyna, Kavram Defteri'ne göz at, sonra tekrar saldır! Savaşta 🧪 Can İksiri de alabilirsin.",
              systemImage: "lightbulb.fill")
            .foregroundStyle(Theme.gold).glassCard(Theme.gold, padding: 14, radius: 18)
        Button { engine.startBoss(c, nodeIndex: c.nodes.count - 1) } label: {
            Label("Tekrar Savaş", systemImage: "bolt.fill").frame(maxWidth: .infinity).fontWeight(.bold)
        }
        .buttonStyle(.glassProminent).tint(Theme.red).controlSize(.extraLarge)
        .keyboardShortcut(.defaultAction)
        Button { engine.openContinent(c) } label: { Text("Haritaya Dön").frame(maxWidth: .infinity) }
            .buttonStyle(.glass).controlSize(.large)
    }
}
