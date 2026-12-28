package app.clearmotion.ui.editor

import app.clearmotion.platform.BackHandler
import androidx.compose.runtime.SideEffect
import app.clearmotion.editor.KeyTarget
import app.clearmotion.editor.toggleKeyframe
import app.clearmotion.editor.deleteSpeedKeyframes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import app.clearmotion.audio.gain
import app.clearmotion.model.PropRef
import app.clearmotion.model.contours
import app.clearmotion.model.SpeedRef
import app.clearmotion.model.atVideoTime
import app.clearmotion.ui.editor.panels.SpeedPanel
import app.clearmotion.model.formatColor
import app.clearmotion.ui.editor.panels.EasingPanel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearmotion.editor.EditorPanel
import app.clearmotion.editor.EditorState
import app.clearmotion.editor.KeypadRequest
import app.clearmotion.editor.editDrawing
import app.clearmotion.editor.editPoints
import app.clearmotion.editor.split
import app.clearmotion.editor.stepBack
import app.clearmotion.editor.trimEnd
import app.clearmotion.editor.trimStart
import app.clearmotion.ui.editor.panels.BlendingPanel
import app.clearmotion.ui.editor.panels.BorderShadowPanel
import app.clearmotion.ui.editor.panels.CameraPanel
import app.clearmotion.ui.editor.panels.BorderShadowTabs
import app.clearmotion.ui.editor.panels.OpacityRef
import app.clearmotion.ui.editor.panels.borderShadowTarget
import app.clearmotion.ui.editor.panels.ColorFillPanel
import app.clearmotion.ui.editor.panels.EditShapePanel
import app.clearmotion.ui.editor.panels.MoveTransformPanel
import app.clearmotion.ui.editor.panels.PanelDark
import app.clearmotion.ui.editor.panels.PanelGreen
import app.clearmotion.ui.editor.panels.PanelIcon
import app.clearmotion.ui.editor.panels.PanelShape
import app.clearmotion.ui.editor.panels.dimmed
import app.clearmotion.ui.editor.panels.formatPlain
import app.clearmotion.ui.editor.panels.px
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.Presence
import app.clearmotion.ui.theme.Swap
import app.clearmotion.ui.theme.fadeBackground

