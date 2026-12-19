// Run with Playwright and its Chromium browser installed, against a running Web server.
const { chromium }=require('playwright')
const assert=require('node:assert/strict')
const url=process.argv[2]||'http://127.0.0.1:10000'
async function test(browser){
  const ctx=await browser.newContext({isMobile:true,hasTouch:true,viewport:{width:390,height:844}})
  const page=await ctx.newPage()
  const errors=[]
  page.on('pageerror',e=>errors.push(e.message))
  const session=await ctx.newCDPSession(page)
  const touch=(type,...touchPoints)=>session.send('Input.dispatchTouchEvent',{type,touchPoints})
  async function point(id,dx,dy,pointer){
    const b=await page.locator('#'+id).boundingBox()
    return {x:b.x+b.width*(.5+dx),y:b.y+b.height*(.5+dy),id:pointer}
  }
  await page.goto(url)
  await page.tap('#solo')
  for(const [width,height] of [[390,844],[320,568],[568,320],[844,390],[390,844]]){
    await page.setViewportSize({width,height})
    await page.waitForTimeout(130)
    for(const id of ['ice','move','aim','quit','pause']){
      const b=await page.locator('#'+id).boundingBox()
      assert(b&&b.x>=-1&&b.y>=-1&&b.y+b.height<=height+1&&b.x+b.width<=width+1,id+JSON.stringify(b))
    }
  }
  const left=await point('move',-.3,0,1),right=await point('aim',.3,0,2)
  await touch('touchStart',left,right)
  await page.waitForTimeout(120)
  assert(await page.evaluate(()=>fire&&run.drift<0&&x>360))
  await touch('touchEnd')
  await page.waitForTimeout(50)
  assert(await page.evaluate(()=>!fire&&!mx))
  await touch('touchStart',await point('move',.3,-.3,1))
  await page.waitForFunction(()=>run.drift>0&&run.dy<0)
  await touch('touchEnd')
  await page.evaluate(()=>{
    const paint=g.fillText.bind(g)
    window.slopeLabels=new Set()
    g.fillText=(text,...args)=>{window.slopeLabels.add(text);paint(text,...args)}
    run.t=run.turnAt-turnWarning-1
  })
  await page.waitForFunction(()=>run.heading===0&&run.pending>0&&[...slopeLabels].some(s=>s.startsWith('TURN ')))
  const announced=await page.evaluate(()=>run.pending)
  await page.evaluate(()=>run.t=run.turnAt-1)
  await page.waitForFunction(h=>run.heading===h&&run.pending===-1&&[...slopeLabels].some(s=>s==='SLOPE '+slopes[h][3]+' '+slopes[h][2]),announced)
  await page.tap('#pause')
  await page.waitForFunction(()=>run.paused)
  await page.tap('#pause')
  await page.waitForFunction(()=>!run.paused)
  await page.evaluate(()=>run.lives=0)
  await page.waitForFunction(()=>$('pause').textContent==='Retry')
  await page.tap('#pause')
  await page.waitForFunction(()=>run.lives>0)
  await page.tap('#quit')
  console.log('Solo phone controls and portrait/landscape layouts passed')
  const guest=await ctx.newPage()
  await page.tap('#multi')
  await page.selectOption('#mode',{index:0})
  await page.evaluate(()=>{
    const paint=g.fillText.bind(g)
    window.waveLabels=new Set()
    g.fillText=(text,...args)=>{window.waveLabels.add(text);paint(text,...args)}
  })
  await page.tap('#create')
  await page.waitForFunction(()=>!!room)
  await guest.goto(url+'/#'+await page.evaluate(()=>room))
  await guest.tap('#join')
  await page.tap('#start')
  await guest.waitForSelector('#ice',{state:'visible'})
  await page.waitForSelector('#ice',{state:'visible'})
  await page.waitForFunction(()=>waveLabels.has('Wave 1') &&
    ['HEAL','DOUBLE','SHIELD','RAPID'].some(name=>waveLabels.has(name)))
  const before=await page.evaluate(()=>originX)
  await touch('touchStart',await point('move',.3,-.3,1),await point('aim',0,-.3,2))
  await page.waitForFunction(v=>originX>v&&originY<320&&fire&&y<originY,before)
  await touch('touchEnd')
  await page.tap('#quit')
  await guest.waitForSelector('#home',{state:'visible'})
  assert.deepEqual(errors,[])
  console.log('Two-player phone match passed')
}
chromium.launch().then(async browser=>{try{await test(browser)}finally{await browser.close()}})
