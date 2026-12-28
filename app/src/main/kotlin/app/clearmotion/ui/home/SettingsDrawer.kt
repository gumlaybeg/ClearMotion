package app.clearmotion.ui.home

import app.clearmotion.platform.Formatter
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import app.clearmotion.platform.Context
import app.clearmotion.platform.LocalContext
import app.clearmotion.platform.Toast
import app.clearmotion.platform.Uri
import app.clearmotion.platform.rememberDocumentPicker
import app.clearmotion.ui.theme.Themes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearmotion.ai.CaptionModel
import app.clearmotion.library.AppSettings
import app.clearmotion.ui.i18n.AppTranslations
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.i18n.Strings
import app.clearmotion.ui.i18n.themeDisplayLabel
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.pressScale
import app.clearmotion.ui.editor.panels.ThinSwitch

private val PanelColor get() = Am.HomePanel
private val PanelShape = RoundedCornerShape(12.dp)
private val DividerColor get() = Am.HomeLine
private val ListLineColor get() = Am.NavyLine
private val ChosenRow get() = Am.NavyHi

@Composable
fun SettingsDrawer(settings: AppSettings, onShowTutorial: () -> Unit = {}) {
    val s = LocalStrings.current
    var transfer by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    var demoNote by remember { mutableStateOf(false) }
    ModalDrawerSheet(
        Modifier.width(280.dp), drawerShape = RectangleShape, drawerContainerColor = Am.HomeDrawer,
        windowInsets = WindowInsets(0),
    ) {
        Column(Modifier.fillMaxWidth().background(Am.Card).statusBarsPadding().padding(bottom = 8.dp)) {
            Text(
                s.settings, Modifier.fillMaxWidth().height(50.dp).wrapContentHeight(Alignment.CenterVertically).padding(start = 11.dp),
                color = Am.HomeInk, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            )
            Column(Modifier.padding(horizontal = 6.dp).fillMaxWidth().clip(PanelShape).background(PanelColor)) {
                SwitchRow(s.draftQualityPreview, settings.lowQualityPreview, enabled = true) { settings.lowQualityPreview = it }
                SwitchRow(s.demoMode, settings.demoMode, enabled = true) { settings.demoMode = it; demoNote = it }
                SwitchRow(s.openXmlProjects, settings.xmlUpload, enabled = true) { settings.xmlUpload = it }
                Divider(15.dp)
                DurationRow(settings, s)
                SwitchRow(s.darkMode, settings.darkMode, enabled = true) { settings.darkMode = it }
                ThemeRow(settings, s)
                LanguageRow(settings, s)
                Spacer(Modifier.height(10.dp))
                Divider(10.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                    s.playbackResampling, Modifier.padding(start = 10.dp), color = Am.HomeMid, fontSize = 13.sp, lineHeight = 18.sp,
                )
                Spacer(Modifier.height(10.dp))
                ResamplingChoices(settings, s)
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(15.dp))
            if (app.clearmotion.transfer.SEND_TO_MAC_ENABLED) {
                LinkRow(app.clearmotion.platform.transferLabel()) { transfer = true }
                Spacer(Modifier.height(8.dp))
            }
            LinkRow(s.appTutorial, onClick = onShowTutorial)
            Spacer(Modifier.height(8.dp))
            LinkRow(s.about) { about = true }
            CaptionModelRow(s)
        }
    }
    if (transfer) app.clearmotion.platform.TransferDialog { transfer = false }
    if (about) AboutScreen { about = false }
    if (demoNote) AlertDialog(
        onDismissRequest = { demoNote = false },
        title = { Text(s.demoModeOnTitle, color = Am.HomeTitle) },
        text = { Text(s.demoModeOnBody, color = Am.HomeTitle) },
        confirmButton = { TextButton({ demoNote = false }) { Text(s.ok, color = Am.HomeTitle) } },
        containerColor = Am.Card,
    )
}

@Composable
private fun CaptionModelRow(s: Strings) {
    val context = LocalContext.current
    var bytes by remember { mutableLongStateOf(CaptionModel.file(context).length()) }
    if (bytes == 0L) return
    Spacer(Modifier.height(15.dp))
    Row(
        Modifier.padding(horizontal = 6.dp).fillMaxWidth().height(48.dp).clip(PanelShape).background(PanelColor)
            .clickable { CaptionModel.remove(context); bytes = CaptionModel.file(context).length() }.padding(start = 15.dp, end = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(s.removeCaptionModel, Modifier.weight(1f), color = Am.HomeInk, fontSize = 13.sp)
        Text(Formatter.formatShortFileSize(context, bytes), color = Am.HomeMid, fontSize = 13.sp)
    }
}

@Composable
private fun Divider(inset: androidx.compose.ui.unit.Dp) {
    Box(Modifier.padding(horizontal = inset).fillMaxWidth().height(1.dp).background(DividerColor))
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Row(
        Modifier.padding(horizontal = 6.dp).fillMaxWidth().height(48.dp).pressScale(press)
            .clip(PanelShape).background(PanelColor)
            .clickable(interactionSource = press, indication = LocalIndication.current, onClick = onClick)
            .padding(start = 15.dp, end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = Am.HomeInk, fontSize = 13.sp)
        Icon(HomeIcons.ChevronRight, null, Modifier.size(24.dp), tint = Am.HomeMid)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).alpha(if (enabled) 1f else 0.35f).padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = Am.HomeInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        RefSwitch(checked, enabled, onChange)
    }
}

