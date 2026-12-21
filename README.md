# LEDGE — Native Android Controller for MELK-OA10 / Magic Lantern

Magic Lantern yerine geliştirilmiş, **Native Kotlin + Jetpack Compose (Material 3)** tabanlı, hafif ve stabil Bluetooth LE LED kontrol uygulaması.

`MELK-OA10   34` (`BE:69:D4:0C:20:0D`) üzerinde canlı doğrulanan protokol:
- **Servis UUID:** `0000fff0-0000-1000-8000-00805f9b34fb`
- **Yazma Karakteristiği:** `0000fff3-0000-1000-8000-00805f9b34fb` (`WRITE_TYPE_NO_RESPONSE`)
- **Paket formatı:** `7E ... EF` (9 byte) — `fff4` bildirim aboneliği bağlantı koparmaması için varsayılan olarak kapalıdır.

## Özellikler

- **Sağlam BLE Bağlantısı:** Bağlı değilken kontroller kilitlidir (boşa renk değiştirme yok). Otomatik son cihaza yeniden bağlanma, canlı RSSI sinyali ve yakın LED tarayıcı.
- **Renk & Sahneler:** Akıcı HSV renk tekeri, hızlı renkler, parlaklık, 2000K–9000K beyaz sıcaklığı, 6 hazır sahne + özel sahne kaydetme.
- **Gelişmiş Müzik Senkronizasyonu:**
  - **Sistem Sesi (`AudioPlaybackCapture`)** veya **Mikrofon** kaynağı.
  - Gerçek **1024-nokta FFT** spektrum analizi ve adaptif **bas vuruşu (beat)** algılama.
  - 4 tepki modu: *Bas Vuruşu*, *Spektrum*, *Ritim Geçişi*, *Enerji Nefesi*.
  - Çalan şarkının **albüm kapağından otomatik renk paleti** (`NotificationListenerService` + `Palette`).
  - Hassasiyet, yumuşatma, minimum parlaklık ayarları ve kontrolcü dahili mikrofon desteği.
- **Efektler:**
  - 6 yazılımsal akıllı efekt (*Şömine*, *Derin Nefes*, *Fırtına*, *Siber Dalga*, *Kuzey Işıkları*, *Polis/Alarm*).
  - Gömülü donanım efekt kataloğu + hız kontrolü.
  - **Efekt Keşfet (`0x00`–`0xFF`)**: `0x03` ve `0x06` alt tiplerini canlı deneyip favorilere ekleme.
- **Ekstra Araçlar:**
  - **Uyku Kısılması** ve **Gün Doğumu** kademeli zamanlayıcıları.
  - **RGB / GRB / BRG** kanal sırası kalibrasyonu + tek tık `Kırmızı → Yeşil → Mavi` testi.
  - **Hızlı Ayarlar (Quick Settings Tile):** Bildirim panelinden tek dokunuşla aç/kapa.

## APK Derleme (GitHub Actions)

Yerel JDK veya Android SDK kurulumu gerekmez.

1. GitHub'da boş bir repo oluştur (örn. `LEDGE`).
2. Bu klasörden push et:
   ```powershell
   git remote add origin https://github.com/<KULLANICI_ADIN>/<REPO_ADIN>.git
   git branch -M main
   git push -u origin main
   ```
3. GitHub reposunda **Actions → Build LEDGE APK** akışı otomatik başlar.
4. İşlem bitince (**Artifacts**) bölümünden **`LEDGE-APK`** dosyasını indir, içindeki `LEDGE.apk` dosyasını Android telefonuna kur.

## PC Test Aracı

[tools/ble_probe.py](tools/ble_probe.py) ile Windows'tan canlı BLE tarama/test yapılabilir:

```powershell
python tools/ble_probe.py scan
python tools/ble_probe.py inspect BE:69:D4:0C:20:0D
python tools/ble_probe.py test BE:69:D4:0C:20:0D
python tools/ble_probe.py effects BE:69:D4:0C:20:0D
```
