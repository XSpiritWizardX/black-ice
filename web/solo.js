let soloActive=false, run, profile, lastTime, debt, muted=false
const panel=$('panel'), tracks=new Audio()
tracks.loop=true
tracks.volume=.36
let song=''
function music(name) {
  if(song!==name) {
    tracks.src='/audio/music/'+name+'.wav'
    song=name
  }
  if(!muted && tracks.paused) tracks.play().catch(()=>{})
}
function sound(name) {
  if(!muted) new Audio('/audio/sfx/'+name+'.wav').play().catch(()=>{})
}
document.addEventListener('pointerdown',()=>music(song||'midnight_on_the_mountain'),{once:true})
$('sound').onclick=()=>{
  muted=!muted
  $('sound').textContent=muted?'Sound off':'Sound on'
  if(muted) tracks.pause()
  else music(song)
}
const upgrades=[
  ['Ski speed','+12% turning speed',5],['Deep freeze','-6% monster speed',8],
  ['Heavy snow','+1 projectile damage',12],['Rapid fire','-1 frame between shots',7],
  ['Coin magnet','+16 px pickup range',4],['Extra health','+1 starting and maximum life',40],
  ['Triple shot','',12],['Ice darts','+2 projectile speed',5],
  ['Snow bombs','+20 px splash radius',10],['Frost armor','+0.5s protection after hits',6]
]
const maxUpgradeRank=10
const upgradePrice=(i,rank)=>Math.round(upgrades[i][2]*1.5**rank)
const coinRadius=rank=>72+16*rank
const enemyLimit=level=>9+2*level
const enemyInterval=level=>Math.max(12,42-3*level)
const killReward=boss=>boss?8:1
const tripleSpread=(rank,volley)=>{
  if(!rank) return 0
  const first=volley%Math.max(1,6-rank)===0?1:0
  const second=rank>5&&volley%(11-rank)===0?1:0
  return first+second
}
function upgradeEffect(i,rank,starter){
  if(i!==6) return upgrades[i][1]
  const next=Math.min(maxUpgradeRank,rank+1)
  if(next<=5){
    const interval=6-next
    return (starter==='scatter'?'Extra 2 shards every ':'3-way volley every ')+(interval===1?'shot':interval+' shots')
  }
  const interval=11-next
  return '+2 shards each shot; +2 every '+(interval===1?'shot':interval+' shots')
}
let shopPage=-1, adAttempt=null, preview
const starters={snow:{name:'SNOWBALL',detail:'Balanced range',color:WHITE},scatter:{name:'ICE SCATTERGUN',detail:'3 short-range shards',color:'#8ee6ff'}}
const bounds={scores:[70,48,330,39],starterSnow:[70,474,280,46],starterScatter:[370,474,280,46],multi:[70,530,580,43],solo:[70,581,280,46],
  shop:[370,581,280,46],reward:[70,636,580,48]}
for(const [id,rect] of Object.entries(bounds)) place($(id),rect)
const profiles=new Map()
const profilePrefix=window.blackIceAdsTestMode?'ice.test.':'ice.'
try {
  for(const p of JSON.parse(localStorage.getItem(profilePrefix+'profiles')||'[]')) profiles.set(p.name,p)
  $('nick').value=localStorage.getItem(profilePrefix+'name')||''
} catch {}
function selectPlayer(){
  const name=$('nick').value.trim()||'Player'
  if(!/^[A-Za-z0-9 _-]{1,16}$/.test(name)){
    $('notice').textContent='Use letters, numbers, spaces, underscores or dashes.'
    return false
  }
  profile=profiles.get(name)||{name,best:0,coins:0,levels:Array(10).fill(0)}
  // Preserve legacy ranks and fill missing/invalid values without resetting saves.
  profile.levels=upgrades.map((_,i)=>Math.max(0,Math.min(maxUpgradeRank,Math.trunc(Number(profile.levels?.[i])||0))))
  if(!Object.hasOwn(starters,profile.starter)) profile.starter='snow'
  updateStarterButtons()
  $('reward').disabled=!!profile.bonus
  return true
}
function updateStarterButtons(){
  $('starterSnow').setAttribute?.('aria-pressed',String(profile.starter==='snow'))
  $('starterScatter').setAttribute?.('aria-pressed',String(profile.starter==='scatter'))
}
function chooseStarter(name){
  if(soloActive||token||adAttempt||!Object.hasOwn(starters,name)) return
  profile.starter=name
  updateStarterButtons()
  save()
  drawTitle()
}
$('starterSnow').onclick=()=>chooseStarter('snow')
$('starterScatter').onclick=()=>chooseStarter('scatter')
function save(){
  profiles.set(profile.name,profile)
  try {
    localStorage.setItem(profilePrefix+'profiles',JSON.stringify([...profiles.values()]))
    localStorage.setItem(profilePrefix+'name',profile.name)
  } catch { $('notice').textContent='Browser storage unavailable. Saves last this session.' }
}

