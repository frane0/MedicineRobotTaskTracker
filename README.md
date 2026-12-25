# MedicineRobotTaskTracker

İki tekerlekli denge robotunun telefon uygulaması. Robot kendi Wi-Fi erişim noktasını açar; uygulama o ağa katılıp WebSocket üzerinden sürer, telemetri okur ve şartnamedeki görev testlerini kaydeder.

Firmware bu depoda `medicine_robot_kodlar/` altındadır. Kalibrasyon ve ilk yükleme adımları [medicine_robot_kodlar/Kullanim.md](medicine_robot_kodlar/Kullanim.md) içindedir. Bu dosya uygulamayı ve robota giden tel protokolü anlatır.

## Şu anki sorumluluk bölümü

Robotu hem telefon hem eldiven sürebilir. Eldiven (ESP-WROOM-32) robotun ağına katılır ve telefonla aynı WebSocket kanalından `k` komutu gönderir. Telefonun kalp atışı yalnız yön pedi veya klavyede bir yön basılıyken `k` gönderir; boştayken `s` ile yalnız durum ister. Böylece telefon bağlıyken eldivenin komutu silinmez. Yön pedi, klavye, kalibrasyon ve ayar kaydının davranışı değişmedi.

Görev Takibi sekmesi sürüş komutu göndermez. Yalnızca mevcut bağlantının telemetrisini okur, kamerayı açar ve geçti/kaldı kaydı üretir.

## Çalıştırma

Android Studio ile açılır. Tek modül `:app`. `minSdk` 24.

1. Robotu çalıştırın. `DengeRobot` ağı yayınlanır, şifre `robot1234`, adres `192.168.4.1`.
2. Uygulamada Kontrol sekmesinden bağlanın. Uygulama sistem Wi-Fi penceresini açar ve soketi robot ağına bağlar.
3. Motorlar açılışta kapalıdır. Dengeyi Kontrol sekmesinden başlatın.

Birim testler:

```text
gradlew :app:testDebugUnitTest
```

## Sekmeler

Üst çubuk üç sekmede de durur: bağlantı yazısı ve “Motorları kapat”.

| Sekme | Ne yapar | Dokunulmaması gereken dosya |
| --- | --- | --- |
| Kontrol | Bağlan, dengeyi başlat, yön pedi, kalibrasyon | `app/src/main/java/com/medicinerobot/tasktracker/ui/ControlScreen.kt` |
| Gelişmiş ayarlar | PID ve diğer kontrol parametrelerini okuyup kaydetmek | `app/src/main/java/com/medicinerobot/tasktracker/ui/SettingsScreen.kt` |
| Görev Takibi | Dört görev testi, kamera önizlemesi, sonuç kaydı | `task/`, `vision/`, `ui/TaskScreen.kt` |

Sekme kabuğu `ui/RobotApp.kt` içindedir. Kontrol sekmesine dönünce basılı sürüş bırakılır. Görev sayacı sekme değişince durmaz; kamera yalnız Görev Takibi görünürken açıktır. Görev seçiminde etiketlerin görüldüğü kontrol edilebilir.

## Eldiven için tel protokol

Robot ESP32 üzerinde bir erişim noktasıdır. Aynı protokol tarayıcı arayüzünde de kullanılır (`medicine_robot_kodlar/arayuz.h`). Uygulamadaki sabitler `robot/RobotProtocol.kt` içindedir.

- SSID: `DengeRobot`
- Parola: `robot1234`
- WebSocket: `ws://192.168.4.1/ws`
- Ayarlar: `http://192.168.4.1/api/settings`
- Erişim noktası en fazla 2 istemci kabul eder.

İstemci metin gönderir. Her metne robot, o anki durum JSON’u ile cevap verir. Ayrı bir yayın yoktur; telemetri, komutun cevabıdır. Uygulama bağlıyken yaklaşık her 100 ms’de bir metin gönderir: yön basılıyken `k,...`, değilken `s`. Bu hem sürüşü canlı tutar hem de durum akışını besler.

Sürüş komutu:

```text
k,<sürüş>,<dönüş>
```

İki sayı da -100 ile 100 arasındadır. Pozitif sürüş ileri, negatif geri; pozitif dönüş sağ, negatif sol. Dur komutu `k,0,0`. Örnek: `k,60,0` ileri, `k,0,-60` sola dönüş.

Firmware son `k` mesajını saklar. Varsayılan `WEB_TIMEOUT` 400 ms’dir. Bu süre dolunca sürüş ve dönüş hedefi sıfırlanır; denge kendi kendine kapanmaz. Eldiven bu kanalı kullanacaksa komutu timeout dolmadan tekrarlamalıdır.

Diğer metin komutlar, web arayüzüyle aynıdır:

