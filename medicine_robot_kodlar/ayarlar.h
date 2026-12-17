#pragma once
#include <stdint.h>
#include <stddef.h>
#include <math.h>
#include <stdlib.h>
#include <string.h>
#include <stdio.h>

// Original values are copied from the supplied denge_robot_wifi.ino.
// They describe that revision, not recommended or verified gains.
enum ParamIndex {
  P_Kp,
  P_Ki,
  P_Kd,
  P_INTEGRAL_LIMIT,
  P_DRIFT_GAIN,
  P_TRIM_GAIN,
  P_TRIM_LOOPS,
  P_TRIM_LIMIT,
  P_TRIM_PAUSE_LOOPS,
  P_TARGET_MAX,
  P_TARGET_SMOOTH,
  P_TARGET_RETURN_SMOOTH,
  P_SPEED_MEMORY,
  P_MAX_PWM,
  P_SLEW_RATE,
  P_OUT_FILTER,
  P_LEFT_MIN_POS,
  P_LEFT_MIN_NEG,
  P_RIGHT_MIN_POS,
  P_RIGHT_MIN_NEG,
  P_invertLeftMotor,
  P_invertRightMotor,
  P_swapSides,
  P_invertYaw,
  P_DRIVE_MIN,
  P_DRIVE_SPEED,
  P_BACK_SCALE,
  P_DRIVE_RAMP,
  P_INVERT_DRIVE,
  P_TURN_MAX_PWM,
  P_TURN_RATE,
  P_TURN_RAMP,
  P_TURN_KP,
  P_TURN_KD,
  P_TURN_FF,
  P_INVERT_TURN,
  P_TURN_SETTLE_LOOPS,
  P_YAW_ACTIVE_LIMIT,
  P_YAW_IDLE_LIMIT,
  P_WRONG_WAY_PWM,
  P_WRONG_WAY_RATE,
  P_WRONG_WAY_LOOPS,
  P_TURN_FAULT_LOOPS,
  P_ANGLE_FILTER,
  P_CONTROL_PERIOD_US,
  P_I2C_CLOCK_HZ,
  P_I2C_TIMEOUT_MS,
  P_MPU_DLPF,
  P_CALIBRATION_SAMPLES,
  P_CALIBRATION_INTERVAL_MS,
  P_PWM_FREQ,
  P_WEB_TIMEOUT,
  P_TELEMETRY_MS,
  P_BALANCE_ZONE,
  P_BALANCE_RATE_ZONE,
  P_BALANCE_HOLD,
  P_QUIET_I_DECAY,
  P_ACTIVATION_ANGLE,
  P_STOP_ANGLE,
  P_MOTOR_TEST_PWM,
  P_MOTOR_TEST_MS,
  P_DB_ENABLE,
  P_DB_LEFT_POS,
  P_DB_LEFT_NEG,
  P_DB_RIGHT_POS,
  P_DB_RIGHT_NEG,
  P_DB_GATE_ON,
  P_DB_GATE_OFF,
  PARAM_COUNT
};
struct ParamDef { const char *key,*label,*group,*unit,*hint; float original,low,high,step; uint8_t kind; };
static const ParamDef PARAMS[PARAM_COUNT]={
  {"Kp","Oransal kazanç","Denge PID","PWM/°","Açı hatasına uygulanan kazanç.",14.0f,0.0f,150.0f,0.1f,0},
  {"Ki","İntegral kazancı","Denge PID","PWM/(°·s)","İlk denemede 0 seçilebilir. Orijinal 90 değeri öneri değil, kaynak dosyanın değeridir.",90.0f,0.0f,400.0f,0.1f,0},
  {"Kd","Açısal hız kazancı","Denge PID","PWM/(°/s)","Jiroskop hızına uygulanan kazanç; titreşime duyarlıdır.",0.4f,0.0f,10.0f,0.01f,0},
  {"INTEGRAL_LIMIT","İntegral birikim sınırı","Denge PID","°·s","Ki ile çarpımı integralin azami katkısıdır.",2.5f,0.0f,10.0f,0.01f,0},
  {"DRIFT_GAIN","PWM tabanlı hedef eğim düzeltmesi","Hedef ve trim","°/PWM","Gerçek hız ölçümü değildir. 0 olunca bu hedef düzeltmesi kapanır.",0.04f,0.0f,0.2f,0.001f,0},
  {"TRIM_GAIN","Otomatik denge noktası öğrenme kazancı","Hedef ve trim","","0 olunca öğrenme kapanır. Uygulamada eski trim sıfırlanır.",0.5f,0.0f,1.0f,0.01f,0},
  {"TRIM_LOOPS","Trim ortalama penceresi","Hedef ve trim","döngü","Süre = döngü sayısı × kontrol periyodu.",2000.0f,200.0f,10000.0f,1.0f,1},
  {"TRIM_LIMIT","Trim açı sınırı","Hedef ve trim","°","Öğrenilen denge noktası düzeltmesinin sınırı.",2.0f,0.0f,5.0f,0.1f,0},
  {"TRIM_PAUSE_LOOPS","Hareket sonrası trim beklemesi","Hedef ve trim","döngü","Orijinal kodda 1000 döngü beklenir.",1000.0f,0.0f,10000.0f,1.0f,1},
  {"TARGET_MAX","Dinamik hedef açı sınırı","Hedef ve trim","°","Hız yaklaşımının oluşturduğu hedef eğimin üst sınırı.",2.5f,0.0f,10.0f,0.1f,0},
  {"TARGET_SMOOTH","Hedef yumuşatma katsayısı","Hedef ve trim","","Hedef büyürken kullanılan filtre katsayısı.",0.1f,0.001f,1.0f,0.001f,0},
  {"TARGET_RETURN_SMOOTH","Hedef dönüş yumuşatma katsayısı","Hedef ve trim","","Hedefin mutlak değeri azalırken kullanılan katsayı.",0.3f,0.001f,1.0f,0.001f,0},
  {"SPEED_MEMORY","PWM ortalamasının hafızası","Hedef ve trim","","Orijinal linearSpeed = eski × 0.98 + sonPWM × 0.02. Fiziksel hız değildir.",0.98f,0.0f,0.9999f,0.0001f,0},
  {"MAX_PWM","Motor PWM sınırı","Motor çıkışı","/255","Her motor için azami mutlak komut.",200.0f,1.0f,255.0f,1.0f,1},
  {"SLEW_RATE","PWM değişim sınırı","Motor çıkışı","PWM/döngü","Bir kontrol adımındaki en büyük değişim.",35.0f,0.1f,255.0f,0.1f,0},
  {"OUT_FILTER","Çıkış filtresi katsayısı","Motor çıkışı","","Küçüldükçe tepki yavaşlar; faz gecikmesi artar.",0.65f,0.001f,1.0f,0.001f,0},
  {"LEFT_MIN_POS","Sol ileri sürtünme payı","Motor çıkışı","PWM","Minimum PWM eşlemesinde eklenen pay; ölçülmüş kalkış PWM değeriyle aynı değildir.",5.0f,0.0f,100.0f,1.0f,1},
  {"LEFT_MIN_NEG","Sol geri sürtünme payı","Motor çıkışı","PWM","Minimum PWM eşlemesinde eklenen pay; ölçülmüş kalkış PWM değeriyle aynı değildir.",5.0f,0.0f,100.0f,1.0f,1},
  {"RIGHT_MIN_POS","Sağ ileri sürtünme payı","Motor çıkışı","PWM","Minimum PWM eşlemesinde eklenen pay; ölçülmüş kalkış PWM değeriyle aynı değildir.",10.0f,0.0f,100.0f,1.0f,1},
  {"RIGHT_MIN_NEG","Sağ geri sürtünme payı","Motor çıkışı","PWM","Minimum PWM eşlemesinde eklenen pay; ölçülmüş kalkış PWM değeriyle aynı değildir.",16.0f,0.0f,100.0f,1.0f,1},
  {"invertLeftMotor","Sol motor ters","Motor yönleri","","0 = kapalı, 1 = açık. Eski kayıtlı motor ayarları ilk geçişte korunur.",1.0f,0.0f,1.0f,1.0f,2},
  {"invertRightMotor","Sağ motor ters","Motor yönleri","","0 = kapalı, 1 = açık. Eski kayıtlı motor ayarları ilk geçişte korunur.",0.0f,0.0f,1.0f,1.0f,2},
  {"swapSides","Sol ve sağ motor yer değiştirsin","Motor yönleri","","0 = kapalı, 1 = açık. Eski kayıtlı motor ayarları ilk geçişte korunur.",0.0f,0.0f,1.0f,1.0f,2},
  {"invertYaw","Dönüş sensörü ters","Motor yönleri","","0 = kapalı, 1 = açık. Eski kayıtlı motor ayarları ilk geçişte korunur.",0.0f,0.0f,1.0f,1.0f,2},
  {"DRIVE_MIN","En küçük sürüş isteği","İleri geri","PWM","Sıfır dışı komutların başlangıç seviyesi.",25.0f,0.0f,150.0f,1.0f,1},
  {"DRIVE_SPEED","Tam sürüş isteği","İleri geri","PWM","Yüzde 100 komutta hedeflenen PWM ortalaması.",65.0f,0.0f,200.0f,1.0f,1},
  {"BACK_SCALE","Geri sürüş ölçeği","İleri geri","","Geri komutunun ileri komutuna oranı.",1.0f,0.0f,2.0f,0.01f,0},
  {"DRIVE_RAMP","Sürüş isteği değişim sınırı","İleri geri","PWM/döngü","İleri geri isteğinin artış/azalış adımı.",1.0f,0.01f,50.0f,0.01f,0},
  {"INVERT_DRIVE","İleri geri komutu ters","İleri geri","","Sürüş komutunun işaretini değiştirir; motor yön testinin yerini almaz.",0.0f,0.0f,1.0f,1.0f,2},
  {"TURN_MAX_PWM","Dönüş düzeltmesi PWM sınırı","Dönüş","PWM","0 olunca dönüş kontrolünün motorlara katkısı kapanır.",60.0f,0.0f,150.0f,1.0f,1},
  {"TURN_RATE","Tam komutta dönüş hızı","Dönüş","°/s","İleri besleme hesabında bölen olduğu için 0 kabul edilmez.",60.0f,1.0f,180.0f,1.0f,1},
  {"TURN_RAMP","Dönüş hızı değişim sınırı","Dönüş","(°/s)/döngü","Dönüş hızı isteğinin yumuşatma adımı.",1.5f,0.01f,20.0f,0.01f,0},
  {"TURN_KP","Yön hatası kazancı","Dönüş","PWM/°","Bütünleşmiş dönüş hatasına uygulanan kazanç.",3.0f,0.0f,20.0f,0.01f,0},
  {"TURN_KD","Dönüş hızı hatası kazancı","Dönüş","PWM/(°/s)","İstenen ve ölçülen dönüş hızlarının farkına uygulanan kazanç.",0.2f,0.0f,5.0f,0.01f,0},
  {"TURN_FF","Dönüş ileri beslemesi","Dönüş","PWM","Tam dönüş isteğinde eklenen ileri besleme.",25.0f,0.0f,150.0f,0.1f,0},
  {"INVERT_TURN","Sağ sol komutu ters","Dönüş","","Kumandadan gelen sağ sol isteğini ters çevirir.",0.0f,0.0f,1.0f,1.0f,2},
  {"TURN_SETTLE_LOOPS","Komut sonrası yön tamamlama süresi","Dönüş","döngü","Orijinal 160 döngü, 5 ms periyotta 0.8 saniyedir.",160.0f,0.0f,2000.0f,1.0f,1},
  {"YAW_ACTIVE_LIMIT","Hareket sırasında yön hatası sınırı","Dönüş","°","Dönüş hatası integralinin hareket sırasındaki sınırı.",40.0f,0.0f,90.0f,0.1f,0},
  {"YAW_IDLE_LIMIT","Boşta yön hatası sınırı","Dönüş","°","Komut yokken dönüş hatası sınırı.",15.0f,0.0f,90.0f,0.1f,0},
  {"WRONG_WAY_PWM","Ters dönüş algılama PWM eşiği","Dönüş koruması","PWM","Dönüş komutu bu eşiği geçince ters yön kontrolü yapılır.",20.0f,0.0f,200.0f,1.0f,1},
  {"WRONG_WAY_RATE","Ters dönüş algılama hız eşiği","Dönüş koruması","°/s","Ölçülen hız için alt eşik.",40.0f,1.0f,240.0f,1.0f,1},
  {"WRONG_WAY_LOOPS","Ters dönüş doğrulama penceresi","Dönüş koruması","döngü","Koşulun kesintisiz sürmesi gereken süre.",60.0f,1.0f,1000.0f,1.0f,1},
  {"TURN_FAULT_LOOPS","Ters dönüş sonrası bekleme","Dönüş koruması","döngü","Bu süre sonunda eski koddaki gibi dönüş kontrolü yeniden dener.",400.0f,1.0f,10000.0f,1.0f,1},
  {"ANGLE_FILTER","Tamamlayıcı açı filtresi katsayısı","Sensör ve zamanlama","","Jiroskopa verilen ağırlık. Kontrol periyodu değişirse etkisi de değişir.",0.995f,0.8f,0.9999f,0.0001f,0},
  {"CONTROL_PERIOD_US","Kontrol periyodu","Sensör ve zamanlama","µs","dt ve MPU örnekleme bölücüsü birlikte güncellenir. 5000 µs = 200 Hz.",5000.0f,5000.0f,20000.0f,1000.0f,1},
  {"I2C_CLOCK_HZ","I2C saat hızı","Sensör ve zamanlama","Hz","Değişiklikte sensör yeniden ayarlanır.",400000.0f,100000.0f,400000.0f,1000.0f,1},
  {"I2C_TIMEOUT_MS","I2C bekleme sınırı","Sensör ve zamanlama","ms","50 ms orijinaldir; kontrol periyodundan uzun bekleme dengeyi bozabilir.",50.0f,1.0f,50.0f,1.0f,1},
  {"MPU_DLPF","MPU6050 DLPF seçimi","Sensör ve zamanlama","kod","1:184/188, 2:94/98, 3:44/42, 4:21/20, 5:10/10, 6:5/5 Hz (ivme/gyro).",3.0f,1.0f,6.0f,1.0f,1},
  {"CALIBRATION_SAMPLES","Kalibrasyon örnek sayısı","Sensör ve zamanlama","örnek","Tüm örnekler tamamlanmadan denge başlatılmaz.",1000.0f,100.0f,2000.0f,1.0f,1},
  {"CALIBRATION_INTERVAL_MS","Kalibrasyon örnek aralığı","Sensör ve zamanlama","ms","Yaklaşık süre = örnek sayısı × örnek aralığı; I2C süresi buna eklenir.",5.0f,5.0f,20.0f,1.0f,1},
  {"PWM_FREQ","PWM frekansı","Sensör ve zamanlama","Hz","Motorlar kapalıyken PWM birimi yeniden kurulur. Çözünürlük 8 bit sabittir.",20000.0f,1000.0f,30000.0f,100.0f,1},
  {"WEB_TIMEOUT","Sürüş komutu zaman aşımı","Sensör ve zamanlama","ms","Komut kesilince sürüş ve dönüş hedefleri sıfırlanır; dengeyi tek başına kapatmaz.",400.0f,200.0f,2000.0f,1.0f,1},
  {"TELEMETRY_MS","Seri telemetri aralığı","Sensör ve zamanlama","ms","Seri port çıktısının aralığı. Arayüz bağlantısı ayrı olarak 50–100 ms kalp atışı kullanır.",100.0f,50.0f,1000.0f,1.0f,1},
  {"BALANCE_ZONE","Motor dinlendirme açı eşiği","Dinlendirme ve devrilme","°","Açı ve hız eşikleri yeterince uzun sağlanırsa motor çıkışı kesilir.",0.1f,0.0f,2.0f,0.01f,0},
  {"BALANCE_RATE_ZONE","Motor dinlendirme hız eşiği","Dinlendirme ve devrilme","°/s","Dinlendirme için açısal hız sınırı.",2.0f,0.0f,20.0f,0.1f,0},
  {"BALANCE_HOLD","Dinlendirme bekleme penceresi","Dinlendirme ve devrilme","döngü","Eşiklerin sağlanması gereken kesintisiz döngü sayısı.",12.0f,1.0f,1000.0f,1.0f,1},
  {"QUIET_I_DECAY","Dinlenirken integral azaltma katsayısı","Dinlendirme ve devrilme","","Motorlar dinlenirken integral bu katsayıyla çarpılır.",0.95f,0.0f,1.0f,0.01f,0},
  {"ACTIVATION_ANGLE","Başlatma açı sınırı","Dinlendirme ve devrilme","°","Başlat düğmesine basınca izin verilen göreli eğim.",3.0f,0.1f,10.0f,0.1f,0},
  {"STOP_ANGLE","Devrilme durdurma açısı","Dinlendirme ve devrilme","°","Aşılırsa motorlar kapanır; yeniden Başlat gerekir.",45.0f,5.0f,60.0f,0.1f,0},
  {"MOTOR_TEST_PWM","Tek motor test gücü","Motor testi","PWM","Tekerlekler boşta ve robot sabitken kullanılır.",70.0f,1.0f,150.0f,1.0f,1},
  {"MOTOR_TEST_MS","Tek motor test süresi","Motor testi","ms","Test sonunda denge kendiliğinden başlamaz.",1500.0f,100.0f,3000.0f,1.0f,1},

  {"DB_ENABLE","Ölü bant telafisi açık","Ölü bant telafisi","","Açı ve PWM kayıtlarıyla açık/kapalı karşılaştırın. Eski sürtünme payları telafi açıkken kullanılmaz.",1.0f,0.0f,1.0f,1.0f,2},
  {"DB_LEFT_POS","Sol ileri kalkış tabanı","Ölü bant telafisi","PWM","Kullanıcının yüksüz kalkış gözlemi 35–37 PWM. İlk ortak taban 37.",37.0f,0.0f,100.0f,1.0f,1},
  {"DB_LEFT_NEG","Sol geri kalkış tabanı","Ölü bant telafisi","PWM","Sürdürme eşiği ölçülmedi; ayrı düşük sürdürme değeri kullanılmaz.",37.0f,0.0f,100.0f,1.0f,1},
  {"DB_RIGHT_POS","Sağ ileri kalkış tabanı","Ölü bant telafisi","PWM","Yük altında uygunluğu ayrıca doğrulanmalıdır.",37.0f,0.0f,100.0f,1.0f,1},
  {"DB_RIGHT_NEG","Sağ geri kalkış tabanı","Ölü bant telafisi","PWM","Yön başına farklı ölçüm elde edilirse ayrı ayarlanabilir.",37.0f,0.0f,100.0f,1.0f,1},
  {"DB_GATE_ON","Komut etkinleşme eşiği","Ölü bant telafisi","PWM","Ham PID/dönüş komutunun PWM birimindedir; motor ölçümü değildir. 3 ilk deneme değeridir.",3.0f,0.1f,20.0f,0.1f,0},
  {"DB_GATE_OFF","Komut kapanma eşiği","Ölü bant telafisi","PWM","ON değerinden küçük olmalı. Histerezis küçük komut dalgalanmalarında aç/kapa sayısını azaltır.",1.0f,0.0f,20.0f,0.1f,0},
};
static float cfg[PARAM_COUNT];
static constexpr uint32_t SETTINGS_SIGNATURE=0xDB370001u;

