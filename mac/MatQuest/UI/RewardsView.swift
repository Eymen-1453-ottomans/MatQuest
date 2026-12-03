//
//  RewardsView.swift
//  MatQuest (macOS)
//
//  Ödüller & Görevler: 7 günlük giriş ödülü takvimi, günlük seri, altın mağazası,
//  her gün yenilenen günlük görevler ve kalıcı görevler.
//

import SwiftData
import SwiftUI

struct RewardsView: View {
    @Environment(GameEngine.self) private var engine
    @Query private var claimed: [ClaimedQuest]

    var body: some View {
        let claimedIDs = Set(claimed.map(\.questID))
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Ödüller & Görevler").font(Theme.title(30))
                HStack(alignment: .top, spacing: 14) {
                    StreakCard()
                    WalletCard()
                }
                RewardCalendar()
                ShopCard()

                SectionLabel("Bugünün görevleri · her gün yenilenir", color: Theme.gold).padding(.top, 6)
                GlassEffectContainer(spacing: 10) {
                    VStack(spacing: 10) {
                        ForEach(Quests.daily) { q in
                            QuestRow(icon: q.icon, title: q.title, value: engine.value(of: q), goal: q.goal,
                                     reward: "+\(q.coins) 🪙", claimed: engine.profile.dailyClaimed.contains(q.id)) {
                                engine.claim(q)
                            }
                        }
                    }
                }

                SectionLabel("Görevler").padding(.top, 6)
                let all = Quests.all.sorted { order($0, claimedIDs) < order($1, claimedIDs) }
                GlassEffectContainer(spacing: 10) {
                    LazyVStack(spacing: 10) {
                        ForEach(all) { q in
                            QuestRow(icon: q.icon, title: q.title, value: engine.value(of: q), goal: q.goal,
                                     reward: "+\(q.xp) XP · +\(q.coins) 🪙", claimed: claimedIDs.contains(q.id)) {
                                engine.claim(q)
                            }
                        }
                    }
                }
            }
            .padding(28)
            .frame(maxWidth: 820)
            .frame(maxWidth: .infinity)
        }
    }

    private func order(_ q: Quest, _ claimed: Set<String>) -> Int {
        if claimed.contains(q.id) { return 2 }
        return engine.value(of: q) >= q.goal ? 0 : 1
    }
}

struct QuestRow: View {
    let icon: String
    let title: String
    let value: Int
    let goal: Int
    let reward: String
    let claimed: Bool
    let onClaim: () -> Void

    var body: some View {
        let ready = value >= goal && !claimed
        HStack(spacing: 14) {
            Text(icon).font(.system(size: 28))
            VStack(alignment: .leading, spacing: 6) {
                Text(title).font(.system(size: 15, weight: .semibold))
                GlowBar(value: Double(value) / Double(max(goal, 1)), color: value >= goal ? Theme.green : Theme.homeAccent, height: 6)
                Text("\(min(value, goal))/\(goal)").font(Theme.mono(11)).foregroundStyle(.secondary)
            }
            Spacer(minLength: 12)
            if claimed {
                Label("Alındı", systemImage: "checkmark").font(.callout).foregroundStyle(Theme.green)
            } else if ready {
                Button("Al  \(reward)", action: onClaim).buttonStyle(.glassProminent).tint(Theme.gold)
            } else {
                Text(reward).font(Theme.mono(12)).foregroundStyle(Theme.gold.opacity(0.85))
            }
        }
        .padding(14)
        .liquidGlass(ready ? Theme.gold : nil, radius: 18)
        .opacity(claimed ? 0.55 : 1)
    }
}

private struct StreakCard: View {
    @Environment(GameEngine.self) private var engine
    var body: some View {
        let p = engine.profile
        VStack(alignment: .leading, spacing: 8) {
            Text("🔥").font(.system(size: 40))
            Text("\(p.streak) günlük seri").font(Theme.title(22))
            Text("En uzun: \(p.bestStreak) gün · 🧊 Koruyucu: \(p.streakFreezes)").font(.callout).foregroundStyle(.secondary)
            Text(p.lastActiveDay == GameEngine.day() ? "Bugün çalıştın ✓" : "Seriyi korumak için bugün 1 soru çöz!")
                .font(.callout).foregroundStyle(p.lastActiveDay == GameEngine.day() ? Theme.green : Theme.orange)
        }
        .glassCard(Theme.orange)
    }
}

private struct WalletCard: View {
    @Environment(GameEngine.self) private var engine
    var body: some View {
        let p = engine.profile
        let r = AcademicRank.of(xp: p.xp)
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 18) {
                VStack(alignment: .leading) {
                    Text("⚡ \(p.xp)").font(Theme.title(24)).foregroundStyle(Theme.gold)
                    Text("XP · seviye & unvan").font(.caption).foregroundStyle(.secondary)
                }
                VStack(alignment: .leading) {
                    Text("🪙 \(p.coins)").font(Theme.title(24)).foregroundStyle(Theme.gold)
                    Text("Altın · harcanabilir").font(.caption).foregroundStyle(.secondary)
                }
            }
            Label(r.rank.title, systemImage: r.rank.icon).font(.headline)
            if let n = r.next {
                Text("Sonraki unvan: \(n.title) (\(n.minXP - p.xp) XP)").font(.caption).foregroundStyle(.secondary)
            }
        }
        .glassCard(Theme.gold)
    }
}

