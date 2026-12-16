'use strict';
const $=id=>document.getElementById(id);
const labels={easy:'Kolay',medium:'Orta',hard:'Zor'}, award={easy:10,medium:20,hard:30};
const native=window.AndroidGame;
let state, level='easy', qs=[], i=0, points=0, good=0, clock, advance, locked=true, elapsedStart=0, epoch=0, audio;
function shuffle(a){for(let j=a.length-1;j>0;j--){const k=Math.floor(Math.random()*(j+1));[a[j],a[k]]=[a[k],a[j]]}return a}
function empty(){return {version:1,best:0,cups:0,total:0,completed:0,levels:{},sound:true,vibration:true}}
function normalize(s){
  let o=Object.assign(empty(),s&&typeof s==='object'?s:{});
  o.levels=o.levels&&typeof o.levels==='object'?o.levels:{};
  for(const key of Object.keys(labels)){
    let p=o.levels[key];
    if(!p||!Array.isArray(p.order)||p.order.length!==100||new Set(p.order).size!==100||
       !p.order.every(n=>Number.isInteger(n)&&n>=0&&n<100)||!Number.isInteger(p.round)||p.round<0||p.round>10)
       delete o.levels[key];
  }
  return o;
}
function initialize(json,name){
  let parsed;try{parsed=JSON.parse(json)}catch(_){}
  state=normalize(parsed);
  $('account').textContent=name?'Google: '+name:'Google hesabı bağlı';
  $('sound').checked=state.sound!==false;$('vibration').checked=state.vibration!==false;
  refreshRecords();view('home');syncProgress();
}
window.initialize=initialize;
window.syncStatus=function(s){$('syncStatus').textContent=s;};
function save(){
  state.sound=$('sound').checked;state.vibration=$('vibration').checked;
  if(native)native.save(JSON.stringify(state));
  else localStorage.setItem('hbb_android_preview',JSON.stringify(state));
}
function view(s){for(const id of ['home','quiz','result'])$(id).classList.toggle('hide',id!==s)}
function choose(l,b){level=l;document.querySelectorAll('#levels button').forEach(x=>x.classList.remove('sel'));b.classList.add('sel');syncProgress()}
function syncProgress(){
  const p=state?.levels[level], n=p?.round||0;
  $('levelProgress').textContent=labels[level]+' · '+n+' / 10 tur tamamlandı';
  $('startBtn').textContent=n===10?'▶ YENİ OYUN':n>0?'▶ '+(n+1)+'. TURA DEVAM ET':'▶ OYUNA BAŞLA';
}
function refreshRecords(){
  $('records').textContent='⭐ Rekor: '+state.best+' puan  ·  🏆 Kupalar: '+state.cups+'  ·  Toplam: '+state.total;
  syncProgress();
}
function stopTimers(){epoch++;clearInterval(clock);clearTimeout(advance);locked=true;}
function stop(){
  if(waitingResult)return;
  if(!$('quiz').classList.contains('hide')&&!confirm('Bu tur baştan başlayacak. Ana menüye dönülsün mü?'))return;
  stopTimers();view('home');refreshRecords();
}
function start(){
  if(!state)return;
  stopTimers();let p=state.levels[level];
  if(!p||p.round===10){
    p={id:Date.now().toString(36)+'-'+Math.random().toString(36).slice(2),round:0,order:shuffle(Array.from({length:100},(_,n)=>n))};
    state.levels[level]=p;save();
  }
  qs=p.order.slice(p.round*10,p.round*10+10).map(n=>bank[level][n]);i=points=good=0;
  try{audio=audio||new(window.AudioContext||window.webkitAudioContext)();audio.resume()}catch(_){}
  view('quiz');draw();
}
function beep(){
  if(!$('sound').checked||!audio)return;
  try{[0,.13,.26].forEach(t=>{let o=audio.createOscillator(),g=audio.createGain();o.frequency.value=780;g.gain.value=.025;o.connect(g);g.connect(audio.destination);o.start(audio.currentTime+t);o.stop(audio.currentTime+t+.06)})}catch(_){}
}
function vibrate(a){if($('vibration').checked&&navigator.vibrate)navigator.vibrate(a)}
let shownOptions=[];
function draw(){
  const token=epoch;locked=false;let q=qs[i];
  $('progress').textContent=labels[level].toUpperCase()+' · Tur '+(state.levels[level].round+1)+' / 10 · Soru '+(i+1)+' / 10';
  $('question').textContent=q[0];$('feedback').textContent='';$('choices').replaceChildren();
  shownOptions=shuffle(q.slice(1,5).map((v,k)=>({v,k})));
  for(let n=0;n<4;n++){let b=document.createElement('button');b.className='answer';b.textContent='ABCD'[n]+') '+shownOptions[n].v;b.onclick=()=>answer(n);$('choices').appendChild(b)}
  elapsedStart=Date.now();let prev=10;$('timer').textContent='10';$('timefill').style.width='100%';$('timefill').style.background='#45dfaa';
  clock=setInterval(()=>{
    if(token!==epoch)return;
    let ms=Math.max(0,10000-(Date.now()-elapsedStart)), left=Math.ceil(ms/1000);
    $('timer').textContent=left;$('timefill').style.width=(ms/100)+'%';$('timefill').style.background=left<=3?'#ff5666':'#45dfaa';
    if(left!==prev&&left>0&&left<=3){beep();vibrate([20,50,20,50,20])}
    prev=left;if(ms===0)answer(-1);
  },100);
}
function answer(n){
  if(locked)return;
  if(Date.now()-elapsedStart>=10000)n=-1;
  locked=true;clearInterval(clock);let q=qs[i],ok=n>=0&&shownOptions[n].k===q[5];
  document.querySelectorAll('.answer').forEach((b,j)=>{b.disabled=true;if(shownOptions[j].k===q[5])b.classList.add('correct');else if(j===n)b.classList.add('wrong')});
  if(ok){good++;points+=award[level];$('feedback').textContent='✓ Doğru!';vibrate([90])}
  else{$('feedback').textContent='Doğru cevap: '+q[q[5]+1];vibrate([80,90,80])}
  const token=epoch;advance=setTimeout(()=>{if(epoch!==token)return;i++;if(i<10)draw();else finish()},850);
}
let waitingResult=false;
function finish(){
  stopTimers();let p=state.levels[level];p.round++;state.completed++;state.total+=points;
  state.best=Math.max(state.best,points);if(good===10)state.cups++;
  save();waitingResult=true;
  $('feedback').textContent='Tur tamamlandı!';
  if(native){native.roundCompleted(p.id+'-'+p.round)}
  else showRoundResult();
}
function showRoundResult(){
  if(!waitingResult)return;waitingResult=false;view('result');let next=state.levels[level].round;
  $('nextRound').textContent=next>=10?'10 tur tamamlandı! Bu seviyedeki 100 soruluk oyun bitti.':'Tur '+next+' tamamlandı · '+(next+1)+'. tura geç';
  $('continueBtn').style.display=next>=10?'none':'';$('score').textContent=points+' Puan';$('stats').textContent=good+' doğru · '+(10-good)+' yanlış / süre';
  refreshRecords();let trophy=$('trophy');trophy.className='';$('cupTop').textContent='';
  if(good===10){trophy.style.display='block';void trophy.offsetWidth;trophy.className='celebrate';const token=epoch;setTimeout(()=>{if(epoch===token&&!$('result').classList.contains('hide')){trophy.className='small';$('cupTop').textContent='✨ 🏆 ✨'}},3200)}
  else trophy.style.display='none';
}
window.showRoundResult=showRoundResult;
function openSettings(){if(waitingResult||!$('quiz').classList.contains('hide'))return;$('settings').classList.remove('hide')}
function closeSettings(){if(state)save();$('settings').classList.add('hide')}
function share(){if(native)native.share()}
function privacy(){if(native)native.privacy()}
function logout(){if(native&&confirm('Google hesabından çıkmak istiyor musun?'))native.logout()}
window.onAndroidBack=function(){
  if(!$('settings').classList.contains('hide'))return closeSettings();
  if(waitingResult)return;
  if(!$('home').classList.contains('hide'))return;
  stop();
};
if(!native)initialize(localStorage.getItem('hbb_android_preview')||'{}','Yerel test');
