#pragma once
// All changes are parsed in the HTTP task and applied only by loop(), with motors stopped.
static float publishedCfg[PARAM_COUNT], queuedCfg[PARAM_COUNT];
static uint32_t settingsRevision=1;
static bool configPending=false, configBusy=false, startPending=false, stopPending=false, calibratePending=false;
static bool balanceEnabled=false, calibrationOk=false, imuReady=false, pwmReady=false;
static char lastNotice[160]="Acilis: motorlar kapali.";
static char statusSnapshot[1024]="{\"st\":\"KALIBRASYON\",\"cal\":0}";

static void setNotice(const char *text) {
  portENTER_CRITICAL(&webMux);
  snprintf(lastNotice,sizeof(lastNotice),"%s",text);
  portEXIT_CRITICAL(&webMux);
}

static void publishSettings() {
  portENTER_CRITICAL(&webMux);
  memcpy(publishedCfg,cfg,sizeof(cfg));
  portEXIT_CRITICAL(&webMux);
}

static void publishStatus() {
  char line[1024],notice[160]; bool busy; uint32_t revision;
  portENTER_CRITICAL(&webMux);
  memcpy(notice,lastNotice,sizeof(notice)); busy=configBusy; revision=settingsRevision;
  portEXIT_CRITICAL(&webMux);
  // Notices are fixed firmware strings without quotation marks or control characters.
  const char *state=robotState==STATE_CALIBRATING ? "KALIBRASYON" : testRunning ? "MOTOR TESTI" : robotActive ? "AKTIF" : "KAPALI";
  snprintf(line,sizeof(line),
    "{\"st\":\"%s\",\"cal\":%d,\"a\":%.3f,\"e\":%.3f,\"l\":%d,\"r\":%d,\"tr\":%.3f,\"yr\":%.2f,\"tp\":%.2f,\"tf\":%d,\"rev\":%lu,\"busy\":%s,\"ready\":%s,\"notice\":\"%s\",\"period\":%d,\"telemetry\":%d}",
    state,(int)calibPercent,angleRoll,activeError,(int)leftMotorPWM,(int)rightMotorPWM,balanceTrim,lastYawRate,turnPWM,turnFault>0,
    (unsigned long)revision,busy?"true":"false",(calibrationOk&&imuReady&&pwmReady)?"true":"false",notice,CONTROL_PERIOD_US,TELEMETRY_MS);
  size_t used=strlen(line);
  snprintf(line+used-1,sizeof(line)-used+1,",\"ref\":%.6f,\"gx\":%.6f,\"gy\":%.6f,\"gz\":%.6f,\"savedCal\":%s,\"calReady\":%s,\"calSavedCurrent\":%s}",
    targetRoll,gyroXoffset,gyroYoffset,gyroZoffset,savedCalibrationPresent?"true":"false",calibrationOk?"true":"false",calibrationMatchesSaved()?"true":"false");
  portENTER_CRITICAL(&webMux);
  memcpy(statusSnapshot,line,sizeof(line));
  portEXIT_CRITICAL(&webMux);
}

static bool saveSettings(const float *values) {
  StoredSettings saved={}; saved.signature=SETTINGS_SIGNATURE;
  memcpy(saved.values,values,sizeof(saved.values)); saved.checksum=settingsChecksum(values);
  if(!prefs.begin("denge",false)) return false;
  size_t count=prefs.putBytes("cfg_v2",&saved,sizeof(saved)); prefs.end();
  return count==sizeof(saved);
}

