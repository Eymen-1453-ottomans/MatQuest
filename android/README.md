# MatQuest — Android (Kotlin · Jetpack Compose · Room)

10. sınıf matematiğini (**Maarif Modeli**) oyunlaştıran Android uygulaması. Mac sürümü
(`../mac/`) ile aynı içerik, aynı oyun dengesi ve aynı belge doğrulama sistemi —
ama tamamen yerel Android: Kotlin + Jetpack Compose + Room. Python yok, web görünümü yok.

![Ekranlar](ekranlar.png)

> Ekran görüntüleri bu projenin Compose arayüz kodundan çizildi (`docs/ekranlar/`).

## Ne test edildi, ne edilmedi?

| | Durum |
|---|---|
| Oyun motoru (`game/`, `data/Content.kt`) | ✅ JVM'de derlendi; **tüm oyun baştan sona otomatik oynandı** (9 kıta, 91 bölüm, 18 şifre, 9 boss, belgeler, görevler, sıfırlama) — `./gradlew test` |
| Belge kodu | ✅ Mac sürümüyle birebir aynı imza (test: `certificateSignatureMatchesMacVersion`) |
| Arayüz (`ui/` — 11 dosya) | ✅ Compose'a karşı hatasız derlendi (masaüstü Compose ile; Android'e özgü 4 küçük parça taklit edilerek) |
| `MainActivity`, Room (`Entities.kt`), `PdfExport.kt` | ⚠️ Android SDK bu ortamda kurulamadığı için derlenmedi — Android Studio'da ilk derlemede küçük bir düzeltme gerekebilir |

## Kurulum

### Yol 1 — Android Studio (önerilen)
1. Android Studio'yu kur (Ladybug 2024.2 veya daha yenisi).
2. **File → Open** → `MatQuest/android` klasörünü seç. Gradle senkronizasyonu kendiliğinden başlar.
3. Telefonunda *Geliştirici seçenekleri → USB hata ayıklama*'yı aç, telefonu bağla, ▶ **Run**.

APK dosyası istersen: **Build → Build App Bundle(s) / APK(s) → Build APK(s)**
→ `app/build/outputs/apk/debug/app-debug.apk`.

### Yol 2 — GitHub (bilgisayara bir şey kurmadan APK)
Klasörü bir GitHub deposuna yükle. `.github/workflows/android.yml` her push'ta testleri
çalıştırır ve APK üretir: **Actions → son çalıştırma → Artifacts → MatQuest-apk**.
APK'yı telefona indirip aç (bilinmeyen kaynaklardan yüklemeye izin vermen gerekir).

### Komut satırı (Android SDK kuruluysa)
```bash
./gradlew testDebugUnitTest
```
```bash
./gradlew assembleDebug
```

## Özellikler

- **Kıtalar:** Hazırlık + 7 tema + Final. Her kıta zikzak bir yol: Ders → Temel/Usta bölümler →
  Karışık Tekrar → Zindan Şifresi → Boss (HP, can, kombo, %15 kritik vuruş).
- **İki seviye:** Temel bölümler çözümlü bir örnekle başlar; Usta bölümlerde yeni nesil, tablolu
  ve algoritma kodlu sorular. Toplam 4.501 adım adım çözümlü soru.
- **XP ve altın:** XP seviye/unvan getirir (Hazırlık Öğrencisi → Matematik Profesörü). Altınla
  İpucu (5), Adım Adım Rehber (15, XP yarıya iner), Can İksiri (40), Seri Koruyucu (60) alınır.
  Yanlıştan sonra çözüm her zaman **ücretsiz**.
- **Günlük:** seri, 7 günlük giriş ödülü takvimi, günlük hedef (20 soru), günlük ve kalıcı görevler.
- **Belgeler:** Kazanım · Teşekkür (%70+) · Takdir (%85+) · Yüksek Onur; A4 PDF, QR ve doğrulama
  kodu; uygulama içinde "Belge Doğrula". Mac'te alınan belge Android'de doğrulanır, tersi de.
- **Kavram Defteri:** kartlar ve çözümlü örnekler otomatik arşivlenir, aranır, PDF'e aktarılır.
- **Çevrimdışı:** her şey cihazda (Room/SQLite).
- **Liquid Glass görünümü:** Android'de sistem cam malzemesi olmadığı için cam; yarı saydam
  katman + ışık yansıması + parlak kenar + hareketli renkli arka planla çizilir (`ui/Theme.kt`).

## Mimari

```
app/src/main/
├─ assets/                 content.json (kıtalar, dersler, bilmeceler) · questions.json (4501 soru)
└─ java/com/matquest/app/
   ├─ MainActivity.kt      içerik + veritabanını yükler, motoru kurar
   ├─ data/                Content (JSON modeli) · Entities (Room) · Repository (kayıt kuyruğu)
   ├─ game/                GameEngine (tüm kurallar) · Economy (fiyat, ödül, unvan, görev) · Certificates
   ├─ pdf/                 PdfExport (belge + defter PDF'i, QR)
   └─ ui/                  Theme (cam) · Components · Root/Map/Play/Battle/Notebook/Rewards/Certificates/Profile
```

- Oyun motoru Android'e bağımlı değildir; bu yüzden telefon olmadan test edilebilir.
- Ekranlar yalnızca çizer; her değişiklik `GameEngine` üzerinden geçer.
- Kayıtlar arka planda, sırayla yazılır; arayüz hiç beklemez.
- Belgeler MEB tarafından verilmiş resmî belgeler değildir; belgenin üzerinde de yazar.
