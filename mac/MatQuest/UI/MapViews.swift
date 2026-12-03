//
//  MapViews.swift
//  MatQuest (macOS)
//
//  1) WorldMapView      — kıtaların dikey listesi; kilitli kıtalar 🔒, fethedilenler 👑
//  2) ContinentPathView — seçilen kıtanın Duolingo tarzı zikzak yolu; düğümler sırayla açılır,
//                         sıradaki düğüm nabız gibi atar ve ekrana otomatik kaydırılır.
//

import SwiftUI

// MARK: - Dünya haritası

struct WorldMapView: View {
    @Environment(GameEngine.self) private var engine

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                header
                DailyGoalCard()
                SectionLabel("Kıtalar · 10. sınıf Maarif Modeli")
                    .frame(maxWidth: .infinity, alignment: .leading)
                GlassEffectContainer(spacing: 14) {
                    VStack(spacing: 0) {
                        ForEach(engine.store.continents) { c in
                            if c.no > 0 {
                                Capsule()
                                    .fill(engine.isUnlocked(c) ? c.accentColor.opacity(0.5) : .white.opacity(0.15))
                                    .frame(width: 4, height: 22)
                            }
                            ContinentCard(continent: c)
                        }
                    }
                }
            }
            .padding(28)
            .frame(maxWidth: 760)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
    }

    private var header: some View {
        HStack(spacing: 16) {
            Image("AppLogo").resizable().frame(width: 64, height: 64)
            VStack(alignment: .leading, spacing: 4) {
                Text(engine.profile.name.isEmpty ? "Hoş geldin, gezgin!" : "Hoş geldin, \(engine.profile.name)!")
                    .font(Theme.title(26))
                Text("> 10. sınıf matematiği · seviye seviye · sıfırdan")
                    .font(Theme.mono(12)).foregroundStyle(Theme.cyan)
            }
            Spacer()
            if engine.canClaimDailyReward {
                Button { engine.showDailyReward = true } label: {
                    Label("Günlük ödül", systemImage: "gift.fill")
                }
                .buttonStyle(.glassProminent)
                .tint(Theme.gold)
            }
        }
        .glassCard()
    }
}

struct DailyGoalCard: View {
    @Environment(GameEngine.self) private var engine
    var body: some View {
        let d = engine.profile.dailySolved
        let ok = d >= Economy.dailyGoal
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Label("Günlük hedef", systemImage: "target").font(.headline)
                Spacer()
                Text("\(min(d, Economy.dailyGoal))/\(Economy.dailyGoal) soru" + (ok ? " ✓" : ""))
                    .font(Theme.mono(12)).foregroundStyle(ok ? Theme.green : .white)
            }
            GlowBar(value: Double(d) / Double(Economy.dailyGoal), color: ok ? Theme.green : Theme.cyan)
        }
        .glassCard(ok ? Theme.green : nil, padding: 16)
    }
}

private struct ContinentCard: View {
    @Environment(GameEngine.self) private var engine
    let continent: Continent
    @State private var hover = false

    var body: some View {
        let c = continent
        let unlocked = engine.isUnlocked(c)
        let p = engine.progress(c.id)
        let total = c.nodes.count
        Button { engine.openContinent(c) } label: {
            HStack(spacing: 16) {
                ZStack {
                    Circle().fill(LinearGradient(colors: [c.palette[1], c.palette[2]], startPoint: .topLeading, endPoint: .bottomTrailing))
                    Text(c.emoji).font(.system(size: 34))
                }
                .frame(width: 66, height: 66)
                .overlay(Circle().stroke(c.accentColor.opacity(0.7), lineWidth: 2))
                .shadow(color: c.accentColor.opacity(0.6), radius: unlocked ? 12 : 0)

                VStack(alignment: .leading, spacing: 5) {
                    HStack(spacing: 8) {
                        Text("KITA \(String(format: "%02d", c.no))").font(Theme.mono(11)).foregroundStyle(c.accentColor)
                        if c.no == 0 { Pill(text: "ÖNERİLEN BAŞLANGIÇ", color: Theme.cyan) }
                        if c.isFinal { Pill(text: "FİNAL · ZOR", color: Theme.red) }
                        if let cert = engine.certificate(c.id), let h = HonorLevel(rawValue: cert.honor) {
                            Pill(text: h.rawValue.trUpper, color: h.color)
                        }
                    }
                    Text(c.name).font(Theme.title(21))
                    Text(c.unit).font(.callout).foregroundStyle(.white.opacity(0.75))
                    GlowBar(value: Double(p.completedNodes) / Double(total), color: c.accentColor, height: 6)
                        .padding(.top, 2)
                }
                Spacer(minLength: 8)
                Group {
                    if !unlocked { Image(systemName: "lock.fill").font(.title2).foregroundStyle(.white.opacity(0.6)) }
                    else if p.bossDefeated { Text("👑").font(.title) }
                    else { Text("\(p.completedNodes)/\(total)").font(Theme.mono(14, .bold)).foregroundStyle(c.accentColor) }
                }
            }
            .padding(16)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .liquidGlass(unlocked ? c.accentColor : nil, radius: 26, interactive: unlocked)
        .opacity(unlocked ? 1 : 0.55)
        .scaleEffect(hover && unlocked ? 1.015 : 1)
        .animation(.spring(duration: 0.3), value: hover)
        .onHover { hover = $0 }
    }
}

// MARK: - Kıta yolu

struct ContinentPathView: View {
    @Environment(GameEngine.self) private var engine
    let continent: Continent
    let highlight: Int?
    @State private var pulse = false

