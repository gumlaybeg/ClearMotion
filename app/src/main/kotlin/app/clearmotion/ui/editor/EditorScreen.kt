package app.clearmotion.ui.editor

import app.clearmotion.platform.Log
import app.clearmotion.platform.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import app.clearmotion.editor.EditorPanel
import app.clearmotion.editor.EditorState
import app.clearmotion.editor.MultiSelect
import app.clearmotion.editor.stepBack
import app.clearmotion.ui.editor.panels.FullColorPicker
import app.clearmotion.ui.home.CoachMarkStep
import app.clearmotion.ui.home.CoachMarksOverlay
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.Swap
import app.clearmotion.ui.theme.enterFade

@Composable
fun EditorScreen(state: EditorState, onExit: () -> Unit) {
    val str = LocalStrings.current
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val targetBounds = remember { mutableStateMapOf<String, Rect>() }
    val recordTarget: (String, Rect) -> Unit = remember {
        { id, rect ->
            targetBounds[id] = rect.translate(-rootOrigin)
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.positionInRoot() }) {
        EditorBody(state, onExit, recordTarget)
        state.fullColor?.let { PhoneScreen { Box(Modifier.fillMaxSize().enterFade()) { FullColorPicker(state, it) } } }
        if (state.markBeatsOpen) MarkBeatsDialog(state)
        val showTutorial = (state.editorTutorialOpen || !state.settings.editorCoachMarksSeen) &&
            state.panel == EditorPanel.Tools &&
            !state.addOpen &&
            !state.effectBrowserOpen &&
            !state.presetsOpen &&
            !state.exportOpen &&
            !state.markBeatsOpen &&
            state.drawing == null &&
            state.fullColor == null
        val steps = remember(targetBounds.toMap(), str) {
            listOf(
                CoachMarkStep(
                    id = "preview",
                    title = str.edTutorialPreviewTitle,
                    body = str.edTutorialPreviewBody,
                    targetRect = targetBounds["preview"],
                    cornerRadius = 14.dp,
                ),
                CoachMarkStep(
                    id = "add_layer",
                    title = str.edTutorialAddTitle,
                    body = str.edTutorialAddBody,
                    targetRect = targetBounds["add_layer"],
                    cornerRadius = 26.dp,
                ),
                CoachMarkStep(
                    id = "timeline",
                    title = str.edTutorialTimelineTitle,
                    body = str.edTutorialTimelineBody,
                    targetRect = targetBounds["timeline"],
                    cornerRadius = 14.dp,
                ),
                CoachMarkStep(
                    id = "playbar",
                    title = str.edTutorialPlaybarTitle,
                    body = str.edTutorialPlaybarBody,
                    targetRect = targetBounds["playbar"],
                    cornerRadius = 12.dp,
                ),
                CoachMarkStep(
                    id = "topbar",
                    title = str.edTutorialTopbarTitle,
                    body = str.edTutorialTopbarBody,
                    targetRect = targetBounds["topbar"],
                    cornerRadius = 12.dp,
                ),
            )
        }
        CoachMarksOverlay(
            visible = showTutorial,
            steps = steps,
            stepLabel = str.stepOf,
            skipLabel = str.skip,
            backLabel = str.back,
            nextLabel = str.next,
            doneLabel = str.done,
            onFinish = {
                state.editorTutorialOpen = false
                state.settings.editorCoachMarksSeen = true
            },
        )
    }
}

@Composable
private fun EditorBody(
    state: EditorState,
    onExit: () -> Unit,
    onTarget: (String, Rect) -> Unit = { _, _ -> },
) {
    val str = LocalStrings.current
    val wide = LocalWide.current
    BackHandler { if (!state.stepBack() && !wide) onExit() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) state.endGesture() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (state.panel == EditorPanel.EditText && state.selected?.kind == "text") {
        PhoneScreen { TextEditor(state) }
        return
    }
    if (state.drawing != null) {
        PhoneScreen { DrawingEditor(state) }
        return
    }
    val addLibrary = rememberAddLibrary(state.settings.demoMode)
    Playback(state)
    LaunchedEffect(state.playing) { state.engine.setPlaying(state.playing) }
    LaunchedEffect(state.panel, state.selectedId) {
        state.easingOpen = false
        state.keypad = null
        if (state.panel == EditorPanel.Tools) state.keyTarget = null
    }
    if (state.easingHint) AlertDialog(
        onDismissRequest = { state.easingHint = false }, title = { Text(str.addKeyframesFirst) },
        text = { Text(str.addKeyframesFirstBody) },
        confirmButton = { TextButton({ state.easingHint = false }) { Text(str.ok, color = Am.Accent) } },
        containerColor = Am.Field, titleContentColor = Am.OnDark, textContentColor = Am.OnDark,
    )
    if (state.effectBrowserOpen) {
        PhoneScreen { Box(Modifier.fillMaxSize().enterFade()) { app.clearmotion.ui.editor.effects.EffectBrowser(state) } }
        return
    }
    if (state.presetsOpen) {
        PhoneScreen { Box(Modifier.fillMaxSize().enterFade()) { PresetScreen(state) } }
        return
    }
    if (wide) {
        WideEditorBody(state, onExit, addLibrary, onTarget)
        return
    }
    Column(Modifier.fillMaxSize().background(Am.TopBar).systemBarsPadding()) {
        EditorTopBar(
            state,
            onExit,
            Modifier.fillMaxWidth().height(42.dp).enterFade()
                .onGloballyPositioned { onTarget("topbar", it.boundsInRoot()) },
        )
        Box(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { onTarget("preview", it.boundsInRoot()) }) {
            Preview(state, Modifier.fillMaxSize())
            if (state.previewPanelOpen) PreviewModePanel(state, Modifier.align(Alignment.CenterEnd).enterFade())
        }
        Box(
            Modifier.fillMaxWidth().height(46.dp).enterFade()
                .onGloballyPositioned { onTarget("playbar", it.boundsInRoot()) },
        ) {
            PlayBar(state, Modifier.fillMaxSize())
            LevelMeter(state, Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.1.dp))
        }
        Box(Modifier.fillMaxWidth().height(280.dp).enterFade().background(Am.TimelineBg)) {
            Timeline(
                state,
                Modifier.fillMaxSize().onGloballyPositioned { onTarget("timeline", it.boundsInRoot()) },
            )
            LowerPanels(state, addLibrary, onTarget = onTarget)
        }
    }
}

