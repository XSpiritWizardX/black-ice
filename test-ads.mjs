import assert from 'node:assert/strict'
import fs from 'node:fs'
import vm from 'node:vm'

const source=fs.readFileSync('web/ads.js','utf8')
function setup(config) {
  const scripts=[],events=[]
  const window={blackIceAdConfig:config,dispatchEvent:e=>events.push(e.type)}
  const document={head:{append:s=>scripts.push(s)},createElement:()=>({
    attrs:{},setAttribute(k,v){this.attrs[k]=v}
  })}
  vm.runInNewContext(source,{window,document,Event:class { constructor(type){this.type=type} }})
  return {scripts,events,window}
}
const client='ca-pub-1234567890123456'
assert.equal(setup({mode:'off',client}).scripts.length,0)
assert.equal(setup({mode:'live',client:'invalid'}).scripts.length,0)
for(const mode of ['test','live']){
  const {scripts,events,window}=setup({mode,client})
  assert.equal(scripts.length,1)
  assert.equal(scripts[0].attrs['data-adbreak-test'],mode==='test'?'on':undefined)
  assert(new URL(scripts[0].src).searchParams.get('client')===client)
  assert.equal(window.blackIceAds.reward({}),false)
  assert.equal(window.adsbygoogle[0].preloadAdBreaks,'on')
  assert(!('preloadAd' in window.adsbygoogle[0]))
  window.adsbygoogle[0].onReady()
  assert.deepEqual(events,['blackice-ads-ready'])
  assert.equal(window.blackIceAds.reward({}),true)
  assert.equal(window.adsbygoogle[1].type,'reward')
  scripts[0].onerror()
  assert.equal(window.blackIceAds.ready,false)
}
console.log('Google ads configuration and SDK readiness checks passed')
