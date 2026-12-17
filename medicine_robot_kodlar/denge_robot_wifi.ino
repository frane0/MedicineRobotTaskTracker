#include <Wire.h>
#include <WiFi.h>
#include <esp_wifi.h>
#include <esp_http_server.h>
#include <Preferences.h>
#include "esp_system.h"
#include "arayuz.h"
#include "ayarlar.h"
#include "calisan_ayarlar.h"
#include "komut_esigi.h"
CommandGate leftGate,rightGate;
#include <esp_arduino_version.h>

// DENGE ROBOTU - ESP32 DEVKIT V1 + MPU6050 + TB6612FNG
// Kumanda: bilgisayar Wi-Fi ile robota bağlanır (eldiven / ESP-NOW yok).
//   1. Bilgisayarda "DengeRobot" Wi-Fi ağına bağlanın (şifre: robot1234)
//   2. Tarayıcıda http://192.168.4.1 adresini açın
//   3. Yön tuşları / WASD / ekrandaki butonlarla sürün, PID değerlerini oradan değiştirin
// Gelişmiş ayarlar tüm kontrol parametrelerini kalıcı kaydeder.
// Açılış ve ayar uygulama sonrası Başlat komutu gerekir; motorlar kendiliğinden başlamaz.
// Seri çıktı USB üzerinden görülür (115200 baud).

// --- 1. WI-FI AYARLARI ---
const char* WIFI_NAME     = "DengeRobot";
const char* WIFI_PASSWORD = "robot1234";  // En az 8 karakter olmalı
const int   WIFI_CHANNEL  = 1;

// --- 2. MPU6050 (IMU) PİNLERİ (bağlantı şeması) ---
#define SDA_PIN 21  // MPU SDA -> D21
#define SCL_PIN 22  // MPU SCL -> D22
const int MPU_ADDR = 0x68;

// --- 3. TB6612FNG PİNLERİ (bağlantı şeması) ---
// Motor 1 -> AO1/AO2 = SOL motor,  Motor 2 -> BO1/BO2 = SAĞ motor
#define LEFT_PWM  18  // PWMA -> D18
#define LEFT_IN1  2   // AIN1 -> D2
#define LEFT_IN2  4   // AIN2 -> D4

#define RIGHT_PWM 19  // PWMB -> D19
#define RIGHT_IN1 5   // BIN1 -> D5
#define RIGHT_IN2 23  // BIN2 -> D23

#define STBY      13  // STBY -> D13
// Not: D2 kartın üzerindeki mavi LED'e de bağlıdır. Artık motor sürücüye gittiği için
// LED sol motorla birlikte yanıp söner, LED olarak kullanılmaz.

#define PWM_RES  8

#define Log Serial

// --- 4. MOTOR YÖN AYARLARI ---
// Bunlar yalnızca ilk açılıştaki varsayılanlar. Arayüzdeki "Motor yönü" bölümünden
// test edilip değiştirilir ve kalıcı olarak kaydedilir; kodu yeniden yüklemek gerekmez.
//   "Ön" = robotu o yöne eğince Açı değeri artı (+) olan taraf.
//   invertLeft/Right: "ileri" testinde tekerlek öne dönmüyorsa
//   swapSides:        "sol" testinde sağ tekerlek dönüyorsa (Motor 1 sağdaysa)
//   invertYaw:        robotu yukarıdan bakınca sağa çevirince Dönüş hızı eksi (-) çıkıyorsa


// ============================================================================
// PID AYARLARI - varsayılanlar. Arayüzden değiştirilen değerler kalıcı olarak
// kaydedilir ve bunların yerine kullanılır ("Varsayılan" butonu buraya döndürür).
// ============================================================================


// Arayüzden kabul edilen sınırlar

// Fren: robotu istenen hıza (komut yoksa 0) getirir. Önerilen aralık 0.03 - 0.07


// ============================================================================
// YUMUŞATMA AYARLARI
// ============================================================================


// ============================================================================
// KUMANDA HAREKET AYARLARI
// ============================================================================


