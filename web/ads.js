// Google H5 Games Ad Placement API. The server includes Google's tag only
// when a valid WEB_AD_PUB_ID is configured. No fake rewards or fake impressions.
const googleAds=(()=>{
  let ready=false
  if(window.blackIceAdsEnabled){
    window.adsbygoogle=window.adsbygoogle||[]
    window.adBreak=window.adConfig=options=>window.adsbygoogle.push(options)
    window.adConfig({preloadAdBreaks:'on',onReady:()=>{ready=true}})
  }
  return {
    available:()=>ready,
    request(options){
      if(!ready) return false
      try { window.adBreak(options); return true }
      catch { return false }
    }
  }
})()