| Metin | Anlamı |
| --- | --- |
| `a` | Dengeyi başlat |
| `x` | Motorları kapat |
| `c` | Yeniden kalibre et |
| `cs` | Kalibrasyonu kaydet |
| `cl` | Kayıtlı kalibrasyona dön |
| `cg` | Yalnızca jiroskopu kalibre et |
| `s` | Durum anlık görüntüsü iste |
| `t,0` `t,1` `t,2` | Motor testi |

### Telefon ve eldiven birlikte

Firmware tek bir `webDrive` / `webTurn` çifti tutar; son gelen `k` kazanır.

- **Telefon** yalnız bir yön basılıyken `k` gönderir. Yön bırakılınca bir kez `k,0,0` gönderir, sonra kalp atışı `s` olur. Uygulama arka plana geçerken `k,0,0` yalnız o anda bir yön basılıysa gönderilir.
- **Eldiven** kalibrasyonu bitince her 100 ms’de `k` gönderir. El düzken `k,0,0` gönderir; bu, şartnamedeki “dur” komutudur. Kalibrasyon bitmeden yalnız `s` gönderir. Sensör okunamazsa `k,0,0` gönderir.
- Eldiven bağlı ve kalibre iken telefonun yön pedi en fazla 100 ms etkili olur, çünkü eldivenin sonraki `k` komutu onu ezer. Sürüş için ikisinden birini kullanın.
- Erişim noktası en fazla 2 istemci kabul eder. Telefon ve eldiven bağlıyken tarayıcı arayüzü bağlanamaz.

Görev Takibi sekmesi kalp atışını durdurmaz; `s` cevabı da aynı durum JSON’unu taşıdığı için telemetri akmaya devam eder.

### Durum JSON’u

Cevap tek satır JSON’dur. Ayrıştırıcı `robot/RobotStatus.kt` içindedir. Eksik alanlar tolere edilir. Görev ekranının okuduğu alanlar:

| Alan | Anlamı | Bugün |
| --- | --- | --- |
| `st` | `KAPALI`, `AKTIF`, `KALIBRASYON`, `MOTOR TESTI` | firmware gönderir |
| `a` | Gövde eğimi, derece | firmware gönderir |
| `bat` | Pil yüzdesi, 0–100 | henüz yok; yoksa arayüz “—” gösterir |
| `chg` | Şarj başladı mı, boolean | henüz yok; yoksa “bilinmiyor” |

`bat` ve `chg` eklendiğinde uygulama tarafında ayrıştırıcı değişikliği gerekmez. Alan yokken şarj görevi geçemez; gerekçe “Şarj bilgisi alınamadı” olur.

## Görev Takibi

Şartname 5.2’deki dört görev `task/ActiveEvaluation.kt` içinde puanlanır. Karar eşikleri:

- Statik denge: 30 sn, eğim örnekleri gelir ve mutlak eğim 10°’yi aşmaz.
- Robot yönlendirmesi: ölçülen yol 0,8 m'yi aştığı anda geçer; üst sınır yoktur, durması beklenmez. Yön ileri veya geri olmalıdır. Ölçüm yoksa geçmez.
- Şarj etme: başlangıçtan itibaren 5 sn içinde `chg` true.
- Bütünleşik görev: 5 sn denge, ardından 0,8–1,2 m, ardından yerleşme anından itibaren 5 sn içinde şarj. Üst süre 90 sn.

“Kutu düştü” yalnız kalır kararı yazar. “Testi bitir” erken keser. Koşul kendiliğinden oluşursa test kapanır.

Sonuç `files/sonuclar/gorev_<bitiş>.json` dosyasına bir kez yazılır. Video varsa `gorev_<başlangıç>.mp4` olarak yanına yazılır. `task/JsonResultStore.kt` aynı JSON dosyasını yeniden yazmaz ve silmez. Kayıt uygulama içinden paylaşılarak dışarı alınır.

### Görüntü işleme

Kamera Görev Takibi sekmesinde, görev seçilirken ve test sırasında açıktır. `AprilTagVisionAnalyzer` tag36h11 etiketlerini okur. Kontrol ve Gelişmiş ayarlar sekmeleri bu işe karışmaz.

Telefon parkurun yan-üstüne sabitlenir: yerden yaklaşık 1,1–1,3 m, yola 1,3–1,6 m, aşağı doğru 30–40°. Etiketler mat kâğıda basılır; ölçü siyah çerçevenin dış kenarıdır.

| ID | Yer | Boyut |
| --- | --- | --- |
| 1 | Robot üst plakası, pil streçinin dışında. Üst kenar robotun önüne bakar. | 5 cm |
| 10–13 | Zemin, yol boyunca | 10 cm |
| 20 | Şarj istasyonu | 5 cm |
| 30 | İlaç kutusu üstü | 2,5 cm |

