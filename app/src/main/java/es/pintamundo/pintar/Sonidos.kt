package es.pintamundo.pintar

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Sonidos cortos y suaves, sintetizados por la app (no hay ficheros de sonido de terceros): «pop» al rellenar,
 * «plic» al poner un sello, una fanfarria al terminar y un «uy» cuando el color no es el de ese número.
 */
class Sonidos(ctx: Context) {
    enum class Cual { POP, PLIC, FANFARRIA, UY }

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = HashMap<Cual, Int>()

    init {
        val carpeta = File(ctx.cacheDir, "sonidos").apply { mkdirs() }
        for (c in Cual.entries) {
            val f = File(carpeta, "${c.name.lowercase()}_v1.wav")
            if (!f.exists()) f.writeBytes(wav(muestras(c)))
            ids[c] = pool.load(f.path, 1)
        }
    }

    fun sonar(c: Cual) {
        ids[c]?.let { pool.play(it, 0.8f, 0.8f, 1, 0, 1f) }
    }

    fun liberar() = pool.release()

    companion object {
        private const val HZ = 22050

        private fun tono(frec: Double, seg: Double, caida: Double, desliz: Double = 0.0): DoubleArray {
            val n = (HZ * seg).toInt()
            var fase = 0.0
            return DoubleArray(n) { i ->
                val t = i.toDouble() / HZ
                fase += 2 * PI * (frec + desliz * t) / HZ
                val env = (if (i < 80) i / 80.0 else 1.0) * exp(-t * caida)
                (sin(fase) + 0.25 * sin(2 * fase)) * env
            }
        }

        fun muestras(c: Cual): DoubleArray = when (c) {
            Cual.POP -> tono(520.0, 0.12, 28.0, 2600.0)
            Cual.PLIC -> tono(1100.0, 0.09, 40.0, -1500.0)
            Cual.UY -> tono(330.0, 0.22, 10.0, -400.0)
            Cual.FANFARRIA -> {
                // Do-Mi-Sol-Do arpegiado.
                val notas = listOf(523.25, 659.25, 783.99, 1046.5)
                val salida = DoubleArray((HZ * 1.1).toInt())
                notas.forEachIndexed { k, f ->
                    val nota = tono(f, if (k == 3) 0.6 else 0.3, if (k == 3) 4.0 else 9.0)
                    val inicio = (HZ * 0.14 * k).toInt()
                    for (i in nota.indices) if (inicio + i < salida.size) salida[inicio + i] += nota[i]
                }
                salida
            }
        }

        /** WAV PCM de 16 bits mono. */
        fun wav(m: DoubleArray): ByteArray {
            val datos = ByteArrayOutputStream()
            val max = m.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6)
            for (v in m) {
                val s = (v / max * 0.7 * Short.MAX_VALUE).toInt()
                datos.write(s and 0xFF); datos.write((s shr 8) and 0xFF)
            }
            val cuerpo = datos.toByteArray()
            val o = ByteArrayOutputStream()
            fun texto(s: String) = o.write(s.toByteArray(Charsets.US_ASCII))
            fun i32(v: Int) { for (k in 0..3) o.write((v shr (8 * k)) and 0xFF) }
            fun i16(v: Int) { o.write(v and 0xFF); o.write((v shr 8) and 0xFF) }
            texto("RIFF"); i32(36 + cuerpo.size); texto("WAVE")
            texto("fmt "); i32(16); i16(1); i16(1); i32(HZ); i32(HZ * 2); i16(2); i16(16)
            texto("data"); i32(cuerpo.size); o.write(cuerpo)
            return o.toByteArray()
        }
    }
}

/** Dice en voz alta el nombre del color elegido (en español), si el perfil lo tiene activado. */
class Voz(ctx: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(ctx.applicationContext, this)
    private var lista = false

    override fun onInit(estado: Int) {
        if (estado == TextToSpeech.SUCCESS) {
            lista = tts.setLanguage(Locale.forLanguageTag("es-ES")) >= TextToSpeech.LANG_AVAILABLE
        }
    }

    fun decir(texto: String) {
        if (lista) tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "color")
    }

    fun liberar() = tts.shutdown()
}
