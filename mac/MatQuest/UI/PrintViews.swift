//
//  PrintViews.swift
//  MatQuest (macOS)
//
//  PDF'e basılan sayfalar (ImageRenderer ile vektörel PDF olur).
//  Ekrandaki cam efektleri baskıda kullanılmaz; kâğıtta okunaklı, resmî bir görünüm hedeflenir.
//
//  • CertificatePage  — A4 yatay Kazanım / Teşekkür / Takdir / Yüksek Onur belgesi (QR + doğrulama kodu)
//  • NotebookCover    — Kavram Defteri kapağı
//  • NotebookPage     — bir kıtanın kavram kartları ya da çözümlü örnekleri
//

import SwiftUI

private let ink = Color(hex: "#1d1640")
private let soft = Color(hex: "#5b5a73")

// MARK: - Belge

struct CertificatePage: View {
    let studentName: String
    let continent: Continent
    let honor: HonorLevel
    let score: Int
    let issuedAt: Date
    let code: String
    var isMastery = false            // finaldeki "10. Sınıf Matematik Ustalık" belgesi

    var body: some View {
        let accent = continent.accentColor
        ZStack {
            Color.white
            // köşe süsleri
            Circle().fill(continent.palette[2].opacity(0.16)).frame(width: 360).offset(x: 360, y: -230)
            Circle().fill(accent.opacity(0.18)).frame(width: 300).offset(x: -380, y: 240)
            RoundedRectangle(cornerRadius: 16).stroke(ink.opacity(0.85), lineWidth: 2).padding(22)
            RoundedRectangle(cornerRadius: 12).stroke(honor == .kazanim ? accent : honorPrint, lineWidth: 1).padding(30)

            VStack(spacing: 8) {
                HStack(spacing: 10) {
                    Image("AppLogo").resizable().frame(width: 46, height: 46)
                    VStack(alignment: .leading, spacing: 0) {
                        Text("MATQUEST").font(.system(size: 13, weight: .heavy, design: .monospaced)).foregroundStyle(ink)
                        Text("10. Sınıf Matematik · Maarif Modeli").font(.system(size: 10)).foregroundStyle(soft)
                    }
                }
                .padding(.top, 6)

                Text(isMastery ? "10. SINIF MATEMATİK USTALIK BELGESİ" : honor.rawValue.trUpper)
                    .font(.system(size: 30, weight: .black, design: .serif))
                    .foregroundStyle(ink)
                    .padding(.top, 8)
                if !isMastery && honor != .kazanim {
                    Text("Kazanım Belgesi · \(honor.rawValue) derecesiyle").font(.system(size: 11)).foregroundStyle(soft)
                }
                Text("Bu belge").font(.system(size: 12)).foregroundStyle(soft).padding(.top, 6)
                Text(studentName).font(.system(size: 30, weight: .semibold, design: .serif)).foregroundStyle(continent.palette[1])
                Rectangle().fill(ink.opacity(0.3)).frame(width: 320, height: 1)
                Text(sentence).font(.system(size: 12)).foregroundStyle(ink).multilineTextAlignment(.center)
                    .frame(width: 600).padding(.top, 4)

                VStack(alignment: .leading, spacing: 3) {
                    ForEach(continent.outcomes, id: \.self) { o in
                        Text("✓  " + o).font(.system(size: 10)).foregroundStyle(ink)
                    }
                }
                .frame(width: 560, alignment: .leading)
                .padding(.top, 6)

                Spacer(minLength: 4)

                HStack(alignment: .bottom) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("Veriliş tarihi").font(.system(size: 9)).foregroundStyle(soft)
                        Text(CertificateService.displayDate.string(from: issuedAt)).font(.system(size: 12, weight: .semibold)).foregroundStyle(ink)
                        Text("İsabet oranı").font(.system(size: 9)).foregroundStyle(soft).padding(.top, 4)
                        Text("%\(score)").font(.system(size: 12, weight: .semibold)).foregroundStyle(ink)
                    }
                    Spacer()
                    VStack(spacing: 4) {
                        Image(systemName: honor.icon).font(.system(size: 34)).foregroundStyle(honorPrint)
                        Text(honor.requirement).font(.system(size: 8)).foregroundStyle(soft)
                    }
                    Spacer()
                    HStack(spacing: 10) {
                        VStack(alignment: .trailing, spacing: 3) {
                            Text("Doğrulama kodu").font(.system(size: 9)).foregroundStyle(soft)
                            Text(code).font(.system(size: 11, weight: .bold, design: .monospaced)).foregroundStyle(ink)
                            Text("Uygulamada: Belgeler → Belge Doğrula").font(.system(size: 8)).foregroundStyle(soft)
                        }
                        if let qr = CertificateService.qr("\(code)|\(studentName)") {
                            Image(decorative: qr, scale: 1).interpolation(.none).resizable().frame(width: 62, height: 62)
                        }
                    }
                }
                .frame(width: 700)

                Text("Bu belge MatQuest uygulamasında tamamlanan çalışmayı gösterir; MEB tarafından verilmiş resmî bir belge değildir.")
                    .font(.system(size: 7.5)).foregroundStyle(soft).padding(.bottom, 4)
            }
            .padding(.vertical, 44)
        }
        .frame(width: CertificateService.a4Landscape.width, height: CertificateService.a4Landscape.height)
        .environment(\.colorScheme, .light)
    }

    private var honorPrint: Color {
        switch honor {
        case .kazanim: return continent.accentColor
        case .tesekkur: return Color(hex: "#8a94a6")
        case .takdir: return Color(hex: "#c99a1d")
        case .yuksekOnur: return Color(hex: "#c2187a")
        }
    }

    private var sentence: String {
        if isMastery {
            return "adlı öğrencinin MatQuest'teki tüm kıtaları tamamlayıp Sonsuzluk Lordu'nu yenerek 10. sınıf matematiğinin yedi temasındaki kazanımları başarıyla edindiğini belgeler."
        }
        return "adlı öğrencinin \(continent.no). kıta '\(continent.name)' (\(continent.shortUnit)) bölümlerini tamamlayıp '\(continent.boss.name)' adlı bossu yenerek aşağıdaki kazanımları edindiğini belgeler."
    }
}

