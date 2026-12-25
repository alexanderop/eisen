package io.github.alexanderop.landing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

val ink = Color(0xFFF4F5F7)
val quiet = Color(0xFFA4ABB7)
val base = Color(0xFF0B0C0E)
val panel = Color(0xFF15171B)
val muted = Color(0xFF1F2228)
val edge = Color(0xFF2B2F37)
val lime = Color(0xFFC8F031)
private val landingTheme = darkColorScheme(primary=lime,onPrimary=Color(0xFF11140A),background=base,
    surface=panel,onSurface=ink,onBackground=ink,onSurfaceVariant=quiet,outline=edge,
    secondaryContainer=muted,onSecondaryContainer=ink,surfaceContainer=panel)

enum class Mark(val path: String) {
    Today("M3 10 L12 3 L21 10 V21 H15 V14 H9 V21 H3 Z"),
    Library("M4 4 V20 M9 4 V20 M14 5 L20 19"),
    Phrases("M3 4 H21 V17 H11 L6 21 V17 H3 Z M7 9 H17 M7 12 H13"),
    Progress("M4 20 V13 M10 20 V5 M16 20 V10 M22 20 V3"),
    Back("M20 12 H4 M11 5 L4 12 L11 19"),
    Settings("M3 7 H9 M13 7 H21 M3 17 H13 M17 17 H21 M9 4 V10 H13 V4 Z M13 14 V20 H17 V14 Z"),
    Save("M6 3 H18 V21 L12 16 L6 21 Z"),
    Saved("M6 3 H18 V21 L12 16 L6 21 Z M9 9 L11 11 L15 7"),
    Plus("M4 12 H20 M12 4 V20"),
    Right("M9 5 L16 12 L9 19"),
    Edit("M4 16 L17 3 L21 7 L8 20 L3 21 Z M14 6 L18 10"),
    Delete("M3 6 H21 M5 6 L6 21 H18 L19 6 M9 6 V3 H15 V6 M10 10 V17 M14 10 V17"),
    Play("M6 4 V20 L20 12 Z"),
    Open("M13 4 H20 V11 M20 4 L10 14 M9 5 H4 V20 H19 V15"),
    Mic("M9 6 Q9 2 12 2 Q15 2 15 6 V11 Q15 14 12 14 Q9 14 9 11 Z M5 10 Q5 18 12 18 Q19 18 19 10 M12 18 V22"),
    Check("M4 12 L10 18 L21 6"),
    Stop("M5 5 H19 V19 H5 Z")
}

@Composable
fun Symbol(mark: Mark, label: String? = null, color: Color = LocalContentColor.current) {
    val vector = remember(mark) {
        ImageVector.Builder(mark.name,24.dp,24.dp,24f,24f).addPath(addPathNodes(mark.path),
            stroke=SolidColor(Color.Black),strokeLineWidth=1.9f,strokeLineCap=StrokeCap.Round,
            strokeLineJoin=StrokeJoin.Round).build()
    }
    Icon(vector,label,tint=color)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionIcon(mark: Mark, label: String, click: () -> Unit) {
    TooltipBox(positionProvider=TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip={ PlainTooltip { Text(label) } }, state=rememberTooltipState()) {
        IconButton(click,Modifier.size(48.dp)) { Symbol(mark,label) }
    }
}

@Composable fun Title(s: String) = Text(s,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,
    modifier=Modifier.semantics { heading() })
@Composable fun Note(s: String) = Text(s,color=quiet,style=MaterialTheme.typography.bodyMedium)
@Composable fun Label(s: String) = Text(s,style=MaterialTheme.typography.labelLarge,color=quiet)
@Composable
fun Panel(hero: Boolean = false, click: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val color = if (hero) Color(0xFF22281A) else panel
    Column(Modifier.fillMaxWidth().background(color,shape).border(1.dp,if(hero) Color(0xFF39432C) else edge,shape)
        .then(if (click == null) Modifier else Modifier.clickable(onClick=click)).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
}

@Composable
fun Primary(text: String, mark: Mark = Mark.Right, enabled: Boolean = true, click: () -> Unit) {
    Button(click,Modifier.fillMaxWidth().heightIn(min=54.dp),enabled=enabled) {
        Symbol(mark)
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize=16.sp,fontWeight=FontWeight.Bold)
    }
}
@Composable
fun Secondary(text: String, mark: Mark? = null, click: () -> Unit) {
    FilledTonalButton(click,Modifier.heightIn(min=48.dp)) {
        if (mark != null) { Symbol(mark); Spacer(Modifier.width(6.dp)) }
        Text(text)
    }
}
@Composable
fun Choices(values: List<String>, current: Int, select: (Int) -> Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { index, text ->
            val selected = index == current
            TextButton({select(index)},Modifier.heightIn(min=48.dp).semantics { this.selected = selected },
                contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp),
                colors=ButtonDefaults.textButtonColors(containerColor=if(selected) ink else muted,
                    contentColor=if(selected) base else ink)) { Text(text) }
        }
    }
}
@Composable
fun Toggle(text: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(text,Modifier.weight(1f))
        Switch(value,change,Modifier.semantics { contentDescription = text })
    }
}
@Composable
fun Confirm(title: String, explanation: String, yes: String, dismiss: () -> Unit, accept: () -> Unit) {
    AlertDialog(onDismissRequest=dismiss,title={Text(title)},text={Text(explanation)},
        confirmButton={TextButton(accept){Text(yes)}},dismissButton={TextButton(dismiss){Text("Cancel")}})
}