function back(){
  if(adAttempt?.phase==='showing'||adAttempt?.phase==='starting') return
  if(adAttempt) clearTimeout(adAttempt.timer)
  adAttempt=null
  shopPage=-1
  panel.hidden=$('options').hidden=$('lobby').hidden=true
  $('home').hidden=false
  $('notice').textContent=''
  if(!selectPlayer()) $('nick').value=profile.name
  drawTitle()
}
function options(online){
  if(adAttempt) return
  $('home').hidden=true
  $('options').hidden=false
  $('online').hidden=!online
  $('profiles').hidden=online
  $('profiles').replaceChildren()
  if(online) return
  const title=document.createElement('h2')
  title.textContent='Leaderboard by best distance'
  $('profiles').append(title)
  for(const p of [...profiles.values()].sort((a,b)=>b.best-a.best)){
    const b=document.createElement('button')
    b.textContent=p.name+'    '+p.best+' m    '+p.coins+' coins'
    b.onclick=()=>{ $('nick').value=p.name;selectPlayer();save();back() }
    $('profiles').append(b)
  }
}
$('close').onclick=()=>{if(selectPlayer()){save();back()}}
$('multi').onclick=()=>options(true)
$('scores').onclick=()=>options(false)
function panelButton(rect,text,action,disabled=false){
  const b=document.createElement('button')
  place(b,rect)
  b.textContent=text
  b.onclick=action
  b.disabled=disabled
  panel.append(b)
  return b
}
function openShop(page){
  if(adAttempt) return
  shopPage=page
  $('home').hidden=true
  panel.hidden=false
  panel.replaceChildren()
  for(let i=page*5;i<page*5+5;i++){
    const rank=profile.levels[i],price=upgradePrice(i,rank)
    panelButton([484,166+i%5*88,156,54],upgrades[i][0],()=>{
      if(profile.levels[i]!==rank||rank>=maxUpgradeRank||profile.coins<price) return
      profile.coins-=price
      profile.levels[i]++
      save()
      sound('checkpoint')
      openShop(page)
    },rank>=maxUpgradeRank||price>profile.coins)
  }
  panelButton([65,634,270,50],'Back',back)
  panelButton([385,634,270,50],'Change page',()=>openShop(1-page))
  drawTitle()
}
$('shop').onclick=()=>openShop(0)
// Rewarded placements are optional. Capture the player and guard callbacks
// against repeat clicks, cancellation, stale placements and duplicate delivery.
$('reward').onclick=()=>{
  if(profile.bonus||adAttempt||soloActive||token) return
  if(!googleAds.available()){
    $('notice').textContent=({
      'not-configured':'Ads not configured on this server.',
      'blocked':'Google ad script did not load. Try without an ad blocker.',
      'loading':'Google ads are loading. Try again shortly.'
    })[googleAds.status()]||'Ads unavailable. Try again shortly.'
    return
  }
  const attempt={player:profile,phase:'waiting',viewed:false,resumeMusic:false}
  adAttempt=attempt
  $('home').hidden=true
  panel.hidden=false
  panel.replaceChildren()
  const active=()=>adAttempt===attempt
  const finish=(message)=>{
    if(!active()) return
    clearTimeout(attempt.timer)
    adAttempt=null
    if(attempt.resumeMusic&&!muted) music(song)
    back()
    $('notice').textContent=message
    if(attempt.viewed) sound('checkpoint')
  }
  const unavailable=()=>finish('Google did not respond to the ad request. Try again later.')
  const waiting=()=>{clearTimeout(attempt.timer);attempt.timer=setTimeout(unavailable,10000)}
  panelButton([220,634,280,50],'Cancel',back)
  drawTitle()
  waiting()
  const requested=googleAds.request({
    type:'reward',name:'double-damage-next-run',
    beforeReward:showAd=>{
      if(!active()||attempt.phase!=='waiting') return
      clearTimeout(attempt.timer)
      attempt.phase='prompt'
      panel.replaceChildren()
      panelButton([100,550,520,50],'Watch ad for 2x damage',()=>{
        if(!active()||attempt.phase!=='prompt') return
        attempt.phase='starting'
        panel.replaceChildren()
        drawTitle()
        waiting()
        try { showAd() } catch { unavailable() }
      })
      panelButton([220,634,280,50],'Cancel',back)
      drawTitle()
    },
    beforeAd:()=>{
      if(!active()||attempt.phase!=='starting') return
      clearTimeout(attempt.timer)
      attempt.phase='showing'
      attempt.resumeMusic=!tracks.paused
      tracks.pause()
      clearControls()
      drawTitle()
    },
    adViewed:()=>{
      if(!active()||attempt.phase!=='showing'||attempt.viewed) return
      attempt.viewed=true
      attempt.player.bonus=true
      save()
    },
    adDismissed:()=>{},
    // adBreakDone is also called on no-fill and failure, not only after ads.
    adBreakDone:info=>finish(attempt.viewed?'Double damage is ready for your next solo run.'
      :({
        dismissed:'Ad skipped. No reward earned.',
        notReady:'Google ads are still initializing. Try again shortly.',
        noAdPreloaded:'Google has no ad ready right now. Try again later.',
        frequencyCapped:'Ad frequency limit reached. Try again later.',
        timeout:'Google ad request timed out. Try again later.',
        ignored:'Ad offer expired. Try again.',
        error:'Google could not show this ad. Try again later.'
      })[info?.breakStatus]||'Google did not provide an ad for this placement.')
  })
  if(!requested) unavailable()
}
function drawTitle(){
  if(!preview||token) return
  withTitle(()=>{
    scene(preview)
    box(0,0,720,760,'#060b1dd6')
    lights(24); lights(718)
    if(window.blackIceAdsTestMode) label('GOOGLE TEST ADS  /  SEPARATE SAVE',360,701,15,GOLD)
    const main=shopPage<0&&!adAttempt
    label('COINS  '+profile.coins,main?525:360,74,21,GOLD)
    if(adAttempt){
      label('REWARDED AD',360,144,23,MINT)
      picture('skier',360,254,120)
      label('DOUBLE DAMAGE',360,384,45,GOLD)
      label('Watch a full ad to unlock for your next run',360,426,17)
      if(adAttempt.phase==='prompt'){
        drawButton([100,550,520,50],'WATCH AD  /  2x DAMAGE',MINT)
        drawButton([220,634,280,50],'CANCEL',GOLD)
      } else {
        label(adAttempt.phase==='waiting'?'Checking for an ad...':'Advertisement',360,550,22)
        if(adAttempt.phase==='waiting') drawButton([220,634,280,50],'CANCEL',GOLD)
      }
    } else if(shopPage>=0){
      label('SOLO UPGRADES   '+(shopPage+1)+'/2',360,129,31)
      upgrades.forEach(([name,effect,cost],i)=>{
        if(Math.floor(i/5)!==shopPage) return
        const y=166+(i%5)*88,rank=profile.levels[i],price=upgradePrice(i,rank)
        box(60,y-10,600,74,INK,7)
        label(name+'   '+rank+'/'+maxUpgradeRank,257,y+18,21)
        effect=upgradeEffect(i,rank,profile.starter)
        label(effect,257,y+46,16,MINT)
        drawButton([484,y,156,54],rank>=maxUpgradeRank?'MAX':price+' coins',rank>=maxUpgradeRank?MINT:profile.coins>=price?GOLD:'#808080')
      })
      drawButton([65,634,270,50],'BACK  /  ESC',MINT)
      drawButton([385,634,270,50],shopPage?'< CORE UPGRADES':'HEALTH + WEAPONS >',GOLD)
    } else {
      drawButton(bounds.scores,'Leaderboard / '+profile.name,MINT)
      picture('mountain_devourer',360,178,180)
      picture('demon-deer',210,213,98)
      picture(enemies[2],510,213,108)
      label('BLACK ICE',364,329,81,RED)
      label('BLACK ICE',360,324,81)
      label('A   C O R R U P T E D   C H R I S T M A S',360,359,17,GOLD)
      label(touchUI?'Drag the left stick to carve':'A / D or arrows to carve    P to pause',360,407,17)
      label(touchUI?'Aim with the right stick or touch a target':'Aim with the mouse and hold to throw',360,436,17)
      label('STARTING WEAPON  /  SELECT FOR SOLO',360,459,14,GOLD)
      for(const [name,id] of [['snow','starterSnow'],['scatter','starterScatter']]){
        const [x,y,w,h]=bounds[id],selected=profile.starter===name
        box(x,y,w,h,selected?MINT:'#1c334b',7)
        if(!selected) box(x+2,y+2,w-4,h-4,INK,6)
        label((selected?'✓  ':'')+starters[name].name,x+w/2,y+18,16,selected?INK:starters[name].color)
        label(starters[name].detail,x+w/2,y+35,13,selected?INK:'#b3cadc')
      }
      drawButton(bounds.multi,'MULTIPLAYER   /   HOST OR JOIN',WHITE)
      drawButton(bounds.solo,touchUI?'SOLO':'SPACE  /  SOLO',RED,WHITE)
      drawButton(bounds.shop,'UPGRADE SHOP',GOLD)
      drawButton(bounds.reward,profile.bonus?'READY  /  2x damage next run':'WATCH AD  /  2x damage next run',MINT)
    }
  })
}
const enemies=['demon-deer','yeti-handdrawn','Forsaken Snowman Pixel Sprite-4',
  'Creeping Pixel Horror Crawler-5','Red-Eyed Pixel Shadow Monster-3','Frostbound Wendigo Sprite-2',
  'Pixel Art Horned Yeti Sprite-1','Pixel Ice Golem with Purple Crystals-6','mountain_devourer']
