const { contextBridge, ipcRenderer } = require('electron')
contextBridge.exposeInMainWorld('disco', {
  search: q => ipcRenderer.invoke('search', q),
  image: u => ipcRenderer.invoke('image', u),
})