private val tabs = listOf(Page.Today,Page.Library,Page.Phrases,Page.Progress)

@Composable
private fun MainActivity.Navigation() {
    BoxWithConstraints(Modifier.fillMaxWidth().background(panel).navigationBarsPadding().padding(vertical=6.dp)) {
        val columns = if (maxWidth.value / LocalDensity.current.fontScale < 340) 2 else 4
        Column {
            tabs.chunked(columns).forEach { group ->
                Row {
                    group.forEach { tab ->
                        val active = tab == page
                        Column(Modifier.weight(1f).semantics { selected = active }.clickable { navigate(tab) }
                            .heightIn(min=54.dp).padding(4.dp), horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.background(if(active) edge else Color.Transparent,RoundedCornerShape(18.dp))
                                .padding(horizontal=16.dp,vertical=3.dp)) { Symbol(Mark.valueOf(tab.name),color=if(active) ink else quiet) }
                            Text(tab.name,style=MaterialTheme.typography.labelMedium,color=if(active) ink else quiet)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Landing(activity: MainActivity) = with(activity) {
    MaterialTheme(colorScheme=landingTheme) {
        Surface(Modifier.fillMaxSize(),color=base,contentColor=ink) {
            if (discardAudio) Confirm("Leave this take?", "Temporary audio will be discarded. You can resume the prompt from Today.",
                "Discard audio", {discardAudio=false}) {navigate(Page.Today)}
            if (pip) {
                Box(Modifier.fillMaxSize().padding(12.dp),contentAlignment=Alignment.Center) {
                    Text(if (page == Page.Review) latest?.report?.advice(selected.skill) ?: lesson.cue else lesson.words)
                }
            } else {
                BackHandler(page != Page.Today) { if (!busy || page != Page.Review) back() }
                Column(Modifier.safeDrawingPadding().imePadding(), horizontalAlignment=Alignment.CenterHorizontally) {
                    key(page,selected.id) {
                        val scroll = rememberScrollState()
                        Column(Modifier.weight(1f).widthIn(max=640.dp).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
                            verticalArrangement=Arrangement.spacedBy(16.dp)) {
                            val title = when(page) {
                                Page.Setup -> "Your set"
                                Page.Review -> "Review"
                                Page.Done -> "Set complete"
                                Page.Editor -> "My script"
                                Page.Phrases -> "Phrasebook"
                                Page.Compare -> "Hear the difference"
                                Page.Practice -> selected.skill.name
                                else -> page.name
                            }
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                if (page !in tabs && !(busy && page == Page.Review)) ActionIcon(Mark.Back,"Back"){back()}
                                Text(title,Modifier.weight(1f).semantics { heading() },
                                    style=if(page in tabs) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineSmall,
                                    fontWeight=FontWeight.Bold,letterSpacing=(-.6).sp)
                                if (page == Page.Today) ActionIcon(Mark.Settings,"Settings"){navigate(Page.Settings)}
                                if (page == Page.Library) ActionIcon(Mark.Plus,"Add script"){navigate(Page.Editor)}
                                if (page == Page.Setup) Bookmark(lesson)
                            }
                            if (message.isNotBlank()) {
                                LaunchedEffect(message) { scroll.animateScrollTo(0) }
                                Text(message,Modifier.semantics { liveRegion = LiveRegionMode.Polite }.background(muted,
                                    RoundedCornerShape(12.dp)).padding(12.dp))
                            }
                            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(),color=ink,trackColor=edge)
                            when (page) {
                                Page.Today -> Today()
                                Page.Library, Page.Phrases -> Library()
                                Page.Setup -> Setup()
                                Page.Practice -> Speaking()
                                Page.Review -> Review()
                                Page.Done -> Complete()
                                Page.Progress -> Progress()
                                Page.Settings -> Settings()
                                Page.Editor -> Editor()
                                Page.Compare -> Compare()
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                    if(page == Page.Practice && (recording || processing)) RecordingControls()
                    if (page in tabs) Navigation()
                }
            }
        }
    }
}
