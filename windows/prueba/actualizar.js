// Simula una actualización real: Disco instalado encuentra una versión nueva, la instala y conserva la música.
const { _electron } = require('playwright-core'), assert = require('assert'), http = require('http'), fs = require('fs'), path = require('path')
const exe = process.argv[2], dir = process.argv[3], sleep = ms => new Promise(r => setTimeout(r, ms))
const start = async () => { const app = await _electron.launch({ executablePath: exe }); const w = await app.firstWindow(); w.setDefaultTimeout(20000); await w.waitForTimeout(2000); return [app, w] }
;(async () => {
  const srv = http.createServer((q, r) => {
    const f = path.join(dir, path.basename(decodeURIComponent(q.url.split('?')[0])))
    if (!fs.existsSync(f)) { r.writeHead(404); return r.end() }
    r.writeHead(200, { 'content-length': fs.statSync(f).size }); fs.createReadStream(f).pipe(r)
  }).listen(8099)
  let [app, w] = await start()
  await w.click('nav [data-k=ajustes]')
  const before = await w.innerText('#upB'), song = await w.innerText('#npT')
  await w.waitForSelector('[data-a=upgo]'); console.log('Aviso:', await w.innerText('[data-a=upgo]'))
  await w.screenshot({ path: 'captura.png' })
  const gone = new Promise(r => app.on('close', r))
  await w.click('[data-a=upgo]'); await gone; console.log('Se cerro para actualizar')
  srv.close()
  await sleep(45000)
  const run = require('child_process').execSync('tasklist').toString().includes('Disco.exe'); console.log('Se volvio a abrir solo:', run)
  require('child_process').spawnSync('taskkill', ['/F', '/IM', 'Disco.exe']); await sleep(2000)
  ;[app, w] = await start(); await w.click('nav [data-k=ajustes]')
  const after = await w.innerText('#upB')
  console.log('Antes:', before.split('\n')[1], '- Despues:', after.split('\n')[1], '- Cancion guardada:', await w.innerText('#npT'))
  assert(after.includes('99.0.0')); assert.equal(await w.innerText('#npT'), song); assert(run)
  await app.close(); console.log('Actualizacion correcta'); process.exit(0)
})().catch(e => { console.error(e); process.exit(1) })
