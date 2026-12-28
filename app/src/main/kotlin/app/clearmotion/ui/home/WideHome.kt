package app.clearmotion.ui.home

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearmotion.library.ProjectInfo
import app.clearmotion.ui.editor.ChromeIcons
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.Motion
import app.clearmotion.ui.theme.pressScale

internal val WideCard = Modifier.widthIn(max = 420.dp)

@Composable
internal fun WideHeader(
    page: Int,
    tab: Int,
    onTab: (page: Int, tab: Int) -> Unit,
    onSettings: () -> Unit,
    onReceive: (() -> Unit)?,
    onNew: () -> Unit,
    onTarget: (id: String, bounds: Rect) -> Unit = { _, _ -> },
) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(s.appName, color = Am.HomeTitle, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.width(16.dp))
        Row(
            Modifier.onGloballyPositioned { onTarget("browse", it.boundsInRoot()) },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Chip(s.projects, page == 0 && tab == 0) { onTab(0, 0) }
            Chip(s.assets, page == 0 && tab == 1) { onTab(0, 1) }
        }
        Chip(
            s.templates,
            page == 1,
            modifier = Modifier.onGloballyPositioned { onTarget("templates", it.boundsInRoot()) },
        ) { onTab(1, tab) }
        Spacer(Modifier.weight(1f))
        HeaderButton(s.newProject, HomeIcons.Plus, Am.Accent, Am.OnAccent, Modifier.onGloballyPositioned { onTarget("create", it.boundsInRoot()) }, onNew)
        if (onReceive != null) HeaderButton(s.receiveFromPhone, HomeIcons.Receive, Am.Navy, Am.OnNavyAccent, onClick = onReceive)
        HeaderButton(s.settings, ChromeIcons.Gear, Am.Card, Am.HomeTitle, Modifier.onGloballyPositioned { onTarget("settings", it.boundsInRoot()) }, onSettings)
    }
}

@Composable
private fun HeaderButton(
    label: String,
    icon: ImageVector,
    background: Color,
    content: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Button(
        onClick, modifier.height(40.dp).pressScale(press), shape = RoundedCornerShape(14.dp),
        interactionSource = press,
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = content),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

@Composable
internal fun ProjectGrid(rows: List<ListRow>, upload: Boolean, onUpload: () -> Unit, card: @Composable (ProjectInfo, Int, Modifier) -> Unit) {
    LazyVerticalGrid(
        GridCells.Adaptive(340.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (upload) item(key = "upload", span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.padding(bottom = 24.dp).then(WideCard)) { UploadCard(onUpload) }
        }
        itemsIndexed(
            rows, key = { _, r -> if (r is ListRow.Card) r.info.id else "date-${(r as ListRow.Date).text}" },
            span = { _, r -> GridItemSpan(if (r is ListRow.Date) maxLineSpan else 1) },
        ) { i, row ->
            when (row) {
                is ListRow.Date -> DateLabel(row.text, first = i == 0)
                is ListRow.Card -> card(row.info, i, Modifier.animateItem(fadeInSpec = null, placementSpec = Motion.enter(), fadeOutSpec = Motion.exit()))
            }
        }
    }
}
