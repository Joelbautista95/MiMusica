// Disco para Windows: abre el reproductor en su propia ventana.
const { app, BrowserWindow, ipcMain, Menu, net, utilityProcess } = require('electron')
const path = require('path')
const { autoUpdater } = require('electron-updater')

if (!app.requestSingleInstanceLock()) app.quit()
app.commandLine.appendSwitch('autoplay-policy', 'no-user-gesture-required')

let win
function open() {
  win = new BrowserWindow({
    width: 1280, height: 820, minWidth: 380, minHeight: 600,
    title: 'Disco', backgroundColor: '#111111', autoHideMenuBar: true, show: false,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true, nodeIntegration: false, backgroundThrottling: false },
  })
  win.once('ready-to-show', () => win.show())
  // La ventana solo muestra Disco: no abre otras páginas.
  win.webContents.on('will-navigate', e => e.preventDefault())
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }))
  win.loadFile(path.join(__dirname, 'index.html'))
}

async function get(url, headers) {
  const r = await net.fetch(url, { headers, signal: AbortSignal.timeout(12000) })
  if (!r.ok) throw new Error('HTTP ' + r.status)
  return r
}
// Solo se envía el texto de búsqueda.
ipcMain.handle('search', async (_, q) => {
  const u = new URL('https://itunes.apple.com/search')
  u.search = new URLSearchParams({ term: String(q).slice(0, 150), media: 'music', entity: 'song', limit: '15', country: 'MX' })
  return (await (await get(u.href)).json()).results
})
// Letras de LRCLIB, un catálogo abierto y gratuito.
ipcMain.handle('lyrics', async (_, q) => {
  const u = new URL('https://lrclib.net/api/search')
  u.search = new URLSearchParams({ q: String(q).slice(0, 150) })
  return (await get(u.href, { 'User-Agent': 'Disco/' + app.getVersion() + ' (https://github.com/Joelbautista95/MiMusica)' })).json()
})
// Sincronizar la letra: un proceso aparte escucha la canción, para que la ventana no se trabe.
let ear = null
const deaf = () => { const e = ear; ear = null; if (e) e.kill() }
ipcMain.handle('align-stop', deaf)
// Para escribir la letra se usa el modelo grande, si la computadora tiene memoria suficiente.
ipcMain.handle('align', (_, { audio, lang, write }) => {
  deaf()
  const e = ear = utilityProcess.fork(path.join(__dirname, 'escucha.mjs'), [], { serviceName: 'Disco: escuchar la letra' })
  const send = m => { if (ear !== e) return; if (win && !win.isDestroyed()) win.webContents.send('align', m); if (m.s === 'done' || m.s === 'error') deaf() }
  e.on('message', send)
  e.on('exit', c => send({ s: 'error', m: 'Se cerró solo (' + c + ')' }))
  e.postMessage({ audio, lang, big: !!write && require('os').totalmem() > 7e9, cache: path.join(app.getPath('userData'), 'modelos') })
})
ipcMain.handle('image', async (_, url) => {
  const u = new URL(String(url))
  if (u.protocol !== 'https:' || !u.hostname.endsWith('.mzstatic.com')) throw new Error('Dirección no permitida')
  return (await get(u.href)).arrayBuffer()
})

// ---------- Actualizaciones ----------
// Al abrir solo revisa si hay versión nueva; se descarga e instala cuando tocas "Actualizar".
const up = { s: 'idle', v: app.getVersion(), n: '', p: 0 }
const tell = x => { Object.assign(up, x); if (win && !win.isDestroyed()) win.webContents.send('update', { ...up }) }
autoUpdater.autoDownload = false
autoUpdater.autoInstallOnAppQuit = false
autoUpdater.on('update-available', i => tell({ s: 'available', n: i.version }))
autoUpdater.on('update-not-available', () => tell({ s: 'none' }))
autoUpdater.on('download-progress', d => tell({ s: 'downloading', p: d.percent }))
autoUpdater.on('update-downloaded', () => {
  tell({ s: 'ready' })
  // Un momento para que se guarde todo; luego instala sin preguntar y vuelve a abrir Disco.
  setTimeout(() => autoUpdater.quitAndInstall(true, true), 1500)
})
autoUpdater.on('error', e => { console.error(e); tell({ s: 'error' }) })
async function check(quiet) {
  if (!app.isPackaged || ['checking', 'downloading', 'ready'].includes(up.s)) return
  tell({ s: 'checking' })
  try { await autoUpdater.checkForUpdates() } catch { tell({ s: quiet ? 'idle' : 'error' }) }
}
ipcMain.handle('update-state', () => ({ ...up }))
ipcMain.handle('update-check', () => check(false))
ipcMain.handle('update-install', async () => {
  if (up.s !== 'available') return
  tell({ s: 'downloading', p: 0 })
  try { await autoUpdater.downloadUpdate() } catch { tell({ s: 'error' }) }
})

Menu.setApplicationMenu(null)
app.whenReady().then(() => {
  open()
  setTimeout(() => check(true), 4000)
  setInterval(() => { if (up.s !== 'available') check(true) }, 6 * 3600 * 1000)
})
app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus() } })
app.on('window-all-closed', () => app.quit())