// Motorlara eklenen en düşük PWM (sürtünme payı), her tekerlek ve yön için ayrı.


// --- 5. SENSÖR VE DENGE DEĞİŞKENLERİ ---
int16_t accX, accY, accZ, gyroX, gyroY, gyroZ;
float gyroXoffset = 0, gyroYoffset = 0, gyroZoffset = 0;
float angleRoll = 0;
float targetRoll = 0;
float dynamicTarget = 0;


bool robotActive = false;
float activeError = 0;
float activeGyroRate = 0, integral = 0;
float linearSpeed = 0;
float lastPID = 0;
float leftMotorPWM = 0, rightMotorPWM = 0;
float filteredOut = 0;
int quietLoops = 0;
float balanceTrim = 0;
float trimSum = 0;
int trimCount = 0;

unsigned long prevMicros = 0;
unsigned long printTimer = 0;
float dt = 0.005;

// --- 6. ARAYÜZ İLE PAYLAŞILAN DEĞİŞKENLER ---
// Web sunucusu ayrı bir görevde çalışır. Komutlar kilit (mux) ile aktarılır.
portMUX_TYPE webMux = portMUX_INITIALIZER_UNLOCKED;
int  webDrive = 0, webTurn = 0;        // -100..100
unsigned long webLastMs = 0;
bool webReceived = false;
bool motorTestPending = false;         // Arayüzden motor testi istendi
int  pendingTestSide = 0;              // 0 sol, 1 sağ, 2 ikisi

// Motor testi (yalnızca loop içinde kullanılır)
int  testSide = -1;                    // -1: test yok
unsigned long testEndMs = 0;
volatile bool testRunning = false;

float lastYawRate = 0;                 // Arayüzde gösterilir (derece/sn, sağa +)


enum RobotState : uint8_t { STATE_CALIBRATING, STATE_WAITING, STATE_ACTIVE };
volatile RobotState robotState = STATE_CALIBRATING;
volatile int calibPercent = 0;

Preferences prefs;

int8_t rcDrive = 0, rcTurn = 0;
bool rcConnected = false;
float driveSpeed = 0;

float turnRateGoal = 0;
float yawError = 0;
float turnPWM = 0;
bool turnActive = false;
int turnFault = 0;
int turnSettle = 0, turnWrong = 0;
float turnedAngle = 0;

bool readMPU();
void calibrate5Seconds();
void disarm();
float wrap180(float a);
float applyMinPWM(float out, float minPwm);
float slew(float current, float target);
void setLeftMotor(int pwmVal);
void setRightMotor(int pwmVal);
void stopMotors();
void controlStep();
void setupWifi();
void startWebServer();
void updateRemote();
void updateTurn(float yawRate);
void learnTrim();
float ramp(float current, float target, float step);
void loadPid();
void printPid(const char* title);
void printMotorConfig();
void driveMotorA(int speed, bool invert);
void driveMotorB(int speed, bool invert);

static void setNotice(const char*);
static void publishStatus();
static void clearController();
static void runCalibration(bool gyroOnly);
static bool restoreCalibration();
static bool saveCalibration();
static bool initCalibrationAngle();
static bool calibrationMatchesSaved();
static bool savedCalibrationPresent=false;
static int calibrationAction=0;
#include "gelismis_web.h"
#include "kalibrasyon.h"

void printBootReason() {
  Log.print("ACILIS NEDENI: ");
  switch (esp_reset_reason()) {
    case ESP_RST_POWERON:  Log.println("GUC VERILDI"); break;
    case ESP_RST_EXT:      Log.println("EN TUSU"); break;
    case ESP_RST_SW:       Log.println("YAZILIM"); break;
    case ESP_RST_PANIC:    Log.println("COKME (PANIC)"); break;
    case ESP_RST_BROWNOUT: Log.println("BROWNOUT - VOLTAJ DUSTU!"); break;
    case ESP_RST_INT_WDT:
    case ESP_RST_TASK_WDT:
    case ESP_RST_WDT:      Log.println("WATCHDOG"); break;
    default:               Log.println((int)esp_reset_reason()); break;
  }
}

