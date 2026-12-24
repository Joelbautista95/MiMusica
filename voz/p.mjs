process.on("uncaughtException", e => { console.log("::error::" + String(e.stack).replace(/\n/g, " ").slice(0, 600)); process.exit(1) })
import { pipeline } from '@huggingface/transformers'
import { execFileSync } from 'child_process'
import fs from 'fs'
const H = { 'User-Agent': 'DiscoPrueba/1.0 (https://github.com/Joelbautista95/MiMusica)' }
const note = x => console.log('::notice::' + String(x).replace(/\n/g, ' ').slice(0, 900))
const find = async q => (await (await fetch('https://commons.wikimedia.org/w/api.php?action=query&list=search&srnamespace=6&srlimit=12&format=json&srsearch=' + encodeURIComponent(q), { headers: H })).json()).query.search.map(x => x.title)
const S = [
  { n: 'pop voz', f: 'America the Beautiful (male vocalist) - United States Navy Band.opus', l: 'english', r: 'O beautiful for spacious skies for amber waves of grain for purple mountain majesties above the fruited plain america america god shed his grace on thee and crown thy good with brotherhood from sea to shining sea' },
  { n: 'jazz', f: 'Amazing Grace (USAFB jazz vocal).ogg', l: 'english', r: 'amazing grace how sweet the sound that saved a wretch like me i once was lost but now am found was blind but now i see' },
]
let es = []; try { es = await find('filetype:audio "Cielito Lindo"') } catch (e) { note('api ' + e.message) } note('Cielito: ' + es.join(' | '))
for (const t of es.slice(0, 2)) S.push({ n: 'es', f: t.replace('File:', ''), l: 'spanish', r: 'ay ay ay ay canta y no llores porque cantando se alegran cielito lindo los corazones' })
const N = x => x.toLowerCase().normalize('NFD').replace(/[^a-z0-9 ]/g, '').split(/\s+/).filter(Boolean)
const lcs = (a, b) => { let p = Array(b.length + 1).fill(0); for (const x of a) { const c = [0]; b.forEach((y, j) => c.push(x === y ? p[j] + 1 : Math.max(p[j + 1], c[j]))); p = c } return p[b.length] }
for (const s of S) {
  const r = await fetch('https://commons.wikimedia.org/wiki/Special:FilePath/' + encodeURIComponent(s.f), { headers: H })
  await new Promise(z => setTimeout(z, 1500)); if (!r.ok) { note(s.f + ' ' + r.status); continue }
  fs.writeFileSync('a.bin', Buffer.from(await r.arrayBuffer()))
  execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-i', 'a.bin', '-t', '150', '-ac', '1', '-ar', '16000', '-f', 'f32le', 'a.raw'])
  const b = fs.readFileSync('a.raw'); s.a = new Float32Array(b.buffer.slice(b.byteOffset, b.byteOffset + b.length))
}
for (const [m, d] of [['onnx-community/whisper-small_timestamped', 'q8'], ['onnx-community/whisper-large-v3-turbo_timestamped', 'q8'], ['onnx-community/whisper-large-v3-turbo_timestamped', 'q4']]) {
  try {
    const F = {}; let t = Date.now()
    const asr = await pipeline('automatic-speech-recognition', m, { dtype: d, device: 'cpu', progress_callback: p => { if (p.total) F[p.file] = p.total } })
    note(`${m} ${d}: ${Math.round(Object.values(F).reduce((a, b) => a + b, 0) / 1048576)} MB, carga ${Math.round((Date.now() - t) / 1000)} s`)
    for (const s of S) { if (!s.a) continue
      t = Date.now(); let out = [], n = 0
      for (let at = 0; at < s.a.length / 16000; at += 30) { const c = s.a.subarray(at * 16000, (at + 30) * 16000); if (c.length < 16000) break; const r = await asr(c, { language: s.l, task: 'transcribe', return_timestamps: 'word' }); out.push(r.text.trim()); n += r.chunks?.length || 0 }
      const x = N(out.join(' ')), y = N(s.r)
      note(`${d} ${m.includes('small') ? 'small' : 'turbo'} | ${s.n} ${s.f.slice(0, 40)} | acierto ${Math.round(lcs(y, x) / y.length * 100)}% | ${((Date.now() - t) / 1000).toFixed(0)} s para ${Math.round(s.a.length / 16000)} s | mem ${Math.round(process.memoryUsage().rss / 1048576)} | palabras ${n} | ${out.join(' / ').slice(0, 520)}`)
    }
    await asr.dispose()
  } catch (e) { note(m + d + ' ERROR ' + e.message) }
}
