// Escucha una canción y dice en qué segundo suena cada palabra. Corre en esta computadora; el audio no sale de aquí.
import { pipeline, env, Tensor } from '@huggingface/transformers'
import fs from 'fs'

const port = process.parentPort
const say = m => port.postMessage(m)
const SMALL = ['onnx-community/whisper-small_timestamped', 'q8'], BIG = ['onnx-community/whisper-large-v3-turbo_timestamped', 'q4']
const RATE = 16000

/** ¿En qué idioma cantan? Pregunta en tres partes de la canción y suma los votos. */
async function language(asr, audio) {
  const ids = asr.model.generation_config.lang_to_id, start = asr.model.generation_config.decoder_start_token_id, votes = {}
  for (const f of [0.25, 0.5, 0.75]) {
    const at = Math.max(0, Math.floor(audio.length * f) - 15 * RATE)
    const { input_features } = await asr.processor(audio.subarray(at, at + 30 * RATE))
    const { logits } = await asr.model({ input_features, decoder_input_ids: new Tensor('int64', [BigInt(start)], [1, 1]) })
    const list = Object.entries(ids).map(([k, i]) => [k.replace(/[<|>]/g, ''), Number(logits.data[i])]), top = Math.max(...list.map(x => x[1]))
    const sum = list.reduce((a, x) => a + Math.exp(x[1] - top), 0)
    for (const [k, v] of list) votes[k] = (votes[k] || 0) + Math.exp(v - top) / sum
  }
  return Object.entries(votes).sort((a, b) => b[1] - a[1])[0][0]
}

port.on('message', async ({ data }) => {
  try {
    env.cacheDir = data.cache
    env.allowLocalModels = false
    const files = {}
    const [model, dtype] = data.big ? BIG : SMALL
    const asr = await pipeline('automatic-speech-recognition', model, {
      dtype, device: 'cpu',
      progress_callback: p => {
        if (p.status !== 'progress' || !p.total) return
        files[p.file] = [p.loaded, p.total]
        const v = Object.values(files), t = v.reduce((a, x) => a + x[1], 0)
        if (t > 5e6) say({ s: 'download', p: v.reduce((a, x) => a + x[0], 0) / t, mb: Math.round(t / 1048576) })
      },
    })
    say({ s: 'work', p: 0 })
    let lang = data.lang
    if (!lang) try { lang = await language(asr, data.audio) } catch (e) { console.error(e); lang = 'es' }
    const audio = data.audio, words = [], WIN = 30, STEP = 24, total = audio.length / RATE
    for (let at = 0; at < total; at += STEP) {
      say({ s: 'work', p: at / total })
      const part = audio.subarray(at * RATE, Math.min(audio.length, (at + WIN) * RATE))
      let e = 0
      for (let i = 0; i < part.length; i += 16) e += part[i] * part[i]
      if (part.length < RATE || Math.sqrt(e / (part.length / 16)) < 0.002) continue
      const r = await asr(part, { language: lang, task: 'transcribe', return_timestamps: 'word' })
      // De cada pedazo se usa el centro, para no cortar palabras en las orillas.
      const from = at ? at + 3 : 0, to = at + WIN >= total ? Infinity : at + STEP + 3
      for (const c of r.chunks || []) {
        const t = at + (c.timestamp?.[0] ?? -1)
        if (t >= from && t < to && c.text.trim()) words.push([t, c.text.trim()])
      }
    }
    say({ s: 'done', words, lang })
  } catch (e) {
    // Una descarga a medias se borra para poder empezar de nuevo.
    if (/protobuf|deserialize|corrupt|unexpected end/i.test(String(e))) fs.rmSync(data.cache, { recursive: true, force: true })
    say({ s: 'error', m: String(e && e.message || e).slice(0, 300) })
  }
})
