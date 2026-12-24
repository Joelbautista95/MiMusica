// Escucha una canción y dice en qué segundo suena cada palabra. Corre en esta computadora; el audio no sale de aquí.
import { pipeline, env } from '@huggingface/transformers'

const port = process.parentPort
const say = m => port.postMessage(m)
const MODEL = 'onnx-community/whisper-small_timestamped'
const RATE = 16000

port.on('message', async ({ data }) => {
  try {
    env.cacheDir = data.cache
    env.allowLocalModels = false
    const files = {}
    const asr = await pipeline('automatic-speech-recognition', MODEL, {
      dtype: 'q8', device: 'cpu',
      progress_callback: p => {
        if (p.status !== 'progress' || !p.total) return
        files[p.file] = [p.loaded, p.total]
        const v = Object.values(files), t = v.reduce((a, x) => a + x[1], 0)
        if (t > 5e6) say({ s: 'download', p: v.reduce((a, x) => a + x[0], 0) / t, mb: Math.round(t / 1048576) })
      },
    })
    const audio = data.audio, words = [], WIN = 30, STEP = 24, total = audio.length / RATE
    for (let at = 0; at < total; at += STEP) {
      say({ s: 'work', p: at / total })
      const part = audio.subarray(at * RATE, Math.min(audio.length, (at + WIN) * RATE))
      let e = 0
      for (let i = 0; i < part.length; i += 16) e += part[i] * part[i]
      if (part.length < RATE || Math.sqrt(e / (part.length / 16)) < 0.002) continue
      const r = await asr(part, { language: data.lang, task: 'transcribe', return_timestamps: 'word' })
      // De cada pedazo se usa el centro, para no cortar palabras en las orillas.
      const from = at ? at + 3 : 0, to = at + WIN >= total ? Infinity : at + STEP + 3
      for (const c of r.chunks || []) {
        const t = at + (c.timestamp?.[0] ?? -1)
        if (t >= from && t < to && c.text.trim()) words.push([t, c.text.trim()])
      }
    }
    say({ s: 'done', words })
  } catch (e) {
    say({ s: 'error', m: String(e && e.message || e).slice(0, 300) })
  }
})
