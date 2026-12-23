const $ = id => document.getElementById(id)
const ice=$('ice'),keys=new Set()
let g=ice.getContext('2d')
// Same 720 x 760 drawing coordinates and palette as Main and Arena.
const INK='#0e1426',RED='#b61333',GOLD='#ffd363',MINT='#77ffd3',WHITE='#fff'
const colors=['#27ccff','#ff5c84']
const titleContext=$('title').getContext('2d')
function box(x,y,w,h,color,r=0){
  g.fillStyle=color
  if(!r) return g.fillRect(x,y,w,h)
  g.beginPath()
  g.roundRect(x,y,w,h,r)
  g.fill()
}
function oval(x,y,rx,ry,color,width=0){
  g.beginPath()
  g.ellipse(x,y,rx,ry,0,0,Math.PI*2)
  if(width){g.strokeStyle=color;g.lineWidth=width;g.stroke()}
  else {g.fillStyle=color;g.fill()}
}
function label(text,x,y,size,color=WHITE){
  g.font='bold '+size+'px monospace'
  // Java's monospaced font advances by a whole number of pixels.
  g.letterSpacing='0px'
  const advance=g.measureText('M').width
  g.letterSpacing=(Math.round(advance)-advance)+'px'
  g.textAlign='center'
  g.fillStyle=color
  g.fillText(text,x,y)
}
function gradient(from,to,top,bottom){
  const fill=g.createLinearGradient(0,from,0,to)
  fill.addColorStop(0,top)
  fill.addColorStop(1,bottom)
  box(0,from,720,to-from,fill)
}
function lights(y){
  for(let i=0;i<36;i++){
    const h=y+Math.trunc(9*Math.sin(i*.53))
    box(i*20,h,21,3,INK)
    box(i*20+7,h+2,7,10,[GOLD,MINT,'#ff4257'][i%3],3)
  }
}
function drawButton([x,y,w,h],text,bg,fg=INK){
  box(x,y,w,h,bg,7)
  label(text,x+w/2,y+h/2+6,17,fg)
}
// Overlay native buttons for focus, pointer and keyboard input.
function place(element,[x,y,w,h]){
  element.className='hit'
  Object.assign(element.style,{left:x/7.2+'%',top:y/7.6+'%',width:w/7.2+'%',height:h/7.6+'%'})
}
function withTitle(paint){
  const previous=g
  g=titleContext
  try { paint() } finally {g=previous}
}
let token, me, room, seq=0, fire=false, x=360, y=380, playing=false
$('code').value = location.hash.slice(1,9)
const post = (body,url='/command') => fetch(url,{method:'POST',headers:{'X-Game':'1'},body,keepalive:body.startsWith('leave,')})
const send = async body => (await post(body)).text()

function leave(message='') {
  if(token) send('leave,'+token).catch(()=>{})
  if(token) music("midnight_on_the_mountain")
  token=null
  clearControls()
  playing=false
  keys.clear()
  $('home').hidden=$('menu').hidden=false
  $('lobby').hidden=ice.hidden=true
  if(!soloActive) back()
  $('notice').textContent=message
}

