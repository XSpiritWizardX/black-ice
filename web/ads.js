// Google H5 Games Ad Placement API. A valid publisher ID is provided
// by the server. Never synthesize impressions or reward events.
const googleAds=(()=>{
  const configured=!!window.blackIceAdsEnabled
  let status=configured?'loading':'not-configured'
  if(configured){
    window.adsbygoogle=window.adsbygoogle||[]
    window.adBreak=window.adConfig=options=>window.adsbygoogle.push(options)
    window.adConfig({preloadAdBreaks:'on',onReady:()=>{
      status='ready'
      console.info('[Black Ice Ads] Google API ready')
    }})
  }
  return {
    tagLoaded(){
      if(status==='loading') status='initializing'
      console.info('[Black Ice Ads] Google tag loaded; SDK status:',status)
    },
    tagFailed(){
      if(status!=='ready') status='blocked'
      console.warn('[Black Ice Ads] Google tag failed to load')
    },
    // onReady may be delayed indefinitely. If the tag loaded, let Google
    // report notReady/noAdPreloaded instead of locking out all placements.
    available:()=>status==='ready'||status==='initializing',
    status:()=>status,
    request(options){
      if(!this.available()) return false
      try {
        window.adBreak({...options,adBreakDone:info=>{
          console.info('[Black Ice Ads] Placement result:',info?.breakStatus||'unknown')
          options.adBreakDone?.(info)
        }})
        return true
      } catch(error){
        console.warn('[Black Ice Ads] Placement failed:',error)
        return false
      }
    }
  }
})()
