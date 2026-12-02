package com.hamxanadeem.arcade.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sound effects, synthesised once on first launch (so the APK needs no audio files)
 * and played through a SoundPool. Rapid repeats are throttled so a big fight doesn't
 * turn into noise.
 */
object Sfx {
    const val TAP = 0
    const val SCORE = 1
    const val PERFECT = 2
    const val GOOD = 3
    const val MISS = 4
    const val COIN = 5
    const val DIE = 6
    const val WIN = 7
    const val MOVE = 8
    const val BAD = 9
    const val CLICK = 10
    private const val COUNT = 11
    private const val RATE = 22050

    @Volatile var enabled = true
    private var pool: SoundPool? = null
    private val ids = IntArray(COUNT)
    private val last = LongArray(COUNT)
    private val gap = longArrayOf(40, 50, 50, 50, 120, 60, 200, 300, 40, 80, 40)
    private val volume = floatArrayOf(0.35f, 0.5f, 0.6f, 0.45f, 0.6f, 0.55f, 0.75f, 0.8f, 0.4f, 0.35f, 0.3f)

    fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
        pool = p
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        Thread {
            for (i in 0 until COUNT) {
                val f = File(dir, "a${i}_v1.wav")
                if (!f.exists()) runCatching { write(f, synth(i)) }
                ids[i] = p.load(f.absolutePath, 1)
            }
        }.start()
    }

    fun play(id: Int) {
        if (!enabled) return
        val p = pool ?: return
        val now = SystemClock.uptimeMillis()
        if (now - last[id] < gap[id]) return
        last[id] = now
        if (ids[id] != 0) p.play(ids[id], volume[id], volume[id], 1, 0, 1f)
    }

    // ---- Synthesis --------------------------------------------------------------

    private fun synth(id: Int): FloatArray {
        val rnd = Random(id * 97 + 5)
        fun buf(sec: Double) = FloatArray((sec * RATE).toInt())
        fun env(t: Double, len: Double, attack: Double = 0.004) = (if (t < attack) t / attack else 1.0) * exp(-5.0 * t / len)
        return when (id) {
            TAP -> buf(0.06).also { b -> for (i in b.indices) { val t = i.toDouble() / RATE; b[i] = (sin(2 * PI * (700 + 2400 * t) * t) * env(t, 0.06)).toFloat() } }
            SCORE -> notes(listOf(880.0, 1320.0), 0.07)
            PERFECT -> notes(listOf(1047.0, 1319.0, 1568.0), 0.06)
            GOOD -> notes(listOf(784.0, 988.0), 0.06)
            MISS -> buf(0.22).also { b -> for (i in b.indices) { val t = i.toDouble() / RATE; b[i] = (sq(t * (220 - 300 * t)) * 0.7 * env(t, 0.22)).toFloat() } }
            COIN -> notes(listOf(1319.0, 1976.0), 0.06)
            DIE -> buf(0.5).also { b -> var lp = 0.0; for (i in b.indices) { val t = i.toDouble() / RATE; lp += ((rnd.nextDouble() * 2 - 1) - lp) * 0.06; b[i] = ((lp * 1.8 + sin(2 * PI * (160 - 200 * t) * t) * 0.5) * env(t, 0.5)).toFloat() } }
            WIN -> notes(listOf(523.0, 659.0, 784.0, 1047.0, 1319.0), 0.1)
            MOVE -> buf(0.07).also { b -> for (i in b.indices) { val t = i.toDouble() / RATE; b[i] = ((sin(2 * PI * 520 * t) * 0.6 + sin(2 * PI * 1040 * t) * 0.2) * env(t, 0.07)).toFloat() } }
            BAD -> buf(0.1).also { b -> for (i in b.indices) { val t = i.toDouble() / RATE; b[i] = (sq(t * 140) * 0.5 * env(t, 0.1)).toFloat() } }
            else -> buf(0.03).also { b -> for (i in b.indices) { val t = i.toDouble() / RATE; b[i] = (sin(2 * PI * 1500 * t) * env(t, 0.03)).toFloat() } }
        }
    }

    private fun sq(phase: Double): Double = if ((phase % 1.0) < 0.5) 0.6 else -0.6

    private fun notes(freqs: List<Double>, each: Double): FloatArray {
        val n = (each * RATE).toInt()
        val out = FloatArray(n * freqs.size + n)
        freqs.forEachIndexed { k, f ->
            for (i in 0 until n * 2) {
                val idx = k * n + i
                if (idx >= out.size) break
                val t = i.toDouble() / RATE
                out[idx] += ((sin(2 * PI * f * t) * 0.5 + sin(4 * PI * f * t) * 0.15) * exp(-4.0 * t / (each * 2)) * 0.7).toFloat()
            }
        }
        return out
    }

    private fun write(f: File, samples: FloatArray) {
        val data = ByteBuffer.allocate(44 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        data.put("RIFF".toByteArray()).putInt(36 + samples.size * 2).put("WAVE".toByteArray())
        data.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        data.put("data".toByteArray()).putInt(samples.size * 2)
        for (s in samples) data.putShort((s.coerceIn(-1f, 1f) * 32000).toInt().toShort())
        FileOutputStream(f).use { it.write(data.array()) }
    }
}