// MARK: - Kavram Defteri

struct NotebookCover: View {
    let name: String
    let learned: Int
    let total: Int
    let examples: Int

    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(hex: "#06122e"), Color(hex: "#3b1d8f"), Color(hex: "#14c8d4")],
                           startPoint: .topLeading, endPoint: .bottomTrailing)
            Circle().fill(Theme.pink.opacity(0.4)).frame(width: 360).blur(radius: 60).offset(x: 200, y: -300)
            VStack(spacing: 14) {
                Image("AppLogo").resizable().frame(width: 190, height: 190)
                Text("KAVRAM DEFTERİM").font(.system(size: 34, weight: .heavy, design: .monospaced)).foregroundStyle(.white)
                Text("> MatQuest · 10. Sınıf").font(.system(size: 14, design: .monospaced)).foregroundStyle(Theme.cyan)
                Text(name).font(.system(size: 24, weight: .bold)).foregroundStyle(.white).padding(.top, 30)
                Text("\(learned)/\(total) kavram · \(examples) çözümlü örnek · \(CertificateService.displayDate.string(from: Date()))")
                    .font(.system(size: 12)).foregroundStyle(.white.opacity(0.8))
            }
        }
        .frame(width: CertificateService.a4Portrait.width, height: CertificateService.a4Portrait.height)
    }
}