/// 7 günlük ödül takvimi
struct RewardCalendar: View {
    @Environment(GameEngine.self) private var engine
    var body: some View {
        let today = engine.todaysRewardIndex
        let can = engine.canClaimDailyReward
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Label("Günlük Giriş Ödülü", systemImage: "gift.fill").font(.headline)
                Spacer()
                if can {
                    Button("Bugünün ödülünü aç") { engine.claimDailyReward() }
                        .buttonStyle(.glassProminent).tint(Theme.gold)
                } else {
                    Text("Yarın yeni kutu ✨").font(.callout).foregroundStyle(.secondary)
                }
            }
            GlassEffectContainer(spacing: 8) {
                HStack(spacing: 8) {
                    ForEach(0..<7, id: \.self) { i in
                        let r = Economy.dailyRewards[i]
                        let claimedDay = (!can && i <= engine.profile.rewardCycleDay) || (can && i < today)
                        let isToday = can && i == today
                        VStack(spacing: 4) {
                            Text("GÜN \(i + 1)").font(Theme.mono(10)).foregroundStyle(.secondary)
                            Text(i == 6 ? "🎁" : (claimedDay ? "✅" : "🪙")).font(.system(size: 26))
                            Text("\(r.coins)").font(Theme.mono(13, .bold)).foregroundStyle(Theme.gold)
                            if r.xp > 0 { Text("+\(r.xp) XP").font(.system(size: 9)).foregroundStyle(.secondary) }
                        }
                        .frame(maxWidth: .infinity, minHeight: 92)
                        .liquidGlass(isToday ? Theme.gold : (claimedDay ? Theme.green : nil), radius: 16)
                        .scaleEffect(isToday ? 1.05 : 1)
                    }
                }
            }
            Text("Her gün girip kutunu aç; 7. gün büyük sandık! Bir gün kaçırırsan takvim 1. güne döner.")
                .font(.caption).foregroundStyle(.secondary)
        }
        .glassCard()
    }
}

private struct ShopCard: View {
    @Environment(GameEngine.self) private var engine
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Label("Altın Mağazası", systemImage: "cart.fill").font(.headline)
            Text("Altını soru çözerek, bölüm bitirerek, şifre kırarak ve boss yenerek kazanırsın. Yanlıştan sonra çözüm her zaman ÜCRETSİZDİR.")
                .font(.caption).foregroundStyle(.secondary)
            item("💡", "İpucu", "Soruda küçük bir yönlendirme", "\(Economy.hintPrice) 🪙 · soruda kullanılır")
            item("🧭", "Adım Adım Rehber", "Cevaplamadan önce çözüm yolu (son adım hariç). XP yarıya iner.", "\(Economy.guidePrice) 🪙 · soruda kullanılır")
            item("🧪", "Can İksiri", "Boss savaşında +1 can (savaş başına 1)", "\(Economy.potionPrice) 🪙 · savaşta kullanılır")
            HStack(spacing: 12) {
                Text("🧊").font(.system(size: 28))
                VStack(alignment: .leading) {
                    Text("Seri Koruyucu").font(.system(size: 15, weight: .semibold))
                    Text("Bir gün kaçırırsan serin bozulmaz (en fazla 2)").font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                Button("Satın al · \(Economy.freezePrice) 🪙") { engine.buyStreakFreeze() }
                    .buttonStyle(.glass).tint(Theme.cyan)
            }
        }
        .glassCard(Theme.cyan)
    }

    private func item(_ icon: String, _ name: String, _ desc: String, _ price: String) -> some View {
        HStack(spacing: 12) {
            Text(icon).font(.system(size: 28))
            VStack(alignment: .leading) {
                Text(name).font(.system(size: 15, weight: .semibold))
                Text(desc).font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Text(price).font(Theme.mono(11)).foregroundStyle(Theme.gold)
        }
    }
}

/// Uygulama açılınca çıkan günlük ödül penceresi
struct DailyRewardSheet: View {
    @Environment(GameEngine.self) private var engine
    @Environment(\.dismiss) private var dismiss
    @State private var opened = false
    @State private var shownIndex: Int?

    var body: some View {
        let i = shownIndex ?? engine.todaysRewardIndex
        let r = Economy.dailyRewards[i]
        VStack(spacing: 18) {
            Text("GÜNLÜK ÖDÜL · GÜN \(i + 1)/7").font(Theme.mono(12)).foregroundStyle(Theme.gold)
            Text(opened ? "🪙" : (i == 6 ? "🎁" : "📦"))
                .font(.system(size: 96))
                .phaseAnimator([0.0, 1.0], trigger: opened) { v, p in v.scaleEffect(1 + 0.25 * p).rotationEffect(.degrees(8 * p)) }
            Text(opened ? "+\(r.coins) altın" + (r.xp > 0 ? " · +\(r.xp) XP" : "") : "Bugünün kutusu seni bekliyor!")
                .font(Theme.title(24))
            Text("🔥 Seri: \(engine.profile.streak) gün — bugün bir soru çözerek devam ettir.")
                .foregroundStyle(.secondary)
            if opened {
                Button("Maceraya devam →") { dismiss() }
                    .buttonStyle(.glassProminent).tint(Theme.gold).controlSize(.extraLarge)
                    .keyboardShortcut(.defaultAction)
            } else {
                Button("Kutuyu Aç") {
                    shownIndex = i
                    withAnimation(.spring) { opened = true }
                    engine.claimDailyReward()
                }
                .buttonStyle(.glassProminent).tint(Theme.gold).controlSize(.extraLarge)
                .keyboardShortcut(.defaultAction)
                Button("Sonra") { dismiss() }.buttonStyle(.glass)
            }
        }
        .padding(40)
        .frame(width: 440)
        .preferredColorScheme(.dark)
    }
}