const hazards=['snow_pine','cursed_tree','corrupted_boulder','dead_tree','crimson_crystals',
  'bloody_stump','bloodstained_rocks','bloody_log'].map(n=>'assets/'+n)
const art=new Map()
function picture(name,px,py,w,h=w){
  const img=art.get(name)
  if(img?.naturalWidth) g.drawImage(img,Math.trunc(px)-Math.floor(w/2),Math.trunc(py)-Math.floor(h/2),w,h)
}
const rand=n=>Math.floor(Math.random()*n)
const weaponFrames=600
const stormWarning=120, stormLength=210
const firstWhiteoutMeter=10_001, whiteoutInterval=2_500
const snowDensity=meters=>95+Math.floor(Math.min(1600,meters)*.13)
function stepWeather(r){
  if(r.stormClock>0){
    if(--r.stormClock===0) r.nextStorm+=whiteoutInterval
  } else if(Math.floor(r.scroll/10)>=r.nextStorm) r.stormClock=stormWarning+stormLength
}
function stormStrength(r){
  const t=r.stormClock??0
  if(t<=0||t>stormLength) return 0
  return Math.min(1,(stormLength-t)/35,t/35)
}
const weaponPickup={lance:'PIERCING ICE',frost:'FROST BURST'}
const stageCount=11, stageGate=i=>10_000+2_500*i, stageBonus=i=>100+50*i
const bossRoster=[['Mountain Devourer',8],['Frostbound Wendigo',5],['Glacial Golem',7],['Corrupted Yeti',6]]
const bossCount=i=>Math.min(4,1+Math.floor(i/3))
const attacks=['ICE SHARDS','DEVOURER CHARGE','FALLING ICE']
const arenaY=305, bossY=195
const weaponColor={lance:'#77ffd3',frost:'#b7d7ff',scatter:'#8ee6ff'}
const scatterLifetime=15
const kindColor=kind=>weaponColor[kind]||WHITE
function equipWeapon(r,name){
  r.weapon=name
  r.weaponTime=weaponFrames
  sound('checkpoint')
}
function row(y,n){
  for(let block=-5;block<=5;block++){
    const lane=rand(5),hazardKind=rand(2)?2:4
    for(let i=0;i<5;i++){
      const kind=(i+5-lane)%5
      const name=block===0&&kind===3&&n%6===0?(n%12===6?'lance':'frost'):kind===0?(n%6===0?'gift':n%2===0?'ramp':null):
        kind===1?'coin':kind===hazardKind?(rand(8)===0?'Corrupted Snow-Capped Deadwood Sprite':hazards[rand(hazards.length)]):kind!==3&&rand(2)===0?'coin':null
      if(name) run.course.push({name,x:block*720+50+i*144+rand(45),y})
    }
  }
}
function spawn(type){
  const edge=rand(4),boss=type===8
  run.foes.push({type,boss,x:boss?360:edge<2?edge*800-40:70+rand(580),
    y:boss?0:edge<2?110+rand(470):edge===2?-40:800,
    hp:boss?12+3*(run.stage||0):(type>=6?3:type===0||type===3?1:2)+Math.floor((run.stage||0)/3),age:0,hit:0})
  if(boss){run.warning=105;sound('boss_appearance')}
  if(type===5) sound('wendigo_screech')
}
let frameId
function startSolo(){
  if(adAttempt) return
  cancelAnimationFrame(frameId)
  if(!selectPlayer()) return
  run={camera:0,warning:0,trail:[],flakes:[],lives:3+profile.levels[5],scroll:0,t:0,kills:0,drift:0,next:200,boss:5000,
    boost:0,shield:0,cool:0,volleys:0,starter:profile.starter,weapon:null,weaponTime:0,stormClock:0,nextStorm:firstWhiteoutMeter,stage:0,clearTicks:0,encounter:null,won:false,course:[],foes:[],shots:[],double:profile.bonus}
  profile.bonus=false
  save()
  row(555,1); row(755,2); spawn(0); spawn(3)
  clearControls()
  originX=360
  originY=305
  $('pause').hidden=false
  soloActive=true
  $('menu').hidden=true
  ice.hidden=false
  keys.clear()
  fire=false
  debt=0
  lastTime=performance.now()
  music('carol_of_the_frozen_shadows')
  frameId=requestAnimationFrame(frame)
}
$('solo').onclick=startSolo
function exitSolo(){
  save()
  clearControls()
  preview=run
  soloActive=false
  keys.clear()
  fire=false
  ice.hidden=true
  $('menu').hidden=false
  music('midnight_on_the_mountain')
  back()
}
function soloKey(e){
  if(e.repeat) return
  const key=e.key.toLowerCase()
  if(key==='m'&&(run.paused||!run.lives||run.won)) return exitSolo()
  if((key==='enter'||key===' ')&&(!run.lives||run.won)) return startSolo()
  if((key==='p'||key==='escape')&&run.lives&&!run.won){
    clearControls()
    run.paused=!run.paused
    if(run.paused){ tracks.pause(); save() }
    else music(song)
  }
  keys.add(key)
}
window.addEventListener('blur',()=>{
  if(soloActive && run.lives&&!run.won){run.paused=true;tracks.pause();save()}
})
window.addEventListener('pagehide',()=>{if(soloActive) save()})
function hurt(effect,amount=1){
  if(run.shield||run.boost) return
  burst(run.encounter?.px??360,305,RED)
  run.shield=85+30*profile.levels[9]
  run.lives=Math.max(0,run.lives-amount)
  if(run.lives===0){
    save()
    music('no_escape_from_the_mountain')
    sound('game_over')
  } else sound(effect)
}
const distance=(a,b={x:360,y:305})=>Math.hypot(a.x-b.x,a.y-b.y)
const canHit=(f,b)=>f.hp>0&&f.y>48&&f.y<760&&f.x>0&&f.x<720&&distance(f,b)<(f.boss?46:26)
function damageSolo(r,f,damage){
  if(f.hp<=0) return
  f.hit=6
  f.hp=Math.max(0,f.hp-damage)
  if(f.hp===0){
    r.kills++
    profile.coins+=killReward(f.boss)
    save()
    sound(f.boss?'checkpoint':'ice_crack')
  }
}
function frostBurst(r,b,damage){
  b.age=100
  for(const f of r.foes){
    if(f.hp<=0||distance(f,b)>95) continue
    f.frozen=120
    damageSolo(r,f,damage+1)
  }
  burst(b.x,b.y,weaponColor.frost)
}
function stepSoloShots(r,L,px=360,py=305){
  if(fire&&!r.cool){
    const kind=r.weapon||(r.starter==='scatter'?'scatter':null),scatter=r.starter==='scatter'
    const triple=tripleSpread(L[6],r.volleys++)
    const spread=scatter?1+triple:triple
    for(let j=-spread;j<=spread;j++){
      const angle=Math.atan2(y-py,x-px)+j*(scatter?.30:.24)
      const v=(scatter?19:14)+(kind==='lance'?10:0)+2*L[7]
      r.shots.push({x:px,y:py,vx:v*Math.cos(angle),vy:v*Math.sin(angle),age:0,kind,scatter,hits:kind==='lance'?new Set():null})
    }
    r.cool=Math.max(1,(scatter?(r.boost?10-Math.floor(L[3]/2):20-L[3]):r.boost?5-Math.floor(L[3]/2):11-L[3]))
  }
  for(const b of r.shots){
    b.x+=b.vx; b.y+=b.vy
    const hit=r.foes.find(f=>canHit(f,b))
    const damage=(1+L[2])*(r.double?2:1)
    if(b.kind==='lance'){
      for(const f of r.foes){
        if(!canHit(f,b)||b.hits.has(f)) continue
        b.hits.add(f)
        damageSolo(r,f,damage+1)
        burst(f.x,f.y,weaponColor.lance)
        if(b.hits.size===3){b.age=100;break}
      }
      continue
    }
    if(b.kind==='frost'){
      if(hit||b.age>=(b.scatter?scatterLifetime-1:24)) frostBurst(r,b,damage)
      continue
    }
    if(!hit) continue
    b.age=100
    for(const f of r.foes){
      if(f.hp<=0||(f!==hit&&distance(hit,f)>=20*L[8])) continue
      damageSolo(r,f,f===hit?damage:Math.max(1,Math.floor(damage/2)))
    }
    burst(hit.x,hit.y,hit.hp<=0?RED:kindColor(b.kind))
  }
  r.shots=r.shots.filter(b=>++b.age<=(b.scatter||b.kind==='scatter'?scatterLifetime:65))
}