struct NotebookPage: View {
    let continent: Continent
    var cards: [ConceptCard] = []
    var examples: [SolvedExample] = []
    let pageNo: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 2) {
                Text("\(String(format: "%02d", continent.no)) · \(continent.name.trUpper)")
                    .font(.system(size: 18, weight: .heavy, design: .monospaced)).foregroundStyle(.white)
                Text(continent.unit + (examples.isEmpty ? "" : " · Çözümlü Örnekler")).font(.system(size: 10)).foregroundStyle(.white.opacity(0.85))
            }
            .padding(.horizontal, 32).padding(.vertical, 18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(continent.palette[1])

            VStack(alignment: .leading, spacing: 16) {
                ForEach(cards) { k in
                    VStack(alignment: .leading, spacing: 5) {
                        HStack(spacing: 8) {
                            Rectangle().fill(continent.accentColor).frame(width: 4, height: 16)
                            Text(k.title).font(.system(size: 14, weight: .bold)).foregroundStyle(ink)
                        }
                        Text(k.body).font(.system(size: 10.5)).foregroundStyle(soft).fixedSize(horizontal: false, vertical: true)
                        Text("ƒ  " + k.formula).font(.system(size: 10, design: .monospaced)).foregroundStyle(Color(hex: "#28145a"))
                            .padding(8).frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color(hex: "#f0eefc"), in: .rect(cornerRadius: 6))
                            .overlay(RoundedRectangle(cornerRadius: 6).stroke(continent.accentColor.opacity(0.8)))
                        Text("Örnek: " + k.example).font(.system(size: 10)).foregroundStyle(Color(hex: "#146e5a"))
                    }
                }
                ForEach(examples, id: \.key) { e in
                    VStack(alignment: .leading, spacing: 4) {
                        Text("✎ " + e.topicTitle).font(.system(size: 9, weight: .bold, design: .monospaced)).foregroundStyle(continent.palette[1])
                        Text(e.question).font(.system(size: 11, weight: .semibold)).foregroundStyle(ink)
                        ForEach(Array(e.steps.enumerated()), id: \.offset) { i, s in
                            Text("\(i + 1). \(s)").font(.system(size: 9.5)).foregroundStyle(soft)
                        }
                        Text("Cevap: \(e.answer)").font(.system(size: 10, weight: .bold)).foregroundStyle(Color(hex: "#146e5a"))
                    }
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(hex: "#f6f5fb"), in: .rect(cornerRadius: 8))
                }
            }
            .padding(.horizontal, 32).padding(.top, 20)

            Spacer()
            Text("MatQuest · Kavram Defteri · sayfa \(pageNo)")
                .font(.system(size: 8, design: .monospaced)).foregroundStyle(soft)
                .frame(maxWidth: .infinity).padding(.bottom, 16)
        }
        .frame(width: CertificateService.a4Portrait.width, height: CertificateService.a4Portrait.height)
        .background(Color.white)
        .environment(\.colorScheme, .light)
    }
}

enum NotebookExport {
    /// Kavram Defteri'nin tüm sayfaları (kapak + kıta başına kavramlar + çözümlü örnekler)
    @MainActor
    static func pages(name: String, learned: Set<String>, examples: [SolvedExample]) -> [AnyView] {
        let store = ContentStore.shared
        var pages: [AnyView] = [AnyView(NotebookCover(name: name.isEmpty ? "Öğrenci" : name, learned: learned.count,
                                                      total: store.totalConcepts, examples: examples.count))]
        var no = 2
        for c in store.continents {
            let cards = c.lesson.filter { learned.contains($0.id) }
            for chunk in cards.chunked(4) {
                pages.append(AnyView(NotebookPage(continent: c, cards: chunk, pageNo: no))); no += 1
            }
            let ex = examples.filter { $0.continentID == c.id }
            for chunk in ex.chunked(4) {
                pages.append(AnyView(NotebookPage(continent: c, examples: chunk, pageNo: no))); no += 1
            }
        }
        return pages
    }
}

extension Array {
    func chunked(_ n: Int) -> [[Element]] {
        stride(from: 0, to: count, by: n).map { Array(self[$0..<Swift.min($0 + n, count)]) }
    }
}
