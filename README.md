# MatQuest

10. sınıf matematiğini (**Maarif Modeli**) oyunlaştıran uygulama — iki yerel sürüm, tek depo.

| Klasör | Platform | Teknoloji |
|---|---|---|
| [`mac/`](mac/) | macOS 26+ | Swift · SwiftUI · SwiftData · yerel Liquid Glass |
| [`android/`](android/) | Android 8+ | Kotlin · Jetpack Compose · Room |

İki sürüm de **aynı içeriği** (9 kıta, 59 kavram kartı, 4.501 adım adım çözümlü soru), aynı oyun
dengesini ve **aynı belge doğrulama kodunu** kullanır: Mac'te alınan bir belge Android'de
doğrulanabilir, tersi de.

![Android ekranları](android/ekranlar.png)

## Hızlı başlangıç

**Mac:** `mac/MatQuest.xcodeproj` → Xcode 26 → Signing'de kendi Apple ID'ni seç → ⌘R.
Ayrıntılar: [mac/README.md](mac/README.md)

**Android:** Android Studio → File → Open → `android` klasörü → ▶ Run.
APK'yı GitHub üzerinden de alabilirsin: depo yüklenince **Actions → Android APK → Artifacts → MatQuest-apk**.
Ayrıntılar: [android/README.md](android/README.md)

## Klasör yapısı

```
MatQuest/
├─ .github/workflows/android.yml   her push'ta Android testleri + APK
├─ mac/
│  ├─ MatQuest.xcodeproj            Xcode projesi
│  ├─ MatQuest/                     Swift kaynakları (App · Model · Engine · UI · Resources)
│  └─ project.yml                   XcodeGen yedeği
└─ android/
   ├─ app/src/main/java/…           Kotlin kaynakları (data · game · pdf · ui)
   ├─ app/src/main/assets/          içerik JSON dosyaları
   └─ app/src/test/…                tüm oyunu otomatik oynayan test
```

## İçerik

Soru ve ders dosyaları iki sürümde de aynıdır:
`mac/MatQuest/Resources/*.json` ve `android/app/src/main/assets/*.json`.
Bir soruyu değiştirirsen iki dosyayı birlikte güncelle.

## Durum

- Android oyun motoru ve arayüzü derlendi; tüm oyun otomatik testle baştan sona oynandı.
- Mac sürümü ve Android'in açılış / kayıt / PDF parçaları henüz gerçek cihaz araçlarında
  (Xcode, Android Studio) derlenmedi; ilk derlemede küçük düzeltmeler gerekebilir.
- Belgeler MEB tarafından verilmiş resmî belgeler değildir; belgenin üzerinde de yazar.
