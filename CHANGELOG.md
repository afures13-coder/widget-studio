# Sürüm notları

## 1.1.0
- **Düzeltme:** HTC Flip saatler ve Pomodoro ana ekranda yüklenmiyordu (“Widget eklenemedi” / boş kutu). Neden: düzenlerde RemoteViews'in izin vermediği düz `View` kullanılmıştı. Artık birim testi bunu engelliyor.
- **Düzeltme:** Döviz ve RSS widget'ları veriyi hiç yüklemiyordu (şablon adı hatası).
- **Düzeltme:** İlk eklemede hava durumu hemen indiriliyor; yapışkan not varsayılan sarı.
- **Yeni:** HTC Sense Weather Clock ailesi (beyaz/koyu/gümüş kartlar, büyük fotogerçekçi ikon, bilgi paneli, 5 günlük şerit) + ayrı 5 günlük tahmin widget'ı.
- **Yeni:** Fotogerçekçi HTC tarzı hava ikonları (güneş, kraterli ay, hacimli bulut, kar tanesi, yağmur, şimşek).
- **Yeni:** RSS rehberi (44 doğrulanmış Türkçe/yabancı kaynak), listem, okuyucu, siteden otomatik akış bulma; kaydırılabilir ve başlıkları tıklanabilir RSS widget'ı.
- **Yeni:** Animasyonlu hava ekranı (yağmur, kar, bulut, ışıma, yıldızlar, şimşek).
- **Yeni:** Ayarlar › Tanılama (çökme ve widget hata kaydı, kopyala).
- CI: emülatörde her tasarımı gerçek widget host üzerinden çizen test; her başarılı derlemede GitHub Release.

## 1.0.0 — İlk sürüm

**Faz 1 – Temel**
- Kotlin + Jetpack Compose + Material 3, MVVM, Room, DataStore, WorkManager, sade DI.
- AMOLED Black (varsayılan), Dark Premium, Light, Sistem temaları.
- Merkezi katalog + JSON paket sistemi, kategoriler, arama.
- HTC Flip Clock motoru (kart gövdesi + menteşe katmanı + gerçek TextClock), dijital ve analog saatler, Open-Meteo hava durumu.

**Faz 2 – Koleksiyonlar**
- Takvim (Türkiye resmî tatilleri, özel günler, cihaz takvimi), pil/sistem, müzik (MediaSession), fotoğraf (Photo Picker), notlar.

**Faz 3 – Kişiselleştirme**
- Tasarım Stüdyosu, favoriler, widget başına bağımsız ayarlar, çoklu örnek, yeniden yapılandırma.

**Faz 4 – Gelişmiş**
- 3D, neon, siberpunk, matrix, LED, terminal yüzeyleri; isteğe bağlı stil paketleri (Neon Nights, Mono Ink); Koleksiyon Marketi; çevrimiçi paket altyapısı (devre dışı).

**Faz 5 – Teslim**
- Birim testleri, GitHub Actions ile debug + release APK.
