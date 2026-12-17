#pragma once
const char PAGE_HTML[] = R"rawliteral(<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Denge Robotu</title>
<style>
:root{color-scheme:light dark;--bg:#f3f5f8;--card:#fff;--ink:#172339;--muted:#627086;--line:#dce2eb;--accent:#215bd8;--soft:#eaf0ff;--danger:#bb2638;--ok:#157b55;--warn:#9a6306}
@media(prefers-color-scheme:dark){:root{--bg:#101722;--card:#192332;--ink:#e7edf8;--muted:#a3b1c5;--line:#334155;--accent:#8ab2ff;--soft:#243650;--danger:#ff9aa9;--ok:#71ddb0;--warn:#f5cd77}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:15px/1.5 system-ui,sans-serif}button,input,select{font:inherit}button{cursor:pointer;border:1px solid var(--line);border-radius:9px;padding:9px 13px;color:var(--ink);background:var(--card)}button:disabled{opacity:.45;cursor:not-allowed}button.primary{background:var(--accent);color:var(--card);border-color:var(--accent);font-weight:650}button.danger{color:var(--danger);border-color:var(--danger);font-weight:700}button.held{background:var(--accent);color:var(--card)}input,select{background:var(--card);color:var(--ink);border:1px solid var(--line);border-radius:7px;padding:8px;min-width:0}input:focus,select:focus,button:focus-visible{outline:3px solid var(--accent);outline-offset:2px}header{background:var(--card);border-bottom:1px solid var(--line);position:sticky;top:0;z-index:3}header>div{max-width:1180px;margin:auto;padding:13px 20px;display:flex;align-items:center;gap:14px;flex-wrap:wrap}h1{font-size:19px;margin:0}h2{font-size:17px;margin:0 0 12px}h3{font-size:16px;margin:0}p{margin:8px 0}.conn{margin-left:auto;color:var(--muted);font-size:13px}.conn.on{color:var(--ok)}nav{max-width:1180px;margin:auto;display:flex;gap:6px;padding:0 20px}nav button{border:0;border-radius:8px 8px 0 0;padding:12px 18px;color:var(--muted)}nav button[aria-selected=true]{background:var(--soft);color:var(--accent);font-weight:700}main{max-width:1180px;margin:20px auto;padding:0 20px 30px}[hidden]{display:none!important}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(285px,1fr));gap:18px}.card,.group{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:20px}.hint{color:var(--muted);font-size:13px}.actions{display:flex;gap:10px;flex-wrap:wrap;margin:14px 0}.pad{display:grid;grid-template-columns:repeat(3,74px);grid-template-rows:repeat(3,64px);gap:8px;justify-content:center;margin:18px 0}.pad button{font-size:24px;touch-action:none;user-select:none}#up{grid-area:1/2}#left{grid-area:2/1}#driveStop{grid-area:2/2;font-size:13px}#right{grid-area:2/3}#down{grid-area:3/2}.slider{display:flex;align-items:center;gap:12px;margin:14px 0}.slider input{flex:1;min-width:60px}.stats{display:grid;grid-template-columns:1fr 1fr;gap:12px}.stat{border:1px solid var(--line);border-radius:9px;padding:12px}.stat small{display:block;color:var(--muted);font-size:12px}.stat b{display:block;font-size:22px;font-variant-numeric:tabular-nums}.note{border-left:3px solid var(--accent);padding:10px 13px;background:var(--soft);border-radius:4px;margin:14px 0}.notice{font-size:14px;min-height:23px}.statusOK{color:var(--ok)}.statusBad{color:var(--danger)}.toolbar{display:flex;gap:10px;align-items:center;flex-wrap:wrap;margin:16px 0}.toolbar input{flex:1;min-width:200px}.savebar{background:var(--card);border:1px solid var(--line);padding:13px 16px;border-radius:10px;margin:16px 0;position:sticky;top:108px;z-index:2;display:flex;align-items:center;gap:12px;flex-wrap:wrap}.savebar span{flex:1;color:var(--muted);font-size:13px}.group{padding:0;margin:18px 0;overflow:hidden}.groupTitle{padding:15px 18px;background:var(--soft);display:flex;gap:12px;align-items:center}.groupTitle small{color:var(--muted)}.tablewrap{overflow-x:auto}table{border-collapse:collapse;width:100%;min-width:730px}th{text-align:left;color:var(--muted);font-size:12px;font-weight:600;padding:10px 16px;border-bottom:1px solid var(--line)}td{padding:13px 16px;border-bottom:1px solid var(--line);vertical-align:middle}tr:last-child td{border-bottom:0}td:first-child{width:45%}td small{display:block;color:var(--muted);font-size:12px;margin-top:4px}code{font-size:11px;color:var(--muted)}td input,td select{width:122px}td.changed input,td.changed select{border-color:var(--warn);box-shadow:0 0 0 1px var(--warn)}.original{font-variant-numeric:tabular-nums;font-weight:650;white-space:nowrap}.current{font-variant-numeric:tabular-nums;color:var(--muted);white-space:nowrap}.reset{font-size:12px;white-space:nowrap;padding:7px 9px}.fixed{color:var(--muted);font-size:13px}.progress{height:5px;background:var(--line);border-radius:3px;margin-top:10px;overflow:hidden}.progress i{display:block;height:100%;width:0;background:var(--accent)}fieldset{padding:0;border:0;min-width:0;margin:0}.empty{padding:20px;color:var(--muted)}
@media(max-width:650px){header>div{padding:10px 12px;gap:8px}h1{font-size:17px}.conn{font-size:12px}nav{padding:0 12px}main{padding:0 12px}.card{padding:16px}.savebar{top:108px}.savebar button{flex:1}.savebar span{flex-basis:100%}.groupTitle{padding:12px}td,th{padding:11px 12px}}
</style>
</head>
<body>
<header><div><h1>Denge Robotu</h1><span class="conn" id="conn">Bağlanıyor…</span><button id="hardStop" class="danger">Motorları kapat</button></div>
<nav role="tablist" aria-label="Ekran seçimi"><button id="controlTab" role="tab" aria-selected="true" aria-controls="control">Kontrol</button><button id="advancedTab" role="tab" aria-selected="false" aria-controls="advanced">Gelişmiş ayarlar</button></nav></header>
<main>
<section id="control" role="tabpanel" aria-labelledby="controlTab">
<div class="grid">
<article class="card"><h2>Denge ve sürüş</h2><details><summary>Motor yönü kısa testi — tekerlekler havada</summary><div class="actions"><button data-test="0">Sol ileri</button><button data-test="1">Sağ ileri</button><button data-test="2">İkisi ileri</button></div></details><p class="hint">Açılışta ve ayar uygulandıktan sonra motorlar kapalı kalır. Kayıtlı kalibrasyon açılışta yüklenir. Robotu denge duruşunda tutup dengeyi başlatın.</p>
<div class="actions"><button id="start" class="primary" disabled>Dengeyi başlat</button><button id="calibrate" disabled>Yeniden kalibre et</button></div>
<div class="pad"><button id="up" data-d="1" data-t="0" aria-label="İleri">▲</button><button id="left" data-d="0" data-t="-1" aria-label="Sol">◀</button><button id="driveStop">Sürüşü<br>bırak</button><button id="right" data-d="0" data-t="1" aria-label="Sağ">▶</button><button id="down" data-d="-1" data-t="0" aria-label="Geri">▼</button></div>
<div class="slider"><label for="speed">Sürüş</label><input id="speed" type="range" min="10" max="100" value="60"><span id="speedText">%60</span></div>
<div class="slider"><label for="turnSpeed">Dönüş</label><input id="turnSpeed" type="range" min="10" max="100" value="60"><span id="turnSpeedText">%60</span></div>
<p class="hint">Yön tuşları / W A S D: sürüş. Boşluk: motorları kapat. Ortadaki düğme yalnızca sürüş isteğini bırakır; denge devam eder.</p></article>
<article class="card"><h2>Canlı durum</h2><div class="stats">
<div class="stat"><small>Durum</small><b id="state">–</b></div><div class="stat"><small>Açı · °</small><b id="angle">–</b></div>
<div class="stat"><small>Sol PWM</small><b id="leftPWM">–</b></div><div class="stat"><small>Sağ PWM</small><b id="rightPWM">–</b></div>
<div class="stat"><small>Denge hatası · °</small><b id="error">–</b></div><div class="stat"><small>Öğrenilen düzeltme · °</small><b id="trim">–</b></div>
<div class="stat"><small>Dönüş hızı · °/s</small><b id="yaw">–</b></div><div class="stat"><small>Dönüş düzeltmesi · PWM</small><b id="turnPWM">–</b></div>
</div><div class="progress"><i id="progress"></i></div><p id="notice" class="notice" role="status"></p><p class="hint">Motorları kapat düğmesi yazılımdan durdurur; fiziksel güç kesmenin yerine geçmez.</p></article>
</div>
<article class="card" style="margin-top:18px"><h2>Kalibrasyon</h2>
<p id="calInfo" class="notice" role="status">Kalibrasyon bekleniyor.</p>
<div class="stats"><div class="stat"><small>Denge referansı · °</small><b id="calRef">–</b></div><div class="stat"><small>Kalıcı kayıt</small><b id="calStored">–</b></div></div>
<p class="hint">Robotu istediğiniz denge duruşunda sabit tutup yeniden kalibre edin. Dengeyi deneyin; uygun sonucu bulunca motorları kapatıp kaydedin. Sonraki açılışlarda kayıt otomatik yüklenir.</p>
<div class="actions"><button id="saveCal" class="primary" disabled>Mevcut kalibrasyonu kaydet</button><button id="loadCal" disabled>Kayıtlı kalibrasyona dön</button><button id="gyroCal" disabled>Yalnızca jiroskopu kalibre et</button><button id="exportCal" disabled>Kalibrasyon ve ayar yedeğini indir</button></div>
<p class="hint">Yeni denemeler kaydınızı değiştirmez; yalnızca Kaydet ile üzerine yazılır. Jiroskop kalibrasyonu denge referansını korur. Sensörün montajı değişirse yeniden kalibre edin.</p></article>
</section>
<section id="advanced" role="tabpanel" aria-labelledby="advancedTab" hidden>
<h2>Gelişmiş ayarlar</h2><p>Kontrol parametreleri tek yerde. <strong>Orijinal</strong>, gönderdiğiniz kaynak koddaki değerdir; önerilen veya doğrulanmış ayar anlamına gelmez.</p>
<div class="note">Satırdaki <strong>Orijinale dön</strong> düğmesi taslağı değiştirir. Robota göndermek için <strong>Kaydet ve uygula</strong> gerekir. Uygulama motorları durdurur, ayarları kalıcı kaydeder ve mevcut denge referansını korur. Ardından dengeyi ayrıca başlatırsınız.</div>

<div class="toolbar"><input id="search" type="search" placeholder="Ayar adı veya kod adı ara…" aria-label="Parametre ara"><button id="reloadSettings">Robottakileri yeniden yükle</button><button id="restoreAll">Tüm taslağı orijinale getir</button></div>
<div class="savebar"><span id="dirtyCount">Ayarlar yükleniyor…</span><button id="saveSettings" class="primary" disabled>Kaydet ve uygula</button></div>
<p id="settingsMessage" class="notice" role="status"></p>
<fieldset id="settingsFields"><div id="groups"></div></fieldset>
<article class="card"><h2>Motor yönünü kontrol etme</h2><p class="hint">Tekerlekler boşta ve robot sabit olmalı. İleri testleri robotu aynı öne götürecek yönde dönmeli. Motor yönü kutularını yukarıdaki Motor yönleri grubundan değiştirip kaydedin.</p><div class="actions"><button data-test="0">Sol ileri</button><button data-test="1">Sağ ileri</button><button data-test="2">İkisi ileri</button></div><p class="hint">Test gücü ve süresi Motor testi grubundadır. Test bitince motorlar kapanır; denge kendiliğinden başlamaz.</p></article>
<p class="fixed">Sabit donanım: SDA 21, SCL 22; sol PWM/IN1/IN2: 18/2/4; sağ: 19/5/23; STBY 13. PWM çözünürlüğü 8 bit. GPIO, sensör adresi ve Wi-Fi kimliği bu panelden değiştirilmez.</p>
</section>
</main>
<script>
'use strict';
const $=id=>document.getElementById(id);
let socket=null,connected=false,robot=null,settings=null,saving=false,saveAccepted=false;
let held=null,lastSent=0;const keys=new Set(),draft=new Map(),inputs=new Map();
const near=(a,b)=>Math.abs(a-b)<=Math.max(1e-6,Math.abs(b)*1e-6);
const fmt=n=>Number(n).toLocaleString('tr-TR',{maximumFractionDigits:6});
function send(text){if(socket&&socket.readyState===1)socket.send(text);}
function releaseDrive(){keys.clear();held=null;paintPad();send('k,0,0');}
function stopAll(){releaseDrive();send('x');}
function showConnection(){
 $('conn').textContent=connected?'Robota bağlı':'Bağlantı yok — yeniden deneniyor';$('conn').classList.toggle('on',connected);refreshButtons();
}
function connect(){
 const mine=new WebSocket('ws://'+location.host+'/ws');socket=mine;
 mine.onopen=()=>{if(socket!==mine)return;connected=true;showConnection();send('s');};
 mine.onclose=()=>{if(socket!==mine)return;connected=false;releaseDrive();showConnection();setTimeout(connect,1000);};
 mine.onerror=()=>mine.close();
 mine.onmessage=e=>{if(socket!==mine)return;try{updateStatus(JSON.parse(e.data));}catch(_){}};
}
function refreshButtons(){
 const busy=saving||!!(robot&&robot.busy)||!!(robot&&robot.st==='KALIBRASYON');
 $('start').disabled=!connected||busy||!(robot&&robot.ready)||robot.st==='AKTIF'||robot.st==='MOTOR TESTI';
 $('calibrate').disabled=!connected||busy||!(robot&&robot.st==='KAPALI');
 $('hardStop').disabled=!connected;
 const stopped=robot&&robot.st==='KAPALI';
 $('saveCal').disabled=!connected||busy||!stopped||!robot.calReady;
 $('loadCal').disabled=!connected||busy||!stopped||!robot.savedCal;
 $('gyroCal').disabled=!connected||busy||!stopped||!robot.calReady;
 $('exportCal').disabled=!connected||!robot||!robot.calReady||busy;
 document.querySelectorAll('[data-test]').forEach(b=>b.disabled=!connected||busy||!(robot&&robot.ready)||robot.st==='MOTOR TESTI');
 $('saveSettings').disabled=!connected||busy||!settings||dirtyItems().length===0;
 $('settingsFields').disabled=saving||!!(robot&&robot.busy);
 $('restoreAll').disabled=saving||!settings;$('reloadSettings').disabled=saving;
}
function switchTab(advanced){
 releaseDrive();$('control').hidden=advanced;$('advanced').hidden=!advanced;
 $('controlTab').setAttribute('aria-selected',String(!advanced));$('advancedTab').setAttribute('aria-selected',String(advanced));
 if(advanced&&!settings)loadSettings();
}
$('saveCal').onclick=()=>send('cs');
$('loadCal').onclick=()=>send('cl');
$('gyroCal').onclick=()=>send('cg');
$('exportCal').onclick=async()=>{
 try {
  const r=await fetch('/api/settings',{cache:'no-store'});if(!r.ok)throw Error('Ayarlar okunamadi');
  const body={firmware:'kalibrasyon-v2',settings:await r.json(),calibration:{reference:robot.ref,gx:robot.gx,gy:robot.gy,gz:robot.gz,trim:robot.tr,saved:robot.savedCal,matchesSaved:robot.calSavedCurrent}};
  const url=URL.createObjectURL(new Blob([JSON.stringify(body,null,2)],{type:'application/json'}));
  const a=document.createElement('a');a.href=url;a.download='robot_kalibrasyon_yedegi.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
 }catch(e){$('settingsMessage').textContent=e.message;}
};
$('controlTab').onclick=()=>switchTab(false);$('advancedTab').onclick=()=>switchTab(true);
$('hardStop').onclick=stopAll;$('start').onclick=()=>{releaseDrive();send('a');};$('calibrate').onclick=()=>{releaseDrive();send('c');};
function driveCommand(){
 if($('control').hidden||!connected||!robot||robot.st!=='AKTIF')return[0,0];
 let d=held?+held.dataset.d:0,t=held?+held.dataset.t:0;
 d+=(keys.has('up')?1:0)-(keys.has('down')?1:0);t+=(keys.has('right')?1:0)-(keys.has('left')?1:0);
 return[Math.round(Math.max(-1,Math.min(1,d))*$('speed').value),Math.round(Math.max(-1,Math.min(1,t))*$('turnSpeed').value)];
}
setInterval(()=>{
 const now=Date.now(),interval=Math.min(100,robot&&robot.telemetry||100);
 if(now-lastSent>=interval){lastSent=now;const[d,t]=driveCommand();send(`k,${d},${t}`);}
},50);
document.querySelectorAll('.pad button').forEach(b=>{
 b.addEventListener('pointerdown',e=>{e.preventDefault();try{b.setPointerCapture(e.pointerId);}catch(_){}keys.clear();held=b.id==='driveStop'?null:b;paintPad();const[d,t]=driveCommand();send(`k,${d},${t}`);});
 const release=()=>{if(held===b){held=null;paintPad();send('k,0,0');}};
 ['pointerup','pointercancel','lostpointercapture'].forEach(ev=>b.addEventListener(ev,release));
});
const KEYMAP={ArrowUp:'up',KeyW:'up',ArrowDown:'down',KeyS:'down',ArrowRight:'right',KeyD:'right',ArrowLeft:'left',KeyA:'left'};
document.addEventListener('keydown',e=>{
 if(['INPUT','SELECT','TEXTAREA'].includes(e.target.tagName))return;
 if(e.code==='Space'){e.preventDefault();stopAll();return;}
 if($('control').hidden)return;const k=KEYMAP[e.code];if(k){keys.add(k);paintPad();e.preventDefault();}
});
document.addEventListener('keyup',e=>{const k=KEYMAP[e.code];if(k){keys.delete(k);paintPad();}});
window.addEventListener('blur',releaseDrive);window.addEventListener('pagehide',releaseDrive);
document.addEventListener('visibilitychange',()=>{if(document.hidden)releaseDrive();});
function paintPad(){['up','down','left','right'].forEach(id=>$(id).classList.toggle('held',keys.has(id)||held&&held.id===id));}
['speed','turnSpeed'].forEach(id=>$(id).addEventListener('input',()=>$(id+'Text').textContent='%'+$(id).value));
document.querySelectorAll('[data-test]').forEach(b=>b.onclick=()=>{releaseDrive();send('t,'+b.dataset.test);});
function updateStatus(s){
 robot=s;$('state').textContent=s.st;
 $('calRef').textContent=s.calReady?fmt(s.ref)+'°':'–';
 $('calStored').textContent=s.savedCal?'Kayıt var':'Kayıt yok';
 $('calInfo').textContent=s.st==='KALIBRASYON'?'Ölçülüyor: robotu hareketsiz tutun.':!s.calReady?(s.savedCal?'Etkin kalibrasyon hazır değil. Yeniden ölçün veya kayıtlı kalibrasyona dönün.':'İlk kalibrasyonu yapın; uygun sonucu bulunca kaydedin.'):s.calSavedCurrent?'Etkin kalibrasyon kalıcı kayıtla aynı. Sonraki açılışta kullanılacak.':s.savedCal?'Etkin kalibrasyon kayıtlı değerden farklı. Uygunsa motorları kapatıp kaydedin.':'Etkin kalibrasyon henüz kaydedilmedi. Uygunsa motorları kapatıp kaydedin.';
 for(const[id,key]of[['angle','a'],['error','e'],['trim','tr'],['yaw','yr'],['turnPWM','tp'],['leftPWM','l'],['rightPWM','r']])
  $(id).textContent=typeof s[key]==='number'?fmt(s[key]):'–';
 $('progress').style.width=(s.st==='KALIBRASYON'?s.cal||0:0)+'%';$('notice').textContent=s.notice||'';
 refreshButtons();
 if(settings&&s.rev!==undefined&&s.rev!==settings.revision&&!saving){
  $('settingsMessage').textContent='Robottaki ayarlar başka bir işlemle değişti. Taslağınızı göndermeden önce robottakileri yeniden yükleyin.';
 }
}
function dirtyItems(){return settings?settings.params.filter(p=>!near(draft.get(p.key),p.value)):[];}
function updateDirty(){
 const count=dirtyItems().length;$('dirtyCount').textContent=count?`${count} değişiklik henüz robota uygulanmadı`:'Taslak robottaki ayarlarla aynı';
 for(const p of settings?settings.params:[]){const input=inputs.get(p.key);if(input)input.parentElement.classList.toggle('changed',!near(draft.get(p.key),p.value));}
 refreshButtons();
}
function setDraft(key,value){
 draft.set(key,value);const input=inputs.get(key);if(input)input.value=String(value);updateDirty();
}
function renderSettings(){
 $('groups').replaceChildren();inputs.clear();draft.clear();const groups=new Map();
 for(const p of settings.params){
  if(!groups.has(p.group)){
   const section=document.createElement('section');section.className='group';section.dataset.group=p.group;
   const title=document.createElement('div');title.className='groupTitle';const heading=document.createElement('h3');heading.textContent=p.group;title.append(heading);section.append(title);
   const wrap=document.createElement('div');wrap.className='tablewrap';const table=document.createElement('table');
   const head=document.createElement('thead');head.innerHTML='<tr><th>Ayar</th><th>Orijinal</th><th>Robotta</th><th>Yeni değer</th><th>Geri döndür</th></tr>';table.append(head);
   const tbody=document.createElement('tbody');table.append(tbody);wrap.append(table);section.append(wrap);$('groups').append(section);groups.set(p.group,{section,tbody});
  }
  const tr=document.createElement('tr');tr.dataset.search=(p.key+' '+p.label+' '+p.group+' '+p.hint).toLocaleLowerCase('tr-TR');
  const label=document.createElement('td');const strong=document.createElement('strong');strong.textContent=p.label;label.append(strong);
  const code=document.createElement('small');const codeName=document.createElement('code');codeName.textContent=p.key;code.append(codeName);label.append(code);
  const hint=document.createElement('small');hint.textContent=p.hint;label.append(hint);tr.append(label);
  const original=document.createElement('td');original.className='original';original.textContent=p.kind===2?(p.original?'Açık':'Kapalı'):fmt(p.original)+(p.unit?' '+p.unit:'');tr.append(original);
  const current=document.createElement('td');current.className='current';current.textContent=p.kind===2?(p.value?'Açık':'Kapalı'):fmt(p.value);tr.append(current);
  const valueCell=document.createElement('td');let input;
  if(p.kind===2){input=document.createElement('select');for(const[value,text]of[[0,'Kapalı'],[1,'Açık']]){const option=document.createElement('option');option.value=String(value);option.textContent=text;input.append(option);}}
  else{input=document.createElement('input');input.type='number';input.min=p.min;input.max=p.max;input.step=p.step;input.inputMode='decimal';}
  input.id='param_'+p.key;input.setAttribute('aria-label',p.label);input.value=String(p.value);input.dataset.key=p.key;draft.set(p.key,p.value);inputs.set(p.key,input);
  input.addEventListener('input',()=>{draft.set(p.key,input.value===''?NaN:Number(input.value));updateDirty();});
  input.addEventListener('change',()=>{draft.set(p.key,input.value===''?NaN:Number(input.value));updateDirty();});
  valueCell.append(input);tr.append(valueCell);
  const action=document.createElement('td');const reset=document.createElement('button');reset.type='button';reset.className='reset';reset.textContent='Orijinale dön';reset.dataset.reset=p.key;
  reset.onclick=()=>setDraft(p.key,p.original);action.append(reset);tr.append(action);groups.get(p.group).tbody.append(tr);
 }
 filterSettings();updateDirty();
}
function filterSettings(){
 const query=$('search').value.toLocaleLowerCase('tr-TR').trim();
 document.querySelectorAll('#groups .group').forEach(group=>{
  let visible=0;group.querySelectorAll('tbody tr').forEach(row=>{row.hidden=!!query&&!row.dataset.search.includes(query);if(!row.hidden)visible++;});group.hidden=visible===0;
 });
}
$('search').addEventListener('input',filterSettings);
function setMessage(text,bad=false){$('settingsMessage').textContent=text;$('settingsMessage').className='notice '+(bad?'statusBad':'statusOK');}
async function fetchSettings(){const response=await fetch('/api/settings',{cache:'no-store'});if(!response.ok)throw Error('Ayarlar alınamadı.');return response.json();}
async function loadSettings(){
 try{const next=await fetchSettings();if(!Array.isArray(next.params))throw Error('Ayar yanıtı geçersiz.');settings=next;renderSettings();setMessage('Robottaki ayarlar yüklendi. Değişiklikler Kaydet ve uygula ile gönderilir.');}
 catch(error){setMessage(error.message,true);}
}
$('reloadSettings').onclick=loadSettings;
$('restoreAll').onclick=()=>{if(!settings)return;for(const p of settings.params)setDraft(p.key,p.original);setMessage('Tüm taslak orijinal değerlere getirildi. Motor yönleri de orijinale döner. Henüz robota gönderilmedi.');};
function validateDraft(){
 for(const p of settings.params){const value=draft.get(p.key);if(!Number.isFinite(value)||value<p.min||value>p.max||p.kind&& !Number.isInteger(value))throw Error(`${p.label}: ${p.min}–${p.max} aralığında ${p.kind?'tam sayı':'sayı'} girin.`);}
 const v=key=>draft.get(key);
 if(v('DB_GATE_OFF')>=v('DB_GATE_ON')||v('DB_GATE_ON')>=v('MAX_PWM'))throw Error('Ölü bant eşikleri OFF < ON < MAX_PWM olmalı.');
 for(const key of ['DB_LEFT_POS','DB_LEFT_NEG','DB_RIGHT_POS','DB_RIGHT_NEG'])if(v(key)>v('MAX_PWM'))throw Error('Kalkış tabanı MAX_PWM değerini aşamaz.');
 if(v('CONTROL_PERIOD_US')%1000!==0)throw Error('Kontrol periyodu 1000 µs katları olmalı.');
 if(v('DRIVE_MIN')>v('DRIVE_SPEED'))throw Error('En küçük sürüş isteği, tam sürüş isteğini aşamaz.');
 for(const key of ['LEFT_MIN_POS','LEFT_MIN_NEG','RIGHT_MIN_POS','RIGHT_MIN_NEG','MOTOR_TEST_PWM','TURN_MAX_PWM'])if(v(key)>v('MAX_PWM'))throw Error(key+' değeri MAX_PWM değerini aşamaz.');
 for(const key of ['ACTIVATION_ANGLE','TARGET_MAX','TRIM_LIMIT'])if(v(key)>=v('STOP_ANGLE'))throw Error(key+' değeri STOP_ANGLE değerinden küçük olmalı.');
 if(v('YAW_IDLE_LIMIT')>v('YAW_ACTIVE_LIMIT'))throw Error('Boşta yön sınırı hareket sınırını aşamaz.');
}
const pause=ms=>new Promise(resolve=>setTimeout(resolve,ms));
async function saveSettings(){
 if(!settings||saving)return;try{validateDraft();}catch(error){setMessage(error.message,true);return;}
 saving=true;saveAccepted=false;releaseDrive();updateDirty();setMessage('Gönderiliyor; motorlar durdurulup ayarlar kaydedilecek…');
 const oldRevision=settings.revision;
 try{
  const body=[settings.schema,settings.revision,...settings.params.map(p=>draft.get(p.key))].join(',');
  const response=await fetch('/api/settings',{method:'POST',headers:{'Content-Type':'text/plain'},body});const result=await response.json();
  if(!response.ok||!result.ok)throw Error(result.error||'Ayarlar kabul edilmedi.');
  saveAccepted=true;setMessage('Kontrol ayarları kaydediliyor; mevcut denge referansı korunuyor.');
  const deadline=Date.now()+120000;
  while(Date.now()<deadline){
   await pause(500);const next=await fetchSettings();
   if(next.busy)continue;
   if(next.revision===oldRevision)throw Error('Kalıcı kayıt tamamlanamadı. Eski ayarlar korunuyor; durum mesajını kontrol edin.');
   settings=next;renderSettings();setMessage('Kontrol ayarları kaydedildi. Denge referansı korundu; dengeyi ayrıca başlatın.');return;
  }
  throw Error('İşlemin sonucu henüz doğrulanamadı. Yeniden göndermeden önce robottakileri yükleyin.');
 }catch(error){setMessage((saveAccepted?'İşlem robota iletildi. Sonucu kontrol edin. ':'')+error.message,true);}
 finally{saving=false;updateDirty();}
}
$('saveSettings').onclick=saveSettings;
connect();
</script>
</body></html>
)rawliteral";
