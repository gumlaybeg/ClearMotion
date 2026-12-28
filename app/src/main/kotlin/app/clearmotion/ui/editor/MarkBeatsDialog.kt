package app.clearmotion.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.clearmotion.audio.BeatOptions
import app.clearmotion.audio.soundUri
import app.clearmotion.editor.BeatStage
import app.clearmotion.editor.EditorState
import app.clearmotion.editor.clearBookmarks
import app.clearmotion.editor.markBeats
import app.clearmotion.platform.LocalContext
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.Motion
import app.clearmotion.ui.theme.enterFade
import app.clearmotion.ui.theme.pressScale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun MarkBeatsDialog(state: EditorState) {
    val str = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = state.settings
    var job by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var stage by remember { mutableStateOf(BeatStage.ReadingAudio) }
    var resultCount by remember { mutableStateOf<Int?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val running = job?.isActive == true
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = Motion.fast(),
        label = "markBeatsProgress",
    )

    DisposableEffect(Unit) {
        onDispose { job?.cancel() }
    }

    fun dismiss() {
        job?.cancel()
        job = null
        state.markBeatsOpen = false
    }

    fun startDetection() {
        if (running) return
        errorMessage = null
        resultCount = null
        progress = 0.01f
        stage = BeatStage.ReadingAudio
        val options = BeatOptions(
            sensitivity = settings.beatSensitivity,
            minGapMs = settings.beatMinGapMs,
            snapToGrid = settings.beatSnapToGrid,
        )
        job = scope.launch {
            try {
                val added = state.markBeats(context, options) { p, st ->
                    progress = p
                    stage = st
                }
                resultCount = added
            } catch (_: CancellationException) {
            } catch (t: Throwable) {
                errorMessage = t.message ?: str.failedToDetectBeats
            } finally {
                job = null
            }
        }
    }

    val cardShape = RoundedCornerShape(22.dp)
    val bookmarkCount = state.scene.bookmarks.size
    val canDetect = !running && state.selected?.soundUri != null

    Dialog(onDismissRequest = ::dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 390.dp)
                    .fillMaxWidth()
                    .enterFade(rise = 12.dp)
                    .clip(cardShape)
                    .background(Am.Field)
                    .border(1.dp, Am.Line, cardShape)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(str.markBeats, color = Am.OnDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (bookmarkCount == 1) str.oneBookmarkOnTimeline else str.bookmarksOnTimelineFormat(bookmarkCount),
                            color = Am.OnDarkDim,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        Modifier
                            .testTag("mark_beats_close_icon")
                            .height(48.dp)
                            .widthIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = ::dismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(ChromeIcons.Close, str.close, tint = Am.OnDark)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Sensitivity
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(str.sensitivity, color = Am.OnDark, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("${(settings.beatSensitivity * 100).roundToInt()}%", color = Am.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Slider(
                        value = settings.beatSensitivity,
                        onValueChange = { if (!running) settings.beatSensitivity = it },
                        valueRange = 0f..1f,
                        enabled = !running,
                        colors = SliderDefaults.colors(
                            thumbColor = Am.Accent,
                            activeTrackColor = Am.Accent,
                            inactiveTrackColor = Am.PanelInset,
                        ),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SensitivityPreset(str.low, 0.25f, settings.beatSensitivity, !running) { settings.beatSensitivity = 0.25f }
                    SensitivityPreset(str.balanced, 0.5f, settings.beatSensitivity, !running) { settings.beatSensitivity = 0.5f }
                    SensitivityPreset(str.high, 0.8f, settings.beatSensitivity, !running) { settings.beatSensitivity = 0.8f }
                }

                Spacer(Modifier.height(14.dp))

                // Minimum beat gap
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(str.minBeatGap, color = Am.OnDark, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(str.msFormat(settings.beatMinGapMs), color = Am.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Slider(
                        value = settings.beatMinGapMs.toFloat(),
                        onValueChange = { if (!running) settings.beatMinGapMs = it.roundToInt() },
                        valueRange = 40f..500f,
                        enabled = !running,
                        colors = SliderDefaults.colors(
                            thumbColor = Am.Accent,
                            activeTrackColor = Am.Accent,
                            inactiveTrackColor = Am.PanelInset,
                        ),
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Detection Mode: Beat Grid vs All Peaks
                Text(str.detectionMode, color = Am.OnDark, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Am.PanelInset)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ModeSegment(
                        label = str.beatGrid,
                        selected = settings.beatSnapToGrid,
                        enabled = !running,
                        modifier = Modifier.weight(1f).testTag("mark_beats_mode_grid"),
                    ) { settings.beatSnapToGrid = true }
                    ModeSegment(
                        label = str.allPeaks,
                        selected = !settings.beatSnapToGrid,
                        enabled = !running,
                        modifier = Modifier.weight(1f).testTag("mark_beats_mode_peaks"),
                    ) { settings.beatSnapToGrid = false }
                }

                AnimatedVisibility(visible = running || resultCount != null || errorMessage != null) {
                    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                        if (running) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = Am.Accent,
                                    trackColor = Am.PanelInset,
                                    strokeCap = StrokeCap.Round,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (stage == BeatStage.ReadingAudio) str.readingAudio else str.detectingBeats,
                                    color = Am.OnDarkDim,
                                    fontSize = 12.sp,
                                )
                                Text("${(animatedProgress * 100).roundToInt()}%", color = Am.Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else if (errorMessage != null) {
                            Text(errorMessage!!, color = Am.Warning, fontSize = 13.sp)
                        } else if (resultCount != null) {
                            Text(
                                if (resultCount == 0) str.noNewBeatsFound else str.beatsMarkedFormat(resultCount!!),
                                color = if (resultCount == 0) Am.OnDarkDim else Am.Accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val clearEnabled = !running && bookmarkCount > 0
                    val clearPress = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .testTag("mark_beats_clear_button")
                            .height(48.dp)
                            .pressScale(clearPress)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Am.Button)
                            .alpha(if (clearEnabled) 1f else 0.45f)
                            .clickable(
                                interactionSource = clearPress,
                                indication = LocalIndication.current,
                                enabled = clearEnabled,
                            ) {
                                resultCount = null
                                errorMessage = null
                                state.clearBookmarks()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(str.clearAll, color = Am.Warning, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(Modifier.weight(1f))

                    val closePress = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .testTag("mark_beats_cancel_button")
                            .height(48.dp)
                            .pressScale(closePress)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Am.Button)
                            .clickable(interactionSource = closePress, indication = LocalIndication.current, onClick = ::dismiss)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (running) str.cancel else str.close, color = Am.OnDark, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    val startPress = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .testTag("mark_beats_start_button")
                            .height(48.dp)
                            .pressScale(startPress)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Am.Accent)
                            .alpha(if (canDetect) 1f else 0.5f)
                            .clickable(
                                interactionSource = startPress,
                                indication = LocalIndication.current,
                                enabled = canDetect,
                                onClick = ::startDetection,
                            )
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(str.markBeats, color = Am.OnAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SensitivityPreset(
    label: String,
    target: Float,
    current: Float,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val active = kotlin.math.abs(current - target) < 0.08f
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .weight(1f)
            .height(48.dp)
            .pressScale(press)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Am.Accent else Am.PanelInset)
            .alpha(if (enabled) 1f else 0.55f)
            .clickable(interactionSource = press, indication = LocalIndication.current, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (active) Am.OnAccent else Am.OnDark,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModeSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxHeight()
            .pressScale(press, pressed = 0.97f)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Am.Accent else Color.Transparent)
            .alpha(if (enabled) 1f else 0.55f)
            .clickable(interactionSource = press, indication = LocalIndication.current, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Am.OnAccent else Am.OnDarkDim,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
