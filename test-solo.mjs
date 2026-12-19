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
// Exercise warning stability, eight headings with no repeat, and the difficulty floor.
execute('startSolo()')
assert.equal(execute('run.heading'),0)
assert.equal(execute('run.pending'),-1)
for(let i=0;i<8;i++){
  const options=JSON.parse(execute(`JSON.stringify(Array.from({length:7},(_,roll)=>nextHeading(${i},roll)))`))
  assert.equal(new Set(options).size,7)
  assert(!options.includes(i))
}
execute('run.t=run.turnAt-turnWarning-1;stepSolo()')
const announced=execute('run.pending')
assert.notEqual(announced,0)
assert.equal(execute('run.heading'),0)
execute('stepSolo();renderSolo()')
assert.equal(execute('run.pending'),announced)
execute('run.t=run.turnAt-1;stepSolo()')
assert.equal(execute('run.heading'),announced)
assert.equal(execute('run.pending'),-1)
assert(execute('turnInterval(100)>turnInterval(800) && turnInterval(999999)===420'))
for(let i=0;i<8;i++){
  execute(`startSolo();run.heading=${i};stepSolo()`)
  assert(execute('Math.abs(run.camera-4*slopes[run.heading][0])<1e-9'))
  assert(execute('Math.abs(run.cameraY-4*slopes[run.heading][1])<1e-9'))
}
execute('startSolo();keys.add("w");keys.add("d");stepSolo()')
assert(execute('run.camera>0 && run.cameraY<4'))
assert(execute('Math.abs(run.drift+run.dy)<1e-9'))
execute('startSolo();mx=-1;my=1;stepSolo()')
assert(execute('run.camera<0 && run.cameraY>4'))
execute('startSolo();run.t=run.turnAt-turnWarning-1;soloKey({key:"p"});frame(lastTime+20)')
assert.equal(execute('run.pending'),-1)
console.log('Solo smoke test and eight-direction slope checks passed')