void setup() {
  Serial.setTxBufferSize(512);
  Serial.begin(115200);
  delay(200);

  printBootReason();

  pinMode(LEFT_IN1, OUTPUT);
  pinMode(LEFT_IN2, OUTPUT);
  pinMode(RIGHT_IN1, OUTPUT);
  pinMode(RIGHT_IN2, OUTPUT);
  pinMode(STBY, OUTPUT);
  digitalWrite(STBY, LOW);

  originalSettings(cfg);
  loadPid();
  if(!configurePWM()) { setNotice("PWM kurulumu basarisiz; baslatma kapali."); }

  stopMotors();

  publishSettings();
  printPid("AYARLAR");
  printMotorConfig();

  // Wi-Fi sensörden önce açılır: MPU yoksa bile arayüz hata gösterebilsin
  setupWifi();
  startWebServer();

  Wire.begin(SDA_PIN, SCL_PIN);
  configureIMU();

  if(imuReady && !restoreCalibration()) {
    robotState=STATE_WAITING; calibrationOk=false;
    setNotice("Kayitli kalibrasyon yok. Sabit referans durusunda Yeniden kalibre et, sonra Kalibrasyonu kaydet.");
  }

  if(!imuReady) robotState=STATE_WAITING;
  prevMicros = micros();
  publishStatus();
}

void loop() {
  processWebActions();
  if(testSide >= 0 && (long)(millis()-testEndMs)>=0) {
    testSide=-1; testRunning=false; disarm();
  }

  uint32_t now=micros();
  if((uint32_t)(now-prevMicros)>=(uint32_t)CONTROL_PERIOD_US) {
    uint32_t elapsed=now-prevMicros;
    prevMicros=now;
    dt=CONTROL_PERIOD_US*0.000001f;
    if(balanceEnabled && robotActive && elapsed>(uint32_t)(3*CONTROL_PERIOD_US)) {
      balanceEnabled=false; disarm(); setNotice("Kontrol dongusu gecikti; motorlar kapali.");
    }
    controlStep();
    publishStatus();
  }

  if (millis() - printTimer >= (unsigned long)TELEMETRY_MS) {
    printTimer = millis();

    Log.print(robotActive ? "AKTIF" : "BEKLIYOR");
    Log.printf(" | Hata: %.2f | Donus Hizi: %.0f | Hedef: %.2f | SOL: %d | SAG: %d",
               activeError, activeGyroRate, dynamicTarget, (int)leftMotorPWM, (int)rightMotorPWM);
    Log.printf(" | HIZ: %.0f | YON HATASI: %.0f | DENGE DUZELTME: %.2f",
               linearSpeed, yawError, balanceTrim);
    if (turnFault) Log.print(" | HATA: ters donuyor, donus kapatildi");
    if (rcConnected) Log.printf(" | ARAYUZ: %d,%d\n", rcDrive, rcTurn);
    else             Log.println(" | ARAYUZ: YOK");
  }
}

// Ayar uygulama ve kalibrasyon işlemleri processWebActions içinde yönetilir.

