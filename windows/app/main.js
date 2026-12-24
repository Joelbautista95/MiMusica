// Disco para Windows: abre el reproductor en su propia ventana.
const { app, BrowserWindow, ipcMain, Menu, net } = require('electron')
const path = require('path')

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

async function get(url) {
  const r = await net.fetch(url, { signal: AbortSignal.timeout(12000) })
  if (!r.ok) throw new Error('HTTP ' + r.status)
  return r
}
// Solo se envía el texto de búsqueda.
ipcMain.handle('search', async (_, q) => {
  const u = new URL('https://itunes.apple.com/search')
  u.search = new URLSearchParams({ term: String(q).slice(0, 150), media: 'music', entity: 'song', limit: '15', country: 'MX' })
  return (await (await get(u.href)).json()).results
})
ipcMain.handle('image', async (_, url) => {
  const u = new URL(String(url))
  if (u.protocol !== 'https:' || !u.hostname.endsWith('.mzstatic.com')) throw new Error('Dirección no permitida')
  return (await get(u.href)).arrayBuffer()
})

Menu.setApplicationMenu(null)
app.whenReady().then(open)
app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus() } })
app.on('window-all-closed', () => app.quit())