// Campaign arenas stop the slope entirely. Every boss stays in the arena,
// telegraphs its next move, and cycles through three distinct attacks.
function beginCampaign(r){
  const i=r.stage,n=bossCount(i)
  r.course=[];r.foes=[];r.shots=[];r.trail=[];r.flakes=[]
  r.boost=r.warning=r.stormClock=0
  r.nextStorm=stageGate(i)+1
  r.drift=0
  r.encounter={px:360,bolts:[],tick:0,period:Math.max(124,180-i*5),damage:2+Math.floor(i/4)}
  originX=360;updateAim()
  for(let j=0;j<n;j++){
    const [name,type]=bossRoster[(i+j)%bossRoster.length],anchor=720*(j+1)/(n+1)
    const hp=140+45*i
    r.foes.push({name,type,boss:true,elite:true,x:anchor,y:bossY,anchor,hp,maxHp:hp,age:0,hit:0,
      attack:(i+j)%3,clock:-45-j*24,lock:360})
  }
  // Always give the first arena the same easy-to-learn opening sequence.
  sound('boss_appearance');music('the_devourer_awakens');save()
}
function strikeLanes(f){
  return [f.lock,f.lock-130,f.lock+130].filter(lane=>lane>=38&&lane<=682)
}
function clearCampaign(r,L){
  const i=r.stage,bonus=stageBonus(i)
  r.stage++;r.encounter=null;r.shots=[];r.foes=[];r.course=[];r.flakes=[]
  r.clearBonus=bonus;r.clearTicks=150;r.won=r.stage===stageCount
  r.lives=Math.min(3+L[5],r.lives+2);r.shield=120;r.drift=0
  profile.coins+=bonus
  r.next=r.scroll+200;r.boss=r.scroll+5000
  originX=360;updateAim()
  save();sound('checkpoint')
  music(r.won?'midnight_on_the_mountain':'corrupted_christmas')
}
function stepCampaign(r,L){
  const a=r.encounter
  r.t++;a.tick++
  for(const prop of ['shield','cool']) if(r[prop]) r[prop]--
  if(r.weaponTime>0&&--r.weaponTime===0) r.weapon=null
  r.drift=.68*r.drift+2.6*(1+.12*L[0])*(down('d','arrowright')-down('a','arrowleft'))
  a.px=Math.max(38,Math.min(682,a.px+r.drift))
  originX=a.px;updateAim()
  for(const p of r.flakes){p.x+=p.vx;p.y+=p.vy;p.vy+=.16}
  r.flakes=r.flakes.filter(p=>++p.age<=17)
  stepSoloShots(r,L,a.px,arenaY)
  r.foes=r.foes.filter(f=>f.hp>0)
  if(!r.foes.length){clearCampaign(r,L);return}
  for(const f of r.foes){
    f.age++;if(f.hit) f.hit--;if(f.frozen>0) f.frozen--
    const t=++f.clock
    if(t===1) f.lock=a.px
    // Advance only along fixed, bounded attack paths; never drift offscreen.
    if(f.attack===1&&t>=45&&t<85){
      const p=t<60?(t-45)/15:t<68?1:1-(t-68)/17
      f.x=f.anchor+(Math.max(55,Math.min(665,f.lock))-f.anchor)*p
      f.y=bossY+(arenaY-bossY)*p
      if(t>=53&&t<=73&&Math.hypot(f.x-a.px,f.y-arenaY)<43) hurt('player_hit',a.damage+1)
    } else { f.x=f.anchor;f.y=bossY }
    if(f.attack===0&&t===45){
      const angle=Math.atan2(arenaY-f.y,f.lock-f.x),speed=(4.5+r.stage*.35)*(1-.035*L[1])
      for(let j=-2-Math.floor(r.stage/5);j<=2+Math.floor(r.stage/5);j++){
        const theta=angle+j*.21
        a.bolts.push({x:f.x,y:f.y,vx:Math.cos(theta)*speed,vy:Math.sin(theta)*speed})
      }
    }
    if(f.attack===2&&t===50){
      for(const lane of strikeLanes(f)){
        burst(lane,arenaY,weaponColor.frost)
        if(Math.abs(a.px-lane)<38) hurt('player_hit',a.damage)
      }
    }
    if(t>=a.period){f.clock=0;f.attack=(f.attack+1)%3}
    if(!r.lives) return
  }
  for(const b of a.bolts){
    b.x+=b.vx;b.y+=b.vy
    if(Math.hypot(b.x-a.px,b.y-arenaY)<23){hurt('player_hit',a.damage);b.y=800}
  }
  a.bolts=a.bolts.filter(b=>b.x>0&&b.x<720&&b.y>95&&b.y<760)
}
function stepSolo(){
  const r=run,L=profile.levels,level=Math.min(8,Math.floor(r.scroll/3000))+Math.min(4,Math.floor(r.stage/2))
  if(r.won||!r.lives) return
  if(r.clearTicks>0){
    if(--r.clearTicks===0){row(555,1);row(755,2);spawn(0);spawn(3)}
    return
  }
  if(r.encounter){stepCampaign(r,L);return}
  const speed=4+Math.floor(level/3)+(r.boost?4:0)
  if(r.stage<stageCount&&r.scroll+speed>=stageGate(r.stage)*10){
    r.scroll=stageGate(r.stage)*10;profile.best=Math.max(profile.best,r.scroll/10);beginCampaign(r);return
  }
  r.t++
  r.scroll+=speed
  stepWeather(r)
  profile.best=Math.max(profile.best,Math.floor(r.scroll/10))
  for(const prop of ['shield','boost','cool','warning']) if(r[prop]) r[prop]--
  if(r.weaponTime>0&&--r.weaponTime===0) r.weapon=null
  r.drift=.68*r.drift+2.1*(1+.12*L[0])*(down('d','arrowright')-down('a','arrowleft'))
  r.camera+=r.drift
  for(const p of r.trail) p.y-=speed
  r.trail=r.trail.filter(p=>p.y>=40)
  for(const p of r.flakes){p.x+=p.vx;p.y+=p.vy;p.vy+=.16}
  r.flakes=r.flakes.filter(p=>++p.age<=17)
  for(const list of [r.course,r.foes,r.shots,r.flakes,r.trail]) for(const item of list) item.x-=r.drift
  r.trail.push({x:360,y:289})
  if(r.scroll>=r.next){ row(800,r.next/200+2); r.next+=200 }
  for(const item of r.course){
    item.y-=speed
    if(item.name==='coin'){
      if(distance(item)>=coinRadius(L[4])) continue
      profile.coins++
      save()
      sound('pickup')
    } else {
      if(Math.abs(item.x-360)>=28||Math.abs(item.y-305)>=24) continue
      if(weaponPickup[item.name]) equipWeapon(r,item.name)
      else if(item.name==='gift'){
        r.lives=Math.min(3+L[5],r.lives+1)
        r.shield=110
        sound('pickup')
      } else if(item.name==='ramp'){r.boost=95;sound('speed_boost')}
      else hurt('crash')
    }
    burst(item.x,item.y,item.name==='coin'?GOLD:WHITE)
    item.y=-100
    if(!r.lives) return
  }
  r.course=r.course.filter(o=>o.y>0)
  if(r.scroll>=r.boss){spawn(8);r.boss+=5000}
  r.foes=r.foes.filter(f=>f.boss||Math.abs(f.x-360)<720)
  if(!r.foes.length||(!(r.t%enemyInterval(level))&&r.foes.length<enemyLimit(level))) spawn(rand(Math.min(8,4+level)))
  stepSoloShots(r,L)
  for(const f of r.foes){
    if(f.hp<=0) continue
    const phase=++f.age%115,slow=1-.06*L[1],d=Math.max(1,distance(f))
    if(f.boss&&Math.abs(f.x-360)>360) f.x+=Math.sign(360-f.x)*6
    const chill=f.frozen>0?.45:1
    if(f.frozen>0) f.frozen--
    if(f.hit) f.hit--
    else if(phase<78){
      const v=((f.boss?1.35:2.05)+level*.14)*slow*chill/d
      f.x+=(360-f.x)*v; f.y+=(305-f.y)*v
    } else if(phase===78){
      f.vx=(360-f.x)*8*slow/d; f.vy=(305-f.y)*8*slow/d
    } else if(phase>=98){f.x+=f.vx*chill;f.y+=f.vy*chill}
    if(distance(f)<(f.boss?45:27)){
      hurt('player_hit')
      if(!r.lives) return
      if(r.boost&&!f.boss) damageSolo(r,f,f.hp)
      f.y+=f.y<305?-130:130
      f.age=0
    }
  }
  r.foes=r.foes.filter(f=>f.hp>0)
  music(r.foes.some(f=>f.boss)?'the_devourer_awakens':r.scroll>=5000?'corrupted_christmas':'carol_of_the_frozen_shadows')
}