// 5 ms'de bir çalışan denge adımı
void controlStep() {
  if (!imuReady || !readMPU()) {
    balanceEnabled=false; testSide=-1; testRunning=false; disarm();
    calibrationOk=false;
    setNotice("MPU6050 okuma hatasi; yeniden kalibrasyon gerekli.");
    return;
  }
  float accRoll = wrap180(atan2(accY, accZ) * 180.0 / PI - targetRoll);

  float gyroXrate = (gyroX - gyroXoffset) / 131.0;

  // Düşey eksendeki dönüş hızı (sağa pozitif). Sensörün takılma açısı hesaba katılır.
  float upAngle = (targetRoll + angleRoll) * PI / 180.0;
  float yawRate = -((gyroY - gyroYoffset) * sin(upAngle) + (gyroZ - gyroZoffset) * cos(upAngle)) / 131.0;

  if (invertYaw) yawRate = -yawRate;
  lastYawRate = yawRate;

  angleRoll = ANGLE_FILTER * (angleRoll + gyroXrate * dt) + (1.0 - ANGLE_FILTER) * accRoll;
  activeGyroRate = gyroXrate;

  // Motor testi: denge kapalı, seçilen motor(lar) "ileri" yönde döner
  if (testSide >= 0) {
    if (robotActive) disarm();
    if ((long)(millis() - testEndMs) < 0) {
      int l = testSide != 1 ? MOTOR_TEST_PWM : 0;
      int r = testSide != 0 ? MOTOR_TEST_PWM : 0;
      setLeftMotor(l);
      setRightMotor(r);
      leftMotorPWM = l;
      rightMotorPWM = r;
    } else {
      testSide = -1;
      testRunning = false;
      stopMotors();
      leftMotorPWM = 0;
      rightMotorPWM = 0;
    }
    return;
  }

  if(!balanceEnabled) { disarm(); activeError=angleRoll; updateRemote(); return; }

  // Devreye girme
  if (!robotActive) {
    activeError = angleRoll;
    if (abs(activeError) < ACTIVATION_ANGLE) {
      robotActive = true;
      robotState = STATE_ACTIVE;
    } else {
      updateRemote();  // Bağlantı durumu güncel kalsın
      return;
    }
  }

  updateRemote();
  updateTurn(yawRate);

  // Hız kontrolü: hız istenenden fazlaysa geriye, azsa ileriye yatır.
  linearSpeed = (linearSpeed * SPEED_MEMORY) + (lastPID * (1.0f - SPEED_MEMORY));
  float speedError = linearSpeed - driveSpeed;

  float goalTarget = -speedError * DRIFT_GAIN;

  float smoothing = TARGET_SMOOTH;
  if (abs(goalTarget) < abs(dynamicTarget)) smoothing = TARGET_RETURN_SMOOTH;
  dynamicTarget += (goalTarget - dynamicTarget) * smoothing;
  dynamicTarget = constrain(dynamicTarget, -TARGET_MAX, TARGET_MAX);

  learnTrim();

  activeError = angleRoll - balanceTrim - dynamicTarget;
  float absError = abs(activeError);

  // Devrilme koruması
  if (abs(angleRoll) > STOP_ANGLE) {
    balanceEnabled=false; setNotice("Egilme limiti asildi; yeniden Baslat gerekli.");
    disarm();
    return;
  }

  // PID
  integral = constrain(integral + activeError * dt, -INTEGRAL_LIMIT, INTEGRAL_LIMIT);
  float pidOut = (Kp * activeError) + (Ki * integral) + (Kd * activeGyroRate);
  pidOut = constrain(pidOut, -MAX_PWM, MAX_PWM);

  // Çıkış filtresi
  filteredOut = filteredOut + OUT_FILTER * (pidOut - filteredOut);
  lastPID = filteredOut;

  // Ölü bölge: robot bir süredir dik ve neredeyse hareketsizse motorları dinlendir.
  bool moving = driveSpeed != 0 || turnRateGoal != 0 || abs(yawError) > 3.0;
  bool quiet = !moving && absError < BALANCE_ZONE && abs(activeGyroRate) < BALANCE_RATE_ZONE;
  quietLoops = quiet ? min(quietLoops + 1, BALANCE_HOLD) : 0;
  if (quietLoops >= BALANCE_HOLD) {
    integral *= QUIET_I_DECAY;
    stopMotors();
    leftMotorPWM = 0;
    rightMotorPWM = 0;
    return;
  }

  float leftOut  = filteredOut + turnPWM;
  float rightOut = filteredOut - turnPWM;
  float leftTarget,rightTarget;
  if(DB_ENABLE) {
    leftTarget=leftGate.apply(leftOut,MAX_PWM,leftOut>0?DB_LEFT_POS:DB_LEFT_NEG,DB_GATE_ON,DB_GATE_OFF);
    rightTarget=rightGate.apply(rightOut,MAX_PWM,rightOut>0?DB_RIGHT_POS:DB_RIGHT_NEG,DB_GATE_ON,DB_GATE_OFF);
  } else {
    leftGate.reset();rightGate.reset();
    leftTarget=applyMinPWM(leftOut,leftOut>0?LEFT_MIN_POS:LEFT_MIN_NEG);
    rightTarget=applyMinPWM(rightOut,rightOut>0?RIGHT_MIN_POS:RIGHT_MIN_NEG);
  }
  // Preserve the old slew limit on activation; a closed gate shuts that motor off immediately.
  leftMotorPWM=(DB_ENABLE&&leftTarget==0)?0:slew(leftMotorPWM,leftTarget);
  rightMotorPWM=(DB_ENABLE&&rightTarget==0)?0:slew(rightMotorPWM,rightTarget);

  setLeftMotor((int)leftMotorPWM);
  setRightMotor((int)rightMotorPWM);
}

