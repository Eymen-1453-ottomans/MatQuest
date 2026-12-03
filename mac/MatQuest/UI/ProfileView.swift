//
//  ProfileView.swift
//  MatQuest (macOS)
//
//  Profil: isim (belgelere yazılır), akademik unvan merdiveni, istatistikler, sıfırlama.
//

import SwiftUI

struct ProfileView: View {
    @Environment(GameEngine.self) private var engine
    @State private var name = ""
    @State private var confirmReset = false

    var body: some View {
        let p = engine.profile
        let r = AcademicRank.of(xp: p.xp)
        let total = p.correct + p.wrong
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Profil").font(Theme.title(30))

                HStack(spacing: 16) {
                    Image(systemName: "person.crop.circle.fill").font(.system(size: 58)).foregroundStyle(Theme.cyan)
                    VStack(alignment: .leading, spacing: 6) {
                        TextField("Adın Soyadın (belgelerde yazar)", text: $name)
                            .textFieldStyle(.plain).font(Theme.title(22))
                            .onSubmit { engine.rename(name) }
                        Text("> \(r.rank.title) · Lv.\(AcademicRank.level(xp: p.xp))").font(Theme.mono(12)).foregroundStyle(Theme.cyan)
                    }
                    Spacer()
                    Button("Kaydet") { engine.rename(name); engine.show("✓ İsim kaydedildi, belgeler güncellendi.", tint: Theme.green) }
                        .buttonStyle(.glassProminent).tint(Theme.cyan)
                        .disabled(name == p.name)
                }
                .glassCard()

                SectionLabel("İstatistikler")
                GlassEffectContainer(spacing: 10) {
                    Grid(horizontalSpacing: 10, verticalSpacing: 10) {
                        GridRow {
                            StatTile(label: "Doğru", value: "\(p.correct)", color: Theme.green)
                            StatTile(label: "İsabet", value: "%\(total == 0 ? 0 : p.correct * 100 / total)", color: Theme.cyan)
                            StatTile(label: "En iyi seri", value: "\(p.bestCombo)", color: Theme.orange)
                            StatTile(label: "Gün serisi", value: "\(p.bestStreak)", color: Theme.orange)
                        }
                        GridRow {
                            StatTile(label: "Bölüm", value: "\(p.levelsDone)", color: Theme.gold)
                            StatTile(label: "Hatasız", value: "\(p.perfectLevels)", color: Theme.gold)
                            StatTile(label: "Boss", value: "\(p.bossesDefeated)", color: Theme.red)
                            StatTile(label: "Kazanılan altın", value: "\(p.coinsEarned)", color: Theme.gold)
                        }
                    }
                }

                SectionLabel("Akademik unvanlar (XP ile)")
                VStack(spacing: 8) {
                    ForEach(AcademicRank.all, id: \.title) { a in
                        let reached = p.xp >= a.minXP
                        HStack {
                            Image(systemName: a.icon).frame(width: 26).foregroundStyle(reached ? Theme.gold : .secondary)
                            Text(a.title).fontWeight(a.title == r.rank.title ? .bold : .regular)
                            Spacer()
                            Text("\(a.minXP) XP").font(Theme.mono(11)).foregroundStyle(.secondary)
                            if reached { Image(systemName: "checkmark.circle.fill").foregroundStyle(Theme.green) }
                        }
                        .padding(.vertical, 4)
                        .opacity(reached ? 1 : 0.55)
                    }
                }
                .glassCard()

                SectionLabel("Tehlikeli bölge", color: Theme.red)
                Button(role: .destructive) { confirmReset = true } label: {
                    Label("Tüm ilerlemeyi sıfırla", systemImage: "trash")
                }
                .buttonStyle(.glass)
                .confirmationDialog("Tüm ilerleme, altın, belgeler ve defter silinsin mi?", isPresented: $confirmReset) {
                    Button("Evet, sıfırla", role: .destructive) { engine.resetAll() }
                    Button("Vazgeç", role: .cancel) {}
                }
            }
            .padding(28)
            .frame(maxWidth: 820)
            .frame(maxWidth: .infinity)
        }
        .onAppear { name = p.name }
    }
}