@Composable
internal fun LowerPanels(
    state: EditorState,
    addLibrary: AddLibrary,
    top: Boolean = false,
    onTarget: (String, Rect) -> Unit = { _, _ -> },
) {
    Swap(
        when {
            state.addOpen -> "add"
            MultiSelect.active -> "multi"
            state.selectedId == null -> "button"
            state.panel == EditorPanel.Tools -> "tools"
            else -> state.panel to state.easingOpen
        },
        Modifier.fillMaxSize(),
    ) {
        val lower = Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth().pointerInput(Unit) {}
        val tall = top && !state.easingOpen && (state.panel == EditorPanel.Blending || state.panel == EditorPanel.Effects)
        when {
            state.addOpen -> AddPopup(state, lower.height(251.dp), addLibrary)
            MultiSelect.active -> MultiBar(state, lower.height(48.dp))
            state.selectedId == null -> AddButton(
                state,
                Modifier.align(Alignment.BottomEnd).onGloballyPositioned { onTarget("add_layer", it.boundsInRoot()) },
            )
            state.volumeOpen && state.panel == EditorPanel.Tools -> key(state.selectedId) { VolumePanel(state, lower.height(PanelHeight)) }
            state.panel == EditorPanel.Tools -> LayerTools(state, lower.height(PanelHeight))
            else -> LayerPanel(state, if (tall) lower.fillMaxHeight() else lower.height(PanelHeight))
        }
    }
    Swap(state.keypad, Modifier.fillMaxSize(), rise = 0.dp) {
        state.keypad?.let { ValueKeypad(it, onClose = { state.keypad = null }, Modifier.fillMaxSize()) }
    }
}

@Composable
private fun Playback(state: EditorState) {
    LaunchedEffect(state.playing) {
        if (!state.playing) return@LaunchedEffect
        if (state.frame >= state.scene.lastFrame) state.frame = 0
        state.engine.timing()
        val audio = state.engine.audio
        audio?.quality = state.settings.audioResampling
        var startFrame = state.frame
        var startMs = state.scene.frameStart(startFrame)
        var audioRev = audio?.revision ?: 0L
        var audible = audio?.play(startMs.toDouble()) == true
        var startNanos = withFrameNanos { it }
        var shown = startFrame
        try {
            while (state.playing) {
                val now = withFrameNanos { it }
                val currentRev = audio?.revision ?: 0L
                if (state.frame != shown || currentRev != audioRev) {
                    startFrame = state.frame
                    startMs = state.scene.frameStart(startFrame)
                    startNanos = now
                    audioRev = currentRev
                    audible = audio?.play(startMs.toDouble()) == true
                }
                val fps = state.scene.fps
                val frame = if (audible) {
                    val ms = audio?.positionMs() ?: startMs.toDouble()
                    startFrame + ((ms - startMs).coerceAtLeast(0.0) * fps / 1000.0 + 0.25).toInt()
                } else {
                    startFrame + (((now - startNanos) * fps + 250_000_000L) / 1_000_000_000L).toInt()
                }
                if (frame >= state.scene.lastFrame) {
                    if (state.settings.loopingPlay) {
                        startFrame = 0
                        startMs = state.scene.frameStart(0)
                        startNanos = now
                        audible = audio?.play(startMs.toDouble()) == true
                        state.frame = 0
                    } else {
                        state.frame = state.scene.lastFrame
                        state.playing = false
                    }
                } else {
                    state.frame = maxOf(frame, startFrame)
                }
                shown = state.frame
                audio?.frameShown(shown, state.scene.frameStart(shown))
            }
        } finally {
            audio?.stop()
            withContext(NonCancellable) { Log.i("AMPlay", state.engine.timing()) }
        }
    }
}
