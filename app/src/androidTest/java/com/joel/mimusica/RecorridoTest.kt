package com.joel.mimusica

import android.content.Intent
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Recorre la app como una persona, en un teléfono virtual. Las canciones de prueba las pone el flujo de GitHub. */
@RunWith(AndroidJUnit4::class)
class RecorridoTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val d = UiDevice.getInstance(ins)
    private val ctx = ins.targetContext
    private var n = 0

    private fun find(s: BySelector, ms: Long = 15_000, what: String = s.toString()): UiObject2 =
        d.wait(Until.findObject(s), ms) ?: run { shot("fallo"); Log.i("RECORRIDO", "En pantalla: " + d.findObjects(By.textStartsWith("")).mapNotNull { it.text }.filter { it.isNotBlank() }.joinToString(" | ").take(420)); throw AssertionError("No aparece: $what") }
    private fun tap(text: String, ms: Long = 15_000) { find(By.text(text), ms, text).click(); Thread.sleep(900) }
    private fun shot(name: String) { d.takeScreenshot(File(ctx.getExternalFilesDir(null), "%02d-%s.png".format(++n, name))) }
    private fun ok(msg: String) { Log.i("RECORRIDO", msg) }

    @Test
    fun recorrido() {
        Configurator.getInstance().waitForIdleTimeout = 0
        val store = Store(ctx)
        d.findObject(By.text("Wait"))?.click()
        ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        find(By.textStartsWith("Buen"), 40_000, "saludo")
        find(By.text("Tu resumen"))
        shot("inicio"); ok("Inicio y saludo")

        // Ordenar
        tap("Biblioteca"); tap("Canciones")
        fun order() = listOf("Ángel de prueba", "La Bikina", "Zeta corta").sortedBy { find(By.text(it)).visibleBounds.top }
        val az = order(); assertTrue("orden A-Z $az", az.first() == "Ángel de prueba" && az.last() == "Zeta corta")
        tap("Ordenar: Título"); shot("ordenar"); tap("Duración")
        val du = order(); assertTrue("orden duración $du", du.first() == "Zeta corta" && du.last() == "La Bikina")
        shot("canciones"); ok("Ordenar: título y duración")

        // Letra que se busca sola en internet
        tap("La Bikina"); d.findObject(By.descStartsWith("Abrir reproductor")).click(); Thread.sleep(1500); shot("reproductor")
        tap("Letra")
        val found = d.wait(Until.hasObject(By.text("Volver a sincronizar")), 30_000)
        shot("letra"); ok("Letra automática: " + if (found) "encontrada con tiempos" else "NO encontrada")
        assertTrue("la letra automática no llegó", found)
        tap("Buscar otra"); find(By.text("Con tiempos"), 25_000, "resultados de letra"); shot("buscar-letra"); ok("Búsqueda de letra: hay resultados con tiempos")
        d.pressBack(); Thread.sleep(700); d.pressBack(); Thread.sleep(700); d.pressBack(); Thread.sleep(700)

        // Sincronizar tocando
        val zeta = MusicRepository.load(ctx).first { it.title == "Zeta corta" }
        store.saveLyrics(zeta.id, "Primera frase\nSegunda frase\nTercera frase")
        tap("Zeta corta"); d.findObject(By.descStartsWith("Abrir reproductor")).click(); Thread.sleep(1200)
        tap("Letra"); tap("Sincronizar tocando"); tap("Reproducir desde el inicio")
        Thread.sleep(1500); val b = find(By.text("Empieza ahora")); b.click(); Thread.sleep(2000)
        shot("sincronizar"); find(By.text("Empieza ahora")).click(); Thread.sleep(2000); find(By.text("Empieza ahora")).click(); Thread.sleep(600)
        tap("Guardar")
        val lines = parseLyrics(store.lyrics(zeta.id) ?: "")
        assertTrue("tiempos $lines", lines.size == 3 && lines[0].timeMs in 500..9000 && lines[1].timeMs - lines[0].timeMs in 1500..6000 && lines[2].timeMs > lines[1].timeMs)
        ok("Sincronizar tocando: " + lines.joinToString { "${it.timeMs} ms" })
        d.pressBack(); Thread.sleep(700); d.pressBack(); Thread.sleep(700)

        // Color y modo
        tap("Ajustes"); tap("Apariencia"); shot("apariencia")
        tap("Medianoche"); tap("Oscuro"); shot("apariencia-noche")
        assertTrue(store.color == "noche" && store.theme == "dark")
        d.pressBack(); Thread.sleep(800); shot("ajustes-noche"); tap("Inicio"); shot("inicio-noche"); ok("Colores y modo")

        // Resumen
        Thread.sleep(17_000)
        tap("Tu resumen"); find(By.text("Lo que más escuchas")); shot("resumen")
        val heard = Stats.total(ctx, true); assertTrue("sin tiempo contado", heard.values.sumOf { it.ms } > 5000)
        ok("Resumen: ${heard.values.sumOf { it.ms } / 1000} s contados, ${heard.values.sumOf { it.plays }} reproducciones")
        ok("TODO CORRECTO")
    }
}
