const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const bankSource=fs.readFileSync('app/src/main/assets/bank.js','utf8'),game=fs.readFileSync('app/src/main/assets/game.js','utf8');
const map=new Map();
function elem(id){if(!map.has(id))map.set(id,{style:{},checked:true,textContent:'',classList:{toggle(){},remove(){},add(){},contains(){return false}},replaceChildren(){},appendChild(){}});return map.get(id);}
const context={console,window:{AndroidGame:{}},document:{getElementById:elem,querySelectorAll:()=>[],createElement:()=>elem(Math.random())},navigator:{},setTimeout:()=>0,clearTimeout(){},setInterval:()=>0,clearInterval(){},confirm:()=>true};
context.window.AndroidGame.save=()=>{};
context.window.AndroidGame.roundCompleted=()=>{};
vm.createContext(context);vm.runInContext(bankSource+game,context);
vm.runInContext(`
const assertTest=(v,m)=>{if(!v)throw Error(m)};
const names=Object.keys(bank);
const questions=names.flatMap(l=>bank[l].map(q=>q[0]));
assertTest(questions.length===300&&new Set(questions).size===300,'300 unique question texts');
for(const l of names){
  assertTest(bank[l].length===100,'100 per level');
  for (const q of bank[l]){
    assertTest(q.length===6&&new Set(q.slice(1,5)).size===4,'4 different options');
    let m=q[0].match(/^(\\d+) ([+−×÷]) (\\d+) kaçtır/);
    if(m){let a=+m[1],b=+m[3],v={'+':a+b,'−':a-b,'×':a*b,'÷':a/b}[m[2]];
      assertTest(+q[q[5]+1]===v,'math correct '+q[0]);}
  }
}
initialize('{}','Test');
for(const l of names){
  level=l;let seen=new Set();
  for(let r=0;r<10;r++){
    start();
    for(const q of qs){assertTest(!seen.has(q[0]),'repeated question');seen.add(q[0]);}
    good=r===0?10:8;points=good*award[l];
    finish();showRoundResult();
  }
  assertTest(seen.size===100,'100 unique in 10 rounds');
  assertTest(state.levels[l].round===10,'ends at round 10');
  assertTest($('continueBtn').style.display==='none','no round 11');
  assertTest($('trophy').style.display==='none','no trophy for 8/10');
}
assertTest(state.cups===3,'one trophy per perfect round only');
assertTest(state.completed===30,'30 finished rounds');
const copy=JSON.stringify(state);
initialize(copy,'Test');
assertTest(state.completed===30&&state.cups===3,'reload restores records');
`,context);
console.log('PASS: 300 questions; 75 math answers; 30 rounds; no repeats within each level; trophy gate; round 10 limit; saved-state restore.');
