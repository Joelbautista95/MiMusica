const { contextBridge, ipcRenderer } = require('electron')
contextBridge.exposeInMainWorld('disco', {
  search: q => ipcRenderer.invoke('search', q),
  updateState: () => ipcRenderer.invoke('update-state'),
  checkUpdate: () => ipcRenderer.invoke('update-check'),
  installUpdate: () => ipcRenderer.invoke('update-install'),
  onUpdate: fn => { ipcRenderer.on('update', (_, s) => fn(s)) },
  lyrics: q => ipcRenderer.invoke('lyrics', q),
  image: u => ipcRenderer.invoke('image', u),
})
