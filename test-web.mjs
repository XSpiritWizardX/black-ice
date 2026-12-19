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
for(const mode of [1,0,2,3,4,5]){
  const [,host,room]= (await send('new,A,'+mode)).split(',')
  const [,guest]= (await send('join,B,'+room)).split(',')
  const teamSize=mode===0||mode===5?2:mode*2
  for(let i=2;i<teamSize;i++) assert.match(await send('join,P'+i+','+room),/^ok,/)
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
      if(data[1] && data.readUInt16BE(21)>90 && data.readUInt16BE(34+11*Math.max(0,teamSize-2))>0){
        matched=true
        break
      }
    }
    assert(matched)
  }
  if(mode===5) {
    const data=await a()
    let i=4
    const skipText=()=>{const length=data.readUInt16BE(i);i+=2+length}
    skipText()
    for(let seat=0;seat<8;seat++) if(data[i++]) {skipText();i+=7}
    const skipBodies=()=>{const size=data.readUInt16BE(i);i+=2+size*7}
    skipBodies();skipBodies()
    const scroll=data.readInt32BE(i);i+=4
    const coins=data.readInt32BE(i);i+=6
    skipText()
    assert(scroll>0 && coins>=0 && data.readUInt16BE(i)>0)
  }
  await send('leave,'+host)
  assert.equal(await send('start,'+guest),'Room closed')
  console.log('Passed mode',mode)
}
