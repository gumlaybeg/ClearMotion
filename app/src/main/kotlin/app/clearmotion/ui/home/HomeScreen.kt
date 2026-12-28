package app.clearmotion.ui.home

import app.clearmotion.platform.BitmapFactory
import app.clearmotion.platform.Uri
import app.clearmotion.platform.rememberLauncherForActivityResult
import app.clearmotion.platform.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import app.clearmotion.platform.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.clearmotion.library.AppSettings
import app.clearmotion.library.ImportReport
import app.clearmotion.library.ProjectInfo
import app.clearmotion.library.ProjectStore
import app.clearmotion.ui.editor.LocalWide
import app.clearmotion.ui.i18n.AppTranslations
import app.clearmotion.ui.i18n.LocalStrings
import app.clearmotion.ui.i18n.Strings
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.Motion
import app.clearmotion.ui.theme.Presence
import app.clearmotion.ui.theme.animatedColor
import app.clearmotion.ui.theme.enterFade
import app.clearmotion.ui.theme.enterOnce
import app.clearmotion.ui.theme.presence
import app.clearmotion.ui.theme.pressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Grey get() = Am.HomeDim
private val FactText get() = Am.HomeFaint
private val MenuScrim get() = Am.MenuScrim
private val BarHeight = 72.dp
private val PlusOverhang = 16.dp

internal sealed interface ListRow {
    data class Date(val text: String) : ListRow
    data class Card(val info: ProjectInfo) : ListRow
}

private class OpenMenu(val id: String, val bounds: Rect)

@Composable
fun HomeScreen(
    store: ProjectStore,
    settings: AppSettings,
    onOpen: (String) -> Unit,
    onExport: (String) -> Unit = {},
    imported: List<ImportReport> = emptyList(),
    onImportShown: () -> Unit = {},
    onImportFile: (Uri) -> Unit = {},
    onTemplate: (String) -> Unit = {},
    onReceive: (() -> Unit)? = null,
) {
    var projects by remember { mutableStateOf<List<ProjectInfo>>(emptyList()) }
    var version by remember { mutableIntStateOf(0) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var manualTutorial by remember { mutableStateOf(false) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val targetBounds = remember { mutableStateMapOf<String, Rect>() }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val wide = LocalWide.current
    val s = LocalStrings.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { version++ }
    LaunchedEffect(version) { projects = withContext(Dispatchers.IO) { store.list() } }
    val shown = remember(projects, tab) { projects.filter { it.isElement == (tab == 1) } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImportFile(uri) }
    val toReport = imported.filter { it.sections.isNotEmpty() }
    LaunchedEffect(imported) {
        if (imported.isEmpty()) return@LaunchedEffect
        tab = if (imported.all { it.element }) 1 else 0
        page = if (imported.all { it.template }) 1 else 0
        version++
        if (toReport.isEmpty()) onImportShown()
    }

    val recordTarget: (String, Rect) -> Unit = remember {
        { id, rect ->
            targetBounds[id] = rect.translate(-rootOrigin)
        }
    }

    ModalNavigationDrawer(
        drawerContent = {
            SettingsDrawer(
                settings = settings,
                onShowTutorial = {
                    scope.launch { drawer.close() }
                    page = 0
                    tab = 0
                    settings.editorCoachMarksSeen = false
                    manualTutorial = true
                },
            )
        },
        drawerState = drawer,
        scrimColor = Color(0xFF11131A).copy(alpha = 0.88f),
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(Am.HomeBg)
                .onGloballyPositioned { rootOrigin = it.positionInRoot() },
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                if (wide) WideHeader(page, tab, { p, t -> page = p; tab = t }, onSettings = { scope.launch { drawer.open() } }, onReceive, onNew = { creating = true }, onTarget = recordTarget)
                else TopBar(onMenu = { scope.launch { drawer.open() } }, onReceive = onReceive, onSettingsTarget = { recordTarget("settings", it) })
                if (page == 1) TemplatesTab(store, version, onTemplate, onOpen, Modifier.weight(1f).then(if (wide) Modifier.widthIn(max = 760.dp).align(Alignment.CenterHorizontally) else Modifier)) else ProjectsPane(
                    Modifier.weight(1f), shown, tab, { tab = it }, settings, version, onOpen, onExport,
                    onUpload = { picker.launch(arrayOf("text/xml", "application/xml", "application/zip", "application/octet-stream")) },
                    onNew = { creating = true },
                    onDuplicate = { id -> scope.launch { withContext(Dispatchers.IO) { store.duplicate(id) }; version++ } },
                    onDelete = { id -> scope.launch { withContext(Dispatchers.IO) { store.delete(id) }; version++ } },
                    wide = wide,
                    onBrowseTarget = { recordTarget("browse", it) },
                )
                if (!wide) Spacer(Modifier.height(BarHeight + navInset))
            }
            if (!wide) BottomBar(onNew = { creating = true }, page, { page = it }, Modifier.align(Alignment.BottomCenter), navInset, onTarget = recordTarget)
            if (toReport.isNotEmpty()) ImportDialog(toReport, onDismiss = onImportShown, onOpen = { onImportShown(); toReport.first().let { if (it.template) onTemplate(it.id) else onOpen(it.id) } })
            Presence(creating) {
                NewProjectSheet(
                    store, settings, projects.map { it.title }, onClose = { creating = false },
                    onOpen = { id -> version++; onOpen(id) },
                )
            }
            val showTutorial = (manualTutorial || !settings.coachMarksSeen) && !creating && toReport.isEmpty()
            val tutorialSteps = remember(targetBounds.toMap(), wide, s) {
                listOf(
                    CoachMarkStep(
                        id = "settings",
                        title = s.tutorialSettingsTitle,
                        body = s.tutorialSettingsBody,
                        targetRect = targetBounds["settings"],
                        cornerRadius = 14.dp,
                    ),
                    CoachMarkStep(
                        id = "browse",
                        title = s.tutorialBrowseTitle,
                        body = s.tutorialBrowseBody,
                        targetRect = targetBounds["browse"],
                        cornerRadius = 16.dp,
                    ),
                    CoachMarkStep(
                        id = "templates",
                        title = s.tutorialTemplatesTitle,
                        body = s.tutorialTemplatesBody,
                        targetRect = targetBounds["templates"],
                        cornerRadius = 14.dp,
                    ),
                    CoachMarkStep(
                        id = "create",
                        title = s.tutorialCreateTitle,
                        body = s.tutorialCreateBody,
                        targetRect = targetBounds["create"],
                        cornerRadius = if (wide) 14.dp else 28.dp,
                    ),
                )
            }
            CoachMarksOverlay(
                visible = showTutorial,
                steps = tutorialSteps,
                stepLabel = s.stepOf,
                skipLabel = s.skip,
                backLabel = s.back,
                nextLabel = s.next,
                doneLabel = s.getStarted,
                onFinish = {
                    manualTutorial = false
                    settings.coachMarksSeen = true
                },
            )
        }
    }
}

