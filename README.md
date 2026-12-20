# WIDGET STUDIO 1.0.0

AMOLED odaklı, premium bir **Android ana ekran widget platformu**. HTC Sense Flip Clock nostaljisini modern Android ile birleştirir; 160+ tasarımı tek APK'da sunar, kullanıcının kendi widget'ını tasarlamasına izin verir.

> Tüm widget'lar gerçek `AppWidgetProvider` + `RemoteViews` ile çalışır. Uygulama içindeki önizleme, ana ekrana gönderilen RemoteViews'in **aynısının** uygulama içinde şişirilmesidir (sahte Compose önizlemesi değildir).

## Özellikler

| Alan | İçerik |
|---|---|
| HTC Classics | 15 Flip Clock tasarımı (Classic, Weather, Black, White, Transparent, Minimal, 3D, Retro, Neon, Premium, Large, Compact, Sense Inspired, Midnight, Silver) + HTC Weather + HTC Analog |
| Saatler | 23 dijital (LED, neon, matrix, terminal, dünya saati, çift saat, lüks, 3D…), 13 analog (12 özgün kadran) |
| Hava durumu | 27 tasarım, Open-Meteo (anlık, hissedilen, min/max, yağış, nem, rüzgâr, UV, gün doğumu/batımı, saatlik/günlük, hava kalitesi), önbellek + "x sa önce" etiketi |
| Takvim | Aylık/haftalık/ajanda/etkinlik/zaman çizelgesi, yaprak takvim, Türkiye resmî tatilleri, özel günler, yıl ilerlemesi |
| Pil ve sistem | 21 tasarım: pil, sıcaklık, şarj, RAM, depolama, Wi-Fi, Bluetooth, ağ, panel (root/gereksiz izin yok) |
| Müzik | 12 tasarım, MediaSession (bildirim erişimi ile), oynat/duraklat/ileri/geri, kapak |
| Fotoğraf | 13 tasarım, Android Photo Picker, fotoğraflar cihazda kalır |
| Notlar ve araçlar | Not, yapılacaklar, alışveriş; geri/ileri sayım, sayaç, günlük hedef, pomodoro, ilerleme, kısayollar, döviz (ECB, gerçek zamanlı değil), RSS, QR, günün sözü |
| Tasarım Stüdyosu | Saat/tarih/hava/pil/alarm/metin/ikon/fotoğraf/boşluk bileşenleri; renk, font, boyut, hizalama, arka plan (düz/degrade/cam/fotoğraf), saydamlık, köşe, kenarlık, gölge, aralık. Kaydet/düzenle/kopyala/sil/ana ekrana ekle |
| Koleksiyon Marketi | JSON tabanlı paket sistemi; yerel paketleri yükle/kaldır; çevrimiçi paket altyapısı (dizin + SHA-256 + motor sürümü) hazır ancak sunucu yapılandırılmadığı için **devre dışı ve arayüzde öyle gösterilir** |

## Mimari

```
app/src/main/
├─ assets/packs/*.json        ← Widget paketleri (veri). Yeni tasarım = yeni JSON kaydı
├─ catalog/                   ← Modeller, CatalogRepository (paket yükleme, market, uzak paket altyapısı)
├─ data/                      ← Room, DataStore, Open-Meteo, cihaz verileri, MediaSession, döviz/RSS
├─ widget/
│  ├─ provider/               ← 11 AppWidgetProvider (tür başına bir tane)
│  ├─ render/                 ← RenderCtx, Parts (RemoteViews kompozisyonu), şablon kayıt defteri (Layouts)
│  ├─ paint/                  ← Canvas çizimleri: yüzeyler, HTC flip kartları, kadranlar, hava ikonları…
│  ├─ WidgetUpdater           ← Tek güncelleme noktası, WorkManager + gece yarısı alarmı
│  ├─ WidgetPinner            ← requestPinAppWidget + manuel talimat
│  └─ WidgetConfigActivity    ← Launcher'dan eklenen/yeniden yapılandırılan widget ayarı
├─ studio/                    ← Tasarım Stüdyosu modeli
└─ ui/                        ← Jetpack Compose + Material 3 (MVVM: MainViewModel)
```

