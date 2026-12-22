// Only Black Ice's first-party local saves; never touch other storage or cookies.
const keys=['ice.profiles','ice.name','ice.test.profiles','ice.test.name']
const status=document.getElementById('dataStatus')
document.getElementById('exportData').onclick=()=>{
  try{
    const saves={}
    for(const key of keys){
      const value=localStorage.getItem(key)
      if(value!==null) saves[key]=value
    }
    const url=URL.createObjectURL(new Blob([JSON.stringify(saves,null,2)],{type:'application/json'}))
    const link=document.createElement('a')
    link.href=url
    link.download='black-ice-local-saves.json'
    link.click()
    setTimeout(()=>URL.revokeObjectURL(url),1000)
    status.textContent='Your local save export is ready. Keep it private if it contains personal information.'
  }catch{status.textContent='Browser storage is unavailable. No data was exported.'}
}
document.getElementById('deleteData').onclick=()=>{
  if(!window.confirm('Permanently remove all Black Ice profiles, scores, coins, upgrades and pending rewards from this browser, including test saves? This cannot be undone.')) return
  try{
    for(const key of keys) localStorage.removeItem(key)
    status.textContent='Black Ice local game saves have been deleted from this browser.'
  }catch{status.textContent='Could not finish clearing storage. Use your browser’s site-data settings to remove Black Ice saves.'}
}
