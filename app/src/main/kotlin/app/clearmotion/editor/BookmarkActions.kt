package app.clearmotion.editor

import app.clearmotion.ai.speechPcm
import app.clearmotion.audio.BeatOptions
import app.clearmotion.audio.Beats
import app.clearmotion.audio.OfflineMix
import app.clearmotion.audio.Resampler
import app.clearmotion.audio.soundUri
import app.clearmotion.model.Scene
import app.clearmotion.platform.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.math.abs
import kotlin.math.roundToInt

fun EditorState.toggleBookmark() = edit { it.withBookmarkToggled(frame) }

fun EditorState.clearBookmarks() = edit { it.withoutBookmarks() }

enum class BeatStage { ReadingAudio, DetectingBeats }

suspend fun EditorState.markBeats(
    context: Context,
    options: BeatOptions = BeatOptions(
        sensitivity = settings.beatSensitivity,
        minGapMs = settings.beatMinGapMs,
        snapToGrid = settings.beatSnapToGrid,
    ),
    onProgress: (Float, BeatStage) -> Unit = { _, _ -> },
): Int {
    val layer = selectedId?.let(scene::layer)?.takeIf { it.soundUri != null } ?: error("Select an audio or video layer")
    val fps = scene.fps
    val alone = Scene(scene.node.copy(children = scene.node.children.filter { it.name !in Scene.LAYER_TAGS } +
        layer.node.with("hidden", null).let { it.copy(children = it.children.filterNot { c -> c.name == "gain" }) }))
    onProgress(0.02f, BeatStage.ReadingAudio)
    val mix = OfflineMix.of(context, alone, Resampler.HIGH) ?: error("There is no sound to read")
    val pcm = try {
        withContext(Dispatchers.IO) {
            speechPcm(mix, layer.startTime, layer.endTime + 1) { frac ->
                onProgress((0.02f + frac * 0.43f).coerceIn(0f, 0.45f), BeatStage.ReadingAudio)
            }
        }
    } finally {
        (mix as? Closeable)?.close()
    }
    onProgress(0.45f, BeatStage.DetectingBeats)
    val beats = withContext(Dispatchers.Default) {
        Beats.detect(pcm, 16000, options) { frac ->
            onProgress((0.45f + frac * 0.52f).coerceIn(0.45f, 0.97f), BeatStage.DetectingBeats)
        }
    }
    val first = scene.frameAt(layer.startTime)
    val last = scene.frameAt(layer.endTime)
    val frames = beats.map { (((layer.startTime + it) * fps / 1000.0).roundToInt()) }.filter { it in first..last }.distinct()
    var added = 0
    edit { s ->
        val existing = s.bookmarks
        val times = frames.map(s::frameStart).filter { t -> existing.none { abs(it - t) <= 1000.0 / fps } }
        added = times.size
        s.withBookmarks(times)
    }
    onProgress(1f, BeatStage.DetectingBeats)
    return added
}
