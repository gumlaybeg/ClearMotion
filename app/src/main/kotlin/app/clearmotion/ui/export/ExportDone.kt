package app.clearmotion.ui.export
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearmotion.export.ExportKind
import app.clearmotion.export.ExportResult
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.i18n.Strings
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.enterFade
import app.clearmotion.ui.theme.presence

@Composable
fun DoneScreen(kind: ExportKind, result: ExportResult, onClose: () -> Unit, onShare: () -> Unit) {
    val str = LocalStrings.current
    app.clearmotion.platform.ExportBars(dark = true, running = false)
    Column(Modifier.fillMaxSize().presence().enterFade(10.dp).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(str.savedToStorage, color = Am.OnNavy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(result.where, color = Am.OnNavy.copy(alpha = 0.7f), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(Am.Scrim)) {
            app.clearmotion.platform.ExportMediaPreview(kind, result.uris)
        }
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            BottomButton(shareLabel(kind, str), ExportIcons.Share, onShare)
            BottomButton(str.ok, null, onClose)
        }
    }
}

private fun shareLabel(kind: ExportKind, str: Strings) = when (kind) {
    ExportKind.Video -> str.shareVideo
    ExportKind.Gif -> str.shareGif
    ExportKind.Sequence -> str.shareFrameSequence
    ExportKind.Frame -> str.shareImage
    ExportKind.Xml -> str.shareProjectXml
    ExportKind.Package -> str.share
}

@Composable
private fun BottomButton(label: String, icon: ImageVector?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(57.dp).clip(RoundedCornerShape(5.dp)).background(Am.NavyHi).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(horizontal = 15.dp).size(20.dp), tint = Am.OnNavy)
        Text(label, Modifier.padding(end = if (icon != null) 15.dp else 0.dp), color = Am.OnNavy, fontSize = 17.sp)
    }
}