Zemin etiketi görülürse ölçek homografi ile kurulur. Yoksa robot etiketinin bilinen boyutu yedek olur. Robot etiketi yoksa kare ölçülmez. Denge salınımı 2 cm altında mesafeye eklenmez.

Analiz karesi 1920×1080 hedeflenir; önizlemede net görünen küçük etiket düşük çözünürlükte kaybolur. Dedektör küçük etiket için ayarlıdır. Titreme yüzünden birkaç kare kaybolan etiket kısa süre elde tutulur; bu sırada sahte yol eklenmez. Kutu etiketi uzun süre hiç görünmezse veya robottan uzaklaşırsa yük düşmüş sayılır.

`analyze` çağrısı kamera iş parçacığındadır. `VisionFrame.image` yalnız bu çağrı boyunca geçerlidir; kare saklanmaz, çağrı bitince kapatılır.

`MovementAnalysis` sözleşmesi:

- `measured = false` ise o karenin yer değiştirmesi mesafeye eklenmez.
- `measured = true` iken `displacementMeters` o karenin metre cinsinden yer değiştirmesidir, toplam yol değil.
- `movement` durunca `STATIC` olmalıdır; yönlendirme geçişi bunu bekler.
- `direction` ileri, geri, sol veya sağ olabilir.
- `loadSecure = false` kutunun düştüğünü bildirir ve görevi kalır yapar. `null`, görülmedi demektir.
- `lastXMeters` / `lastYMeters` robot etiketinin zemin düzlemindeki son konumudur.
- `dockedVisually` robotun istasyon etiketine 30 cm içinde olup olmadığıdır. Şarj geçişi yine `chg` ister.

Sahte hız eklemeyin. Cihaz önizleme, analiz ve videoyu birlikte bağlayamazsa ölçüm sürer, kayıt ekranında video yokluğu yazılır.

### Mesafe füzyonu

Robot enkodersizdir; durum JSON'undaki `l`/`r` sürücü PWM'idir. `task/PwmOdometer.kt` bu PWM'den tahmini tekerlek yolu üretir: 37 PWM altı (firmware kalkış tabanı) sıfır sayılır, işaretli ortalama düşük geçiren filtreden geçer, en az iki ardışık örnek aynı yönde kalmadan yol eklenmez. Üst sınır hız tekerlek yarıçapı 3 cm ve 250 devir/dk varsayımından gelir; gerçek katsayı bilinmediği için kamera ölçeği düzeltir.

`ActiveEvaluation` füzyonu şöyle çalışır: kamera yolu ve PWM yolu ayrı birikir. Kamera bir kareyi ölçtüğünde iki yol arasındaki fark %25 oranında düzeltme olarak işlenir; kare başına 15 cm üstü adım etiket sıçraması sayılıp düzeltmeye girmez. Kamera etiketi kaybettiğinde yol PWM tahmininden birikmeye devam eder. PWM telemetrisi hiç gelmezse mesafe yalnız kamera yer değiştirmesinden artar; eski davranış değişmez.

## Paketler

```text
app/src/main/java/com/medicinerobot/tasktracker/
  MainActivity.kt          izin ve iki ViewModel
  robot/                   Wi-Fi, WebSocket, protokol, sürüş, ayarlar
  task/                    görev kararı, kayıt, TaskViewModel
  vision/                  AprilTag tespit, sahne takibi, analizör
  ui/                      Kontrol, Ayarlar, Görev ekranları, kamera önizlemesi
medicine_robot_kodlar/     ESP32 firmware anlık kopyası
```

`robot/` sürüş ve ayar katmanıdır. Görev kodu buradan komut göndermez. `RobotApp`, `RobotViewModel.uiState` akışını toplayıp `TaskViewModel.onRobotSample` ile iletir. Bu köprü `StateFlow` üzerinde doğrudan `collect` kullanır; `snapshotFlow` kullanılmaz çünkü `StateFlow.value` Compose state’i değildir ve akış tek seferde donar.

## Ajanlar için kısa kurallar

- `ControlScreen.kt` ve `SettingsScreen.kt` içindeki sürüş, kalibrasyon ve ayar akışını değiştirme.
- Kalp atışında boştayken `k,0,0` gönderme; eldivenin sürüş komutunu siler. Karar `RobotProtocol.heartbeat` içindedir.
- Protokol metinlerini (`k,...`, `a`, `x`, durum alan adları) çok gerekli değilse değiştirme. Değiştirirsen de firmware ile birlikte değiştir ve kullanıcıya robotta çalışan yazılımın değiştirilmesi gerektiğini söyle.
- Görüntü işleme için yeni bir ekran açma. Analizör `TaskViewModel` üzerinden bağlı kalır.
- Görev sonucunu güncelleyen veya silen bir API ekleme.
- `bat` / `chg` gelmeden şarj görevini geçirme.
