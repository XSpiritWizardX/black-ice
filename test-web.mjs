import assert from 'node:assert/strict'
const url='http://127.0.0.1:10000'
const post=(body,path='/command')=>fetch(url+path,{method:'POST',headers:{'X-Game':'1'},body})
const send=async body=>(await post(body)).text()
assert.equal(await (await fetch(url+'/health')).text(),'ok')
assert.match(await (await fetch(url)).text(),/BLACK ICE/)
async function frame(key) {
  const reader=(await post(key,'/stream')).body.getReader()
  let buffer=Buffer.alloc(0)
  return async ()=>{
    while(buffer.length<2 || buffer.length<2+buffer.readUInt16BE()){
      const {done,value}=await reader.read()
      assert(!done)
      buffer=Buffer.concat([buffer,value])
    }
    const n=2+buffer.readUInt16BE()
    const data=buffer.subarray(2,n)
    buffer=buffer.subarray(n)
    return data
  }
}
for(const mode of [1,0,2,3,4]){
  const [,host,room]= (await send('new,A,'+mode)).split(',')
  const [,guest]= (await send('join,B,'+room)).split(',')
  for(let i=2;i<mode*2;i++) assert.match(await send('join,P'+i+','+room),/^ok,/)
  const a=await frame(host), b=await frame(guest)
  await send('start,'+guest)
  assert.equal((await a())[1],0)
  assert.equal((await b())[1],0)
  await send('start,'+host)
  await send('input,'+guest+',1,1,0,300,400,1')
  for(const read of [a,b]){
    let matched=false
    for(let i=0;i<20;i++){
      const data=await read()
      if(data[1] && data.readUInt16BE(21)>90 && data.readUInt16BE(34+11*Math.max(0,mode*2-2))>0){
        matched=true
        break
      }
    }
    assert(matched)
  }
  await send('leave,'+host)
  assert.equal(await send('start,'+guest),'Room closed')
  console.log('Passed mode',mode)
}