static void loadSettings() {
  workingSettings(cfg);
  if(!prefs.begin("denge",true)) return;
  bool loaded=false; StoredSettings saved={}; char why[160];
  if(prefs.getBytesLength("cfg_v2")==sizeof(saved) && prefs.getBytes("cfg_v2",&saved,sizeof(saved))==sizeof(saved) &&
     saved.signature==SETTINGS_SIGNATURE && saved.checksum==settingsChecksum(saved.values) && validateSettings(saved.values,why,sizeof(why))) {
    memcpy(cfg,saved.values,sizeof(cfg)); loaded=true;
  }
  if(!loaded) {
    // Exact migration from the 61-field advanced-settings revision supplied previously.
    struct PreviousSettings {uint32_t signature;float values[61];uint32_t checksum;};
    PreviousSettings old={};
    if(prefs.getBytesLength("cfg_v2")==sizeof(old)&&prefs.getBytes("cfg_v2",&old,sizeof(old))==sizeof(old)&&old.signature==4260333628u) {
      uint32_t hash=2166136261u;const uint8_t *bytes=(const uint8_t*)old.values;
      for(size_t i=0;i<sizeof(old.values);i++){hash^=bytes[i];hash*=16777619u;}
      if(hash==old.checksum) {
        float candidate[PARAM_COUNT];originalSettings(candidate);memcpy(candidate,old.values,sizeof(old.values));
        // Retain a previously lowered motor limit rather than silently raising it to fit the new taban.
        candidate[P_DB_GATE_ON]=fminf(3.0f,candidate[P_MAX_PWM]*0.5f);
        candidate[P_DB_GATE_OFF]=fminf(1.0f,candidate[P_DB_GATE_ON]*0.5f);
        const int dbFloors[]={P_DB_LEFT_POS,P_DB_LEFT_NEG,P_DB_RIGHT_POS,P_DB_RIGHT_NEG};
        for(int i=0;i<4;i++)candidate[dbFloors[i]]=fminf(37.0f,candidate[P_MAX_PWM]);
        if(validateSettings(candidate,why,sizeof(why))){memcpy(cfg,candidate,sizeof(cfg));loaded=true;}
      }
    }
  }
  if(!loaded) {
    // Uploaded settings.json is the fallback when no valid versioned record exists.
    workingSettings(cfg);
  }
  prefs.end();
}

static bool configurePWM() {
  digitalWrite(STBY,LOW);
#if ESP_ARDUINO_VERSION_MAJOR >= 3
  if(pwmReady) { ledcDetach(LEFT_PWM); ledcDetach(RIGHT_PWM); }
  bool a=ledcAttach(LEFT_PWM,PWM_FREQ,PWM_RES);
  bool b=ledcAttach(RIGHT_PWM,PWM_FREQ,PWM_RES);
  pwmReady=a&&b;
  if(!pwmReady) { if(a) ledcDetach(LEFT_PWM); if(b) ledcDetach(RIGHT_PWM); }
#else
  double a=ledcSetup(0,PWM_FREQ,PWM_RES), b=ledcSetup(1,PWM_FREQ,PWM_RES);
  ledcAttachPin(LEFT_PWM,0); ledcAttachPin(RIGHT_PWM,1); pwmReady=a>0&&b>0;
#endif
  return pwmReady;
}

static bool setImuRegister(uint8_t reg,uint8_t value) {
  Wire.beginTransmission(MPU_ADDR); Wire.write(reg); Wire.write(value);
  return Wire.endTransmission(true)==0;
}

static bool configureIMU() {
  Wire.setClock(I2C_CLOCK_HZ); Wire.setTimeOut(I2C_TIMEOUT_MS);
  int divider=(CONTROL_PERIOD_US/1000)-1;
  imuReady=setImuRegister(0x6B,0x00) && setImuRegister(0x1A,MPU_DLPF) &&
    setImuRegister(0x19,divider) && setImuRegister(0x1B,0x00) && setImuRegister(0x1C,0x00);
  if(!imuReady) setNotice("MPU6050 ayarlanamadi. Baglantiyi kontrol edip kalibrasyonu yeniden deneyin.");
  return imuReady;
}

static void clearController() {
  balanceEnabled=false; testSide=-1; testRunning=false; disarm();
  quietLoops=0; turnFault=0; turnSettle=0; turnWrong=0; turnedAngle=0;
  portENTER_CRITICAL(&webMux);
  webDrive=0; webTurn=0; webReceived=false; motorTestPending=false; startPending=false;
  portEXIT_CRITICAL(&webMux);
}

