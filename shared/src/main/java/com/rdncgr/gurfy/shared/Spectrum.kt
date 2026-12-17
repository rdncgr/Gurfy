package com.rdncgr.gurfy.shared

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Çalan sesin frekans bantları (Şimdi çalıyor ekranındaki ekolayzer). Oynatıcının çıkışından kopya alır,
 * 1024 örneklik pencerelerle FFT yapar ve [BANDS] logaritmik bandın 0..1 seviyesini tutar. Mikrofon ya da
 * izin gerekmez. Ses bir süre gelmezse (duraklatma) seviyeler sıfır döner.
 */
@OptIn(UnstableApi::class)
object Spectrum : TeeAudioProcessor.AudioBufferSink {
    const val BANDS = 48
    private const val N = 1024

    private var channels = 0
    private var rate = 44100
    private var encoding = C.ENCODING_INVALID
    private val window = FloatArray(N)
    private var filled = 0
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val hann = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / (N - 1))).toFloat() }
    private val levels = FloatArray(BANDS)
    private val raw = FloatArray(BANDS)
    private var ref = -20f
    private var updated = 0L

    @Synchronized
    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        rate = sampleRateHz.takeIf { it > 0 } ?: 44100
        channels = channelCount
        this.encoding = encoding
        filled = 0
    }

    @Synchronized
    override fun handleBuffer(buffer: ByteBuffer) {
        if (channels <= 0) return
        val b = buffer.order(ByteOrder.nativeOrder())
        val float = encoding == C.ENCODING_PCM_FLOAT
        if (!float && encoding != C.ENCODING_PCM_16BIT) return
        val frameBytes = (if (float) 4 else 2) * channels
        while (b.remaining() >= frameBytes) {
            var sum = 0f
            repeat(channels) { sum += if (float) b.float else b.short / 32768f }
            window[filled++] = sum / channels
            if (filled == N) {
                analyse()
                filled = 0
            }
        }
    }

    private fun analyse() {
        for (i in 0 until N) { re[i] = window[i] * hann[i]; im[i] = 0f }
        fft()
        // 40 Hz .. 16 kHz arası logaritmik bantlar; her bantta en güçlü kutu, dB'den 0..1'e
        val lo = 40.0
        val hi = minOf(16000.0, rate / 2.0)
        val binHz = rate.toDouble() / N
        for (k in 0 until BANDS) {
            val f0 = lo * (hi / lo).pow(k.toDouble() / BANDS)
            val f1 = lo * (hi / lo).pow((k + 1).toDouble() / BANDS)
            val a = (f0 / binHz).toInt().coerceIn(1, N / 2 - 1)
            val z = max(a + 1, (f1 / binHz).toInt()).coerceAtMost(N / 2)
            var peak = 0f
            for (i in a until z) peak = max(peak, sqrt(re[i] * re[i] + im[i] * im[i]))
            // dB; yüksek frekanslar doğal olarak zayıf olduğundan bant arttıkça biraz kazanç
            raw[k] = 20 * ln(peak / (N / 4f) + 1e-6f) / ln(10f) + k * 0.3f
        }
        // Otomatik kazanç: en yüksek bant referans alınır, referans yavaşça (~6 dB/sn) düşer. Sessiz ve gürültülü
        // şarkılar aynı doluluğta görünür; referansın 30 dB altı boş çubuk.
        val top = raw.max()
        ref = if (top > ref) top else maxOf(top, ref - 0.15f)
        for (k in 0 until BANDS) {
            val v = ((raw[k] - (ref - 30f)) / 30f).coerceIn(0f, 1f)
            levels[k] = v * sqrt(v)
        }
        updated = System.nanoTime()
    }

    /** Yerinde radix-2 FFT. */
    private fun fft() {
        var j = 0
        for (i in 1 until N) {
            var bit = N shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }
        var len = 2
        while (len <= N) {
            val ang = -2 * PI / len
            val wr = cos(ang).toFloat()
            val wi = sin(ang).toFloat()
            var i = 0
            while (i < N) {
                var cr = 1f
                var ci = 0f
                for (k in 0 until len / 2) {
                    val ur = re[i + k]
                    val ui = im[i + k]
                    val xr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val xi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                    re[i + k] = ur + xr; im[i + k] = ui + xi
                    re[i + k + len / 2] = ur - xr; im[i + k + len / 2] = ui - xi
                    val nr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = nr
                }
                i += len
            }
            len = len shl 1
        }
    }

    /** Son seviyeleri [out]'a yazar; 250 ms'dir ses gelmediyse sıfırlar. */
    @Synchronized
    fun read(out: FloatArray) {
        val fresh = System.nanoTime() - updated < 250_000_000L
        for (i in out.indices) out[i] = if (fresh) levels[i * BANDS / out.size] else 0f
    }
}