async function enter(create) {
  if(!selectPlayer()) return
  const name=profile.name

  $('create').disabled=$('join').disabled=true
  $('notice').textContent='Connecting...'
  try {
    const reply=await send(create?'new,'+name+','+$('mode').selectedIndex:
      'join,'+name+','+$('code').value.trim().toLowerCase())
    const [status,key,code,id]=reply.split(',')
    if(status!=='ok') return leave(reply)
    token=key
    room=code
    me=Number(id)
    $('options').hidden=true
    $('home').hidden=true
    $('lobby').hidden=false
    $('start').hidden=me!==0
    $('start').disabled=true
    $('notice').textContent=''
    place($('start'),[194,583,332,52])
    place($('copy'),[215,102,290,42])
    place($('leave'),[210,712,300,46])
    withTitle(()=>{ box(0,0,720,760,INK);label('Connecting...',360,365,23,GOLD) })
    stream(key)
  } catch { leave('Unable to connect.') }
  finally { $('create').disabled=$('join').disabled=false }
}
$('create').onclick=()=>enter(true)
$('join').onclick=()=>enter(false)
$('leave').onclick=()=>leave()
$('copy').onclick=async()=>{
  try {
    await navigator.clipboard.writeText(location.origin+'/#'+room)
    $('notice').textContent='Invite copied'
  } catch { $('notice').textContent='Share the room code above.' }
}
$('start').onclick=()=>send('start,'+token).catch(()=>leave('Connection lost'))
window.onpagehide=()=>leave()
window.onblur=clearControls
window.addEventListener('resize',clearControls)
window.onkeydown=e=>{
  if(soloActive){
    if(e.key===' ') e.preventDefault()
    return soloKey(e)
  }
  if(!token){
    if(e.key==='Escape') back()
    if(e.key===' '&&!e.repeat&&!$('home').hidden&&!['BUTTON','A','INPUT','SELECT','TEXTAREA'].includes(e.target.tagName)){
      e.preventDefault()
      startSolo()
    }
    return
  }
  if(e.key==='Enter'&&me===0&&!playing) $('start').click()
  if(e.key==='Escape') return leave()
  if(playing) keys.add(e.key.toLowerCase())
}
// Google publishes the actual consent message through Privacy & messaging.
// When its API is unavailable, the link follows its real data-policy URL.
const privacyChoices=$('privacyChoices')
if(privacyChoices) privacyChoices.onclick=e=>{
  const fc=window.googlefc
  if(typeof fc?.showRevocationMessage!=='function'||typeof fc.callbackQueue?.push!=='function') return
  try {
    fc.callbackQueue.push(()=>fc.showRevocationMessage())
    e.preventDefault()
  } catch { /* Keep the ordinary policy link usable. */ }
}
window.onkeyup=e=>keys.delete(e.key.toLowerCase())
const touchUI=window.matchMedia?.('(any-pointer:coarse)').matches
let moveId=null, aimId=null, targetId=null, mx=0, my=0, ax=0, ay=1
let originX=360, originY=305
function clearControls(){
  keys.clear()
  moveId=aimId=targetId=null
  mx=my=0
  fire=false
  for(const id of ['move','aim']){
    const knob=$(id).firstElementChild
    if(knob) knob.style.transform=''
  }
}
function updateAim(){
  if(aimId===null) return
  x=Math.round(originX+ax*500)
  y=Math.round(originY+ay*500)
}
function bindStick(id){
  const stick=$(id), move=id==='move'
  const owner=()=>move?moveId:aimId
  stick.onpointerdown=e=>{
    if(owner()!==null || (!move && targetId!==null)) return
    e.preventDefault()
    stick.setPointerCapture(e.pointerId)
    if(move) moveId=e.pointerId
    else { aimId=e.pointerId; fire=true }
    stick.onpointermove(e)
  }
  stick.onpointermove=e=>{
    if(owner()!==e.pointerId) return
    const rect=stick.getBoundingClientRect()
    const dx=e.clientX-rect.left-rect.width/2
    const dy=e.clientY-rect.top-rect.height/2
    const radius=rect.width*.29
    const length=Math.hypot(dx,dy)
    const ratio=radius/Math.max(radius,length)
    stick.firstElementChild.style.transform='translate('+dx*ratio+'px,'+dy*ratio+'px)'
    if(move){
      const threshold=Math.max(6,length*.38)
      mx=Math.abs(dx)>threshold?Math.sign(dx):0
      my=Math.abs(dy)>threshold?Math.sign(dy):0
    } else {
      if(length>5){ ax=dx/length; ay=dy/length }
      updateAim()
    }
  }
  stick.onlostpointercapture=stick.onpointercancel=stick.onpointerup=e=>{
    if(owner()!==e.pointerId) return
    if(move){ moveId=null; mx=my=0 }
    else { aimId=null; fire=false }
    stick.firstElementChild.style.transform=''
  }
}
bindStick('move')
bindStick('aim')
$('quit').onclick=()=>soloActive?exitSolo():leave()
$('pause').onclick=()=>soloKey({key:run.lives&&!run.won?'p':'enter'})
ice.onpointermove=e=>{
  if(e.pointerId!==targetId) return
  const rect=ice.getBoundingClientRect()
  x=Math.round((e.clientX-rect.left)*720/rect.width)
  y=Math.round((e.clientY-rect.top)*760/rect.height)
}
ice.onpointerdown=e=>{
  if(e.button!==0 || aimId!==null || targetId!==null) return
  if(soloActive&&(run.paused||!run.lives||run.won)){
    const rect=ice.getBoundingClientRect()
    const px=(e.clientX-rect.left)*720/rect.width,py=(e.clientY-rect.top)*760/rect.height
    if(px>=220&&px<=500&&py>=475&&py<=523) exitSolo()
    return
  }
  ice.setPointerCapture(e.pointerId)
  targetId=e.pointerId
  ice.onpointermove(e)
  fire=true
}
ice.onlostpointercapture=ice.onpointerup=ice.onpointercancel=e=>{
  if(targetId===e.pointerId){ targetId=null; fire=false }
}
const down=(a,b)=>Number(keys.has(a)||keys.has(b)||
  (a==='d'&&mx>0)||(a==='a'&&mx<0)||(a==='w'&&my<0)||(a==='s'&&my>0))
