package app.clearmotion.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.clearmotion.editor.EditorState
import app.clearmotion.editor.addImage
import app.clearmotion.editor.addVideo
import app.clearmotion.media.mediaDeclaration
import app.clearmotion.media.mediaThumbnail
import app.clearmotion.media.cachedMediaThumbnail
import app.clearmotion.media.persistPickedMediaUri
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.theme.Am
import kotlinx.coroutines.launch

@Composable
internal fun MediaTab(state: EditorState, modifier: Modifier, library: AddLibrary) {
    val context = LocalContext.current
    val str = LocalStrings.current
    val scope = rememberCoroutineScope()
    var album by remember { mutableStateOf<String?>(null) }
    var albumsOpen by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var permTick by remember { mutableIntStateOf(0) }
    val files = library.media
    LaunchedEffect(files) { if (album != null && files.none { it.albumId == album }) album = null }
    fun granted(name: String) = context.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
    val fullAccess = remember(permTick, library.mediaRevision) {
        if (Build.VERSION.SDK_INT < 33) granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        else granted(Manifest.permission.READ_MEDIA_IMAGES) && granted(Manifest.permission.READ_MEDIA_VIDEO)
    }
    val partialAccess = remember(permTick, library.mediaRevision) {
        Build.VERSION.SDK_INT >= 34 && !fullAccess && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    }
    val anyAccess = remember(permTick, library.mediaRevision) {
        if (Build.VERSION.SDK_INT < 33) granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        else fullAccess || partialAccess || granted(Manifest.permission.READ_MEDIA_IMAGES) || granted(Manifest.permission.READ_MEDIA_VIDEO)
    }
    val requestedPerms = remember {
        when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permTick++
        library.mediaRevision++
        state.engine.refreshMedia()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                adding = true
                try {
                    val usableUri = persistPickedMediaUri(context, uri)
                    mediaDeclaration(context, usableUri)?.let { if (it.type.startsWith("video/")) state.addVideo(it) else state.addImage(it) }
                } finally { adding = false }
            }
        }
    }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("media", android.content.Context.MODE_PRIVATE)
        if (!prefs.getBoolean("asked", false) && !fullAccess && !partialAccess) {
            prefs.edit().putBoolean("asked", true).apply()
            permission.launch(requestedPerms)
        }
    }
    fun requestOrOpenSettings() {
        val prefs = context.getSharedPreferences("media", android.content.Context.MODE_PRIVATE)
        val count = prefs.getInt("askCount", 0)
        val activity = context as? android.app.Activity
        val canPrompt = count < 2 || (activity != null && requestedPerms.any { activity.shouldShowRequestPermissionRationale(it) })
        if (canPrompt) {
            prefs.edit().putInt("askCount", count + 1).apply()
            permission.launch(requestedPerms)
        } else {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
    val filtered = remember(files, album) { files.filter { album == null || it.albumId == album } }
    LazyHorizontalGrid(GridCells.Fixed(2), modifier.clipToBounds(), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
        item(key = "albums") {
            Column(Modifier.width(97.dp).padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.fillMaxWidth().weight(1f).background(Am.Well).semantics { contentDescription = str.viewAll }.clickable {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }, Alignment.Center) { MediaGridIcon(Modifier.size(24.dp)) }
                Box(Modifier.fillMaxWidth().weight(1f).background(Am.Well).clickable { albumsOpen = true }, Alignment.Center) {
                    Text(files.firstOrNull { it.albumId == album }?.album ?: str.all, color = Am.OnDark, fontSize = 16.sp, maxLines = 1)
                    MediaAlbumArrow(Modifier.align(Alignment.TopEnd).padding(3.dp).size(6.dp))
                    if (albumsOpen) Popup(onDismissRequest = { albumsOpen = false }, properties = PopupProperties(focusable = true)) {
                        Column(Modifier.width(220.dp).heightIn(max = 300.dp).background(Am.Field).verticalScroll(rememberScrollState())) {
                            val albums = listOf(null to str.all) + files.distinctBy { it.albumId }.map { it.albumId to it.album }
                            albums.forEach { (id, name) ->
                                Box(Modifier.fillMaxWidth().height(44.dp).clickable { album = id; albumsOpen = false }.padding(horizontal = 16.dp), Alignment.CenterStart) {
                                    Text(name, color = Am.OnDark, fontSize = 15.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item(key = "browse_media") {
                Box(Modifier.size(97.dp).padding(4.dp).clip(RoundedCornerShape(8.dp)).background(Am.Well)
                    .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(6.dp)) {
                        Icon(ChromeIcons.MediaTab, contentDescription = str.browseFiles, modifier = Modifier.size(22.dp), tint = Am.Accent)
                        Spacer(Modifier.height(4.dp))
                        Text(str.pickPhotoVideo, color = Am.OnDark, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
            item(key = "access_media") {
                val label = when {
                    !anyAccess -> str.allowMedia
                    partialAccess -> str.allowMore
                    album != null -> str.showAll
                    else -> str.refresh
                }
                Box(Modifier.size(97.dp).padding(4.dp).clip(RoundedCornerShape(8.dp)).background(Am.Well).clickable {
                    when {
                        !anyAccess || partialAccess -> requestOrOpenSettings()
                        album != null -> album = null
                        else -> { library.mediaRevision++; state.engine.refreshMedia() }
                    }
                }, Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(6.dp)) {
                        Icon(ChromeIcons.Plus, contentDescription = label, modifier = Modifier.size(22.dp), tint = Am.OnDark)
                        Spacer(Modifier.height(4.dp))
                        Text(label, color = Am.OnDarkDim, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
        items(filtered, key = { it.uri.toString() }) { file ->
            val bitmap by produceState<android.graphics.Bitmap?>(cachedMediaThumbnail(file.uri), file.uri, file.modified, library.mediaRevision) { value = mediaThumbnail(context, file.uri) }
            Box(Modifier.size(97.dp).background(Color.Black).clickable(enabled = !adding) {
                scope.launch {
                    adding = true
                    try { mediaDeclaration(context, file.uri)?.let { if (file.video) state.addVideo(it) else state.addImage(it) } } finally { adding = false }
                }
            }) {
                bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                if (file.video) {
                    MediaPlayIcon(Modifier.align(Alignment.BottomStart).padding(5.dp).size(12.dp))
                    val seconds = file.durationMs / 1000
                    Text("${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
                        Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color(0x66000000)), color = Color.White, fontSize = 10.sp)
                }
            }
        }
    }
}
