// Voz con pausas conocidas + música de fondo: compara los tiempos que encuentra Disco con los reales.
const { _electron } = require('playwright-core'), assert = require('assert'), fs = require('fs'), path = require('path'), { execFileSync } = require('child_process')
const lines = ['The morning light is on the river', 'I walk alone beside the water', 'Every window has a story', 'And the city wakes up slowly', 'Take my hand and hold it closer', 'We will dance until the evening', 'Never let the music leave us', 'Now the stars are coming home']
const RATE = 16000, pcm = [], starts = []
const quiet = s => { for (let i = 0; i < s * RATE; i++) pcm.push(0) }
quiet(6)
lines.forEach((l, i) => {
  const f = path.resolve('voz' + i + '.wav')
  execFileSync('powershell', ['-NoProfile', '-Command', `Add-Type -AssemblyName System.Speech; $s = New-Object System.Speech.Synthesis.SpeechSynthesizer; $s.Rate = -2; $s.SetOutputToWaveFile('${f}', (New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000, 'Sixteen', 'Mono'))); $s.Speak('${l}'); $s.Dispose()`])
  const b = fs.readFileSync(f), d = b.indexOf('data') + 8, a = new Int16Array(b.buffer.slice(b.byteOffset + d, b.byteOffset + b.length - ((b.length - d) % 2)))
  let k = 0; while (k < a.length && Math.abs(a[k]) < 500) k++
  starts.push((pcm.length + k) / RATE); for (const x of a) pcm.push(x * 0.8); quiet(1 + (i * 1.7) % 4)
})
quiet(3)
const out = Buffer.alloc(44 + pcm.length * 2)
out.write('RIFF', 0); out.writeUInt32LE(36 + pcm.length * 2, 4); out.write('WAVEfmt ', 8); out.writeUInt32LE(16, 16); out.writeUInt16LE(1, 20); out.writeUInt16LE(1, 22); out.writeUInt32LE(RATE, 24); out.writeUInt32LE(RATE * 2, 28); out.writeUInt16LE(2, 32); out.writeUInt16LE(16, 34); out.write('data', 36); out.writeUInt32LE(pcm.length * 2, 40)
pcm.forEach((x, i) => { const t = i / RATE, c = [220, 277, 330, 440].reduce((a, f) => a + Math.sin(2 * Math.PI * f * (1 + (Math.floor(t / 2) % 3) * 0.12) * t), 0) * 450 + (t % 0.5 < 0.04 ? (Math.random() - 0.5) * 6000 : 0); out.writeInt16LE(Math.max(-32768, Math.min(32767, Math.round(x + c))), 44 + i * 2) })
fs.writeFileSync('Voz de prueba.wav', out)
;(async () => {
  const app = await _electron.launch({ executablePath: process.argv[2] }), w = await app.firstWindow(); w.setDefaultTimeout(20000)
  w.on('console', m => m.type() === 'error' && console.log('consola:', m.text().slice(0, 300))); await w.waitForTimeout(1500)
  await w.setInputFiles('#fA', path.resolve('Voz de prueba.wav')); await w.waitForTimeout(2500)
  await w.click('nav [data-k=biblio]'); await w.click('#view [data-t=songs]'); await w.click('#view .row:has-text("Voz de prueba") > button >> nth=0'); await w.waitForTimeout(500)
  await w.click('#pbY'); await w.waitForTimeout(400); await w.click('#lyE [data-a=lyed]'); await w.fill('#lt', '[Verse]\n' + lines.join('\n')); await w.click('[data-a=x0]'); await w.click('#j1')
  const t0 = Date.now()
  await w.waitForFunction(() => window.lastFit || /No pude/.test(document.querySelector('#shC').textContent), null, { timeout: 480000 })
  const r = await w.evaluate(() => window.lastFit)
  if (!r) throw new Error(await w.innerText('#shC'))
  const e = r.T.map((t, i) => t - starts[i])
  console.log('Sincronia:', Math.round((Date.now() - t0) / 1000) + ' s de trabajo para ' + Math.round(pcm.length / RATE) + ' s de audio, frases seguras ' + Math.round(r.sure * 100) + '%, error por frase ' + e.map(x => x.toFixed(2)).join(' '))
  assert(e.filter(x => Math.abs(x) < 0.8).length >= 7, 'tiempos malos'); await w.waitForTimeout(500)
  console.log('Sincronizar sola correcta, renglones con tiempo:', await w.locator('#ly button').count())
  // Ahora sin letra: que la escriba solo, detectando el idioma. Primero la voz de prueba y luego canto real de dominio público.
  const words = s => s.toLowerCase().normalize('NFD').replace(/[^a-z ]/g, ' ').split(/ +/).filter(Boolean)
  const write = async (name, ref) => {
    await w.evaluate(() => { window.lastWrite = null }); const t1 = Date.now()
    await w.click('#lyE [data-a=lywrite]'); await w.click('#w1')
    await w.waitForFunction(() => window.lastWrite || /No pude/.test(document.querySelector('#shC').textContent), null, { timeout: 700000 })
    const r = await w.evaluate(() => window.lastWrite), got = words((r ? r.P : []).map(x => x[1]).join(' ')), need = words(ref); let k = 0, n = 0
    for (const x of need) { const j = got.indexOf(x, k); if (j >= 0 && j < k + 12) { n++; k = j + 1 } }
    console.log('Escribe:', name, '| idioma', r && r.lang, '|', Math.round(n / need.length * 100) + '% de las palabras |', Math.round((Date.now() - t1) / 1000) + ' s |', (r ? r.P : []).slice(0, 7).map(x => x[0].toFixed(1) + ' ' + x[1]).join(' / ').slice(0, 330))
    return n / need.length
  }
  await w.click('#lyE [data-a=lyed]'); await w.fill('#lt', ''); await w.click('#ls'); await w.waitForTimeout(300)
  assert(await write('voz de prueba', lines.join(' ')) > 0.8, 'no escribe bien')
  try {
    const q = await fetch('https://commons.wikimedia.org/wiki/Special:FilePath/' + encodeURIComponent('America the Beautiful (male vocalist) - United States Navy Band.opus'), { headers: { 'User-Agent': 'DiscoPrueba/1.0 (https://github.com/Joelbautista95/MiMusica)' } })
    if (!q.ok) throw new Error('HTTP ' + q.status)
    fs.writeFileSync('Canto real.opus', Buffer.from(await q.arrayBuffer()))
    await w.setInputFiles('#fA', path.resolve('Canto real.opus')); await w.waitForTimeout(3000); await w.click('nav [data-k=biblio]'); await w.click('#view [data-t=songs]'); await w.click('#view .row:has-text("Canto real") > button >> nth=0, #view .row:has-text("America") > button >> nth=0'); await w.waitForTimeout(500); await w.click('#pbY'); await w.waitForTimeout(600)
    await write('canto real', 'O beautiful for spacious skies for amber waves of grain for purple mountain majesties above the fruited plain america america god shed his grace on thee and crown thy good with brotherhood from sea to shining sea')
  } catch (e) { console.log('Canto real FALLO:', e.message.split('\n')[0]) }
  console.log('Escribir sola correcta')
  await app.close()
})().catch(e => { console.log('Sincronia FALLO:', String(e.message).split('\n')[0].slice(0, 300)); process.exit(1) })
