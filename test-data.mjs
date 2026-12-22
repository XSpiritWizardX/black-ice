import assert from 'node:assert/strict'
import fs from 'node:fs'
import vm from 'node:vm'

const initial={
  'ice.profiles':'[{"name":"Tester","best":500}]',
  'ice.name':'Tester',
  'ice.test.profiles':'[]',
  'ice.test.name':'Test',
  'other.app':'unchanged'
}
const storage=new Map(Object.entries(initial))
const dom={dataStatus:{},exportData:{},deleteData:{}}
let allowed=false, clicked=false, payload, unavailable=false
const ctx={
  document:{
    getElementById:id=>dom[id],
    createElement:()=>({click(){clicked=true;assert.equal(this.download,'black-ice-local-saves.json')}})
  },
  localStorage:{
    getItem:key=>{if(unavailable)throw Error('storage');return storage.get(key)??null},
    removeItem:key=>{if(unavailable)throw Error('storage');storage.delete(key)}
  },
  window:{confirm:()=>allowed},
  Blob,
  URL:{createObjectURL:blob=>{payload=blob;return 'blob:test'},revokeObjectURL:()=>{}},
  setTimeout:fn=>fn()
}
vm.runInNewContext(fs.readFileSync('web/data-controls.js','utf8'),ctx)
dom.exportData.onclick()
assert(clicked)
const exported=JSON.parse(await payload.text())
assert.deepEqual(exported,Object.fromEntries(Object.entries(initial).filter(([key])=>key.startsWith('ice.'))))
assert.deepEqual(Object.fromEntries(storage),initial)
dom.deleteData.onclick()
assert.deepEqual(Object.fromEntries(storage),initial)
allowed=true
dom.deleteData.onclick()
assert.deepEqual(Object.fromEntries(storage),{'other.app':'unchanged'})
assert.match(dom.dataStatus.textContent,/deleted/)
unavailable=true
dom.exportData.onclick()
assert.match(dom.dataStatus.textContent,/unavailable/)
dom.deleteData.onclick()
assert.match(dom.dataStatus.textContent,/Could not finish/)
console.log('Local data export, confirmed deletion, isolation and failure checks passed')