@Composable
fun LayerTools(state: EditorState, modifier: Modifier = Modifier) {
    val str = LocalStrings.current
    val drawn = state.selected?.shape?.isEmpty() == true
    var properties by remember(state.selectedId) { mutableStateOf(false) }
    if (properties) {
        ElementProperties(state, { properties = false }, modifier)
        return
    }
    Column(modifier.background(Am.Panel).padding(start = 62.px, top = 42.px, end = 62.px)) {
        Row(Modifier.fillMaxWidth().height(107.px)) {
            SmallTool(PanelIcons.Speed, Modifier.width(183.px), ToolShape, enabled = state.selected?.mediaFill?.video == true || state.selected?.kind == "audio") { state.panel = EditorPanel.Speed }
            Spacer(Modifier.width(17.px))
            Row(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(3.px)) {
                SmallTool(PanelIcons.TrimLeft, Modifier.weight(1f), ToolShape.copy(topEnd = Square, bottomEnd = Square)) { state.trimStart() }
                SmallTool(PanelIcons.Split, Modifier.weight(1f), RoundedCornerShape(0.dp)) { state.split() }
                SmallTool(PanelIcons.TrimRight, Modifier.weight(1f), ToolShape.copy(topStart = Square, bottomStart = Square)) { state.trimEnd() }
            }
            Spacer(Modifier.width(17.px))
            val sound = state.selected?.let { it.kind == "audio" || it.mediaFill?.video == true } == true
            SmallTool(if (!sound || (state.selected?.gain ?: 1f) <= 0f) PanelIcons.AudioMuted else AudioIcons.Speaker, Modifier.width(183.px), ToolShape, enabled = sound) { state.volumeOpen = true }
        }
        Spacer(Modifier.height(28.px))
        if (state.selected?.kind == "audio") {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Column(Modifier.fillMaxSize().clip(ToolShape).background(Am.Button).clickable { openPresets(state) }, Arrangement.Center, Alignment.CenterHorizontally) {
                    PanelIcon(PanelIcons.Star, Am.OnDark, size = 28.dp)
                    Text(str.presets, color = ToolLabel, fontSize = 13.sp)
                }
                Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp, 28.dp).clip(ToolShape)
                    .background(Am.Button).clickable { state.effectBrowserOpen = true }, Alignment.Center) {
                    Text(str.ai, color = Am.OnDark, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(49.px))
            return@Column
        }
        if (state.selected?.kind == "camera") {
            Row(Modifier.fillMaxWidth().height(160.px), Arrangement.spacedBy(17.px)) {
                ToolButton(CameraOptions, str.cameraOptions, Modifier.weight(1f)) { state.panel = EditorPanel.Camera }
                ToolButton(MoveTransform, str.transform, Modifier.weight(1f)) { state.panel = EditorPanel.MoveTransform }
                ToolButton(Effects, str.effects, Modifier.weight(1f)) { state.effectIndex = -1; state.panel = EditorPanel.Effects }
            }
            Spacer(Modifier.height(17.px))
            ToolButton(Presets, str.presets, Modifier.fillMaxWidth().height(160.px)) { openPresets(state) }
            return@Column
        }
        Row(Modifier.fillMaxWidth().height(160.px), Arrangement.spacedBy(17.px)) {
            ToolButton(ColorFill, str.fillAndColor, Modifier.weight(1f)) { state.panel = EditorPanel.ColorFill }
            ToolButton(BorderShadow, str.frameAndShadow, Modifier.weight(1f)) { state.panel = EditorPanel.BorderShadow }
            ToolButton(Blending, str.opacityAndBlendMode, Modifier.weight(1f)) { state.panel = EditorPanel.Blending }
        }
        Spacer(Modifier.height(17.px))
        Row(Modifier.fillMaxWidth().height(160.px), Arrangement.spacedBy(17.px)) {
            ToolButton(MoveTransform, str.transform, Modifier.weight(1f)) { state.panel = EditorPanel.MoveTransform }
            if (state.selected?.kind == "text") ToolButton(EditText, str.editText, Modifier.weight(1f)) { state.panel = EditorPanel.EditText }
            else if (state.selected?.kind == "embedScene") {
                if (state.selected?.link != null) ToolButton(ElementPropsButton, str.assetProperties, Modifier.weight(1f)) { properties = true }
            }
            else if (state.selected?.kind == "drawing") ToolButton(EditDrawing, str.editDrawing, Modifier.weight(1f)) { state.editDrawing() }
            else if (drawn) ToolButton(EditPoints, str.editPoints, Modifier.weight(1f), enabled = state.selected?.contours != null) { state.editPoints() }
            else ToolButton(EditShape, str.editShape, Modifier.weight(1f)) { state.panel = EditorPanel.EditShape }
            ToolButton(Presets, str.presets, Modifier.weight(1f)) { openPresets(state) }
            ToolButton(Effects, str.effects, Modifier.weight(1f)) { state.effectIndex = -1; state.panel = EditorPanel.Effects }
        }
    }
}

private fun openPresets(state: EditorState) {
    state.playing = false
    state.presetsOpen = true
}

private val ToolShape = RoundedCornerShape(4.dp)
private val Square = androidx.compose.foundation.shape.CornerSize(0.dp)
private val ToolLabel get() = Am.OnDarkDim

private class Tool(val icon: ImageVector, val textSp: Float, val iconY: Float, val textY: Float)

private val ColorFill = Tool(PanelIcons.PaintBucket, 11f, 18.1f, 44.3f)
private val BorderShadow = Tool(PanelIcons.BorderShadow, 11f, 18.1f, 44.3f)
private val Blending = Tool(PanelIcons.Blending, 11f, 18.3f, 44.3f)
private val MoveTransform = Tool(PanelIcons.MoveTransform, 7.1f, 18.1f, 41.4f)
private val EditShape = Tool(PanelIcons.EditShape, 10.2f, 16f, 42.5f)
private val EditText = Tool(TextIcons.Edit, 10.8f, 16f, 42.5f)
private val ElementPropsButton = Tool(PanelIcons.EditShape, 7.1f, 16f, 42.5f)
private val EditPoints = Tool(PanelIcons.EditShape, 10.8f, 16f, 42.5f)
private val EditDrawing = Tool(PanelIcons.EditShape, 10.8f, 16f, 42.5f)
private val CameraOptions = Tool(PanelIcons.Camera, 8.9f, 19.4f, 42.5f)
private val Presets = Tool(PanelIcons.Star, 8.9f, 19.4f, 42.1f)
private val Effects = Tool(PanelIcons.Effects, 8.9f, 19.6f, 44.4f)