// ============================================================================
// WI-FI VE WEB ARAYÜZÜ
// ============================================================================
void setupWifi() {
  WiFi.mode(WIFI_AP);
  WiFi.setSleep(false);
  if (WiFi.softAP(WIFI_NAME, WIFI_PASSWORD, WIFI_CHANNEL, 0, 2)) {
    Log.printf("WI-FI HAZIR | Ag: \"%s\" Sifre: \"%s\" | Adres: http://%s\n",
               WIFI_NAME, WIFI_PASSWORD, WiFi.softAPIP().toString().c_str());
  } else {
    Log.println("HATA: Wi-Fi erisim noktasi acilamadi");
  }
}

esp_err_t onPageRequest(httpd_req_t* req) {
  httpd_resp_set_type(req, "text/html; charset=utf-8");
  httpd_resp_set_hdr(req, "Cache-Control", "no-store");
  return httpd_resp_send(req, PAGE_HTML, HTTPD_RESP_USE_STRLEN);
}


// Web handlers are implemented in gelismis_web.h after the globals.

void startWebServer() {
  httpd_config_t config = HTTPD_DEFAULT_CONFIG();
  config.lru_purge_enable = true;  // Bilgisayar yeniden bağlanınca eski bağlantıyı düşür
  config.stack_size = 12288;
  config.max_uri_handlers = 8;
  config.core_id = 0;              // Denge döngüsü (loop) çekirdek 1'de çalışır
  httpd_handle_t server = NULL;
  if (httpd_start(&server, &config) != ESP_OK) {
    Log.println("HATA: Web sunucusu baslatilamadi");
    return;
  }

  httpd_uri_t page = {};
  page.uri = "/";
  page.method = HTTP_GET;
  page.handler = onPageRequest;
  httpd_register_uri_handler(server, &page);

  httpd_uri_t ws = {};
  ws.uri = "/ws";
  ws.method = HTTP_GET;
  ws.handler = onWsMessage;
  ws.is_websocket = true;
  httpd_register_uri_handler(server, &ws);
  httpd_uri_t settingsGet={}; settingsGet.uri="/api/settings"; settingsGet.method=HTTP_GET; settingsGet.handler=onSettingsGet;
  httpd_register_uri_handler(server,&settingsGet);
  httpd_uri_t settingsPost={}; settingsPost.uri="/api/settings"; settingsPost.method=HTTP_POST; settingsPost.handler=onSettingsPost;
  httpd_register_uri_handler(server,&settingsPost);
}