@Composable
private fun RefSwitch(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) =
    ThinSwitch(checked, enabled = enabled, offTrack = Am.SwitchOff, onTrack = Am.HomeAccent, onThumb = Color.White, onChange = onChange)

@Composable
private fun DurationRow(settings: AppSettings, s: Strings) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s.newLayerLength, Modifier.weight(1f), color = Am.HomeInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.size(90.dp, 40.dp)) {
            Row(
                Modifier.fillMaxSize().clip(shape).background(Am.Card).clickable { open = true }.padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${settings.defaultLayerDuration}s", Modifier.weight(1f), color = Am.HomeTitle, fontSize = 16.sp)
                Icon(HomeIcons.ChevronDown, null, Modifier.size(24.dp), tint = Am.HomeTitle)
            }
            RefMenu(open, { open = false }, Am.Navy, shape, Modifier.width(90.dp), maxHeight = 327.dp) {
                AppSettings.LAYER_DURATIONS.forEachIndexed { i, seconds ->
                    val chosen = seconds == settings.defaultLayerDuration
                    Box(
                        Modifier.fillMaxWidth().height(48.dp).background(if (chosen) ChosenRow else Color.Transparent)
                            .clickable { settings.defaultLayerDuration = seconds; open = false }.padding(start = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text("${seconds}s", color = Am.OnNavy, fontSize = 16.sp)
                    }
                    if (i < AppSettings.LAYER_DURATIONS.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(ListLineColor))
                }
            }
        }
    }
}

@Composable
private fun ThemeRow(settings: AppSettings, s: Strings) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val picker = rememberDocumentPicker { uri ->
        if (uri != null) {
            val failure = runCatching { settings.importTheme(readThemeText(context, uri, s)) }.exceptionOrNull()
            if (failure != null) Toast.makeText(context, failure.message ?: s.couldNotReadFile, Toast.LENGTH_LONG).show()
        }
    }
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s.theme, Modifier.weight(1f), color = Am.HomeInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.size(150.dp, 40.dp)) {
            Row(
                Modifier.fillMaxSize().clip(shape).background(Am.Card).clickable { open = true }.padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.themeDisplayLabel(settings.theme, settings.themeLabel), Modifier.weight(1f), color = Am.HomeTitle, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(HomeIcons.ChevronDown, null, Modifier.size(24.dp), tint = Am.HomeTitle)
            }
            RefMenu(open, { open = false }, Am.Navy, shape, Modifier.width(210.dp), maxHeight = 327.dp) {
                for ((id, label) in settings.themes) ThemeItem(s.themeDisplayLabel(id, label), id == settings.theme) { settings.theme = id; open = false }
                Box(Modifier.fillMaxWidth().height(1.dp).background(ListLineColor))
                ThemeItem(s.importThemeFile, false) { open = false; picker.launch() }
            }
        }
    }
}

@Composable
private fun LanguageRow(settings: AppSettings, s: Strings) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val currentLabel = AppTranslations.nativeName(settings.language, s)
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s.language, Modifier.weight(1f), color = Am.HomeInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.size(150.dp, 48.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier.testTag("language_selector").fillMaxWidth().height(48.dp).clip(shape).background(Am.Card).clickable { open = true }.padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(currentLabel, Modifier.weight(1f), color = Am.HomeTitle, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(HomeIcons.ChevronDown, null, Modifier.size(24.dp), tint = Am.HomeTitle)
            }
            RefMenu(open, { open = false }, Am.Navy, shape, Modifier.width(220.dp), maxHeight = 340.dp) {
                ThemeItem(s.followSystem, settings.language == "system") { settings.language = "system"; open = false }
                Box(Modifier.fillMaxWidth().height(1.dp).background(ListLineColor))
                for (lang in AppTranslations.languages) {
                    ThemeItem(lang.nativeName, settings.language == lang.code) { settings.language = lang.code; open = false }
                }
            }
        }
    }
}

@Composable
private fun ThemeItem(label: String, chosen: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(48.dp).background(if (chosen) ChosenRow else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, color = Am.OnNavy, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

private fun readThemeText(context: Context, uri: Uri, s: Strings): String {
    val stream: java.io.InputStream? = try { context.contentResolver.openInputStream(uri) } catch (e: Exception) { null }
    val bytes = stream?.use { it.readNBytes(Themes.MAX_BYTES + 1) } ?: throw IllegalArgumentException(s.couldNotOpenFile)
    require(bytes.size <= Themes.MAX_BYTES) { s.notAThemeFile }
    return String(bytes, Charsets.UTF_8)
}

@Composable
private fun ResamplingChoices(settings: AppSettings, s: Strings) {
    val shape = RoundedCornerShape(9.dp)
    Row(Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(48.dp).background(Am.Card, shape).padding(3.dp)) {
        for ((index, label) in listOf(s.resamplingLow, s.resamplingHigh, s.resamplingUltra).withIndex()) {
            val selected = index == settings.audioResampling
            Box(
                Modifier.weight(1f).fillMaxHeight().background(if (selected) Am.Navy else Color.Transparent, shape).clickable { settings.audioResampling = index },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (selected) Am.OnNavyAccent else Am.HomeTitle, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