@Composable
private fun TopBar(onMenu: () -> Unit, onReceive: (() -> Unit)? = null, onSettingsTarget: (Rect) -> Unit = {}) {
    val s = LocalStrings.current
    val menuPress = remember { MutableInteractionSource() }
    if (onReceive == null) {
        Box(Modifier.fillMaxWidth().height(57.dp)) {
            Box(
                Modifier.align(Alignment.CenterStart).size(50.dp).pressScale(menuPress, pressed = 0.9f)
                    .onGloballyPositioned { onSettingsTarget(it.boundsInRoot()) }
                    .clickable(interactionSource = menuPress, indication = LocalIndication.current, onClick = onMenu),
                contentAlignment = Alignment.Center,
            ) {
                Icon(HomeIcons.Menu, s.settings, Modifier.size(24.dp), tint = Am.HomeTitle)
            }
            Text(s.appName, Modifier.align(Alignment.Center), color = Am.HomeTitle, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }
    } else Row(Modifier.fillMaxWidth().height(57.dp).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).pressScale(menuPress, pressed = 0.9f)
                .onGloballyPositioned { onSettingsTarget(it.boundsInRoot()) }
                .clickable(interactionSource = menuPress, indication = LocalIndication.current, onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(HomeIcons.Menu, s.settings, Modifier.size(24.dp), tint = Am.HomeTitle)
        }
        Text(s.appName, Modifier.weight(1f), color = Am.HomeTitle, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        androidx.compose.material3.Button(
            onClick = onReceive, modifier = Modifier.height(36.dp), shape = RoundedCornerShape(8.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Am.Navy, contentColor = Am.OnNavyAccent),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        ) {
            Icon(HomeIcons.Receive, null, Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(s.receiveFromPhone, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun ProjectsPane(
    modifier: Modifier,
    shown: List<ProjectInfo>,
    tab: Int,
    onTab: (Int) -> Unit,
    settings: AppSettings,
    version: Int,
    onOpen: (String) -> Unit,
    onExport: (String) -> Unit,
    onUpload: () -> Unit,
    onNew: () -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    wide: Boolean = false,
    onBrowseTarget: (Rect) -> Unit = {},
) {
    val thumbs = remember { HashMap<String, ImageBitmap>() }
    val seen = remember { HashSet<Any>() }
    var menu by remember { mutableStateOf<OpenMenu?>(null) }
    var deleting by remember { mutableStateOf<ProjectInfo?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var query by rememberSaveable(tab) { mutableStateOf("") }
    val s = LocalStrings.current
    val locale = remember(settings.language) { AppTranslations.localeFor(settings.language) }
    val byName = settings.sortBy == "name"
    val filtered = remember(shown, query) {
        val q = query.trim()
        if (q.isEmpty()) shown else shown.filter { it.title.contains(q, ignoreCase = true) }
    }
    val rows = remember(filtered, byName, locale) { listRows(filtered, byName, locale) }
    val card: @Composable (ProjectInfo, Int, Modifier) -> Unit = { info, i, itemModifier ->
        ProjectCard(
            info, version, thumbs, itemModifier.enterOnce(seen, info.id, i), menuOpen = menu?.id == info.id,
            onMenu = { menu = OpenMenu(info.id, it) },
            onDismissMenu = { menu = null },
            onOpen = { onOpen(info.id) },
            onExport = { menu = null; onExport(info.id) },
            onDuplicate = { menu = null; onDuplicate(info.id) },
            onDelete = { menu = null; deleting = info },
        )
    }

    Box(modifier.fillMaxWidth().onGloballyPositioned { origin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            if (!wide) {
                Spacer(Modifier.height(16.dp))
                Chips(tab, onTab, Modifier.onGloballyPositioned { onBrowseTarget(it.boundsInRoot()) })
            }
            Spacer(Modifier.height(12.dp))
            SearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = if (tab == 0) s.searchProjects else s.searchAssets,
                modifier = Modifier.padding(horizontal = 16.dp).then(if (wide) Modifier.widthIn(max = 520.dp) else Modifier),
            )
            if (shown.isEmpty() && tab == 0 && settings.xmlUpload) {
                Spacer(Modifier.height(13.dp))
                Box(Modifier.padding(horizontal = 16.dp).then(if (wide) WideCard else Modifier)) { UploadCard(onUpload) }
            }
            if (shown.isNotEmpty() && filtered.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ListHeader(if (tab == 0) s.yourProjects else s.yourAssets, byName) { settings.sortBy = if (it) "name" else "date" }
                if (wide) ProjectGrid(rows, tab == 0 && settings.xmlUpload, onUpload, card) else LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                ) {
                    if (tab == 0 && settings.xmlUpload) item(key = "upload") {
                        UploadCard(onUpload)
                        Spacer(Modifier.height(24.dp))
                    }
                    itemsIndexed(rows, key = { _, r -> if (r is ListRow.Card) r.info.id else "date-${(r as ListRow.Date).text}" }) { i, row ->
                        when (row) {
                            is ListRow.Date -> DateLabel(row.text, first = i == 0)
                            is ListRow.Card -> card(row.info, i, Modifier.animateItem(fadeInSpec = null, placementSpec = Motion.enter(), fadeOutSpec = Motion.exit()))
                        }
                    }
                }
            } else if (shown.isNotEmpty()) {
                NoSearchResults(query = query, onClear = { query = "" }, modifier = Modifier.weight(1f))
            } else {
                EmptyState(
                    element = tab == 1,
                    arrow = !wide,
                    onNew = if (tab == 0) onNew else null,
                    onUpload = if (tab == 0) onUpload else null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        menu?.let { open ->
            Box(
                Modifier.fillMaxSize().enterFade()
                    .drawBehind {
                        val hole = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(Offset.Zero, size))
                            addRoundRect(RoundRect(open.bounds.translate(-origin), CornerRadius(12.dp.toPx())))
                        }
                        drawPath(hole, MenuScrim)
                    }
                    .pointerInput(Unit) { detectTapGestures { menu = null } },
            )
        }
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(if (target.isElement) s.deleteAssetQuestion else s.deleteProjectQuestion, color = Am.HomeTitle) },
            dismissButton = { TextButton({ deleting = null }) { Text(s.cancel, color = Am.HomeTitle) } },
            confirmButton = { TextButton({ deleting = null; onDelete(target.id) }) { Text(s.delete, color = Am.HomeTitle) } },
            containerColor = Am.Card,
        )
    }
}

@Composable
internal fun UploadCard(onUpload: () -> Unit) {
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Am.Card).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(HomeIcons.Upload, null, Modifier.size(48.dp), tint = Am.HomeTitle)
        Spacer(Modifier.width(8.dp))
        Text(s.importProjectFile, Modifier.weight(1f), color = Am.HomeTitle, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(16.dp))
        val press = remember { MutableInteractionSource() }
        Box(
            Modifier.height(40.dp).pressScale(press).clip(RoundedCornerShape(14.dp)).background(Am.Navy)
                .clickable(interactionSource = press, indication = LocalIndication.current, onClick = onUpload)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text(s.chooseFile, color = Am.OnNavy, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
    }
}

@Composable
private fun ImportDialog(reports: List<ImportReport>, onDismiss: () -> Unit, onOpen: () -> Unit) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.importComplete, color = Am.HomeTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (report in reports) {
                    if (reports.size > 1) Text(report.title, Modifier.padding(top = 8.dp), color = Am.HomeTitle, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    for ((heading, lines) in report.sections) {
                        Text(heading, Modifier.padding(top = 8.dp), color = Am.HomeTitle, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        for (line in lines) Text("\u2022 $line", color = Am.HomeTitle, fontSize = 14.sp, lineHeight = 19.sp)
                    }
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(s.ok, color = Am.HomeTitle) } },
        confirmButton = { TextButton(onOpen) { Text(s.open, color = Am.HomeTitle) } },
        containerColor = Am.Card,
    )
}

@Composable
internal fun DateLabel(text: String, first: Boolean) {
    Text(text, Modifier.padding(top = if (first) 0.dp else 12.dp, bottom = 12.dp), color = Am.HomeTitle, fontSize = 15.sp, lineHeight = 19.sp)
}

private fun listRows(list: List<ProjectInfo>, byName: Boolean, locale: Locale): List<ListRow> =
    if (byName) {
        list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }).map { ListRow.Card(it) }
    } else {
        val fmt = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
        list.sortedByDescending { it.modified }
            .groupBy { Instant.ofEpochMilli(it.modified).atZone(ZoneId.systemDefault()).format(fmt) }
            .flatMap { (date, items) -> listOf<ListRow>(ListRow.Date(date)) + items.map { ListRow.Card(it) } }
    }

@Composable
private fun Chips(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    Row(modifier.padding(start = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Chip(s.projects, tab == 0) { onTab(0) }
        Chip(s.assets, tab == 1) { onTab(1) }
    }
}

@Composable
internal fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val press = remember { MutableInteractionSource() }
    Box(
        modifier.height(40.dp).pressScale(press).shadow(3.dp, shape).clip(shape)
            .background(animatedColor(if (selected) Am.Navy else Am.Card))
            .clickable(interactionSource = press, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = animatedColor(if (selected) Am.OnNavy else Grey), fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ListHeader(title: String?, byName: Boolean, onSort: (Boolean) -> Unit) {
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title.orEmpty(), Modifier.weight(1f), color = Am.HomeTitle, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Box {
            Row(Modifier.height(48.dp).clickable { open = true }, verticalAlignment = Alignment.CenterVertically) {
                Text(if (byName) s.sortByName else s.sortByDate, color = Am.HomeTitle, fontSize = 15.sp)
                Icon(HomeIcons.ChevronDown, null, Modifier.size(24.dp), tint = Am.HomeTitle)
            }
            RefMenu(open, { open = false }, Am.Card, RoundedCornerShape(14.dp), Modifier.width(211.dp)) {
                SortRow(s.sortName, byName) { open = false; onSort(true) }
                SortRow(s.sortDate, !byName) { open = false; onSort(false) }
            }
        }
    }
}

@Composable
private fun SortRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Am.HomeInk, fontSize = 16.sp)
        RadioButton(
            selected, onClick,
            colors = RadioButtonDefaults.colors(selectedColor = Am.HomeTitle, unselectedColor = Am.HomeDim),
        )
    }
}