static void processWebActions() {
  bool stop=false,start=false,cal=false,apply=false; int test=-1; float candidate[PARAM_COUNT];
  portENTER_CRITICAL(&webMux);
  stop=stopPending; stopPending=false;
  start=startPending; startPending=false;
  cal=calibratePending; calibratePending=false;
  int ca=calibrationAction; calibrationAction=0;
  if(configPending) { memcpy(candidate,queuedCfg,sizeof(candidate)); configPending=false; apply=true; }
  if(motorTestPending) { test=pendingTestSide; motorTestPending=false; }
  portEXIT_CRITICAL(&webMux);
  if(stop) { ca=0; cal=false; clearController(); start=false; test=-1; setNotice("Motorlar kullanici tarafindan kapatildi."); }
  if(apply) {
    clearController();
    // Save before changing live values. A failed save leaves the previous settings active.
    if(saveSettings(candidate)) {
      memcpy(cfg,candidate,sizeof(cfg));
      configurePWM(); configureIMU();
      publishSettings();
      if(imuReady && pwmReady && calibrationOk) {
        balanceTrim=constrain(balanceTrim,-TRIM_LIMIT,TRIM_LIMIT);
        if(!initCalibrationAngle()) calibrationOk=false;
        if(calibrationOk) setNotice("Ayarlar kaydedildi; denge referansi korundu. Motorlar kapali.");
      }
      else if(!imuReady || !pwmReady) { calibrationOk=false; setNotice("Ayarlar kaydedildi fakat PWM/IMU kurulumu basarisiz. Motorlar kapali."); }
      else setNotice("Ayarlar kaydedildi. Referans kalibrasyonu yapin veya kayitli kalibrasyonu yukleyin.");
      portENTER_CRITICAL(&webMux); settingsRevision++; portEXIT_CRITICAL(&webMux);
    } else setNotice("Kayit BASARISIZ. Eski ayarlar korundu; motorlar kapali.");
    portENTER_CRITICAL(&webMux); configBusy=false; portEXIT_CRITICAL(&webMux);
    prevMicros=micros(); publishStatus(); return;
  }
  if(ca) {
    if(robotActive || balanceEnabled || testSide>=0 || apply) {
      setNotice("Once Motorlari kapat dugmesine basin.");
    } else if(ca==1) saveCalibration();
    else if(ca==2) { clearController(); if(configureIMU()) restoreCalibration(); }
    else if(ca==3) { clearController(); if(configureIMU()) runCalibration(true); }
    prevMicros=micros(); publishStatus(); return;
  }
  if(cal) {
    clearController();
    if(configureIMU()) calibrate5Seconds();
    prevMicros=micros(); publishStatus(); return;
  }
  if(test>=0 && calibrationOk && imuReady && pwmReady) {
    clearController(); testSide=test; testRunning=true;
    testEndMs=millis()+MOTOR_TEST_MS;
    setNotice("Motor testi: tekerlekler bosta olmali; test bitince motorlar kapanir.");
  } else if(start) {
    if(calibrationOk && imuReady && pwmReady && robotState!=STATE_CALIBRATING && fabsf(angleRoll)<ACTIVATION_ANGLE) {
      balanceEnabled=true; setNotice("Denge etkin. Motorlari kapat dugmesi fiziksel cikislari durdurur.");
    } else setNotice("Baslatma reddedildi: saglikli kalibrasyon ve baslatma aci siniri gerekli.");
  }
}

static String jsonQuoted(const char *text) {
  String s="\"";
  for(const char *p=text;*p;p++) { if(*p=='\"'||*p=='\\') s+='\\'; if((unsigned char)*p>=32) s+=*p; }
  s+='\"'; return s;
}

static esp_err_t jsonResponse(httpd_req_t *req,const char *status,const String &body) {
  httpd_resp_set_status(req,status); httpd_resp_set_type(req,"application/json; charset=utf-8");
  httpd_resp_set_hdr(req,"Cache-Control","no-store");
  return httpd_resp_send(req,body.c_str(),body.length());
}

static esp_err_t onSettingsGet(httpd_req_t *req) {
  float values[PARAM_COUNT]; uint32_t revision; bool busy;
  portENTER_CRITICAL(&webMux);
  memcpy(values,publishedCfg,sizeof(values)); revision=settingsRevision; busy=configBusy;
  portEXIT_CRITICAL(&webMux);
  String json; json.reserve(24576);
  json="{\"schema\":"+String((unsigned long)SETTINGS_SIGNATURE)+",\"revision\":"+String((unsigned long)revision)+",\"busy\":"+(busy?String("true"):String("false"))+",\"params\":[";
  for(int i=0;i<PARAM_COUNT;i++) {
    const ParamDef &d=PARAMS[i]; if(i) json+=',';
    json+="{\"key\":"+jsonQuoted(d.key)+",\"label\":"+jsonQuoted(d.label)+",\"group\":"+jsonQuoted(d.group)+",\"unit\":"+jsonQuoted(d.unit)+",\"hint\":"+jsonQuoted(d.hint);
    json+=",\"original\":"+String(d.original,6)+",\"value\":"+String(values[i],6)+",\"min\":"+String(d.low,6)+",\"max\":"+String(d.high,6)+",\"step\":"+String(d.step,6)+",\"kind\":"+String(d.kind)+"}";
  }
  json+="]}"; return jsonResponse(req,"200 OK",json);
}

