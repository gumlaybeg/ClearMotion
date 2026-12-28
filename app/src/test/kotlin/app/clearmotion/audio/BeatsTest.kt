package app.clearmotion.audio

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

class BeatsTest {
    private val rate = 16000
    private val frameMs = 1000.0 / 30

    private fun track(seconds: Int, firstBeatMs: Double, seed: Long, hz: Double, decayMs: Double): Pair<FloatArray, List<Double>> {
        val pcm = FloatArray(seconds * rate)
        val random = Random(seed)
        for (i in pcm.indices) pcm[i] = (random.nextGaussian() * 0.02).toFloat()
        fun hit(ms: Double, amplitude: Double, hz: Double, decayMs: Double) {
            val start = (ms * rate / 1000).toInt()
            for (k in 0 until (decayMs * 5 * rate / 1000).toInt()) {
                val i = start + k
                if (i >= pcm.size) break
                val t = k.toDouble() / rate
                val carrier = if (hz > 0) sin(2 * PI * hz * t) else random.nextGaussian()
                pcm[i] += (amplitude * carrier * exp(-t * 1000 / decayMs)).toFloat()
            }
        }
        val beats = generateSequence(firstBeatMs) { it + 500.0 }.takeWhile { it < seconds * 1000 - 600 }.toList()
        beats.forEach { hit(it, 0.7, hz, decayMs) }
        beats.filterIndexed { i, _ -> i % 3 != 1 }.forEach { hit(it + 250, 0.25, 0.0, 12.0) }
        listOf(130.0, 760.0, 1390.0, 2230.0, 3170.0, 4410.0, 5650.0).forEach { hit(firstBeatMs + it, 0.25, 0.0, 12.0) }
        return pcm to beats
    }

    @Test
    fun marksTheBeatsOfA120BpmClickTrack() {
        for ((first, seed) in listOf(430.0 to 1L, 90.0 to 2L, 275.0 to 3L, 611.0 to 4L, 333.0 to 5L, 205.0 to 6L)) {
            val thump = seed % 2 == 1L
            val (pcm, truth) = track(30, first, seed, if (thump) 200.0 else 1000.0, if (thump) 40.0 else 10.0)
            val found = Beats.detect(pcm, rate)
            val missed = truth.filter { t -> found.none { abs(it - t) <= frameMs } }
            assertTrue("first beat $first: missed ${missed.size} of ${truth.size}: found ${found.take(8)}", missed.isEmpty())
            val extra = found.filter { f -> truth.none { abs(f - it) <= frameMs } }
            assertTrue("first beat $first: extra beats $extra", extra.isEmpty())
        }
    }

    @Test
    fun silenceHasNoBeats() {
        val progress = mutableListOf<Float>()
        assertTrue(Beats.detect(FloatArray(10 * rate), rate, BeatOptions(), progress::add).isEmpty())
        assertTrue(progress.isNotEmpty())
        assertTrue(progress.all { it in 0f..1f })
        assertTrue(progress.last() == 1f)
    }

    @Test
    fun beatOptionsReportMonotonicProgressAndRespectSettings() {
        val (pcm, truth) = track(20, 250.0, 7L, 200.0, 40.0)

        val gridProgress = mutableListOf<Float>()
        val gridBeats = Beats.detect(pcm, rate, BeatOptions(sensitivity = 0.5f, minGapMs = 120, snapToGrid = true), gridProgress::add)
        assertTrue(gridBeats.size >= truth.size - 2)
        assertTrue(gridProgress.size >= 4)
        assertTrue(gridProgress.all { it in 0f..1f })
        assertTrue(gridProgress.zipWithNext().all { (a, b) -> b >= a })
        assertTrue(gridProgress.last() == 1f)

        val freeProgress = mutableListOf<Float>()
        val highSens = Beats.detect(pcm, rate, BeatOptions(sensitivity = 0.9f, minGapMs = 100, snapToGrid = false), freeProgress::add)
        val lowSens = Beats.detect(pcm, rate, BeatOptions(sensitivity = 0.1f, minGapMs = 100, snapToGrid = false))
        assertTrue(highSens.size >= lowSens.size)
        assertTrue(freeProgress.zipWithNext().all { (a, b) -> b >= a })
        assertTrue(freeProgress.last() == 1f)

        val wideGap = Beats.detect(pcm, rate, BeatOptions(sensitivity = 0.5f, minGapMs = 600, snapToGrid = false))
        val minSpacingMs = wideGap.zipWithNext().minOfOrNull { (a, b) -> b - a } ?: Double.MAX_VALUE
        assertTrue("Expected gap >= 540ms, got $minSpacingMs", minSpacingMs >= 540.0)
    }

    @Test
    fun shortAudioCompletesProgressWithNoBeats() {
        val progress = mutableListOf<Float>()
        assertTrue(Beats.detect(FloatArray(256), rate, BeatOptions(), progress::add).isEmpty())
        assertTrue(progress.isNotEmpty())
        assertTrue(progress.last() == 1f)
    }
}