@Composable
private fun ProjectCard(
    info: ProjectInfo,
    version: Int,
    thumbs: MutableMap<String, ImageBitmap>,
    modifier: Modifier,
    menuOpen: Boolean,
    onMenu: (Rect) -> Unit,
    onDismissMenu: () -> Unit,
    onOpen: () -> Unit,
    onExport: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val s = LocalStrings.current
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val cardPress = remember { MutableInteractionSource() }
    Box(
        modifier.padding(bottom = 12.dp).fillMaxWidth().height(96.dp).pressScale(cardPress, pressed = 0.975f)
            .onGloballyPositioned { coords[0] = it }
            .clip(RoundedCornerShape(12.dp)).background(Am.Card)
            .clickable(interactionSource = cardPress, indication = LocalIndication.current, onClick = onOpen),
    ) {
        Thumbnail(info, version, thumbs, Modifier.padding(8.dp))
        Column(Modifier.padding(start = 104.dp, top = 16.dp, end = 52.dp)) {
            Text(
                info.title, color = Am.HomeTitle, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            facts(info).forEachIndexed { i, row ->
                if (i > 0) Spacer(Modifier.height(4.dp))
                Row { row.forEach { (icon, text) -> Fact(icon, text) } }
            }
        }
        Box(
            Modifier.align(Alignment.CenterEnd).size(48.dp).clickable { coords[0]?.let { onMenu(it.boundsInRoot()) } },
            contentAlignment = Alignment.Center,
        ) {
            Icon(HomeIcons.More, s.more, Modifier.size(24.dp), tint = Grey)
        }
        Box(Modifier.align(Alignment.BottomEnd).offset(y = 8.dp)) {
            RefMenu(menuOpen, onDismissMenu, Am.Card, RoundedCornerShape(14.dp), Modifier.width(246.dp)) {
                MenuRow(s.export, HomeIcons.Export, onExport)
                MenuRow(if (info.isElement) s.duplicateAsset else s.duplicate, HomeIcons.Duplicate, onDuplicate)
                MenuRow(if (info.isElement) s.deleteAsset else s.delete, HomeIcons.Delete, onDelete)
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = Am.HomeInk, fontSize = 16.sp)
        Icon(icon, null, Modifier.size(24.dp), tint = Am.HomeInk)
    }
}

@Composable
private fun Fact(icon: ImageVector, text: String) {
    Row(Modifier.widthIn(min = 85.dp).height(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = Grey)
        Spacer(Modifier.width(6.dp))
        Text(text, color = FactText, fontSize = 12.sp, maxLines = 1)
    }
}

private fun facts(p: ProjectInfo): List<List<Pair<ImageVector, String>>> {
    val ratio = aspectName(p.width, p.height)
    val first = if (ratio != null) {
        listOf(HomeIcons.Aspect to ratio, HomeIcons.Resolution to "${minOf(p.width, p.height)}p")
    } else {
        listOf(HomeIcons.Resolution to "${p.width}x${p.height}")
    }
    return listOf(first, listOf(HomeIcons.Folder to fileSize(p.sizeBytes), HomeIcons.FrameRate to "${p.fps}fps"))
}

private fun aspectName(w: Int, h: Int): String? =
    listOf(16 to 9, 9 to 16, 4 to 5, 1 to 1, 4 to 3).firstOrNull { (a, b) -> w * b == h * a }?.let { (a, b) -> "$a:$b" }

private fun fileSize(bytes: Long): String {
    fun unit(v: Double, suffix: String) =
        (if (v >= 10) "%.0f".format(Locale.ROOT, v) else "%.1f".format(Locale.ROOT, v).removeSuffix(".0")) + suffix
    return when {
        bytes < 1024 -> "${bytes}b"
        bytes < 1024 * 1024 -> unit(bytes / 1024.0, "KB")
        else -> unit(bytes / (1024.0 * 1024.0), "MB")
    }
}

private fun duration(ms: Int): String {
    val s = (ms + 500) / 1000
    return String.format(Locale.ROOT, "%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
}

@Composable
private fun Thumbnail(info: ProjectInfo, version: Int, cache: MutableMap<String, ImageBitmap>, modifier: Modifier) {
    val bitmap by produceState<ImageBitmap?>(cache[info.id], info.id, info.modified, version) {
        val file = info.thumbnail
        if (file == null) {
            value = null
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
        if (decoded != null) {
            cache[info.id] = decoded
            value = decoded
        }
    }
    Box(modifier.size(80.dp).clip(RoundedCornerShape(8.dp)).checkerboard(5.dp)) {
        bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        Text(
            duration(info.durationMs),
            Modifier.align(Alignment.BottomStart).padding(4.dp).background(Am.Navy, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
            color = Am.OnNavy, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium,
        )
    }
}

internal fun Modifier.checkerboard(cell: Dp): Modifier = drawWithCache {
    val c = cell.toPx()
    val dark = Path()
    for (row in 0 until (size.height / c).toInt() + 1) {
        for (col in 0 until (size.width / c).toInt() + 1) {
            if ((row + col) % 2 == 0) dark.addRect(Rect(col * c, row * c, (col + 1) * c, (row + 1) * c))
        }
    }
    onDrawBehind {
        drawRect(Color(0xFFE5E5E5))
        drawPath(dark, Color(0xFFCCCCCC))
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.fillMaxWidth().height(48.dp)
            .shadow(2.dp, shape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
            .clip(shape)
            .background(Am.Card)
            .border(0.75.dp, Am.HomeDim.copy(alpha = 0.18f), shape)
            .padding(start = 14.dp, end = if (query.isEmpty()) 14.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(HomeIcons.Search, contentDescription = null, Modifier.size(18.dp), tint = Grey)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(placeholder, color = Grey, fontSize = 15.sp, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = Am.HomeTitle, fontSize = 15.sp, fontWeight = FontWeight.Normal),
                cursorBrush = SolidColor(Am.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(Motion.fast()) + scaleIn(Motion.bouncySpring(), initialScale = 0.7f),
            exit = fadeOut(Motion.fast()) + scaleOut(Motion.fast(), targetScale = 0.7f),
        ) {
            val s = LocalStrings.current
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(HomeIcons.ClearCircle, contentDescription = s.clearSearch, Modifier.size(18.dp), tint = Grey)
            }
        }
    }
}

@Composable
private fun NoSearchResults(query: String, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp).enterFade(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Am.Card),
            contentAlignment = Alignment.Center,
        ) {
            Icon(HomeIcons.Search, null, Modifier.size(26.dp), tint = Grey)
        }
        Spacer(Modifier.height(14.dp))
        Text(s.noMatchesFound, color = Am.HomeTitle, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            s.nothingMatchedFormat(query.trim()),
            color = Grey, fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(16.dp))
        val clearPress = remember { MutableInteractionSource() }
        Box(
            Modifier.height(48.dp).pressScale(clearPress).clip(RoundedCornerShape(14.dp)).background(Am.Card)
                .border(1.dp, Am.HomeDim.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                .clickable(interactionSource = clearPress, indication = LocalIndication.current, onClick = onClear)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(s.clearSearch, color = Am.HomeTitle, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun EmptyState(
    element: Boolean,
    arrow: Boolean = true,
    onNew: (() -> Unit)? = null,
    onUpload: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val accent = Am.Accent
    val floatTransition = rememberInfiniteTransition(label = "emptyFloat")
    val floatDp by floatTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "floatY",
    )
    Box(modifier.fillMaxWidth().enterFade()) {
        Column(
            Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = if (arrow) 48.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(116.dp).offset(y = floatDp.dp).drawBehind {
                    drawCircle(
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.06f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.62f,
                        ),
                    )
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(72.dp).offset(x = (-10).dp, y = (-6).dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Am.Card.copy(alpha = 0.65f))
                        .border(1.dp, Am.HomeDim.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
                )
                Box(
                    Modifier.size(76.dp).shadow(12.dp, RoundedCornerShape(22.dp), ambientColor = accent.copy(alpha = 0.25f), spotColor = accent.copy(alpha = 0.25f))
                        .clip(RoundedCornerShape(22.dp))
                        .background(Am.Card)
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (element) HomeIcons.Layers else HomeIcons.Film,
                        contentDescription = null,
                        Modifier.size(34.dp),
                        tint = accent,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                if (element) s.noAssetsSavedYet else s.noProjectsYet,
                color = Am.HomeTitle, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (element) buildPrompt(s.assetsEmptyPrefix, s.assetsEmptyHighlight, FontWeight.Bold)
                else buildPrompt(s.projectsEmptyPrefix, s.projectsEmptyHighlight, FontWeight.SemiBold),
                color = Grey, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
            )
            if (onNew != null) {
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val newPress = remember { MutableInteractionSource() }
                    Box(
                        Modifier.height(48.dp).pressScale(newPress)
                            .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = accent.copy(alpha = 0.35f), spotColor = accent.copy(alpha = 0.35f))
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent)
                            .clickable(interactionSource = newPress, indication = LocalIndication.current, onClick = onNew)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(HomeIcons.Plus, null, Modifier.size(16.dp), tint = Am.OnAccent)
                            Text(s.newProject, color = Am.OnAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (onUpload != null) {
                        val importPress = remember { MutableInteractionSource() }
                        Box(
                            Modifier.height(48.dp).pressScale(importPress)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Am.Card)
                                .border(1.dp, Am.HomeDim.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                                .clickable(interactionSource = importPress, indication = LocalIndication.current, onClick = onUpload)
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(s.importLabel, color = Am.HomeTitle, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        if (arrow) {
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp).offset(y = (floatDp * 0.7f).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(HomeIcons.ArrowDown, null, Modifier.size(34.dp), tint = Am.HomeTitle.copy(alpha = 0.45f))
            }
        }
    }
}

private fun buildPrompt(prefix: String, highlight: String, weight: FontWeight): AnnotatedString = buildAnnotatedString {
    append(prefix)
    withStyle(SpanStyle(fontWeight = weight)) { append(highlight) }
}

@Composable
private fun BottomBar(
    onNew: () -> Unit,
    page: Int,
    onPage: (Int) -> Unit,
    modifier: Modifier,
    navInset: Dp,
    onTarget: (id: String, bounds: Rect) -> Unit = { _, _ -> },
) {
    val s = LocalStrings.current
    Box(modifier.fillMaxWidth().height(BarHeight + PlusOverhang + navInset)) {
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(BarHeight + navInset)
                .shadow(8.dp).background(Am.Card).padding(top = 12.dp),
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                BarItem(s.projects, if (page == 0) HomeIcons.ProjectsTab else HomeIcons.ProjectsTabOff) { onPage(0) }
            }
            Spacer(Modifier.width(56.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                BarItem(
                    s.templates,
                    if (page == 1) HomeIcons.TemplatesTabOn else HomeIcons.TemplatesTab,
                    Modifier.onGloballyPositioned { onTarget("templates", it.boundsInRoot()) },
                ) { onPage(1) }
            }
        }
        val press = remember { MutableInteractionSource() }
        Box(
            Modifier.align(Alignment.TopCenter).size(56.dp).pressScale(press)
                .onGloballyPositioned { onTarget("create", it.boundsInRoot()) }
                .shadow(14.dp, CircleShape, ambientColor = Am.Accent, spotColor = Am.Accent)
                .background(Am.Accent, CircleShape).clickable(interactionSource = press, indication = null, onClick = onNew),
            contentAlignment = Alignment.Center,
        ) {
            Icon(HomeIcons.Plus, s.newProject, Modifier.size(24.dp), tint = Am.OnAccent)
        }
    }
}

@Composable
private fun BarItem(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Column(
        modifier.width(78.dp).height(48.dp).pressScale(press, pressed = 0.92f)
            .clickable(interactionSource = press, indication = LocalIndication.current, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = Am.HomeTitle)
        Spacer(Modifier.height(8.dp))
        Text(label, color = Am.HomeTitle, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
internal fun RefMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    color: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
    maxHeight: Dp = Dp.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    Presence(expanded) {
        Popup(popupPositionProvider = MenuPosition, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
            Surface(Modifier.presence(scaleFrom = 0.94f, origin = TransformOrigin(1f, 0f)), color = color, shape = shape, shadowElevation = 8.dp) {
                Column(modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()), content = content)
            }
        }
    }
}

private object MenuPosition : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val fitsBelow = anchorBounds.bottom + popupContentSize.height <= windowSize.height
        val y = if (fitsBelow) anchorBounds.bottom else (anchorBounds.top - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}