const scenery=['blood_trail','antler_skull','skeletal_remains','cracked_bloody_ice',
  'blood_pool','broken_snowman','cursed_banner','cursed_signpost','bloodstained_fence',
  'bloody_flag','snow_rocks','ski_tracks'].map(n=>'assets/'+n)
const mod=(v,n)=>(v%n+n)%n
function burst(x,y,color){
  for(let i=0;i<14;i++) run.flakes.push({x,y,color,vx:Math.random()*8-4,vy:Math.random()*8-4,age:0})
}
function scene(r){
  g.imageSmoothingEnabled=false
  if(r.encounter){
    gradient(0,760,'#101b35','#567388')
    for(let i=0;i<8;i++){box(0,120+i*85,720,1,'#90b6d333');box(i*96,95,1,665,'#90b6d322')}
    box(0,95,12,665,'#77d3ed66');box(708,95,12,665,'#77d3ed66')
    box(0,arenaY+26,720,2,'#a7d7ef44')
  } else {
  gradient(0,760,'#35373f','#b8b9bd')
  for(let i=0;i<240;i++){
    const x=mod(i*317-Math.round(r.camera),820)-50,y=mod(i*113-r.scroll,860)-50
    if(i<12) picture(scenery[i*7%12],x,y,42)
    else {
      const color=i%3?'#ffffff55':'#14141832'
      box(x,y,3+i%14,2,color)
      if(i%7===0) box(x+6,y-3,19,3,color)
    }
  }
  }
  for(const p of r.trail) for(const dx of [-9,9]) box(Math.trunc(p.x)+dx,p.y,3,10,'#f5f5f59b')
  for(const o of r.course){
    const x=Math.trunc(o.x),y=o.y
    if(x<-40||x>760) continue
    if(weaponPickup[o.name]){
      oval(x,y,20,20,INK)
      oval(x,y,17,17,weaponColor[o.name],3)
      label(o.name==='lance'?'L':'F',x,y+6,17,weaponColor[o.name])
    } else if(o.name==='coin'){
      oval(x,y,14,14,INK);oval(x,y,12,12,GOLD)
      oval(x,y,9,9,'#b8680e',1);box(x-2,y-6,4,12,'#b8680e')
    } else if(o.name==='gift'){
      box(x-19,y-17,38,36,INK);box(x-16,y-14,32,30,RED)
      box(x-3,y-14,6,30,GOLD);box(x-16,y-5,32,6,GOLD)
      for(const dx of [-6,6]) oval(x+dx,y-19,6,5,GOLD,1)
    } else {
      const ramp=o.name==='ramp'
      oval(x,y+20,26,5.5,ramp?MINT:RED)
      picture(o.name,x,y,ramp?46:64)
    }
  }
  if(r.encounter){
    for(const f of r.foes){
      const t=f.clock
      if(t<1||t>65) continue
      if(f.attack===1) box(f.lock-31,110,62,arenaY-70,t<45?'#ff426349':'#ff42638c')
      if(f.attack===2) for(const lane of strikeLanes(f)){
        oval(lane,arenaY,38,23,t<50?'#ffb65c55':'#c6f3ff99')
        oval(lane,arenaY,38,23,GOLD,2)
      }
      if(f.attack===0&&t<45){
        g.beginPath();g.moveTo(f.x,f.y);g.lineTo(f.lock,arenaY)
        g.strokeStyle='#87dfff99';g.lineWidth=2;g.stroke()
      }
    }
    for(const b of r.encounter.bolts){
      oval(b.x,b.y,11,11,RED);oval(b.x,b.y,7,7,'#bceaff')
    }
  }
  for(const f of r.foes){
    const x=Math.trunc(f.x),y=Math.trunc(f.y),size=f.boss?106:64
    if(!f.elite&&f.age%115>=78&&f.age%115<98){
      g.beginPath();g.moveTo(x,y);g.lineTo(x+17*f.vx,y+17*f.vy)
      g.strokeStyle=RED;g.lineWidth=3;g.stroke()
      label('!',x,y-size/2,24,RED)
    }
    oval(x,y+24,24,5.5,'#2e102e4b')
    picture(enemies[f.type],x+f.hit%2*4,y+Math.trunc(3*Math.sin(f.age*.3)),size)
    if(f.frozen>0) oval(x,y,Math.round(size*.48),Math.round(size*.48),weaponColor.frost,2)
    if(f.elite){
      box(x-49,y+size/2,98,9,INK,3)
      box(x-47,y+size/2+2,94*f.hp/f.maxHp,5,RED,2)
      label(f.name,x,y-60,12,GOLD)
      if(f.clock>0&&f.clock<66) label(attacks[f.attack],x,y+size/2+22,12,f.attack===0?'#bceaff':GOLD)
    } else if(f.hp>1||f.boss) for(let i=0;i<f.hp;i++) box(x-f.hp*3+i*6,y+size/2,5,5,RED)
  }
  const px=r.encounter?.px??360
  if(r.shield||r.boost) oval(px,305,31,31,r.boost?MINT:GOLD,3)
  g.save();g.translate(px,305);g.rotate(r.drift*.034)
  picture('skier',0,0,32,46)
  g.restore()
  for(const b of r.shots){
    if(b.kind==='scatter'||b.scatter){
      g.save();g.translate(b.x,b.y);g.rotate(Math.atan2(b.vy,b.vx))
      if(b.kind==='frost') g.scale(1.55,1.55)
      else if(b.kind==='lance') g.scale(1.35,.85)
      g.beginPath();g.moveTo(11,0);g.lineTo(-6,-5);g.lineTo(-10,0);g.lineTo(-6,5);g.closePath()
      g.fillStyle=weaponColor[b.kind]||weaponColor.scatter;g.fill();g.strokeStyle=INK;g.lineWidth=1.5;g.stroke()
      box(-5,-1,12,2,WHITE);g.restore()
    } else if(b.kind==='lance'){
      g.save();g.translate(b.x,b.y);g.rotate(Math.atan2(b.vy,b.vx))
      box(-13,-3,24,6,weaponColor.lance,3);g.restore()
    } else {const size=b.kind==='frost'?15:8;oval(b.x,b.y,size,size,INK);oval(b.x,b.y,size-2,size-2,weaponColor[b.kind]||WHITE)}
  }
  for(const p of r.flakes) box(Math.trunc(p.x),Math.trunc(p.y),5,5,p.color)
  const storm=stormStrength(r)
  if(storm>0) {
    const shade=g.createRadialGradient(360,305,70,360,305,215)
    shade.addColorStop(0,'rgba(9,16,31,0)')
    shade.addColorStop(1,'rgba(9,16,31,'+(storm*.91)+')')
    box(0,0,720,760,shade)
  }
  const count=r.encounter?28:snowDensity(Math.floor(r.scroll/10))+Math.floor(180*storm)
  const wind=Math.floor(r.t/3)+Math.floor(90*storm)
  for(let i=0;i<count;i++){
    const size=2+i%3+(i>=95?Math.floor(storm*2):0)
    box(mod(i*173+wind,720),mod(i*121-r.t*(2+i%4),760),size,size,i<95?WHITE:'#e3efffd0')
  }
  if(r.lives===1) gradient(610,760,'#aa002000','#aa002096')
}
const menuRect=[220,475,280,48]
function renderSolo(){
  const r=run,meters=Math.floor(r.scroll/10)
  scene(r)
  box(0,0,720,53,INK)
  label('LIFE '+r.lives+'/'+(3+profile.levels[5]),78,34,19,r.lives===1?'pink':GOLD)
  label(meters+' m',252,34,21)
  label('KILLS '+r.kills,423,34,18,MINT)
  label('BEST '+profile.best+' m',612,34,17)
  box(12,60,158,32,INK,5)
  label('COINS '+profile.coins,91,82,16,GOLD)
  box(234,60,252,32,INK,5)
  if(r.weapon) label((r.starter==='scatter'?'SCATTER':'SNOWBALL')+' + '+(r.weapon==='lance'?'PIERCE':'FROST')+' '+Math.ceil(r.weaponTime/60)+'s',360,82,15,weaponColor[r.weapon])
  else label(starters[r.starter||'snow'].name,360,82,16,starters[r.starter||'snow'].color)
  if(r.double){box(550,60,158,32,INK,5);label('2x DAMAGE',629,82,16,MINT)}
  if(r.encounter){
    box(150,98,420,34,INK,5)
    label('BOSS ARENA '+(r.stage+1)+' / '+stageCount+'   •   '+r.foes.length+' REMAIN',360,121,18,GOLD)
  } else if(r.stormClock>0){
    box(218,98,284,34,INK,5)
    label(r.stormClock>stormLength?'WHITEOUT IN '+Math.ceil((r.stormClock-stormLength)/60)+'s':'WHITEOUT',360,121,18,
      r.stormClock>stormLength?GOLD:'#c8dcff')
  }
  if(!r.encounter&&!r.clearTicks&&!r.won){
    box(170,660,380,34,INK,5)
    label('STAGE '+(r.stage+1)+'/'+stageCount+'  •  BOSS AT '+stageGate(r.stage)+' m',360,682,16,GOLD)
  }
  if(r.warning||r.boost||r.shield){
    box(177,704,366,38,INK)
    label(r.warning?'THE DEVOURER HAS AWOKEN':r.boost?'RAPID FIRE  /  INVINCIBLE':'SHIELDED',360,730,19,r.warning?'pink':MINT)
  }
  if(r.clearTicks>0&&!r.won){
    box(65,240,590,245,'#080c1dee',10)
    label('STAGE '+r.stage+' CLEARED!',360,310,42,MINT)
    label('+'+r.clearBonus+' COINS   /   UP TO +2 LIFE',360,360,22,GOLD)
    label('Next boss at '+stageGate(r.stage)+' meters',360,407,20)
  }
  const action=!r.lives||r.won?'Retry':r.paused?'Resume':'Pause'
  if($('pause').textContent!==action) $('pause').textContent=action
  if(!r.lives||r.paused||r.won){
    box(0,210,720,340,'#080c1dde')
    lights(216)
    label(r.won?'MOUNTAIN CONQUERED':r.lives?'PAUSED':'SILENT NIGHT',360,327,r.won?36:50)
    label(meters+' m    /    '+r.kills+' kills',360,382,22,GOLD)
    if(r.won) label('11/11 STAGES  •  +'+r.clearBonus+' COINS',360,410,19,MINT)
    drawButton(menuRect,touchUI?'MAIN MENU':'M  /  MAIN MENU',GOLD)
    label(touchUI?'Tap '+action:r.lives&&!r.won?'P to resume':'SPACE to retry',360,449,22,MINT)
  }
}
function frame(now){
  if(!soloActive) return
  debt+=Math.min(100,now-lastTime)
  lastTime=now
  while(debt>=1000/60){
    if(run.lives&&!run.paused&&!run.won) stepSolo()
    debt-=1000/60
  }
  renderSolo()
  frameId=requestAnimationFrame(frame)
}

selectPlayer()
run={camera:0,t:0,scroll:0,drift:0,course:[],foes:[],trail:[],flakes:[],shots:[]}
row(555,1);row(755,2);spawn(0)
preview=run
drawTitle()
for(const name of ['mountain_devourer',enemies[0],enemies[2],'skier',...enemies,...hazards,...scenery,'ramp','Corrupted Snow-Capped Deadwood Sprite']){
  if(art.has(name)) continue
  const img=new Image()
  art.set(name,img)
  img.onload=()=>{if(!soloActive&&!token) drawTitle()}
  img.src='/images/'+name+'.png'
}
if($('code').value) options(true)
