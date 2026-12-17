# Kalıcı kalibrasyon — v2

Son gönderilen settings.json dosyasındaki 68 kontrol parametresi temel alındı. Kp=14, Ki=90, Kd=0,30; sol motor ters=kapalı, sağ motor ters=açık; ölü bant telafisi açık ve dört taban 25 PWM. Bunlar yeni ayar önerileri değil, dosyanızdaki mevcut değerlerdir. ESP32'de geçerli kayıtlı kontrol ayarları varsa onlar korunur; yoksa bu değerler kullanılır.

## Yükleme

1. ZIP'i çıkarın. `denge_robot_wifi` klasöründeki `denge_robot_wifi.ino` dosyasını Arduino IDE ile açın. Altı `.h` dosyası da aynı klasörde kalmalı; sadece `.ino` dosyasını kopyalamayın.
2. USB kullanırken ESP32'nin harici 3V3 beslemesini ayırın. Enerji varken kablo değiştirmeyin.
3. ESP32 kartınızı ve portunu seçip derleyin ve yükleyin. Kalıcı kayıtları korumak için tüm flash belleği silme seçeneğini kapalı tutun.
4. USB'yi çıkarıp bataryalı bağlantıya dönün. `DengeRobot` Wi-Fi ağına bağlanın (şifre: `robot1234`) ve http://192.168.4.1 adresini açın. Yeni arayüz görünmezse sayfayı yeniden yükleyin.

## İlk kalibrasyonu bulma ve kaydetme

1. Motorlar kapalıyken robotu istediğiniz denge duruşunda sabit tutun. **Yeniden kalibre et** düğmesine basın; ilerleme tamamlanana kadar hareket ettirmeyin. Varsayılan ölçüm süresi yaklaşık 5 saniyedir.
2. Ölçüm kabul edildikten sonra robotu destekleyip **Dengeyi başlat** ile deneyin. Sonuç uygun değilse **Motorları kapat**, konumu düzelt ve yeniden kalibre et adımlarını tekrarlayın.
3. Uygun sonucu bulduğunuzda önce **Motorları kapat**, ardından ana kontrol ekranındaki **Mevcut kalibrasyonu kaydet** düğmesine basın. Denge referansı, üç jiroskop ofseti ve öğrenilen denge düzeltmesi birlikte saklanır. Kayıt sonrasında geri okunup doğrulanır.
4. Arayüzde **Etkin kalibrasyon kalıcı kayıtla aynı** mesajını kontrol edin. **Kalibrasyon ve ayar yedeğini indir** düğmesiyle ayrıca JSON yedeği alabilirsiniz.
5. Robot destekliyken kapatıp açın. Kayıtlı kalibrasyon otomatik yüklenir; motorlar kapalı kalır. Robotu denge duruşuna getirip **Dengeyi başlat** düğmesine basın.

## Sonraki kullanım ve denemeler

- Açılışta otomatik yeniden ölçüm yapılmaz. Robot eğik konumda açılırsa o duruş sıfır kabul edilmez; kayıtlı referansa göre gerçek eğimi hesaplanır.
- Pil çıkarılsa da kayıt NVS bellekte kalır. Flash belleğin tamamen silinmesi kaydı siler.
- Yeni kalibrasyon denemeleri yalnızca geçici çalışma değerlerini değiştirir. Eski kalıcı kayıt ancak **Mevcut kalibrasyonu kaydet** düğmesine basınca değişir. Sonuç kötü çıkarsa motorlar kapalıyken **Kayıtlı kalibrasyona dön** düğmesini kullanın.
- Arayüz “kayıt var” bilgisini, etkin kalibrasyonun o kayıtla aynı olup olmadığından ayrı gösterir. Otomatik öğrenilen denge düzeltmesi zamanla değişirse tekrar “farklı” görünebilir; bu, kaydın silindiği anlamına gelmez. Yeni düzeltmeyi korumak isterseniz motorları kapatıp tekrar kaydedin.
- Motorları kapatmak öğrenilen denge düzeltmesini silmez.
- **Kaydet ve uygula**, kontrol parametrelerini kaydeder ve motorları durdurur; denge referansını yeniden ölçmez, kalibrasyon kaydının üzerine yazmaz.
- Hareket veya eksik sensör okuması algılanırsa kalibrasyon reddedilir ve dengeyi başlatma engellenir. Tekrar ölçün veya kayıtlı kalibrasyona dönün.
- Geçerli kayıt yoksa ilk kalibrasyon kullanıcı tarafından başlatılır. Kayıt bozuksa checksum kontrolü nedeniyle kullanılmaz.
- Sensörün montajı veya mekanik denge noktası değişirse referans kalibrasyonunu tekrarlayın. Sıcaklık kaynaklı jiroskop sapması oluşursa robot hareketsizken **Yalnızca jiroskopu kalibre et** kullanılabilir; denge referansı değişmez. Kalıcı olması için ardından ayrıca kaydedin.
- JSON yedeğinin otomatik içe aktarılması bu sürümde yoktur. Yedek, sayısal kurtarma içindir. Eski yazılımın RAM'indeki kaydedilmemiş kalibrasyon dosyalardan kurtarılamaz.

## Doğrulama

Tam sketch, sahte donanım API'leriyle masaüstü C++ derleyicisinde derlendi ve çalıştırıldı. Kalıcı kayıt/geri yükleme, eğik açılışta referansın korunması, geçici yeniden kalibrasyon, yalnızca jiroskop ölçümü, motorlar açıkken kayıt engeli, durdurmada trim korunması, yazma hatası, bozuk kayıt reddi ve sensör hatası sonrası tekrar deneme kontrolleri geçti.

Arayüz JavaScript sözdizimi, düğme-komut eşleşmeleri, kalibrasyon durum mesajları ve düğmelerin etkinleşme koşulları kontrol edildi. 68 başlangıç değeri ayar yedeğiyle eşleşiyor. Önceki paketteki denge kontrol gövdesi korundu.

Bunlar ESP32 araç zinciriyle gerçek derleme veya fiziksel robot testi değildir. İlk yüklemede Arduino IDE'de derleyin; ilk denemeyi robot destekliyken yapın. Kart üzerinde kapat/aç testiyle kaydın yüklenmesini doğrulayın.

Preferences/NVS referansı: https://docs.espressif.com/projects/arduino-esp32/en/latest/libraries/preferences.html
