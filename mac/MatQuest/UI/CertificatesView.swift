//
//  CertificatesView.swift
//  MatQuest (macOS)
//
//  Kıta Kazanım Belgeleri: her boss yenilince verilir. Derece kıtadaki isabete göre:
//  Kazanım · Teşekkür (%70–84) · Takdir (%85+) · Yüksek Onur (final). Belge PDF olarak
//  (A4 yatay, QR ve doğrulama kodlu) CV / portfolyo için indirilebilir. "Belge Doğrula" ile
//  bir kodun gerçek olup olmadığı kontrol edilir.
//

import AppKit
import SwiftData
import SwiftUI

struct CertificatesView: View {
    @Environment(GameEngine.self) private var engine
    @Query private var certs: [EarnedCertificate]
    @State private var preview: EarnedCertificate?
    @State private var verifyCode = ""
    @State private var verifyName = ""
    @State private var verification: CertificateService.Verification?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Belgeler").font(Theme.title(30))
                Text("Her kıtanın bossunu yenince kazanım belgesi alırsın. İsabet oranın yüksekse belge Teşekkür ya da Takdir derecesiyle verilir.")
                    .foregroundStyle(.secondary)
                legend
                if engine.profile.name.isEmpty {
                    Label("Belgede adının yazması için Profil'den adını gir.", systemImage: "person.text.rectangle")
                        .foregroundStyle(Theme.gold).glassCard(Theme.gold, padding: 14, radius: 16)
                }
                GlassEffectContainer(spacing: 12) {
                    VStack(spacing: 12) {
                        ForEach(engine.store.continents) { c in row(c) }
                    }
                }
                if let finalCert = certs.first(where: { $0.continentID == "final" }), let fc = engine.store.continent("final") {
                    Button {
                        export(finalCert, c: fc, mastery: true)
                    } label: {
                        Label("10. Sınıf Matematik Ustalık Belgesi (PDF)", systemImage: "crown.fill").frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.glassProminent).tint(Theme.pink).controlSize(.extraLarge)
                }
                verifyCard
            }
            .padding(28)
            .frame(maxWidth: 860)
            .frame(maxWidth: .infinity)
        }
        .sheet(item: $preview) { cert in
            if let c = engine.store.continent(cert.continentID) {
                VStack(spacing: 14) {
                    CertificatePage(studentName: cert.studentName, continent: c, honor: HonorLevel(rawValue: cert.honor) ?? .kazanim,
                                    score: cert.score, issuedAt: cert.issuedAt, code: cert.verifyCode)
                        .scaleEffect(0.8).frame(width: 842 * 0.8, height: 595 * 0.8)
                        .clipShape(.rect(cornerRadius: 12))
                        .shadow(radius: 20)
                    HStack {
                        Button("Kapat") { preview = nil }.buttonStyle(.glass).keyboardShortcut(.cancelAction)
                        Button("PDF olarak indir") { export(cert, c: c, mastery: false) }
                            .buttonStyle(.glassProminent).keyboardShortcut(.defaultAction)
                    }
                }
                .padding(24)
            }
        }
    }

    private var legend: some View {
        HStack(spacing: 10) {
            ForEach(HonorLevel.allCases, id: \.self) { h in
                VStack(spacing: 4) {
                    Image(systemName: h.icon).font(.title2).foregroundStyle(h.color)
                    Text(h.rawValue).font(.system(size: 12, weight: .semibold))
                    Text(h.requirement).font(.system(size: 10)).foregroundStyle(.secondary).multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity).padding(10)
                .liquidGlass(h.color, radius: 16)
            }
        }
    }

    @ViewBuilder
    private func row(_ c: Continent) -> some View {
        let cert = certs.first { $0.continentID == c.id }
        let h = cert.flatMap { HonorLevel(rawValue: $0.honor) }
        HStack(spacing: 14) {
            Text(c.emoji).font(.system(size: 32)).frame(width: 52, height: 52)
                .background(c.palette[1].opacity(0.6), in: .circle)
            VStack(alignment: .leading, spacing: 3) {
                Text(c.name).font(.system(size: 16, weight: .bold))
                Text(c.unit).font(.caption).foregroundStyle(.secondary)
                if let cert, let h {
                    Text("\(h.rawValue) · %\(cert.score) · \(cert.verifyCode)").font(Theme.mono(10)).foregroundStyle(h.color)
                } else {
                    Text("Kilitli — \(c.boss.emoji) \(c.boss.name)'ı yen").font(.caption).foregroundStyle(.secondary)
                }
            }
            Spacer()
            if let cert {
                Button { preview = cert } label: { Label("Önizle", systemImage: "eye") }.buttonStyle(.glass)
                Button { export(cert, c: c, mastery: false) } label: { Label("PDF", systemImage: "arrow.down.doc") }
                    .buttonStyle(.glassProminent).tint(h?.color ?? c.accentColor)
            } else {
                Image(systemName: "lock.fill").foregroundStyle(.secondary)
            }
        }
        .padding(14)
        .liquidGlass(h?.color, radius: 20)
        .opacity(cert == nil ? 0.6 : 1)
    }

    private var verifyCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Label("Belge Doğrula", systemImage: "checkmark.shield").font(.headline)
            Text("Bir belgedeki kodu ve öğrencinin adını gir; belge gerçekse ve değiştirilmemişse GEÇERLİ çıkar.")
                .font(.caption).foregroundStyle(.secondary)
            HStack {
                TextField("MM10-3-261202-092-7F3A9C", text: $verifyCode).textFieldStyle(.roundedBorder).font(Theme.mono(13))
                TextField("Öğrenci adı", text: $verifyName).textFieldStyle(.roundedBorder)
                Button("Doğrula") { verification = CertificateService.verify(code: verifyCode, name: verifyName) }
                    .buttonStyle(.glassProminent).tint(Theme.cyan)
            }
            if let v = verification {
                VStack(alignment: .leading, spacing: 4) {
                    Label(v.message, systemImage: v.valid ? "checkmark.seal.fill" : "xmark.octagon.fill")
                        .font(.headline).foregroundStyle(v.valid ? Theme.green : Theme.red)
                    if v.valid, let c = v.continent, let s = v.score, let d = v.date {
                        Text("\(c.emoji) \(c.name) · \(c.shortUnit) · İsabet %\(s) · \(CertificateService.displayDate.string(from: d))")
                            .font(.callout)
                    }
                }
            }
        }
        .glassCard(Theme.cyan)
    }

    private func export(_ cert: EarnedCertificate, c: Continent, mastery: Bool) {
        let honor = HonorLevel(rawValue: cert.honor) ?? .kazanim
        let page = CertificatePage(studentName: cert.studentName, continent: c, honor: honor, score: cert.score,
                                   issuedAt: cert.issuedAt, code: cert.verifyCode, isMastery: mastery)
        let file = mastery ? "Ustalık Belgesi.pdf" : "\(honor.rawValue) - \(c.name).pdf"
        if let url = CertificateService.savePDF(pages: [AnyView(page)], size: CertificateService.a4Landscape, suggestedName: file) {
            engine.show("📄 Belge kaydedildi: \(url.lastPathComponent)", tint: Theme.green)
            NSWorkspace.shared.activateFileViewerSelecting([url])
        }
    }
}
