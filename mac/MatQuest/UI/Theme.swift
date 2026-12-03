//
//  Theme.swift
//  MatQuest (macOS)
//
//  "Liquid Glass" tasarım dili — macOS 26'nın yerel Liquid Glass malzemesi (`glassEffect`)
//  kullanılır; taklit değil, sistemin gerçek cam efekti. Arka planda her kıtanın renginde
//  yavaşça dalgalanan bir MeshGradient var, cam kartlar onun üstünde kırılarak parlar.
//

import SwiftUI

// MARK: - Renkler & yazı

enum Theme {
    static let green = Color(hex: "#3ddc97")
    static let red = Color(hex: "#ff5c7a")
    static let gold = Color(hex: "#ffd166")
    static let cyan = Color(hex: "#7cf7ff")
    static let pink = Color(hex: "#ff6ad5")
    static let orange = Color(hex: "#ff9f43")
    static let home = ["#06122e", "#2a1670", "#0d4f6b"].map(Color.init(hex:))
    static let homeAccent = Color(hex: "#9b7bff")

    static func mono(_ size: CGFloat, _ weight: Font.Weight = .semibold) -> Font {
        .system(size: size, weight: weight, design: .monospaced)
    }
    static func title(_ size: CGFloat) -> Font { .system(size: size, weight: .bold, design: .rounded) }
}

// MARK: - Cam

/// Yerel Liquid Glass malzemesi: isteğe bağlı renk tonu ve dokunma tepkisi.
func glassStyle(_ tint: Color?, opacity: Double = 0.28, interactive: Bool = false) -> Glass {
    var g = Glass.regular
    if let tint { g = g.tint(tint.opacity(opacity)) }
    if interactive { g = g.interactive() }
    return g
}

extension View {
    /// Yerel Liquid Glass. `tint` cama hafif renk verir, `interactive` basınca parlar/esner.
    func liquidGlass(_ tint: Color? = nil, radius: CGFloat = 24, interactive: Bool = false) -> some View {
        glassEffect(glassStyle(tint, interactive: interactive), in: .rect(cornerRadius: radius))
    }

    func liquidCapsule(_ tint: Color? = nil, interactive: Bool = false) -> some View {
        glassEffect(glassStyle(tint, opacity: 0.3, interactive: interactive), in: .capsule)
    }

    /// Kart: iç boşluk + cam
    func glassCard(_ tint: Color? = nil, padding: CGFloat = 18, radius: CGFloat = 24, interactive: Bool = false) -> some View {
        self.padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .liquidGlass(tint, radius: radius, interactive: interactive)
    }
}

// MARK: - Arka plan

/// Kıta renginde, canlı ve yavaş hareket eden mesh degrade.
struct LiquidBackground: View {
    var colors: [Color]
    var accent: Color

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30)) { tl in
            let t = Float(tl.date.timeIntervalSinceReferenceDate)
            let w1: Float = 0.5 + 0.18 * sin(t * 0.35)
            let w2: Float = 0.5 + 0.16 * cos(t * 0.27)
            let points: [SIMD2<Float>] = [
                SIMD2(0, 0), SIMD2(0.5, 0), SIMD2(1, 0),
                SIMD2(0, 0.5), SIMD2(w1, w2), SIMD2(1, 0.5),
                SIMD2(0, 1), SIMD2(0.5, 1), SIMD2(1, 1),
            ]
            let colors: [Color] = [
                c(0), c(1), c(0),
                c(1), accent.opacity(0.55), c(2),
                c(0), c(2), c(1),
            ]
            MeshGradient(width: 3, height: 3, points: points, colors: colors)
        }
        .overlay(alignment: .topTrailing) {
            Circle().fill(accent.opacity(0.35)).frame(width: 420).blur(radius: 120).offset(x: 120, y: -140)
        }
        .overlay(alignment: .bottomLeading) {
            Circle().fill(c(2).opacity(0.45)).frame(width: 380).blur(radius: 120).offset(x: -120, y: 120)
        }
        .ignoresSafeArea()
    }

    private func c(_ i: Int) -> Color { colors.isEmpty ? .black : colors[min(i, colors.count - 1)] }
}

// MARK: - Küçük bileşenler

struct SectionLabel: View {
    let text: String
    var color: Color = Theme.cyan
    init(_ text: String, color: Color = Theme.cyan) { self.text = text; self.color = color }
    var body: some View {
        Text("// " + text.trUpper).font(Theme.mono(11)).foregroundStyle(color).tracking(1)
    }
}

struct Pill: View {
    let text: String
    var color: Color = .white
    var tint: Color? = nil
    var body: some View {
        Text(text)
            .font(Theme.mono(12, .bold))
            .foregroundStyle(color)
            .padding(.horizontal, 12).padding(.vertical, 6)
            .liquidCapsule(tint)
    }
}

struct GlowBar: View {
    var value: Double
    var color: Color
    var height: CGFloat = 8
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .leading) {
                Capsule().fill(.white.opacity(0.14))
                Capsule()
                    .fill(LinearGradient(colors: [color, color.opacity(0.65)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: max(height, g.size.width * min(max(value, 0), 1)))
                    .shadow(color: color.opacity(0.7), radius: 6)
            }
        }
        .frame(height: height)
        .animation(.spring(duration: 0.5), value: value)
    }
}

struct StatTile: View {
    let label: String
    let value: String
    let color: Color
    var body: some View {
        VStack(spacing: 4) {
            Text(value).font(Theme.title(22)).foregroundStyle(color).contentTransition(.numericText())
            Text(label).font(.caption).foregroundStyle(.white.opacity(0.75))
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 14)
        .liquidGlass(color, radius: 18)
    }
}

/// Üst çubuktaki XP / altın / seri rozetleri
struct WalletBar: View {
    @Environment(GameEngine.self) private var engine
    var body: some View {
        GlassEffectContainer(spacing: 8) {
            HStack(spacing: 8) {
                Pill(text: "⚡ \(engine.profile.xp)", color: Theme.gold)
                Pill(text: "🪙 \(engine.profile.coins)", color: Theme.gold, tint: Theme.gold)
                Pill(text: "🔥 \(engine.profile.streak)", color: Theme.orange)
            }
        }
    }
}

/// Ekranın altında beliren cam bildirim
struct ToastView: View {
    let toast: Toast
    var body: some View {
        Text(toast.text)
            .font(.system(size: 14, weight: .semibold, design: .rounded))
            .foregroundStyle(.white)
            .padding(.horizontal, 20).padding(.vertical, 12)
            .liquidCapsule(toast.tint)
            .shadow(color: .black.opacity(0.3), radius: 16, y: 6)
    }
}

/// Kapat (✕) + başlık satırı
struct ScreenHeader: View {
    let title: String
    var accent: Color = Theme.cyan
    var trailing: AnyView? = nil
    let onClose: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Button(action: onClose) { Image(systemName: "xmark").font(.headline) }
                .buttonStyle(.glass)
                .keyboardShortcut(.cancelAction)
            Text(title).font(Theme.mono(13)).foregroundStyle(accent).lineLimit(1)
            Spacer()
            if let trailing { trailing }
        }
    }
}
