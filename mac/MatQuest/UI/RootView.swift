//
//  RootView.swift
//  MatQuest (macOS)
//
//  Ana pencere: solda Liquid Glass kenar çubuğu (Harita · Defter · Ödüller · Belgeler · Profil),
//  sağda seçili bölüm. Harita bölümü kendi içinde Dünya → Kıta → Ders/Bölüm/Kapı/Boss ekranlarına geçer.
//

import SwiftUI

struct RootView: View {
    @Environment(GameEngine.self) private var engine

    var body: some View {
        @Bindable var engine = engine
        NavigationSplitView {
            Sidebar()
                .navigationSplitViewColumnWidth(min: 210, ideal: 230, max: 280)
        } detail: {
            ZStack {
                LiquidBackground(colors: theme.colors, accent: theme.accent)
                    .animation(.easeInOut(duration: 0.8), value: theme.accentKey)
                detail
                    .transition(.opacity.combined(with: .scale(scale: 0.98)))
                    .id(screenKey)
            }
            .animation(.smooth(duration: 0.35), value: screenKey)
            .overlay(alignment: .bottom) {
                if let t = engine.toast {
                    ToastView(toast: t)
                        .padding(.bottom, 26)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                        .task(id: t.id) {
                            try? await Task.sleep(for: .seconds(2.6))
                            if engine.toast?.id == t.id { withAnimation { engine.toast = nil } }
                        }
                }
            }
            .animation(.spring(duration: 0.4), value: engine.toast)
            .toolbar {
                ToolbarItem(placement: .primaryAction) { WalletBar() }
            }
        }
        .sheet(isPresented: $engine.showDailyReward) {
            DailyRewardSheet()
        }
    }

    // MARK: İçerik seçimi

    @ViewBuilder private var detail: some View {
        switch engine.section {
        case .map: mapScreen
        case .notebook: NotebookView()
        case .rewards: RewardsView()
        case .certificates: CertificatesView()
        case .profile: ProfileView()
        }
    }

    @ViewBuilder private var mapScreen: some View {
        switch engine.screen {
        case .world: WorldMapView()
        case .continent(let id, let hl):
            if let c = engine.store.continent(id) { ContinentPathView(continent: c, highlight: hl) }
        case .lesson: if let s = engine.lesson { LessonView(session: s) }
        case .quiz: if let s = engine.quiz { QuizView(session: s) }
        case .quizResult: if let r = engine.quizResult { QuizResultView(result: r) }
        case .riddle: if let s = engine.riddle { RiddleView(session: s) }
        case .boss: if let s = engine.boss { BossView(session: s) }
        case .bossResult: if let r = engine.bossResult { BossResultView(result: r) }
        }
    }

    private var screenKey: String {
        engine.section == .map ? "map-\(engine.screen)" : engine.section.rawValue
    }

    /// Arka plan rengi: o an içinde bulunulan kıtanın renkleri, yoksa ana tema.
    private var theme: (colors: [Color], accent: Color, accentKey: String) {
        guard engine.section == .map else { return (Theme.home, Theme.homeAccent, "home") }
        let c: Continent? = {
            switch engine.screen {
            case .continent(let id, _): return engine.store.continent(id)
            case .lesson: return engine.lesson?.continent
            case .quiz: return engine.quiz?.continent
            case .quizResult: return engine.quizResult?.continent
            case .riddle: return engine.riddle?.continent
            case .boss, .bossResult:
                if let c = engine.boss?.continent ?? engine.bossResult?.continent {
                    return c
                }
                return nil
            case .world: return nil
            }
        }()
        guard let c else { return (Theme.home, Theme.homeAccent, "home") }
        if engine.screen == .boss {
            return ([c.palette[0], Color(hex: "#3a0614"), c.palette[2]], Theme.red, c.id + "-boss")
        }
        return (c.palette, c.accentColor, c.id)
    }
}

// MARK: - Kenar çubuğu

private struct Sidebar: View {
    @Environment(GameEngine.self) private var engine

    var body: some View {
        let selection = Binding<Section?>(
            get: { engine.section },
            set: { if let s = $0 { engine.section = s } })
        let r = AcademicRank.of(xp: engine.profile.xp)

        List(selection: selection) {
            ForEach(Section.allCases) { s in
                Label(s.title, systemImage: s.icon)
                    .badge(s == .rewards ? engine.claimableCount : 0)
                    .tag(s)
            }
        }
        .safeAreaInset(edge: .top) {
            HStack(spacing: 10) {
                Image("AppLogo").resizable().frame(width: 40, height: 40)
                VStack(alignment: .leading, spacing: 0) {
                    Text("MatQuest").font(Theme.title(15))
                    Text("10. sınıf matematik").font(Theme.mono(11)).foregroundStyle(Theme.cyan)
                }
                Spacer()
            }
            .padding(.horizontal, 14).padding(.vertical, 8)
        }
        .safeAreaInset(edge: .bottom) {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Image(systemName: r.rank.icon).foregroundStyle(Theme.gold)
                    Text(r.rank.title).font(.system(size: 13, weight: .semibold))
                }
                Text("Lv.\(AcademicRank.level(xp: engine.profile.xp)) · \(engine.profile.xp) XP")
                    .font(Theme.mono(11)).foregroundStyle(.secondary)
                if let next = r.next {
                    GlowBar(value: Double(engine.profile.xp - r.rank.minXP) / Double(next.minXP - r.rank.minXP),
                            color: Theme.gold, height: 6)
                }
            }
            .padding(14)
            .liquidGlass(Theme.gold, radius: 18)
            .padding(10)
        }
    }
}
