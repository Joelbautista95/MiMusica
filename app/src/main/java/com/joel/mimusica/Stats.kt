package com.joel.mimusica

import android.content.Context
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/** Cuántas veces y cuánto tiempo has escuchado cada canción, por mes. Lo cuenta el servicio de reproducción. */
object Stats {
    data class Heard(val plays: Int, val ms: Long)

    private val months = LinkedHashMap<String, HashMap<Long, Heard>>()
    private var loaded = false
    private var dirty = false

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("mimusica", Context.MODE_PRIVATE)

    fun month(): String = Calendar.getInstance().let { String.format(Locale.US, "%04d-%02d", it.get(Calendar.YEAR), it.get(Calendar.MONTH) + 1) }

    @Synchronized
    private fun load(c: Context) {
        if (loaded) return
        loaded = true
        try {
            val root = JSONObject(prefs(c).getString("stats", "{}") ?: "{}")
            root.keys().forEach { m ->
                val o = root.getJSONObject(m)
                val map = months.getOrPut(m) { HashMap() }
                o.keys().forEach { id -> o.getJSONArray(id).let { map[id.toLong()] = Heard(it.getInt(0), it.getLong(1)) } }
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun add(c: Context, id: Long, plays: Int, ms: Long, month: String = month()) {
        load(c)
        val map = months.getOrPut(month) { HashMap() }
        val old = map[id] ?: Heard(0, 0)
        map[id] = Heard(old.plays + plays, old.ms + ms)
        dirty = true
    }

    /** Al recuperar un respaldo se queda el número más alto, para no contar doble. */
    @Synchronized
    fun restore(c: Context, id: Long, month: String, h: Heard) {
        load(c)
        val map = months.getOrPut(month) { HashMap() }
        val old = map[id] ?: Heard(0, 0)
        map[id] = Heard(maxOf(old.plays, h.plays), maxOf(old.ms, h.ms))
        dirty = true
    }

    @Synchronized
    fun save(c: Context) {
        if (!dirty) return
        dirty = false
        val root = JSONObject()
        months.forEach { (m, map) ->
            val o = JSONObject()
            map.forEach { (id, h) -> o.put(id.toString(), org.json.JSONArray().put(h.plays).put(h.ms)) }
            root.put(m, o)
        }
        prefs(c).edit().putString("stats", root.toString()).apply()
    }

    @Synchronized
    fun byMonth(c: Context): Map<String, Map<Long, Heard>> {
        load(c)
        return months.mapValues { HashMap(it.value) }
    }

    fun total(c: Context, onlyThisMonth: Boolean): Map<Long, Heard> {
        val now = month()
        val out = HashMap<Long, Heard>()
        byMonth(c).forEach { (m, map) ->
            if (!onlyThisMonth || m == now) map.forEach { (id, h) ->
                val o = out[id]
                out[id] = if (o == null) h else Heard(o.plays + h.plays, o.ms + h.ms)
            }
        }
        return out
    }
}