@Composable
private fun SmallTool(icon: ImageVector, modifier: Modifier, shape: RoundedCornerShape, enabled: Boolean = true, onClick: () -> Unit = {}) {
    Box(
        modifier.fillMaxHeight().then(if (enabled) Modifier else Modifier.dimmed()).clip(shape).background(Am.Button)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        PanelIcon(icon, Am.OnDark)
    }
}

@Composable
private fun ToolButton(tool: Tool, label: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit = {}) {
    Box(
        modifier.fillMaxHeight().then(if (enabled) Modifier else Modifier.dimmed()).clip(ToolShape).background(Am.Button)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        PanelIcon(tool.icon, Am.OnDark, Modifier.align(Alignment.TopCenter).offset(y = (tool.iconY - 12f).dp))
        Text(
            label, Modifier.align(Alignment.TopCenter).offset(y = (tool.textY - tool.textSp * 0.6f).dp),
            color = ToolLabel, fontSize = tool.textSp.sp, lineHeight = (tool.textSp * 1.2f).sp, maxLines = 1, softWrap = false,
        )
    }
}

@Composable
fun LayerPanel(state: EditorState, modifier: Modifier = Modifier) {
    val str = LocalStrings.current
    val selected = state.selected ?: return
    val panel = state.panel
    val layer = if (panel == EditorPanel.Speed) selected.atVideoTime(state.sampleMs, state.scene.fps) else selected
    if (panel == EditorPanel.Effects) {
        app.clearmotion.ui.editor.panels.EffectsPanel(state, modifier)
        return
    }
    val move = panel == EditorPanel.MoveTransform
    var tab by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var askDeleteSpeed by remember { mutableStateOf(false) }
    val named = panel != EditorPanel.EditShape && panel != EditorPanel.Camera
    val known = if (!named) null else when {
        move -> TransformTargets[tab]
        panel == EditorPanel.Speed -> KeyTarget(SpeedRef, layer.node["speed"] ?: "1")
        panel == EditorPanel.ColorFill && layer.fillType == "color" -> KeyTarget(PropRef.FillColor, formatColor(layer.fillColor))
        panel == EditorPanel.BorderShadow -> borderShadowTarget(layer)
        panel == EditorPanel.Blending -> KeyTarget(OpacityRef, "1.000000")
        else -> null
    }
    if (named) SideEffect { state.keyTarget = known }
    if (state.easingOpen) {
        EasingPanel(state, modifier)
        return
    }
    val target = if (named) known else state.keyTarget
    if (askDeleteSpeed) AlertDialog(onDismissRequest = { askDeleteSpeed = false }, title = { Text(str.removeEveryKeyframe) },
        confirmButton = { TextButton({ askDeleteSpeed = false; state.deleteSpeedKeyframes() }) { Text(str.delete, color = Am.Accent) } },
        dismissButton = { TextButton({ askDeleteSpeed = false }) { Text(str.cancel, color = Am.Accent) } }, containerColor = Am.Field, titleContentColor = Am.OnDark, textContentColor = Am.OnDark)
    Row(modifier.background(Am.Panel)) {
        Column(Modifier.width(168.px).heightIn(max = PanelHeight).fillMaxHeight()) {
            FrameButton(PanelIcons.Back, Modifier.weight(1f).fillMaxWidth()) { state.stepBack() }
            if (target == null) {
                FrameButton(PanelIcons.Keyframe, Modifier.weight(1f).fillMaxWidth().dimmed(), enabled = false)
                FrameButton(PanelIcons.Easing, Modifier.weight(1f).fillMaxWidth().dimmed(), enabled = false)
            } else {
                val onKeyframe = layer.onKeyframe(target.ref)
                FrameButton(if (onKeyframe) PanelIcons.KeyframeRemove else PanelIcons.Keyframe, Modifier.weight(1f).fillMaxWidth()) {
                    if (panel == EditorPanel.Speed && onKeyframe) askDeleteSpeed = true else state.toggleKeyframe()
                }
                FrameButton(PanelIcons.Easing, Modifier.weight(1f).fillMaxWidth()) { if (layer.easing(target.ref) != null) state.easingOpen = true else state.easingHint = true }
            }
            if (move) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    FrameButton(PanelIcons.More, Modifier.fillMaxSize()) { menuOpen = true }
                    Presence(menuOpen) { TransformMenu(state, tab) { menuOpen = false } }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().background(if (move) Am.PanelInset else Am.Panel)) {
            if (panel == EditorPanel.BorderShadow) BorderShadowTabs(Modifier.align(Alignment.CenterEnd).width(168.px).fillMaxHeight().background(Am.Panel))
            when (panel) {
                EditorPanel.MoveTransform -> Swap(tab, Modifier.fillMaxSize(), rise = 0.dp) { MoveTransformPanel(state, layer, tab, Modifier.fillMaxSize()) }
                EditorPanel.ColorFill -> ColorFillPanel(state, layer, Modifier.fillMaxSize())
                EditorPanel.EditShape -> EditShapePanel(state, layer, Modifier.fillMaxSize())
                EditorPanel.Speed -> SpeedPanel(state, layer, Modifier.fillMaxSize())
                EditorPanel.BorderShadow -> BorderShadowPanel(state, layer, Modifier.fillMaxSize())
                EditorPanel.Blending -> BlendingPanel(state, layer, Modifier.fillMaxSize())
                EditorPanel.Camera -> CameraPanel(state, layer, Modifier.fillMaxSize())
                EditorPanel.Tools, EditorPanel.EditText, EditorPanel.Effects -> {}
            }
            Box(Modifier.width(2.px).fillMaxHeight().background(PanelDark))
            if (move) Box(Modifier.align(Alignment.CenterEnd).width(2.px).fillMaxHeight().background(PanelDark))
        }
        if (move) {
            Column(Modifier.width(168.px).fillMaxHeight()) {
                listOf(PanelIcons.TabMove, PanelIcons.TabRotate, PanelIcons.TabSize, PanelIcons.TabSkew).forEachIndexed { i, icon ->
                    val usable = i < 2 || selected.kind != "camera"
                    Box(Modifier.weight(1f).fillMaxWidth().then(if (usable) Modifier.clickable { tab = i } else Modifier.dimmed()).padding(start = 10.px, end = 11.px, top = 11.px, bottom = 11.px)) {
                        Box(
                            Modifier.fillMaxSize().clip(PanelShape).fadeBackground(tab == i, PanelDark),
                            contentAlignment = Alignment.Center,
                        ) {
                            PanelIcon(icon, if (tab == i) Am.Accent else Am.OnDark)
                        }
                    }
                }
            }
        }
    }
}

