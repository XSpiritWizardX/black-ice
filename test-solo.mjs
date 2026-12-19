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
console.log('Solo smoke test passed')
