#pragma once
#include <stddef.h>
// Versioned NVS record, independent of the controller settings schema.
struct CalibrationRecord {
  uint32_t magic;
  float reference, gx, gy, gz, trim;
  uint32_t checksum;
};
static CalibrationRecord savedCalibrationRecord={};
static bool calibrationMatchesSaved() {
  return savedCalibrationPresent && calibrationOk &&
    fabsf(targetRoll-savedCalibrationRecord.reference)<0.00001f &&
    fabsf(gyroXoffset-savedCalibrationRecord.gx)<0.00001f &&
    fabsf(gyroYoffset-savedCalibrationRecord.gy)<0.00001f &&
    fabsf(gyroZoffset-savedCalibrationRecord.gz)<0.00001f &&
    fabsf(balanceTrim-savedCalibrationRecord.trim)<0.00001f;
}
static uint32_t calibrationChecksum(const CalibrationRecord &r) {
  uint32_t h=2166136261u;
  const uint8_t *p=(const uint8_t*)&r;
  for(size_t i=0;i<offsetof(CalibrationRecord,checksum);i++) { h^=p[i]; h*=16777619u; }
  return h;
}
static bool calibrationValid(const CalibrationRecord &r) {
  return r.magic==0x43414C31u && r.checksum==calibrationChecksum(r) &&
    isfinite(r.reference)&&fabsf(r.reference)<=180 && isfinite(r.trim)&&fabsf(r.trim)<=5 &&
    isfinite(r.gx)&&fabsf(r.gx)<=32768 && isfinite(r.gy)&&fabsf(r.gy)<=32768 &&
    isfinite(r.gz)&&fabsf(r.gz)<=32768;
}
static bool initCalibrationAngle() {
  if(!imuReady || !readMPU()) { setNotice("Sensor okunamadi; motorlar kapali."); return false; }
  angleRoll=wrap180(atan2((float)accY,(float)accZ)*180.0f/PI-targetRoll);
  dynamicTarget=0; return true;
}
static bool saveCalibration() {
  if(!calibrationOk || !imuReady || robotActive || balanceEnabled || testSide>=0) {
    setNotice("Kaydedilmedi: saglikli kalibrasyon ve kapali motorlar gerekli."); return false;
  }
  CalibrationRecord r={0x43414C31u,targetRoll,gyroXoffset,gyroYoffset,gyroZoffset,balanceTrim,0};
  r.checksum=calibrationChecksum(r);
  if(!calibrationValid(r)) { setNotice("Kalibrasyon degerleri gecersiz; kaydedilmedi."); return false; }
  Preferences p;
  if(!p.begin("denge_cal",false)) { setNotice("Kalibrasyon hafizasi acilamadi."); return false; }
  size_t n=p.putBytes("record",&r,sizeof(r));
  CalibrationRecord check={};
  bool ok=n==sizeof(r)&&p.getBytes("record",&check,sizeof(check))==sizeof(check)&&memcmp(&r,&check,sizeof(r))==0;
  p.end();
  if(ok) { savedCalibrationPresent=true; savedCalibrationRecord=r; }
  setNotice(ok?"Kalibrasyon kalici kaydedildi ve dogrulandi. Pil cikarilsa da korunur.":"Kalibrasyon kaydi dogrulanamadi. Yeniden deneyin.");
  return ok;
}
static bool restoreCalibration() {
  clearController();
  Preferences p; CalibrationRecord r={}; bool ok=false;
  if(p.begin("denge_cal",true)) {
    ok=p.getBytesLength("record")==sizeof(r)&&p.getBytes("record",&r,sizeof(r))==sizeof(r)&&calibrationValid(r);
    p.end();
  }
  savedCalibrationPresent=ok;
  if(!ok) { setNotice("Gecerli kayitli kalibrasyon yok; mevcut referans degistirilmedi."); return false; }
  if(!imuReady || !readMPU()) { calibrationOk=false; setNotice("Sensor okunamadi; kayit uygulanmadi."); return false; }
  savedCalibrationRecord=r;
  targetRoll=r.reference; gyroXoffset=r.gx; gyroYoffset=r.gy; gyroZoffset=r.gz;
  balanceTrim=constrain(r.trim,-TRIM_LIMIT,TRIM_LIMIT);
  calibrationOk=initCalibrationAngle(); robotState=STATE_WAITING; calibPercent=100;
  if(calibrationOk) setNotice("Kayitli kalibrasyon yuklendi. Motorlar kapali; dik konumda Baslat gerekir.");
  return calibrationOk;
}
static void runCalibration(bool gyroOnly) {
  if(gyroOnly&&!calibrationOk) { setNotice("Once referans kalibrasyonu yapin veya kayit yukleyin."); return; }
  balanceEnabled=false; calibrationOk=false; clearController();
  robotState=STATE_CALIBRATING; calibPercent=0;
  setNotice(gyroOnly?"Yalniz jiroskop: robotu hareketsiz tutun; referans korunacak.":"Referans kalibrasyonu: robotu istediginiz denge konumunda SABIT tutun.");
  publishStatus();
  double sum[3]={},sq[3]={}; double ay=0,az=0; int count=0;
  float first=0; bool moving=false;
  for(int i=0;i<CALIBRATION_SAMPLES;i++) {
    if(readMPU()) {
      float v[3]={(float)gyroX,(float)gyroY,(float)gyroZ};
      for(int j=0;j<3;j++) { sum[j]+=v[j];sq[j]+=(double)v[j]*v[j]; }
      ay+=accY;az+=accZ;count++;
      float a=atan2((float)accY,(float)accZ)*180.0f/PI;
      if(count==1) first=a;
      if(fabsf(wrap180(a-first))>1.0f) moving=true;
      double norm=sqrt((double)accX*accX+(double)accY*accY+(double)accZ*accZ)/16384.0;
      if(norm<0.8||norm>1.2) moving=true;
    }
    calibPercent=(i+1)*100/CALIBRATION_SAMPLES;
    if(i%20==0) publishStatus();
    delay(CALIBRATION_INTERVAL_MS);
  }
  if(count>0) for(int j=0;j<3;j++) {
    double variance=fmax(0.0,sq[j]/count-(sum[j]/count)*(sum[j]/count));
    if(variance>131.0*131.0) moving=true;
  }
  robotState=STATE_WAITING;
  if(count!=CALIBRATION_SAMPLES||moving) {
    setNotice("Kalibrasyon reddedildi: hareket veya eksik okuma. Eski kalici kayit korundu; tekrar deneyin veya kaydi yukleyin.");
    return;
  }
  gyroXoffset=sum[0]/count;gyroYoffset=sum[1]/count;gyroZoffset=sum[2]/count;
  if(!gyroOnly) { targetRoll=atan2(ay/count,az/count)*180.0/PI;balanceTrim=0; }
  calibrationOk=initCalibrationAngle();
  portENTER_CRITICAL(&webMux); webDrive=0;webTurn=0;webReceived=false;portEXIT_CRITICAL(&webMux);
  if(calibrationOk) setNotice("Kalibrasyon tamamlandi; henuz kalici kaydedilmedi. Sonucu deneyip Kalibrasyonu kaydet dugmesine basin.");
}