internal val TransformTargets = listOf(
    KeyTarget(PropRef.Location, "0.000000,0.000000,0.000000"),
    KeyTarget(PropRef.Rotation, "0.000000"),
    KeyTarget(PropRef.Scale, "1.000000,1.000000"),
    KeyTarget(PropRef.Skew, "0.000000,0.000000"),
)

@Composable
private fun FrameButton(icon: ImageVector, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit = {}) {
    Box(modifier.then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier), contentAlignment = Alignment.Center) {
        PanelIcon(icon, Am.OnDark)
    }
}

@Composable
fun ValueKeypad(request: KeypadRequest, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val fields = request.fields
    if (fields.isEmpty()) return
    var active by remember(request) { mutableIntStateOf(request.active.coerceIn(0, fields.lastIndex)) }
    val texts = remember(request) { mutableStateListOf<String>().apply { fields.forEach { add(formatPlain(it.value)) } } }
    var selected by remember(request) { mutableStateOf(true) }

    fun type(c: Char) {
        val t = texts[active]
        texts[active] = when {
            selected -> if (c == '.') "0." else "$c"
            c == '.' -> if ('.' in t) t else if (t.isEmpty() || t == "-") t + "0." else "$t."
            t == "0" -> "$c"
            t == "-0" -> "-$c"
            t.length >= MAX_DIGITS -> t
            else -> t + c
        }
        selected = false
    }
    fun backspace() {
        texts[active] = if (selected) "" else texts[active].dropLast(1)
        selected = false
    }
    fun flipSign() {
        val t = texts[active]
        texts[active] = if (t.startsWith("-")) t.drop(1) else "-$t"
        selected = false
    }
    fun done() {
        request.onDone(fields.indices.map { texts[it].toFloatOrNull() ?: fields[it].value })
        onClose()
    }

    BackHandler(onBack = onClose)
    val silent = remember { MutableInteractionSource() }
    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF11131A).copy(alpha = 0.8f)).clickable(silent, null, onClick = onClose))
        Column(Modifier.fillMaxWidth().height(247.dp).background(Am.TimelineBg).clickable(silent, null) {}.padding(horizontal = 6.dp)) {
            Spacer(Modifier.height(7.5.dp))
            Row(Modifier.height(40.dp), Arrangement.spacedBy(5.dp)) {
                fields.forEachIndexed { i, field ->
                    KeypadBox(
                        field.label, texts[i], KeypadLabels[i % KeypadLabels.size], i == active, selected,
                        Modifier.weight(1f),
                    ) {
                        active = i
                        selected = true
                    }
                }
            }
            Spacer(Modifier.height(12.8.dp))
            KeyGrid(::type, ::backspace, ::flipSign, ::done)
        }
    }
}