// Arayüzün son komutunu yumuşatarak hız ve dönüş isteğine çevirir.
// Bağlantı koparsa (sekme kapandı, Wi-Fi gitti) istek sıfırlanır ve robot durur.
void updateRemote() {
  portENTER_CRITICAL(&webMux);
  int drive = webDrive, turn = webTurn;
  unsigned long last = webLastMs;
  bool received = webReceived;
  portEXIT_CRITICAL(&webMux);

  rcConnected = received && (millis() - last < WEB_TIMEOUT);
  rcDrive = rcConnected ? drive : 0;
  rcTurn  = rcConnected ? turn : 0;

  float driveGoal = 0, turnGoal = 0;
  if (rcConnected) {
    if (rcDrive != 0) {
      driveGoal = DRIVE_MIN + abs(rcDrive) / 100.0f * (DRIVE_SPEED - DRIVE_MIN);
      if (rcDrive < 0) driveGoal = -driveGoal * BACK_SCALE;
    }
    turnGoal = rcTurn / 100.0f * TURN_RATE;
    if (INVERT_DRIVE) driveGoal = -driveGoal;
    if (INVERT_TURN)  turnGoal  = -turnGoal;
  }
  if (!robotActive) {
    driveSpeed = 0;
    turnRateGoal = 0;
    return;
  }
  driveSpeed = ramp(driveSpeed, driveGoal, DRIVE_RAMP);
  if (turnGoal != 0 && turnRateGoal == 0) turnedAngle = 0;
  turnRateGoal = ramp(turnRateGoal, turnGoal, TURN_RAMP);
}

// ============================================================================
// PID KAYIT (kalıcı hafıza)
// ============================================================================
void loadPid() { loadSettings(); }

void printMotorConfig() {
  Log.printf("MOTOR AYARI -> SolTers=%d SagTers=%d SolSagDegis=%d DonusTers=%d\n",
             invertLeftMotor, invertRightMotor, swapSides, invertYaw);
}


void printPid(const char* title) {
  Log.printf("%s -> Kp=%.2f Ki=%.2f Kd=%.3f MAX_PWM=%.0f\n", title, Kp, Ki, Kd, MAX_PWM);
}

// ============================================================================
// DENGE YARDIMCILARI
// ============================================================================
void learnTrim() {
  bool idle = driveSpeed == 0 && turnRateGoal == 0 && abs(angleRoll) < 5.0;
  if (!idle) {
    trimSum = 0;
    trimCount = -TRIM_PAUSE_LOOPS;
    return;
  }

  trimCount++;
  if (trimCount <= 0) return;
  trimSum += angleRoll;
  if (trimCount < TRIM_LOOPS) return;

  float offset = trimSum / trimCount;
  balanceTrim = constrain(balanceTrim + TRIM_GAIN * (offset - balanceTrim), -TRIM_LIMIT, TRIM_LIMIT);
  trimSum = 0;
  trimCount = 0;
}

void updateTurn(float yawRate) {
  turnedAngle += yawRate * dt;

  if (turnFault > 0) {
    turnFault--;
    turnActive = false;
    yawError = 0;
    turnPWM = 0;
    return;
  }
  if (!turnActive) {
    turnActive = true;
    yawError = 0;
  }

  if (turnRateGoal != 0 || driveSpeed != 0) turnSettle = TURN_SETTLE_LOOPS;
  else if (turnSettle > 0) turnSettle--;

  float limit = turnSettle > 0 ? YAW_ACTIVE_LIMIT : YAW_IDLE_LIMIT;
  yawError = constrain(yawError + (turnRateGoal - yawRate) * dt, -limit, limit);

  float out = TURN_KP * yawError + TURN_KD * (turnRateGoal - yawRate) + TURN_FF * turnRateGoal / TURN_RATE;
  turnPWM = constrain(out, -TURN_MAX_PWM, TURN_MAX_PWM);

  bool wrongWay = abs(turnPWM) > WRONG_WAY_PWM && abs(yawRate) > WRONG_WAY_RATE && (turnPWM > 0) != (yawRate > 0);
  turnWrong = wrongWay ? turnWrong + 1 : 0;
  if (turnWrong >= WRONG_WAY_LOOPS) {
    turnWrong = 0;
    turnFault = TURN_FAULT_LOOPS;
    turnPWM = 0;
  }
}

float ramp(float current, float target, float step) {
  return current + constrain(target - current, -step, step);
}

