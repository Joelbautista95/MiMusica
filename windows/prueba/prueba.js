// Abre el programa ya compilado y revisa que toque, guarde y busque portadas.
const { _electron } = require('playwright-core'), path = require('path'), assert = require('assert')
const start = async () => {
  const app = await _electron.launch({ executablePath: process.argv[2], args: process.argv.slice(3) })
  const w = await app.firstWindow(); w.setDefaultTimeout(15000); await w.waitForTimeout(1500); return [app, w]
}
;(async () => {
  let [app, w] = await start()
  await w.setInputFiles('#fA', path.join(__dirname, 'prueba.mp3'))
  await w.click('#view [data-a=all]'); await w.waitForTimeout(2500)
  const t = await w.evaluate(() => document.getElementById('au').currentTime)
  assert(t > 1, 'no avanza: ' + t); console.log('Reproduce:', t.toFixed(1), 's')
  assert.equal(await w.innerText('#pbT'), 'Cancion de prueba')
  assert(await w.evaluate(() => document.getElementById('np').classList.contains('tint')), 'sin colores de portada')
  await w.click('.pbS [data-a=big]'); await w.waitForTimeout(1200)
  const waves = await w.evaluate(() => { const c = document.getElementById('viz'), d = c.getContext('2d').getImageData(0, 0, c.width, c.height).data; let m = 0; for (let i = 3; i < d.length; i += 4) m = Math.max(m, d[i]); return m })
  assert(waves > 120, 'el sonido no pasa por el ecualizador: ' + waves); console.log('Ondas y ecualizador: si', waves)
  await w.screenshot({ path: 'captura.png' })
  await w.click('.pbS [data-a=big]'); await w.waitForTimeout(400)
  try {
    const r = await w.evaluate(async () => { const a = await window.disco.search('la bikina luis miguel'); const x = a[0]; const i = await window.disco.image(x.artworkUrl100.replace('100x100', '800x800')); return [a.length, x.trackName, x.artistName, x.collectionName, x.trackTimeMillis, i.byteLength] })
    console.log('Busqueda:', JSON.stringify(r))
    await w.click('.pbS [data-a=big]'); await w.waitForTimeout(500); await w.click('#np [data-a=npm]'); await w.click('[data-a=edit]'); await w.click('#eN'); await w.fill('#nq', 'la bikina luis miguel'); await w.press('#nq', 'Enter')
    await w.waitForSelector('#nr [data-i]'); await w.waitForTimeout(500); await w.click('#nr [data-i="0"]'); await w.waitForSelector('#eT'); await w.click('#ef .big'); await w.waitForTimeout(500)
    console.log('Datos de internet:', await w.innerText('#pbT'), '/', await w.innerText('#pbA'))
  } catch (e) { console.log('Busqueda FALLO:', e.message.split('\n')[0]) }
  try {
    const y = await w.evaluate(async () => { const a = await window.disco.lyrics('Yellow Coldplay'); return [a.length, a.filter(x => x.syncedLyrics).length] })
    console.log('Letras encontradas y con tiempos:', JSON.stringify(y))
    await w.click('#pbY'); await w.waitForTimeout(500); await w.click('#lyE [data-a=lyfind]'); await w.waitForSelector('#nr [data-i]'); await w.click('#nr [data-i="0"]'); await w.waitForTimeout(500)
    console.log('Letra puesta, renglones:', await w.locator('#ly > *').count())
  } catch (e) { console.log('Letras FALLO:', e.message.split('\n')[0]) }
  const name = await w.innerText('#pbT')
  await app.close(); [app, w] = await start()
  assert.equal(await w.innerText('#pbT'), name); console.log('Guarda la musica al cerrar: si')
  await app.close()
})().catch(e => { console.error(e); process.exit(1) })
