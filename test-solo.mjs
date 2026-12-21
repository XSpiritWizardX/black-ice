import vm from 'node:vm'
import fs from 'node:fs'
import assert from 'node:assert/strict'
const nodes={}, storage=new Map()
const canvas=new Proxy({},{get:()=>()=>({width:10,addColorStop(){}})})
const noop=()=>{}
const el=id=>nodes[id]??={value:'',style:{},getContext:()=>canvas,replaceChildren(){this.items=[]},append(b){this.items.push(b)}}
const ctx=vm.createContext({
  document:{getElementById:el,addEventListener:noop,createElement:()=>({style:{}})},
  window:{addEventListener:noop},location:{hash:''},performance,
  Audio:class {play(){return Promise.resolve()} pause(){}}, Image:class {},
  setInterval:noop, requestAnimationFrame:noop,cancelAnimationFrame:noop,
  setTimeout:()=>1,clearTimeout:noop,
  localStorage:{getItem:k=>storage.get(k),setItem:(k,v)=>storage.set(k,v)}
})
const execute=s=>vm.runInContext(s,ctx)
for(const path of ['web/game.js','web/solo.js']) execute(fs.readFileSync(path,'utf8'))
el('solo').onclick()
execute('run.course=[{name:"coin",x:360,y:309}]; stepSolo(); renderSolo()')
assert.equal(execute('profile.coins'),1)
execute('profile.coins=10;exitSolo()')
el('shop').onclick()
el('panel').items[0].onclick()
assert.equal(JSON.parse(storage.get('ice.profiles'))[0].levels[0],1)
execute('startSolo(); fire=true; for(let i=0;i<1500;i++){run.shield=10;stepSolo()} renderSolo()')
assert(execute('run.scroll>=5000'))
execute('soloKey({key:"p"})')
assert(execute('run.paused'))
console.log('Solo smoke test passed')

// Run the real Solo tick with predictable pickup and projectile fixtures.
execute('startSolo(); row(600,6); row(800,12)')
assert(execute('run.course.filter(o=>o.name==="lance").length===1 && run.course.filter(o=>o.name==="frost").length===1'))
execute('run.course=[{name:"lance",x:360,y:309}]; stepSolo()')
assert(execute('run.weapon==="lance" && run.weaponTime===600'))
execute('run.foes=[350,362,373,382].map(x=>({x,y:450,hp:5,age:0,hit:0})); run.shots=[{x:360,y:450,vx:0,vy:0,age:0,kind:"lance",hits:new Set()}]; stepSolo()')
assert.equal(execute('run.foes.map(f=>f.hp).join(",")'),'3,3,3,5')
assert.equal(execute('run.shots.length'),0)
execute('run.foes=[{x:360,y:450,hp:5,age:0,hit:0}];run.shots=[{x:360,y:450,vx:0,vy:0,age:0,kind:"lance",hits:new Set()}];stepSolo();stepSolo()')
assert.equal(execute('run.foes[0].hp'),3)
execute('run.course=[{name:"frost",x:360,y:309}];stepSolo();renderSolo()')
assert(execute('run.weapon==="frost" && run.weaponTime===600'))
execute('run.foes=[360,430,490].map(x=>({x,y:450,hp:5,age:0,hit:0}));run.shots=[{x:360,y:450,vx:0,vy:0,age:0,kind:"frost"}];stepSolo();renderSolo()')
assert.equal(execute('run.foes.map(f=>f.hp).join(",")'),'3,3,5')
assert(execute('run.foes[0].frozen===119 && run.foes[1].frozen===119 && !run.foes[2].frozen'))
execute('run.weaponTime=1;fire=true;run.cool=0;stepSolo()')
assert(execute('run.weapon===null && run.shots[0].kind===null'))
execute('startSolo()')
assert(execute('!run.weapon && run.weaponTime===0'))
execute('run.foes=[{x:430,y:450,hp:5,age:0,hit:0}];run.shots=[{x:360,y:450,vx:0,vy:0,age:24,kind:"frost"}];stepSolo()')
assert(execute('run.foes[0].hp===3 && run.foes[0].frozen===119'))
console.log('Solo temporary weapon checks passed')

execute('startSolo()')
assert(execute('snowDensity(0)===95 && snowDensity(600)>snowDensity(200) && snowDensity(1600)===snowDensity(9999)'))
assert(execute('run.nextStorm===10_001 && run.stormClock===0'))
execute('run.scroll=100_000;stepWeather(run);renderSolo()')
assert.equal(execute('run.stormClock'),0,'No warning at exactly 10,000 m')
execute('run.scroll=run.nextStorm*10-4;stepSolo();renderSolo()')
assert(execute('run.stormClock===stormWarning+stormLength && stormStrength(run)===0'))
execute('soloKey({key:"p"});frame(lastTime+40)')
assert(execute('run.stormClock===stormWarning+stormLength'))
execute('soloKey({key:"p"});for(let i=0;i<stormWarning+40;i++) stepWeather(run);renderSolo()')
assert(execute('run.stormClock===stormLength-40 && stormStrength(run)===1'))
execute('run.stormClock=10;renderSolo()')
assert(execute('stormStrength(run)>0 && stormStrength(run)<1'))
execute('for(let i=0;i<10;i++) stepWeather(run)')
assert(execute('run.stormClock===0 && run.nextStorm===12_501'))
execute('run.scroll=125_000;stepWeather(run)')
assert.equal(execute('run.stormClock'),0)
execute('run.scroll=125_010;stepWeather(run)')
assert.equal(execute('run.stormClock'),330)
execute('startSolo()')
assert(execute('run.scroll===0 && run.stormClock===0'))
console.log('Solo snowfall and whiteout checks passed')

// Simulate Google's documented callbacks; never request a real ad in this suite.
execute('exitSolo()')
assert(el('reward').hidden)
let placement,shows=0
ctx.window.blackIceAds={ready:true,reward(p){placement=p;return true}}
execute('refreshReward()')
assert(!el('reward').hidden)
el('reward').onclick()
let attempt=placement
attempt.adBreakDone({breakStatus:'noAdPreloaded'})
assert(!execute('profile.bonus')&&!el('home').hidden)
assert.match(el('notice').textContent,/No ad available/)

el('reward').onclick()
attempt=placement
attempt.beforeReward(()=>{shows++})
el('panel').items.at(-1).onclick()
attempt.adViewed()
assert.equal(shows,0)
assert(!execute('profile.bonus')&&!el('home').hidden)

el('reward').onclick()
attempt=placement
attempt.beforeReward(()=>{shows++;attempt.beforeAd()})
el('panel').items[0].onclick()
assert.equal(shows,1)
assert(execute("adSession.phase==='playing'"))
execute('startSolo(); back()')
assert(!execute('soloActive')&&el('home').hidden)
attempt.adBreakDone({breakStatus:'dismissed'})
assert(!execute('profile.bonus')&&!el('home').hidden)

el('reward').onclick()
attempt=placement
attempt.beforeReward(()=>attempt.beforeAd())
el('panel').items[0].onclick()
attempt.adViewed()
attempt.adBreakDone({breakStatus:'viewed'})
assert(execute('profile.bonus')&&el('reward').disabled)
assert.equal(JSON.parse(storage.get('ice.profiles'))[0].bonus,true)
execute('startSolo()')
assert(execute('run.double && !profile.bonus'))
execute('startSolo()')
assert(!execute('run.double'))
console.log('Rewarded-ad no-fill, cancel, dismissal, and one-run reward checks passed')