static esp_err_t onSettingsPost(httpd_req_t *req) {
  char body[3072],why[160]; float candidate[PARAM_COUNT]; uint32_t revision;
  if(req->content_len<1 || req->content_len>=sizeof(body)) return jsonResponse(req,"413 Payload Too Large","{\"ok\":false,\"error\":\"Ayar listesi cok buyuk veya bos.\"}");
  int total=0;
  while(total<(int)req->content_len) {
    int n=httpd_req_recv(req,body+total,req->content_len-total);
    if(n<=0) return jsonResponse(req,"400 Bad Request","{\"ok\":false,\"error\":\"Ayar listesi tam alinamadi.\"}");
    total+=n;
  }
  body[total]=0;
  if(!parseSettingsBody(body,revision,candidate,why,sizeof(why))) return jsonResponse(req,"400 Bad Request","{\"ok\":false,\"error\":"+jsonQuoted(why)+"}");
  bool busy,conflict,calibrating;
  portENTER_CRITICAL(&webMux);
  busy=configBusy; conflict=revision!=settingsRevision; calibrating=robotState==STATE_CALIBRATING;
  if(!busy && !conflict && !calibrating) {
    memcpy(queuedCfg,candidate,sizeof(candidate)); configPending=true; configBusy=true;
    startPending=false; motorTestPending=false;
  }
  portEXIT_CRITICAL(&webMux);
  if(busy||calibrating) return jsonResponse(req,"409 Conflict","{\"ok\":false,\"error\":\"Kalibrasyon veya ayar uygulama suruyor.\"}");
  if(conflict) return jsonResponse(req,"409 Conflict","{\"ok\":false,\"error\":\"Baska sekme ayarlari degistirdi. Robottakileri yeniden yukleyin.\"}");
  return jsonResponse(req,"202 Accepted","{\"ok\":true,\"pending\":true}");
}

static esp_err_t onWsMessage(httpd_req_t *req) {
  if(req->method==HTTP_GET) return ESP_OK;
  char text[64]={}; httpd_ws_frame_t frame={}; frame.type=HTTPD_WS_TYPE_TEXT; frame.payload=(uint8_t*)text;
  esp_err_t err=httpd_ws_recv_frame(req,&frame,sizeof(text)-1);
  if(err!=ESP_OK) return err;
  if(frame.type!=HTTPD_WS_TYPE_TEXT) return ESP_OK;
  if(frame.len>=sizeof(text)) return ESP_FAIL;
  text[frame.len]=0;
  int drive,turn,side; char extra;
  portENTER_CRITICAL(&webMux);
  if(strcmp(text,"x")==0) { stopPending=true; startPending=false; motorTestPending=false; }
  else if(!configBusy && robotState!=STATE_CALIBRATING && !stopPending) {
    if(strcmp(text,"a")==0) startPending=true;
    else if(strcmp(text,"c")==0) calibratePending=true;
    else if(strcmp(text,"cs")==0) calibrationAction=1;
    else if(strcmp(text,"cl")==0) calibrationAction=2;
    else if(strcmp(text,"cg")==0) calibrationAction=3;
    else if(sscanf(text,"t,%d%c",&side,&extra)==1 && side>=0 && side<=2) { pendingTestSide=side; motorTestPending=true; }
  }
  if(sscanf(text,"k,%d,%d%c",&drive,&turn,&extra)==2) {
    webDrive=constrain(drive,-100,100); webTurn=constrain(turn,-100,100); webLastMs=millis(); webReceived=true;
  }
  char response[1024]; memcpy(response,statusSnapshot,sizeof(response));
  portEXIT_CRITICAL(&webMux);
  httpd_ws_frame_t reply={}; reply.type=HTTPD_WS_TYPE_TEXT; reply.payload=(uint8_t*)response; reply.len=strlen(response);
  return httpd_ws_send_frame(req,&reply);
}