**Modüler tasarım sistemi:** Bir tasarım = `kind` (hangi provider) + `layout` (motorun bildiği şablon) + `style` (renkler, yüzey, font, kart stili…). Mevcut şablonları kullanan yeni koleksiyonlar yalnızca JSON eklenerek gelir; kod değişmez. Yeni bir şablon eklendiğinde `ENGINE_VERSION` artırılır, eski sürümler desteklemediği paketi kurmaz.

### Ana ekranda güncelleme stratejisi (pil dostu)
- Saat/tarih: `TextClock` / `AnalogClock` → sistem günceller, arka plan işi yok.
- Pomodoro: `Chronometer` geri sayımı.
- Hava, takvim, sistem, döviz, RSS: WorkManager (30 dk) + gece yarısı kesin olmayan alarm + dokununca yenileme.
- Müzik: NotificationListenerService üzerinden MediaSession geri çağrıları ile anlık.
- HTC flip animasyonu uygulama içinde gerçek mekanik yaprak animasyonudur; ana ekranda Android sürekli animasyona izin vermediği için rakamlar dakikasında anında değişir.

### Bilinen sınırlamalar (dürüst liste)
- Android 10–11'de analog widget'lar tasarıma özel kadranı gösterir ancak ibreler standarttır (özel ibre API'si Android 12+).
- Dini bayramlar her yıl değiştiği için resmî tatil listesinde yoktur.
- Hisse senedi widget'ı yok: anahtarsız ve güvenilir ücretsiz bir veri kaynağı olmadığı için eklenmedi.
- İkili (binary) ve kelime saati gibi her dakika bitmap gerektiren tasarımlar, pil/doğruluk sorunları nedeniyle eklenmedi.
- Çevrimiçi paket indirme ve satın alma yoktur (altyapı hazır, sunucu yok).

## Kurulum

Gereksinimler: Android Studio (Ladybug veya üzeri), JDK 17, Android SDK 35.

```bash
git clone https://github.com/afures13-coder/widget-studio.git
cd widget-studio
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # birim testleri
```

Hazır APK'lar `release/` klasöründedir. Her `main` push'unda GitHub Actions testleri çalıştırıp debug + release APK üretir.

### Release imzalama
Anahtarlar **repoya konmaz**. İki yol:
1. Yerel: kök dizine `keystore.properties` (git'e eklenmez):
   ```
   storeFile=/tam/yol/release.jks
   storePassword=...
   keyAlias=...
   keyPassword=...
   ```
2. CI: GitHub › Settings › Secrets › Actions: `WS_KEYSTORE_BASE64` (jks dosyasının base64'ü), `WS_KEYSTORE_PASSWORD`, `WS_KEY_ALIAS`, `WS_KEY_PASSWORD`.

Anahtar yoksa release APK imzasız üretilir (`*-release-unsigned.apk`); kurulum için debug APK'yı kullanın.

## Yeni tasarım ekleme
`app/src/main/assets/packs/` altına bir JSON ekleyin veya var olana kayıt ekleyin:

```json
{ "id": "my_clock", "name": "Benim Saatim", "kind": "DIGITAL", "category": "clock",
  "layout": "digital_center", "sizes": ["4x2","4x1"], "collections": ["minimal"],
  "style": { "surface": "glass", "font": "thin", "accent": "#4D8DFF" } }
```
Kullanılabilir şablonlar `widget/render/Layouts.kt`, yüzeyler `widget/paint/Gfx.surface` içinde listelenir. `CatalogTest` her tasarımın desteklenen bir şablon kullandığını doğrular.

## Gizlilik
Hesap, reklam veya analiz yok. Veriler cihazda. Ağ: yalnızca HTTPS (Open-Meteo, Frankfurter/ECB, kullanıcının RSS adresi). Ayrıntılar uygulama içinde *Ayarlar › Gizlilik politikası*.
