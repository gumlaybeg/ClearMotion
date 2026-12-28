package app.clearmotion.ui.editor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearmotion.audio.audioDeclaration
import app.clearmotion.editor.EditorState
import app.clearmotion.editor.addAudio
import app.clearmotion.media.persistPickedMediaUri
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.theme.Am
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val TilePalettes = listOf(
    0xFF85A776 to 0xFF8C7968, 0xFFE9B96A to 0xFF895060, 0xFFD26E72 to 0xFF772F54, 0xFFB1BD93 to 0xFF4F8F7A,
)

@Composable
internal fun AudioTab(state: EditorState, modifier: Modifier, library: AddLibrary) {
    val context = LocalContext.current
    val str = LocalStrings.current
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var permTick by remember { mutableIntStateOf(0) }
    val files = library.audio
    val audioPerm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val hasPermission = remember(permTick, library.audioRevision) {
        context.checkSelfPermission(audioPerm) == PackageManager.PERMISSION_GRANTED
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permTick++
        library.audioRevision++
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                adding = true
                try {
                    val usableUri = persistPickedMediaUri(context, uri)
                    audioDeclaration(context, usableUri)?.let { state.addAudio(it) }
                } finally { adding = false }
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("media", Context.MODE_PRIVATE)
        if (!hasPermission && !prefs.getBoolean("askedAudio", false)) {
            prefs.edit().putBoolean("askedAudio", true).apply()
            permission.launch(audioPerm)
        }
    }
    fun requestOrOpenSettings() {
        val prefs = context.getSharedPreferences("media", Context.MODE_PRIVATE)
        val count = prefs.getInt("askAudioCount", 0)
        val activity = context as? android.app.Activity
        val canPrompt = count < 2 || (activity != null && activity.shouldShowRequestPermissionRationale(audioPerm))
        if (canPrompt) {
            prefs.edit().putInt("askAudioCount", count + 1).apply()
            permission.launch(audioPerm)
        } else {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
    val preview = remember { SoundPreview(context) }
    DisposableEffect(Unit) { onDispose { preview.stop() } }

    LazyHorizontalGrid(GridCells.Fixed(2), modifier.clipToBounds()) {
        item(key = "viewAll") {
            Box(Modifier.width(80.dp).fillMaxHeight(), Alignment.Center) {
                Column(
                    Modifier.size(75.dp).clip(RoundedCornerShape(6.dp)).background(Am.Well).clickable { picker.launch(arrayOf("audio/*")) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    MediaGridIcon(Modifier.size(20.dp))
                    Text(str.viewAll, Modifier.padding(top = 4.dp), color = Am.OnDark, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
        item(key = "speech") {
            Box(Modifier.width(80.dp).fillMaxHeight(), Alignment.Center) {
                Column(
                    Modifier.size(75.dp).clip(RoundedCornerShape(6.dp)).background(Am.Well).clickable { speaking = true }.padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(ChromeIcons.Captions, null, Modifier.size(20.dp), tint = Am.OnDark)
                    Text(str.textToSpeechTwoLine, Modifier.padding(top = 3.dp), color = Am.OnDark, fontSize = 10.sp, lineHeight = 12.sp, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
        if (files.isEmpty()) {
            item(key = "browse_audio") {
                Box(Modifier.width(80.dp).fillMaxHeight(), Alignment.Center) {
                    Column(
                        Modifier.size(75.dp).clip(RoundedCornerShape(6.dp)).background(Am.Well).clickable { picker.launch(arrayOf("audio/*")) }.padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(ChromeIcons.AudioTab, contentDescription = str.browseAudio, modifier = Modifier.size(20.dp), tint = Am.Accent)
                        Spacer(Modifier.height(3.dp))
                        Text(str.pickAudio, color = Am.OnDark, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
            item(key = "access_audio") {
                val label = if (!hasPermission) str.allowAudio else str.refresh
                Box(Modifier.width(80.dp).fillMaxHeight(), Alignment.Center) {
                    Column(
                        Modifier.size(75.dp).clip(RoundedCornerShape(6.dp)).background(Am.Well).clickable {
                            if (!hasPermission) requestOrOpenSettings() else library.audioRevision++
                        }.padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(ChromeIcons.Plus, contentDescription = label, modifier = Modifier.size(20.dp), tint = Am.OnDark)
                        Spacer(Modifier.height(3.dp))
                        Text(label, color = Am.OnDarkDim, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
        items(files, key = { it.uri.toString() }) { file ->
            val (top, bottom) = TilePalettes[file.title.hashCode().mod(TilePalettes.size)]
            val playing = preview.uri == file.uri
            Box(Modifier.width(80.dp).fillMaxHeight(), Alignment.Center) {
                Box(
                    Modifier.size(75.dp).clip(RoundedCornerShape(2.dp))
                        .background(Brush.verticalGradient(listOf(Color(top), Color(bottom))))
                        .then(if (playing) Modifier.border(2.dp, Am.Accent, RoundedCornerShape(2.dp)) else Modifier)
                        .clickable { preview.toggle(file.uri) },
                ) {
                    WaveformArt(file.title.hashCode(), Modifier.align(Alignment.Center).fillMaxWidth().height(30.dp))
                    Text(file.title, Modifier.padding(start = 3.dp, top = 0.5.dp).fillMaxWidth(), color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                    Text(duration(file.durationMs), Modifier.padding(start = 3.dp, top = 15.dp).fillMaxWidth(), color = Color.White, fontSize = 9.sp, maxLines = 1)
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(26.dp).background(Color(0x32000000))
                            .clickable(enabled = !adding) {
                                scope.launch { adding = true; try { audioDeclaration(context, file.uri)?.let { state.addAudio(it) } } finally { adding = false } }
                            },
                        Alignment.Center,
                    ) { Icon(ChromeIcons.Plus, str.add, Modifier.size(16.dp), tint = Color.White) }
                }
            }
        }
    }
    if (speaking) VoiceSheet(state) { speaking = false }
}

private fun duration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

@Composable
private fun WaveformArt(seed: Int, modifier: Modifier) {
    Canvas(modifier) {
        val gap = 3.dp.toPx()
        var x = gap
        var i = 0
        while (x < size.width - gap) {
            val h = size.height * (0.15f + 0.85f * abs(sin((i + seed % 7) * 0.45f) * sin(i * 0.17f + 1f)))
            drawLine(Color.White.copy(alpha = 0.55f), Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), 1.dp.toPx())
            x += gap; i++
        }
    }
}

private class SoundPreview(private val context: Context) {
    private var player: MediaPlayer? = null
    var uri by mutableStateOf<Uri?>(null)
        private set

    fun toggle(next: Uri) {
        val same = uri == next
        stop()
        if (same) return
        try {
            player = MediaPlayer().apply {
                setDataSource(context, next)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { stop() }
                setOnErrorListener { _, _, _ -> stop(); true }
                prepareAsync()
            }
            uri = next
        } catch (_: Exception) { stop() }
    }

    fun stop() {
        player?.release()
        player = null
        uri = null
    }
}
