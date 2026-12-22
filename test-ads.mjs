import vm from 'node:vm'
import fs from 'node:fs'
import assert from 'node:assert/strict'

const nodes={}, storage=new Map(), timers=new Map()
let timerId=0
const noop=()=>{}
const canvas=new Proxy({},{get:()=>()=>({width:10,addColorStop(){}})})
const el=id=>nodes[id]??={value:'',style:{},getContext:()=>canvas,replaceChildren(){this.items=[]},append(b){this.items.push(b)}}
const testMode=process.argv.includes('--test-mode')
const window={blackIceAdsEnabled:true,blackIceAdsTestMode:testMode,addEventListener:noop}
const ctx=vm.createContext({
  document:{getElementById:el,addEventListener:noop,createElement:()=>({style:{}})},
  window,location:{hash:''},performance,
  Audio:class {paused=true;play(){this.paused=false;return Promise.resolve()} pause(){this.paused=true}},
  Image:class {},setTimeout:fn=>{timers.set(++timerId,fn);return timerId},clearTimeout:id=>timers.delete(id),
  setInterval:noop,requestAnimationFrame:noop,cancelAnimationFrame:noop,
  localStorage:{getItem:k=>storage.get(k),setItem:(k,v)=>storage.set(k,v)}
})
const execute=s=>vm.runInContext(s,ctx)
for(const path of ['web/ads.js','web/game.js','web/solo.js']) execute(fs.readFileSync(path,'utf8'))
const reward=()=>el('reward').onclick()
const bonus=()=>Boolean(execute('profile.bonus'))
const unlock=()=>{execute('profile.bonus=false;save();back()')}
reward()
assert.match(el('notice').textContent,/loading/)
assert.equal(bonus(),false)
let placement
window.adBreak=options=>{placement=options}
execute('googleAds.tagFailed()')
reward()
assert.match(el('notice').textContent,/did not load/)
// Recover from a loaded tag with a delayed onReady callback.
window.adsbygoogle[0].onReady()
assert.equal(execute('googleAds.status()'),'ready')

reward()
assert.equal(placement.type,'reward')
assert.equal(bonus(),false)
placement.adBreakDone({breakStatus:'noAdPreloaded'})
assert.equal(bonus(),false)
assert.equal(el('home').hidden,false)

// Cancellation invalidates old callbacks, even if they come in late.
reward()
const cancelled=placement
cancelled.beforeReward(()=>assert.fail('Cancelled reward must not show'))
el('panel').items[1].onclick()
cancelled.beforeAd()
cancelled.adViewed()
cancelled.adBreakDone({breakStatus:'viewed'})
assert.equal(bonus(),false)

// A failed or skipped placement never earns a bonus.
reward()
placement.beforeReward(()=>placement.beforeAd())
el('panel').items[0].onclick()
assert.equal(execute('adAttempt.phase'),'showing')
execute('back();startSolo()')
assert.equal(execute('soloActive'),false)
placement.adDismissed()
placement.adBreakDone({breakStatus:'dismissed'})
assert.equal(bonus(),false)
assert.equal(el('home').hidden,false)

// Only completed adViewed earns, saves and consumes the one-run bonus.
reward()
placement.beforeReward(()=>placement.beforeAd())
el('panel').items[0].onclick()
placement.adViewed()
placement.adViewed()
placement.adBreakDone({breakStatus:'viewed'})
assert.equal(bonus(),true)
assert.equal(JSON.parse(storage.get(testMode?'ice.test.profiles':'ice.profiles'))[0].bonus,true)
assert.equal(storage.has(testMode?'ice.profiles':'ice.test.profiles'),false)
reward()
assert.equal(execute('adAttempt'),null)
execute('startSolo()')
assert.equal(execute('run.double'),true)
assert.equal(bonus(),false)
execute('exitSolo()')
assert.equal(execute('run.double'),true)
execute('startSolo()')
assert.equal(Boolean(execute('run.double')),false)
execute('exitSolo()')
unlock()

// Timeout and SDK failure return to the menu without a reward.
reward()
for(const timer of [...timers.values()]) timer()
assert.equal(execute('adAttempt'),null)
assert.equal(bonus(),false)
window.adBreak=()=>{throw Error('SDK failure')}
reward()
assert.equal(execute('adAttempt'),null)
assert.equal(bonus(),false)
const lateWindow={blackIceAdsEnabled:true}
const late=vm.createContext({window:lateWindow})
vm.runInContext(fs.readFileSync('web/ads.js','utf8'),late)
assert.equal(vm.runInContext('googleAds.available()',late),false)
vm.runInContext('googleAds.tagLoaded()',late)
assert.equal(vm.runInContext('googleAds.available()',late),true)
lateWindow.adBreak=opts=>opts.adBreakDone({breakStatus:'notReady'})
let result
late.result=info=>{result=info}
assert.equal(vm.runInContext("googleAds.request({type:'reward',adBreakDone:result})",late),true)
assert.equal(result.breakStatus,'notReady')
console.log('Rewarded ad lifecycle checks passed',testMode?'(isolated test mode)':'(live mode mock)')