    private let offsets: [CGFloat] = [0, 70, 110, 70, 0, -70, -110, -70]

    var body: some View {
        let c = continent
        let p = engine.progress(c.id)
        let nodes = c.nodes
        ScrollViewReader { proxy in
            ScrollView {
                VStack(spacing: 18) {
                    header(c, done: p.completedNodes, total: nodes.count)
                    Text(c.story).font(.system(size: 14).italic()).foregroundStyle(.white.opacity(0.9))
                        .glassCard(c.accentColor, padding: 16)
                    GlassEffectContainer(spacing: 30) {
                        VStack(spacing: 22) {
                            ForEach(nodes) { nd in
                                node(nd, c: c, done: p.completedNodes, stars: nd.index < p.stars.count ? p.stars[nd.index] : 0)
                                    .offset(x: offsets[nd.index % offsets.count] * 1.4)
                                    .id(nd.index)
                            }
                        }
                        .padding(.vertical, 10)
                    }
                    if let cert = engine.certificate(c.id) {
                        Button {
                            engine.section = .certificates
                        } label: {
                            Label("\(cert.honor) kazandın — Belgeler'de gör", systemImage: "rosette")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.glassProminent).tint(c.accentColor).controlSize(.large)
                    }
                }
                .padding(28)
                .frame(maxWidth: 760)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
            .onAppear {
                pulse = true
                // Uzun yolda sıradaki düğümü ekrana getir
                let target = min(p.completedNodes, nodes.count - 1)
                if target >= 3 {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) {
                        withAnimation(.smooth(duration: 0.6)) { proxy.scrollTo(target, anchor: .center) }
                    }
                }
            }
        }
    }

    private func header(_ c: Continent, done: Int, total: Int) -> some View {
        HStack(spacing: 14) {
            Button { engine.openWorld() } label: { Image(systemName: "chevron.left").font(.headline) }
                .buttonStyle(.glass)
            VStack(alignment: .leading, spacing: 2) {
                Text("\(c.emoji) \(c.name)").font(Theme.title(26))
                Text(c.unit).font(Theme.mono(12)).foregroundStyle(c.accentColor)
            }
            Spacer()
            Pill(text: "\(done)/\(total)", color: c.accentColor, tint: c.accentColor)
        }
    }

    @ViewBuilder
    private func node(_ nd: PathNode, c: Continent, done: Int, stars: Int) -> some View {
        let state: NodeState = nd.index < done ? .done : (nd.index == done ? .current : .locked)
        let isBoss = nd.kind == .boss
        let size: CGFloat = isBoss ? 104 : 78
        VStack(spacing: 8) {
            if state == .current {
                Text(nd.index == highlight ? "YENİ! BAŞLA" : "BAŞLA")
                    .font(Theme.mono(12, .heavy))
                    .foregroundStyle(c.palette[0])
                    .padding(.horizontal, 12).padding(.vertical, 5)
                    .background(.white, in: .capsule)
            }
            Button { engine.tap(c, node: nd) } label: {
                ZStack {
                    Circle().fill(fill(state, c: c, boss: isBoss))
                    Text(label(nd, state: state))
                        .font(nd.kind == .level && state != .locked ? Theme.mono(isBoss ? 34 : 26, .heavy) : .system(size: isBoss ? 40 : 28))
                        .foregroundStyle(state == .done ? Color(hex: "#3a2600") : .white)
                }
                .frame(width: size, height: size)
                .overlay(Circle().stroke(.white.opacity(state == .locked ? 0.2 : 0.6), lineWidth: 3))
                .shadow(color: (state == .current ? (isBoss ? Theme.red : c.accentColor) : .black).opacity(0.6),
                        radius: state == .current ? 22 : 8, y: 6)
                .scaleEffect(state == .current && pulse ? 1.08 : 1)
                .animation(state == .current ? .easeInOut(duration: 0.8).repeatForever(autoreverses: true) : .default, value: pulse)
            }
            .buttonStyle(.plain)
            .glassEffect(glassStyle(state == .locked ? nil : c.accentColor, opacity: 0.2, interactive: state != .locked), in: .circle)

            Text(nd.title).font(.system(size: 12, weight: .semibold)).multilineTextAlignment(.center)
                .opacity(state == .locked ? 0.5 : 1).frame(width: 200)
            if nd.kind == .level && state == .done {
                Text(String(repeating: "★", count: stars) + String(repeating: "☆", count: max(0, 3 - stars)))
                    .font(.system(size: 12)).foregroundStyle(Theme.gold)
            }
        }
    }

    private enum NodeState { case done, current, locked }

    private func label(_ nd: PathNode, state: NodeState) -> String {
        switch state {
        case .locked: return "🔒"
        case .done: return nd.kind == .level ? "✓" : nd.icon
        case .current: return nd.icon
        }
    }

    private func fill(_ s: NodeState, c: Continent, boss: Bool) -> LinearGradient {
        let colors: [Color]
        switch s {
        case .done: colors = [Theme.gold, Theme.orange]
        case .current: colors = boss ? [Color(hex: "#ff3c5a"), Color(hex: "#7a0019")] : [c.accentColor, c.palette[2]]
        case .locked: colors = [.white.opacity(0.12), .white.opacity(0.04)]
        }
        return LinearGradient(colors: colors, startPoint: .topLeading, endPoint: .bottomTrailing)
    }
}