private const val MAX_DIGITS = 12
private val KeypadLabels get() = listOf(PanelGreen, Am.OnDark, Am.Cool)
private val KeyShape = RoundedCornerShape(4.dp)

@Composable
private fun KeypadBox(label: String, text: String, labelColor: Color, active: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxHeight().clip(KeyShape).background(if (active) PanelDark else Am.PanelInset)
            .then(if (active) Modifier.border(1.dp, PanelGreen, KeyShape) else Modifier)
            .clickable(onClick = onClick),
    ) {
        Text(label, Modifier.padding(start = 5.dp, top = 5.dp), color = labelColor, fontSize = 10.5.sp, maxLines = 1, softWrap = false)
        Text(
            text,
            Modifier.align(Alignment.BottomEnd).padding(end = 7.dp, bottom = 1.dp)
                .then(if (active && selected) Modifier.background(Am.CoolDeep) else Modifier),
            color = Am.OnDark, fontSize = 17.5.sp, maxLines = 1, softWrap = false,
        )
    }
}

@Composable
private fun KeyGrid(onDigit: (Char) -> Unit, onBackspace: () -> Unit, onSign: () -> Unit, onDone: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(174.2.dp)) {
            val gap = 5.dp
            val w = (maxWidth - gap * 3) / 4
            val h = 39.8.dp
            fun at(col: Int, row: Int, rows: Int = 1) = Modifier.offset((w + gap) * col, (h + gap) * row).size(w, h * rows + gap * (rows - 1))

            val digits = listOf("789", "456", "123")
            digits.forEachIndexed { row, chars ->
                chars.forEachIndexed { col, c -> KeyCap(at(col, row), DigitKey, { onDigit(c) }) { KeyText(c.toString()) } }
            }
            KeyCap(at(0, 3), SymbolKey, onSign) { KeyText("\u00B1") }
            KeyCap(at(1, 3), DigitKey, { onDigit('0') }) { KeyText("0") }
            KeyCap(at(2, 3), SymbolKey, { onDigit('.') }) { KeyText(".") }
            KeyCap(at(3, 0), SymbolKey, onBackspace) { PanelIcon(PanelIcons.Backspace, Am.OnDark) }
            KeyCap(at(3, 1, 3), TickKey, onDone) { PanelIcon(PanelIcons.Check, Am.OnDark, size = 30.dp) }
        }
    }
}

private val DigitKey get() = Am.KeyDigit
private val SymbolKey get() = Am.KeySymbol
private val TickKey get() = Am.Well

@Composable
private fun KeyCap(modifier: Modifier, color: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier.shadow(2.dp, KeyShape).clip(KeyShape).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        content()
    }
}

@Composable
private fun KeyText(text: String) {
    Text(text, color = Am.OnDark, fontSize = 21.5.sp, maxLines = 1, softWrap = false)
}
