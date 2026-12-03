//
//  CertificateService.swift
//  MatQuest (macOS)
//
//  Kazanım belgelerinin doğrulama kodu, QR kodu ve PDF dışa aktarımı.
//
//  Doğrulama kodu biçimi:   MM10-<kıta no>-<yyMMdd>-<puan>-<imza>
//      örn.  MM10-3-261202-092-7F3A9C
//  İmza = SHA-256( "MM10|isim|kıta|tarih|puan" ) ilk 6 hex hanesi.
//  "Belge Doğrula" ekranına kod + isim girilince imza yeniden hesaplanır; kod ya da isim
//  değiştirilmişse belge GEÇERSİZ çıkar. (Çevrimdışı, uygulama içi doğrulamadır; resmî
//  bir kurum onayı değildir — belgede de bu şekilde yazar.)
//

import AppKit
import CoreImage
import CoreImage.CIFilterBuiltins
import CryptoKit
import Foundation
import SwiftUI
import UniformTypeIdentifiers

enum CertificateService {
    private static let stampFormatter: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyMMdd"
        return f
    }()

    static let displayDate: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "tr_TR")
        f.dateFormat = "d MMMM yyyy"
        return f
    }()

    private static func signature(name: String, continentNo: Int, stamp: String, score: Int) -> String {
        let norm = name.trimmingCharacters(in: .whitespaces).lowercased(with: Locale(identifier: "tr_TR"))
        let raw = "MM10|\(norm)|\(continentNo)|\(stamp)|\(score)"
        let digest = SHA256.hash(data: Data(raw.utf8))
        return digest.prefix(3).map { String(format: "%02X", $0) }.joined()
    }

    static func code(name: String, continent: Continent, score: Int, date: Date) -> String {
        let stamp = stampFormatter.string(from: date)
        let sig = signature(name: name, continentNo: continent.no, stamp: stamp, score: score)
        return "MM10-\(continent.no)-\(stamp)-\(String(format: "%03d", score))-\(sig)"
    }

    struct Verification {
        let valid: Bool
        let message: String
        let continent: Continent?
        let score: Int?
        let date: Date?
    }

    @MainActor
    static func verify(code raw: String, name: String) -> Verification {
        let parts = raw.trimmingCharacters(in: .whitespaces).uppercased().split(separator: "-").map(String.init)
        guard parts.count == 5, parts[0] == "MM10", let no = Int(parts[1]), let score = Int(parts[3]),
              let date = stampFormatter.date(from: parts[2]) else {
            return .init(valid: false, message: "Kod biçimi hatalı. Örnek: MM10-3-261202-092-7F3A9C", continent: nil, score: nil, date: nil)
        }
        guard let c = ContentStore.shared.continents.first(where: { $0.no == no }) else {
            return .init(valid: false, message: "Böyle bir kıta yok.", continent: nil, score: nil, date: nil)
        }
        let ok = signature(name: name, continentNo: no, stamp: parts[2], score: score) == parts[4]
        return .init(valid: ok,
                     message: ok ? "Belge GEÇERLİ ✓" : "Belge doğrulanamadı: kod ya da isim eşleşmiyor.",
                     continent: c, score: score, date: date)
    }

    // MARK: QR

    static func qr(_ text: String, scale: CGFloat = 12) -> CGImage? {
        let f = CIFilter.qrCodeGenerator()
        f.message = Data(text.utf8)
        f.correctionLevel = "M"
        guard let out = f.outputImage?.transformed(by: CGAffineTransform(scaleX: scale, y: scale)) else { return nil }
        return CIContext().createCGImage(out, from: out.extent)
    }

    // MARK: PDF

    /// SwiftUI görünümlerini çok sayfalı vektörel PDF olarak yazar. Her görünüm bir sayfa.
    @MainActor
    static func writePDF(pages: [AnyView], size: CGSize, to url: URL) -> Bool {
        var box = CGRect(origin: .zero, size: size)
        guard let ctx = CGContext(url as CFURL, mediaBox: &box, nil) else { return false }
        for page in pages {
            let renderer = ImageRenderer(content: page.frame(width: size.width, height: size.height))
            renderer.proposedSize = ProposedViewSize(size)
            renderer.render { _, draw in
                ctx.beginPDFPage(nil)
                draw(ctx)
                ctx.endPDFPage()
            }
        }
        ctx.closePDF()
        return true
    }

    /// Kaydet penceresi açıp PDF'i kullanıcının seçtiği yere yazar.
    @MainActor
    static func savePDF(pages: [AnyView], size: CGSize, suggestedName: String) -> URL? {
        let panel = NSSavePanel()
        panel.allowedContentTypes = [.pdf]
        panel.nameFieldStringValue = suggestedName
        panel.canCreateDirectories = true
        panel.title = "PDF olarak kaydet"
        guard panel.runModal() == .OK, let url = panel.url else { return nil }
        return writePDF(pages: pages, size: size, to: url) ? url : nil
    }

    static let a4Portrait = CGSize(width: 595, height: 842)
    static let a4Landscape = CGSize(width: 842, height: 595)
}
