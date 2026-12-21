(() => {
  const {mode, client} = window.blackIceAdConfig || {}
  if (!['test', 'live'].includes(mode) || !/^ca-pub-\d{16}$/.test(client || '')) return

  let ready = false
  window.blackIceAds = {
    get ready() { return ready },
    reward(callbacks) {
      if (!ready) return false
      return queue({ ...callbacks, type: 'reward', name: 'solo-double-damage' })
    },
  }
  window.adsbygoogle = window.adsbygoogle || []
  function queue(options) {
    try { window.adsbygoogle.push(options); return true }
    catch { return false }
  }

  const sdk = document.createElement('script')
  sdk.async = true
  sdk.crossOrigin = 'anonymous'
  sdk.src = 'https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client=' + client
  sdk.setAttribute('data-ad-client', client)
  if (mode === 'test') sdk.setAttribute('data-adbreak-test', 'on')
  sdk.onerror = () => { ready = false }
  if (queue({
    preloadAd: 'on',
    sound: 'off', // Ad experience starts muted. The game audio is paused separately.
    onReady: () => {
      ready = true
      window.dispatchEvent(new Event('blackice-ads-ready'))
    },
  })) document.head.append(sdk)
})()
