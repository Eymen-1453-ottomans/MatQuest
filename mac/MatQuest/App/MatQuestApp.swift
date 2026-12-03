//
//  MatQuestApp.swift
//  MatQuest — 10. sınıf matematiğini sıfırdan, Duolingo mantığıyla öğreten macOS uygulaması.
//
//  Teknoloji: saf Swift + SwiftUI (macOS 26, yerel Liquid Glass) · kalıcı kayıt: SwiftData
//  Hiçbir üçüncü parti kütüphane, web görünümü ya da çapraz platform katmanı yoktur.
//

import SwiftData
import SwiftUI

@main
struct MatQuestApp: App {
    private let container: ModelContainer
    @State private var engine: GameEngine

    init() {
        let schema = Schema(AppSchema.models)
        let container: ModelContainer
        do {
            container = try ModelContainer(for: schema, configurations: ModelConfiguration("MatQuest", schema: schema))
        } catch {
            // Kayıt dosyası bozulduysa uygulama yine açılsın (bellekte çalışır, kullanıcı uyarılır).
            print("Kayıt deposu açılamadı:", error)
            container = try! ModelContainer(for: schema, configurations: ModelConfiguration(isStoredInMemoryOnly: true))
        }
        self.container = container
        _engine = State(initialValue: GameEngine(context: container.mainContext))
    }

    var body: some Scene {
        WindowGroup("MatQuest") {
            RootView()
                .environment(engine)
                .modelContainer(container)
                .frame(minWidth: 980, minHeight: 680)
                .preferredColorScheme(.dark)
        }
        .defaultSize(width: 1240, height: 840)
        .windowToolbarStyle(.unified)
        .commands {
            CommandGroup(replacing: .newItem) {}
            CommandMenu("Oyun") {
                Button("Dünya Haritası") { engine.openWorld() }.keyboardShortcut("1")
                Button("Kavram Defteri") { engine.section = .notebook }.keyboardShortcut("2")
                Button("Ödüller & Görevler") { engine.section = .rewards }.keyboardShortcut("3")
                Button("Belgeler") { engine.section = .certificates }.keyboardShortcut("4")
                Divider()
                Button("Günlük Ödülü Aç") { engine.showDailyReward = true }
                    .disabled(!engine.canClaimDailyReward)
            }
        }
    }
}
