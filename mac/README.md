# MatQuest — macOS (saf SwiftUI · Liquid Glass)

10. sınıf matematiğini (**Maarif Modeli**, 2024–2025 sonrası 10. sınıf programı) oyunlaştıran,
tamamen **Swift + SwiftUI + SwiftData** ile yazılmış bağımsız bir Mac uygulaması.
Python yok, web görünümü yok; arayüz macOS 26'nın yerel **Liquid Glass** malzemesiyle çizilir.

> ⚠️ Bu proje Linux bir ortamda yazıldı; Swift derleyicisi orada çalıştırılamadığı için
> **henüz Xcode'da derlenmedi**. İlk açılışta küçük derleme hataları çıkabilir — hata
> mesajını gönderirsen hızlıca düzeltirim.

## Çalıştırma

1. Gerekenler: **macOS 26 (Tahoe)** ve **Xcode 26**.
2. `MatQuest.xcodeproj` dosyasına çift tıkla.
3. *Signing & Capabilities* → Team olarak kendi Apple ID'ni seç (ücretsiz hesap yeter).
4. ⌘R.

Proje açılmazsa yedek yol:

```bash
brew install xcodegen
```

```bash
cd mac && xcodegen
```

## Özellikler

| Özellik | Nerede |
|---|---|
| Hazırlık + 7 tema kıtası + Final; her kıta zigzag yol, sonunda **zindan bilmecesi** ve **boss** (HP, can, kritik vuruş) | `MapViews`, `BattleViews` |
| Her konu **Temel** (çözümlü örnekle başlar) ve **Usta** (yeni nesil, tablo/kod soruları) katmanı | `Content.swift` (Ramp) |
| İkili para: **XP** (seviye & akademik unvan) ve **Altın** (harcanır) | `Economy.swift` |
| Altınla: İpucu (5), Adım Adım Rehber (15, XP yarıya iner), Can İksiri (40), Seri Koruyucu (60). Yanlıştan sonra çözüm **ücretsiz** | `PlayViews`, `RewardsView` |
| Günlük seri, 7 günlük giriş ödülü takvimi, günlük hedef, günlük ve kalıcı görevler | `RewardsView` |
| Akademik unvanlar: Hazırlık Öğrencisi → … → Matematik Profesörü | `AcademicRank` |
| Belge dereceleri: Kazanım · Teşekkür (%70+) · Takdir (%85+) · Yüksek Onur (final) | `HonorLevel` |
| **Kavram Defteri**: ders kartları ve çözümlü örnekler otomatik arşivlenir, aranabilir, PDF'e aktarılır | `NotebookView`, `PrintViews` |
| **CV'ye eklenebilir belgeler**: A4 PDF, QR + SHA-256 doğrulama kodu, uygulama içi "Belge Doğrula" | `CertificatesView`, `CertificateService` |
| Tamamen çevrimdışı; ilerleme **SwiftData** ile cihazda | `Persistence.swift` |

Klavye: ⌘1–4 bölümler, 1–4 şık seçimi, Enter devam.

## Mimari

```
MatQuest/
├─ App/        MatQuestApp — pencere, ModelContainer, menü komutları
├─ Model/      Content (JSON içerik + soru seçimi) · Persistence (SwiftData modelleri)
├─ Engine/     GameEngine (@Observable, tüm oyun kuralları) · Economy (fiyatlar, ödüller,
│              unvanlar, görevler) · CertificateService (kod, QR, PDF)
├─ UI/         Theme (Liquid Glass yardımcıları) · Root/Map/Play/Battle/Notebook/
│              Rewards/Certificates/Profile/Print görünümleri
└─ Resources/  content.json (kıtalar, dersler, bilmeceler) · questions.json (4501 soru)
```

- Görünümler yalnızca okur; her değişiklik `GameEngine` metotlarından geçer.
- İçerik koddan ayrı (`Resources/*.json`). Aynı JSON dosyaları ileride Android (Kotlin + Jetpack
  Compose + Room) sürümünde değiştirilmeden kullanılabilir.
- Belgeler MEB tarafından verilmiş resmî belgeler değildir; bunu belgenin üzerinde de yazar.

## Sonraki adımlar (öneri)

- Android sürümü hazır: `../android/`.
- Game Center liderlik tablosu / başarımlar.
- iPad / iPhone hedefi (SwiftUI kodunun büyük kısmı ortak).