void disarm() {
  stopMotors();
  robotActive = false;
  if (robotState == STATE_ACTIVE) robotState = STATE_WAITING;
  integral = 0;
  linearSpeed = 0;
  lastPID = 0;
  filteredOut = 0;
  dynamicTarget = 0;
  driveSpeed = 0;
  trimSum = 0;
  trimCount = 0;
  turnRateGoal = 0;
  turnActive = false;
  yawError = 0;
  turnPWM = 0;
  leftMotorPWM = 0;
  rightMotorPWM = 0;
}

float wrap180(float a) {
  while (a > 180.0) a -= 360.0;
  while (a < -180.0) a += 360.0;
  return a;
}

float applyMinPWM(float out, float minPwm) {
  if (out == 0) return 0;
  minPwm = constrain(minPwm, 0.0, MAX_PWM);
  float mag = minPwm + (min(abs(out), MAX_PWM) / MAX_PWM) * (MAX_PWM - minPwm);
  return (out > 0 ? mag : -mag);
}

float slew(float current, float target) {
  float diff = target - current;
  diff = constrain(diff, -SLEW_RATE, SLEW_RATE);
  return current + diff;
}

// ============================================================================
// MOTOR SÜRME FONKSİYONLARI
// ============================================================================
void writePwm(int pin, int channel, int value) {
  if(!pwmReady) return;
  #if ESP_ARDUINO_VERSION_MAJOR >= 3
    ledcWrite(pin, value);
  #else
    ledcWrite(channel, value);
  #endif
}

// Fiziksel kanallar: A = Motor 1 (AO1/AO2), B = Motor 2 (BO1/BO2)
void driveMotorA(int speed, bool invert) {
  if (speed == 0) {
    digitalWrite(LEFT_IN1, LOW);
    digitalWrite(LEFT_IN2, LOW);
    writePwm(LEFT_PWM, 0, 0);
    return;
  }
  bool forward = (speed > 0) ^ invert;
  digitalWrite(LEFT_IN1, forward ? HIGH : LOW);
  digitalWrite(LEFT_IN2, forward ? LOW : HIGH);
  writePwm(LEFT_PWM, 0, constrain(abs(speed), 0, (int)MAX_PWM));
  digitalWrite(STBY,HIGH);
}

void driveMotorB(int speed, bool invert) {
  if (speed == 0) {
    digitalWrite(RIGHT_IN1, LOW);
    digitalWrite(RIGHT_IN2, LOW);
    writePwm(RIGHT_PWM, 1, 0);
    return;
  }
  bool forward = (speed > 0) ^ invert;
  digitalWrite(RIGHT_IN1, forward ? HIGH : LOW);
  digitalWrite(RIGHT_IN2, forward ? LOW : HIGH);
  writePwm(RIGHT_PWM, 1, constrain(abs(speed), 0, (int)MAX_PWM));
  digitalWrite(STBY,HIGH);
}

// Mantıksal sol/sağ: swapSides açıksa Motor 1 sağ, Motor 2 sol tekerlektir
void setLeftMotor(int speed) {
  if (swapSides) driveMotorB(speed, invertLeftMotor);
  else           driveMotorA(speed, invertLeftMotor);
}

void setRightMotor(int speed) {
  if (swapSides) driveMotorA(speed, invertRightMotor);
  else           driveMotorB(speed, invertRightMotor);
}

void stopMotors() {
  leftGate.reset();rightGate.reset();
  digitalWrite(STBY,LOW);
  setLeftMotor(0);
  setRightMotor(0);
}

// ============================================================================
// 5 SANİYE KALİBRASYON VE SENSÖR OKUMA
// ============================================================================
void calibrate5Seconds() { runCalibration(false); }

bool readMPU() {
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x3B);
  if (Wire.endTransmission(false) != 0) return false;
  if (Wire.requestFrom(MPU_ADDR, 14, true) != 14) return false;

  accX = Wire.read() << 8 | Wire.read();
  accY = Wire.read() << 8 | Wire.read();
  accZ = Wire.read() << 8 | Wire.read();
  Wire.read(); Wire.read();
  gyroX = Wire.read() << 8 | Wire.read();
  gyroY = Wire.read() << 8 | Wire.read();
  gyroZ = Wire.read() << 8 | Wire.read();
  return true;
}