let last='', sent=0
setInterval(()=>{
  if(!token) return
  const input=[down('d','arrowright')-down('a','arrowleft'),
    down('s','arrowdown')-down('w','arrowup'),x,y,+fire].join(',')
  if(input===last && performance.now()-sent<(playing?220:3000)) return
  last=input
  sent=performance.now()
  send('input,'+token+','+(++seq)+','+input).catch(()=>{})
},40)

// Frames are length-prefixed Arena.World snapshots in network byte order.
async function stream(key) {
  try {
    const res=await post(key,'/stream')
    if(!res.ok) throw Error()
    const reader=res.body.getReader()
    let rest=new Uint8Array()
    while(token===key) {
      const {done,value}=await reader.read()
      if(done || token!==key) break
      const bytes=new Uint8Array(rest.length+value.length)
      bytes.set(rest)
      bytes.set(value,rest.length)
      rest=bytes
      while(rest.length>=2) {
        const end=2+rest[0]*256+rest[1]
        if(rest.length<end) break
        draw(new DataView(rest.buffer,rest.byteOffset+2,end-2))
        rest=rest.subarray(end)
      }
    }
    await reader.cancel()
  } catch(e) { console.warn(e) }
  if(token===key) leave('Connection lost or host left.')
}

function draw(data) {
  let i=0
  const byte=()=>data.getUint8(i++)
  const short=()=>byte()*256+byte()
  const text=()=>String.fromCharCode(...Array.from({length:short()},byte))
  const body=()=>({x:short(),y:short(),team:byte(),hp:byte(),shield:byte()})
  const mode=byte(), started=byte(), time=short(), result=text()
  const downhill=mode===5, versus=mode>0&&!downhill
  const players=Array.from({length:8},()=>byte()?{name:text(),...body()}:null)
  if(started && !playing) music("corrupted_christmas")
  if(!started) {
    const count=players.filter(Boolean).length,need=versus?mode*2:2
    $('start').disabled=count<need
    withTitle(()=>{
      box(0,0,720,760,INK)
      lights(12)
      label('BLACK ICE   /   '+$('mode').options[mode].text,360,88,30)
      label('Room: '+room+'   /   Copy invite link',360,124,17,GOLD)
      if(versus) label('BLUE                    RED',360,167,16)
      players.forEach((p,i)=>{
        if(p) label((i===me?'> ':'')+(i+1)+'  '+p.name,190+i%2*340,215+Math.floor(i/2)*65,19,colors[p.team])
      })
      label(downhill?'Ski together  /  Share coins and power-ups':versus?'Last team standing or most HP at timeout':'Endless waves  /  Pickups help the team',360,495,20)
      label(touchUI?'Move with left stick   /   Aim and fire with right':'Equal stats   /   WASD or arrows   /   Hold to fire',360,537,16,MINT)
      const status=count<need?'Players: '+count+' / '+(versus?need:'2 minimum'):me?'Waiting for host':touchUI?'START':'START  /  ENTER'
      drawButton([194,583,332,52],status,count>=need&&!me?GOLD:'#c0c0c0')
      label('Host leaving ends the match',360,680,15,'#c0c0c0')
      label(touchUI?'Leave match':'ESC   /   Leave match',360,745,16,GOLD)
    })
    return
  }
  $('pause').hidden=true
  originX=players[me].x
  originY=players[me].y
  updateAim()
  playing=true
  $('menu').hidden=true
  ice.hidden=false
  const shots=Array.from({length:short()},body), monsters=Array.from({length:short()},body)
  // Arena.World appends co-op data only for a running team match.
  let wave=0,countdown=0,pickup,px,py,effect,scroll=0,coins=0,rally=0,course=[]
  const int=()=>{const n=data.getInt32(i);i+=4;return n}
  if(!mode){
    wave=int()
    countdown=short()
    pickup=['','HEAL','SHIELD','RAPID','DOUBLE'][byte()]
    px=short(); py=short(); effect=text()
  } else if(downhill){
    scroll=int(); coins=int(); rally=short(); effect=text()
    course=Array.from({length:short()},body)
  }
  g.imageSmoothingEnabled=false
  box(0,0,720,760,INK)
  lights(12)
  label(touchUI?'Tap Leave to exit':'ESC   /   Leave match',360,745,16,GOLD)
  gradient(65,710,'#424f66','#8797ad')
  for(let i=0;i<52;i++) box(i*173%720,80+((i*127-scroll)%610+610)%610,3,6,'#ffffff5a')
  const self=players[me]
  label(downhill?Math.floor(scroll/10)+' m  /  '+coins+' coins':versus?$('mode').options[mode].text+'   '+time+'s':'Wave '+wave+(wave%5===0?'  BOSS':''),165,51,19,GOLD)
  if(downhill){
    for(const item of course){
      const {x,y,team}=item
      if(team<2){
        oval(x,y+19,23,5,RED)
        picture(team===0?'assets/snow_pine':'assets/corrupted_boulder',x,y,56)
      } else {
        const color=team===2?GOLD:MINT
        oval(x,y,17,17,INK)
        oval(x,y,17,17,color,2)
        label(['','','$','+','S','R','2x','>>'][team],x,y+6,16,color)
      }
    }
    if(rally) label('TEAM CHECKPOINT   /   +3 COINS',360,104,17,GOLD)
  }
  label(self.hp?'P'+(me+1)+'   HP '+self.hp+'/8':'Spectating',530,51,19,colors[self.team])
  if(pickup){
    box(px-38,py-18,76,36,MINT,6)
    box(px-37,py-17,74,34,INK,6)
    label(pickup,px,py+6,16,MINT)
  }
  if(effect) label(effect,350,51,15,MINT)
  for(const b of monsters){
    const boss=b.team===3
    picture(enemies[boss?8:downhill?Math.floor(scroll/1250)%8:(wave-1)%8],b.x,b.y,boss?94:48)
    if(boss) label('HP '+b.hp,b.x,b.y+48,17,GOLD)
  }
  players.forEach((p,id)=>{
    if(!p?.hp) return
    const {x,y}=p
    oval(x,y,21,21,colors[p.team])
    picture('skier',x,y,39)
    if(id===me||p.shield) oval(x,y,24,24,p.shield?WHITE:GOLD,3)
    box(x-19,y-41,38,16,INK)
    label('P'+(id+1),x,y-29,13)
    box(x-16,y+24,p.hp*4,4,colors[p.team])
  })
  for(const b of shots){
    oval(b.x,b.y,8,8,colors[b.team])
    oval(b.x,b.y,5,5,WHITE)
  }
  if(countdown&&!result){
    box(0,330,720,81,INK)
    label('Wave '+wave+(wave%5===0?' / BOSS':'')+' in '+Math.ceil(countdown/60),360,366,25,GOLD)
    label('Survive to bring fallen teammates back',360,394,17,MINT)
  }
  if(result){
    box(0,300,720,145,INK)
    label(result,360,368,37,GOLD)
    label(touchUI?'Tap Leave to exit':'ESC to return to menu',360,410,18)
  }
}
