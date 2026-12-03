//
//  NotebookView.swift
//  MatQuest (macOS)
//
//  Kavram Defteri: derslerde görülen her kavram kartı (tanım + formül + örnek) ve her çözümlü
//  örnek otomatik arşivlenir. Kartlara tıklayınca açılır; henüz öğrenilmeyenler en sonda kilitli
//  durur. PDF dışa aktarma bu ekranın içindedir.
//

import AppKit
import SwiftData
import SwiftUI

struct NotebookView: View {
    @Environment(GameEngine.self) private var engine
    @Query private var learned: [LearnedConcept]
    @Query(sort: \SolvedExample.savedAt, order: .reverse) private var examples: [SolvedExample]
    @State private var tab = 0
    @State private var search = ""
    @State private var open: Set<String> = []

    var body: some View {
        let store = engine.store
        let ids = Set(learned.map(\.conceptID))
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                header(ids: ids, total: store.totalConcepts)
                Picker("", selection: $tab) {
                    Text("Kavramlar (\(ids.count))").tag(0)
                    Text("Çözümlü Örnekler (\(examples.count))").tag(1)
                }
                .pickerStyle(.segmented)
                .labelsHidden()

                if tab == 0 { concepts(ids: ids) } else { exampleList }
            }
            .padding(28)
            .frame(maxWidth: 820)
            .frame(maxWidth: .infinity)
        }
        .searchable(text: $search, placement: .toolbar, prompt: "Defterde ara (ör. eğim, EBOB)")
    }

    private func header(ids: Set<String>, total: Int) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 14) {
                Image(systemName: "book.closed.fill").font(.system(size: 34)).foregroundStyle(Theme.cyan)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Kavram Defteri").font(Theme.title(28))
                    Text("// \(ids.count)/\(total) kavram · \(examples.count) çözümlü örnek").font(Theme.mono(12)).foregroundStyle(Theme.cyan)
                }
                Spacer()
                Button {
                    let pages = NotebookExport.pages(name: engine.profile.name, learned: ids, examples: examples)
                    if let url = CertificateService.savePDF(pages: pages, size: CertificateService.a4Portrait,
                                                            suggestedName: "Kavram Defterim.pdf") {
                        engine.show("📄 Defter kaydedildi: \(url.lastPathComponent)", tint: Theme.green)
                        NSWorkspace.shared.activateFileViewerSelecting([url])
                    }
                } label: { Label("PDF olarak indir", systemImage: "arrow.down.doc.fill") }
                .buttonStyle(.glassProminent).tint(Color(hex: "#5b8cff")).controlSize(.large)
                .disabled(ids.isEmpty)
            }
            GlowBar(value: Double(ids.count) / Double(max(total, 1)), color: Theme.cyan)
        }
        .glassCard()
    }

    private func matches(_ s: String) -> Bool {
        search.isEmpty || s.localizedCaseInsensitiveContains(search)
    }

    @ViewBuilder
    private func concepts(ids: Set<String>) -> some View {
        let store = engine.store
        if ids.isEmpty {
            Text("Henüz kavram yok. Haritadan bir kıtanın 📖 dersini aç; her kart buraya otomatik eklenir.")
                .foregroundStyle(.secondary).glassCard()
        }
        ForEach(store.continents) { c in
            let got = c.lesson.filter { ids.contains($0.id) && matches($0.title + $0.body + $0.formula) }
            if !got.isEmpty {
                SectionLabel("\(c.emoji) \(c.name) · \(c.shortUnit)", color: c.accentColor).padding(.top, 6)
                ForEach(got) { k in conceptRow(k, c: c) }
            }
        }
        let locked = store.allConcepts.filter { !ids.contains($0.1.id) }
        if !locked.isEmpty && search.isEmpty {
            DisclosureGroup {
                VStack(spacing: 6) {
                    ForEach(Array(locked.enumerated()), id: \.offset) { _, pair in
                        let (c, k) = pair
                        HStack {
                            Image(systemName: "lock.fill").foregroundStyle(.secondary)
                            Text(k.title)
                            Spacer()
                            Text(c.name).font(.caption).foregroundStyle(.secondary)
                        }
                        .padding(.vertical, 4)
                    }
                }
                .padding(.top, 8)
            } label: {
                Label("Kilitli kavramlar (\(locked.count)) — dersleri açtıkça gelir", systemImage: "lock")
                    .font(.headline)
            }
            .glassCard(padding: 16)
            .opacity(0.8)
        }
    }

    private func conceptRow(_ k: ConceptCard, c: Continent) -> some View {
        let isOpen = open.contains(k.id)
        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(k.title).font(.system(size: 17, weight: .bold))
                Spacer()
                Image(systemName: "chevron.right").rotationEffect(.degrees(isOpen ? 90 : 0)).foregroundStyle(c.accentColor)
            }
            if isOpen {
                Text(k.body).foregroundStyle(.white.opacity(0.9)).fixedSize(horizontal: false, vertical: true)
                Text(k.formula).font(Theme.mono(14, .bold)).textSelection(.enabled)
                    .glassCard(c.accentColor, padding: 12, radius: 14)
                Text("✏️ " + k.example).foregroundStyle(Theme.green)
            }
        }
        .padding(16)
        .contentShape(Rectangle())
        .liquidGlass(isOpen ? c.accentColor : nil, radius: 18, interactive: true)
        .onTapGesture {
            withAnimation(.spring(duration: 0.35)) {
                if isOpen { open.remove(k.id) } else { open.insert(k.id) }
            }
        }
    }

    @ViewBuilder
    private var exampleList: some View {
        if examples.isEmpty {
            Text("Her konunun 'Temel' bölümü çözümlü bir örnekle başlar; gördüğün örnekler buraya arşivlenir.")
                .foregroundStyle(.secondary).glassCard()
        }
        ForEach(examples.filter { matches($0.question + $0.topicTitle) }) { e in
            let c = engine.store.continent(e.continentID)
            DisclosureGroup {
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(Array(e.steps.enumerated()), id: \.offset) { i, s in
                        HStack(alignment: .top) {
                            Text(String(format: "%02d", i + 1)).font(Theme.mono(11)).foregroundStyle(c?.accentColor ?? Theme.cyan)
                            Text(s)
                        }
                    }
                    Text("✔ Cevap: \(e.answer)").bold().foregroundStyle(Theme.green)
                }
                .padding(.top, 8)
            } label: {
                VStack(alignment: .leading, spacing: 4) {
                    Text("\(c?.emoji ?? "") \(e.topicTitle)").font(Theme.mono(11)).foregroundStyle(c?.accentColor ?? Theme.cyan)
                    Text(e.question).font(.system(size: 15, weight: .semibold)).lineLimit(3)
                }
            }
            .glassCard(padding: 16, radius: 18)
        }
    }
}