inline void originalSettings(float *out) {
  for(int i=0;i<PARAM_COUNT;i++) out[i]=PARAMS[i].original;
}
inline bool validateSettings(const float *values,char *why,size_t capacity) {
  for(int i=0;i<PARAM_COUNT;i++) {
    const ParamDef &d=PARAMS[i]; float x=values[i];
    if(!isfinite(x)||x<d.low||x>d.high||(d.kind && fabsf(x-roundf(x))>0.00001f)) {
      snprintf(why,capacity,"Gecersiz deger: %s",d.key); return false;
    }
  }
  if(values[P_DRIVE_MIN]>values[P_DRIVE_SPEED]) {
    snprintf(why,capacity,"DRIVE_MIN, DRIVE_SPEED degerini asamaz."); return false;
  }
  if(((int)values[P_CONTROL_PERIOD_US])%1000!=0) {
    snprintf(why,capacity,"Kontrol periyodu 1000 us katlari olmali."); return false;
  }
  const int pwmKeys[]={P_LEFT_MIN_POS,P_LEFT_MIN_NEG,P_RIGHT_MIN_POS,P_RIGHT_MIN_NEG,P_MOTOR_TEST_PWM,P_TURN_MAX_PWM};
  for(unsigned i=0;i<sizeof(pwmKeys)/sizeof(pwmKeys[0]);i++) if(values[pwmKeys[i]]>values[P_MAX_PWM]) {
    snprintf(why,capacity,"%s, MAX_PWM degerini asamaz.",PARAMS[pwmKeys[i]].key); return false;
  }
  if(values[P_ACTIVATION_ANGLE]>=values[P_STOP_ANGLE] || values[P_TARGET_MAX]>=values[P_STOP_ANGLE] || values[P_TRIM_LIMIT]>=values[P_STOP_ANGLE]) {
    snprintf(why,capacity,"Baslatma, hedef ve trim acilari STOP_ANGLE degerinden kucuk olmali."); return false;
  }
  if(values[P_YAW_IDLE_LIMIT]>values[P_YAW_ACTIVE_LIMIT]) {
    snprintf(why,capacity,"Bosta yon siniri hareket sinirini asamaz."); return false;
  }
  if(values[P_DB_GATE_OFF]>=values[P_DB_GATE_ON] || values[P_DB_GATE_ON]>=values[P_MAX_PWM]) {
    snprintf(why,capacity,"Olu bant esikleri: OFF < ON < MAX_PWM olmali.");return false;
  }
  const int dbKeys[]={P_DB_LEFT_POS,P_DB_LEFT_NEG,P_DB_RIGHT_POS,P_DB_RIGHT_NEG};
  for(unsigned i=0;i<4;i++) if(values[dbKeys[i]]>values[P_MAX_PWM]) {
    snprintf(why,capacity,"Kalkis tabani MAX_PWM degerini asamaz.");return false;
  }
  why[0]=0; return true;
}
// Strict versioned CSV wire format: schema signature, revision, then all values.
// No partial mutation; caller validates a complete candidate before queuing it.
inline bool parseSettingsBody(char *text,uint32_t &revision,float *values,char *why,size_t size) {
  char *end; char *p=text;
  unsigned long signature=strtoul(p,&end,10);
  if(end==p || *end!=',' || signature!=SETTINGS_SIGNATURE) { snprintf(why,size,"Ayar semasi uyusmuyor; sayfayi yenileyin."); return false; }
  p=end+1;
  if(*p<'0'||*p>'9') { snprintf(why,size,"Gecersiz revizyon."); return false; }
  unsigned long rev=strtoul(p,&end,10);
  if(end==p||*end!=','||rev>0xFFFFFFFFul) { snprintf(why,size,"Gecersiz revizyon."); return false; }
  revision=(uint32_t)rev; p=end+1;
  for(int i=0;i<PARAM_COUNT;i++) {
    values[i]=strtof(p,&end);
    if(end==p || (i+1<PARAM_COUNT ? *end!=',' : *end!=0)) { snprintf(why,size,"Eksik/fazla veya bozuk ayar listesi."); return false; }
    p=end+(i+1<PARAM_COUNT ? 1:0);
  }
  return validateSettings(values,why,size);
}
struct StoredSettings { uint32_t signature; float values[PARAM_COUNT]; uint32_t checksum; };
inline uint32_t settingsChecksum(const float *values) {
  const uint8_t *data=(const uint8_t*)values; uint32_t hash=2166136261u;
  for(size_t i=0;i<sizeof(float)*PARAM_COUNT;i++) { hash^=data[i]; hash*=16777619u; }
  return hash;
}
#define Kp (cfg[P_Kp])
#define Ki (cfg[P_Ki])
#define Kd (cfg[P_Kd])
#define INTEGRAL_LIMIT (cfg[P_INTEGRAL_LIMIT])
#define DRIFT_GAIN (cfg[P_DRIFT_GAIN])
#define TRIM_GAIN (cfg[P_TRIM_GAIN])
#define TRIM_LOOPS ((int)cfg[P_TRIM_LOOPS])
#define TRIM_LIMIT (cfg[P_TRIM_LIMIT])
#define TRIM_PAUSE_LOOPS ((int)cfg[P_TRIM_PAUSE_LOOPS])
#define TARGET_MAX (cfg[P_TARGET_MAX])
#define TARGET_SMOOTH (cfg[P_TARGET_SMOOTH])
#define TARGET_RETURN_SMOOTH (cfg[P_TARGET_RETURN_SMOOTH])
#define SPEED_MEMORY (cfg[P_SPEED_MEMORY])
#define MAX_PWM (cfg[P_MAX_PWM])
#define SLEW_RATE (cfg[P_SLEW_RATE])
#define OUT_FILTER (cfg[P_OUT_FILTER])
#define LEFT_MIN_POS ((int)cfg[P_LEFT_MIN_POS])
#define LEFT_MIN_NEG ((int)cfg[P_LEFT_MIN_NEG])
#define RIGHT_MIN_POS ((int)cfg[P_RIGHT_MIN_POS])
#define RIGHT_MIN_NEG ((int)cfg[P_RIGHT_MIN_NEG])
#define invertLeftMotor ((bool)cfg[P_invertLeftMotor])
#define invertRightMotor ((bool)cfg[P_invertRightMotor])
#define swapSides ((bool)cfg[P_swapSides])
#define invertYaw ((bool)cfg[P_invertYaw])
#define DRIVE_MIN (cfg[P_DRIVE_MIN])
#define DRIVE_SPEED (cfg[P_DRIVE_SPEED])
#define BACK_SCALE (cfg[P_BACK_SCALE])
#define DRIVE_RAMP (cfg[P_DRIVE_RAMP])
#define INVERT_DRIVE ((bool)cfg[P_INVERT_DRIVE])
#define TURN_MAX_PWM (cfg[P_TURN_MAX_PWM])
#define TURN_RATE (cfg[P_TURN_RATE])
#define TURN_RAMP (cfg[P_TURN_RAMP])
#define TURN_KP (cfg[P_TURN_KP])
#define TURN_KD (cfg[P_TURN_KD])
#define TURN_FF (cfg[P_TURN_FF])
#define INVERT_TURN ((bool)cfg[P_INVERT_TURN])
#define TURN_SETTLE_LOOPS ((int)cfg[P_TURN_SETTLE_LOOPS])
#define YAW_ACTIVE_LIMIT (cfg[P_YAW_ACTIVE_LIMIT])
#define YAW_IDLE_LIMIT (cfg[P_YAW_IDLE_LIMIT])
#define WRONG_WAY_PWM ((int)cfg[P_WRONG_WAY_PWM])
#define WRONG_WAY_RATE ((int)cfg[P_WRONG_WAY_RATE])
#define WRONG_WAY_LOOPS ((int)cfg[P_WRONG_WAY_LOOPS])
#define TURN_FAULT_LOOPS ((int)cfg[P_TURN_FAULT_LOOPS])
#define ANGLE_FILTER (cfg[P_ANGLE_FILTER])
#define CONTROL_PERIOD_US ((int)cfg[P_CONTROL_PERIOD_US])
#define I2C_CLOCK_HZ ((int)cfg[P_I2C_CLOCK_HZ])
#define I2C_TIMEOUT_MS ((int)cfg[P_I2C_TIMEOUT_MS])
#define MPU_DLPF ((int)cfg[P_MPU_DLPF])
#define CALIBRATION_SAMPLES ((int)cfg[P_CALIBRATION_SAMPLES])
#define CALIBRATION_INTERVAL_MS ((int)cfg[P_CALIBRATION_INTERVAL_MS])
#define PWM_FREQ ((int)cfg[P_PWM_FREQ])
#define WEB_TIMEOUT ((int)cfg[P_WEB_TIMEOUT])
#define TELEMETRY_MS ((int)cfg[P_TELEMETRY_MS])
#define BALANCE_ZONE (cfg[P_BALANCE_ZONE])
#define BALANCE_RATE_ZONE (cfg[P_BALANCE_RATE_ZONE])
#define BALANCE_HOLD ((int)cfg[P_BALANCE_HOLD])
#define QUIET_I_DECAY (cfg[P_QUIET_I_DECAY])
#define ACTIVATION_ANGLE (cfg[P_ACTIVATION_ANGLE])
#define STOP_ANGLE (cfg[P_STOP_ANGLE])
#define MOTOR_TEST_PWM ((int)cfg[P_MOTOR_TEST_PWM])
#define MOTOR_TEST_MS ((int)cfg[P_MOTOR_TEST_MS])

#define DB_ENABLE ((bool)cfg[P_DB_ENABLE])
#define DB_LEFT_POS ((int)cfg[P_DB_LEFT_POS])
#define DB_LEFT_NEG ((int)cfg[P_DB_LEFT_NEG])
#define DB_RIGHT_POS ((int)cfg[P_DB_RIGHT_POS])
#define DB_RIGHT_NEG ((int)cfg[P_DB_RIGHT_NEG])
#define DB_GATE_ON (cfg[P_DB_GATE_ON])
#define DB_GATE_OFF (cfg[P_DB_GATE_OFF])
