package io.github.alexanderop.landing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.*

@Composable
fun MainActivity.Bookmark(item: Lesson) {
    val saved = item.id in journal.stars
    ActionIcon(if(saved) Mark.Saved else Mark.Save,if(saved) "Remove bookmark" else "Save for recall") {
        send(Change.Star(item.id))
    }
}

@Composable
private fun MainActivity.Entry(item: Lesson, recall: Boolean = false) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable { choose(item,if(recall) Level.Recall else Level.Read) }
            .heightIn(min=56.dp).padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(if(recall) item.subtitle else item.title,style=MaterialTheme.typography.titleMedium)
            Note(if(recall) "Recall without looking" else item.subtitle)
        }
        Bookmark(item)
    }
}

@Composable
fun MainActivity.Today() {
    val active = journal.active
    val plan = journal.daily(today)
    val next = journal.find(active?.id ?: plan.first()) ?: lessons.first()
    val due = journal.due(today)
    val completed = journal.log.filter { it.date == today.toString() }
    Panel(hero=true) {
        Label(if(active == null) "DAILY PRACTICE   /   3 SETS" else "IN PROGRESS   /   ${active.skill.name.uppercase()}")
        Text(if (active == null) "Land the last word" else next.title,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            for (i in 0..55) {
                val x = size.width*(i+.5f)/56
                val wave = abs(sin(i*.32f))*(.5f+.5f*abs(cos(i*.73f)))
                val height = if (i in 24..29) 0f else size.height*.45f*wave*(if(i>44) (56-i)/12f else 1f)
                drawLine(if(i in 24..29) quiet else ink,Offset(x,center.y-height),Offset(x,center.y+height),
                    size.width/100,StrokeCap.Round)
            }
        }
        Text(if(active == null) "Listen to ${next.title}, practise a useful phrase, then speak in your own words." else active.level.title)
        Primary(if(active == null) "Start daily practice" else "Resume practice",Mark.Play) {
            if (active == null) daily() else begin(active)
        }
    }
    if (due.isNotEmpty()) Panel {
        Title("Ready to recall")
        Entry(due.first(),true)
    }
    if (completed.isEmpty()) Panel(click={navigate(Page.Compare)}) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Title("Hear the difference")
                Note("Three readings. One change at a time.")
            }
            Symbol(Mark.Right)
        }
    } else {
        Title("Practice today")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cols = min(journal.cards,max(1,(maxWidth.value / (102 * LocalDensity.current.fontScale)).toInt()))
            val values = listOf("Sets" to completed.size, "Skills" to completed.map { it.skill }.distinct().size,
                "Takes kept" to completed.count { it.clip != null })
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                values.take(cols).forEach { (label,value) ->
                    Box(Modifier.weight(1f)) {
                        Panel(click={navigate(Page.Progress)}) {
                            Label(label)
                            Text("$value",style=MaterialTheme.typography.headlineLarge)
                            if (cols == 1) Note("Last set · ${completed.last().skill}")
                            if (cols == 2) Note("Today")
                        }
                    }
                }
            }
        }
    }
    val revisit = journal.log.lastOrNull()?.takeIf { it.reflection == "Needs work" }
    if (revisit != null && active == null) journal.find(revisit.id)?.let { item ->
        Panel(click={
            choose(item,revisit.level)
            selected=selected.copy(skill=revisit.skill)
        }) {
            Label("FROM YOUR LAST SET")
            Title("Revisit ${revisit.skill.name.lowercase()}")
            Note(item.subtitle)
        }
    }
    Title("Practise one skill")
    Panel {
        listOf(Skill.Landing,Skill.Pauses,Skill.Pace,Skill.Emphasis,Skill.Variety,Skill.Fillers,Skill.Spontaneity)
            .forEachIndexed { n,skill ->
                Row(Modifier.fillMaxWidth().clickable {
                    choose(lessons[listOf(0,1,7,8,2,9,10)[n]],if(skill==Skill.Spontaneity) Level.Speak else Level.Read)
                    selected=selected.copy(skill=skill)
                }.heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(skill.name,fontWeight=FontWeight.SemiBold); Note(skill.tip) }
                    Symbol(Mark.Right)
                }
                if(n<6) HorizontalDivider(color=edge)
            }
    }
}

@Composable
fun MainActivity.Library() {
    val phrases = page == Page.Phrases
    val groups = listOf("TED Talks","At work","Warm-ups","My scripts","Saved")
    if (phrases) {
        Note("Choose what you want to say. Borrow a phrase, then use it in a different situation.")
        Choices(listOf("All phrases","Saved"),if(savedOnly) 1 else 0){savedOnly=it==1}
    } else {
        Choices(groups,groups.indexOf(category)){category=groups[it]}
        if (category=="My scripts") Primary(if(journal.draft.isBlank()) "Add a script" else "Continue draft",Mark.Plus){navigate(Page.Editor)}
    }
    val entries = (lessons+journal.scripts).filter {
        if(phrases) it.phrase && (!savedOnly || it.id in journal.stars)
        else if(category=="Saved") it.id in journal.stars else it.group==category
    }
    if (entries.isEmpty()) Note(if (!phrases && category=="My scripts")
        "Paste a talk, pick a photo of a page or share text to Landing." else "Bookmark a passage to bring it back for recall.")
    if (entries.isNotEmpty()) Panel {
        entries.forEachIndexed { n,item ->
            if(n>0) HorizontalDivider(color=edge)
            Entry(item)
        }
    }
    if (phrases || category=="TED Talks") Note("Video links open the original TED talks at the relevant moment. The exercises and coaching cues are original.")
    if (!phrases && category=="Warm-ups") Secondary("Hear the difference",Mark.Play){navigate(Page.Compare)}
}

@Composable
fun MainActivity.Setup() {
    var replace by remember { mutableStateOf(false) }
    val item = lesson
    val reveal = selected.level <= Level.Read
    Panel {
        Label(if(item.phrase) "PHRASEBOOK" else item.group.uppercase())
        Title(if(reveal) item.title else item.subtitle)
        if (reveal) {
            Note(item.subtitle)
            if(item.phrase) {
                Label("First draft")
                Text(item.draft)
                Label("A shorter version")
            }
            Text(item.words,style=MaterialTheme.typography.titleLarge)
            if (item.url.isNotBlank()) Secondary("Watch ${item.speaker.ifBlank { item.title }}",Mark.Open){openTalk(item.url)}
        } else Note(item.prompt)
        if (item.group=="My scripts") Secondary("Edit script",Mark.Edit){
            if(journal.draft.isNotBlank() && journal.editing!=item.id) message="Finish or discard your draft in My scripts first."
            else {
                save(journal.copy(title=item.title,draft=item.first+"\n"+item.second,editing=item.id))
                navigate(Page.Editor)
            }
        }
    }
    Title("How to practise")
    Choices(Level.entries.map { it.title },selected.level.ordinal) {
        selected=selected.copy(level=Level.entries[it],skill=if(selected.skill==Skill.Spontaneity && Level.entries[it]!=Level.Speak) Skill.Landing else selected.skill)
    }
    Title("Focus")
    Choices(Skill.entries.map { it.name },selected.skill.ordinal) {
        selected=selected.copy(skill=Skill.entries[it],level=if(Skill.entries[it]==Skill.Spontaneity) Level.Speak else selected.level)
    }
    Note(selected.skill.tip)
    Primary("Start set",Mark.Play) {
        if(journal.active!=null && journal.active!=selected) replace=true else begin()
    }
    if(replace) Confirm("Replace your current set?","Completed sets are kept. Your unfinished prompt will change.",
        "Replace",{replace=false}){begin()}
}

@Composable
fun MainActivity.Editor() {
    val j = journal
    var discard by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    val (a,b) = splitScript(j.draft)
    Note("Add two thoughts. Use a line break to separate them. Your draft stays on this device.")
    OutlinedTextField(j.title,{save(journal.copy(title=it.take(80)))},Modifier.fillMaxWidth(),label={Text("Title")},singleLine=true)
    OutlinedTextField(j.draft,{save(journal.copy(draft=it.take(4000)))},Modifier.fillMaxWidth(),
        label={Text("Practice text")},minLines=4,maxLines=10)
    if(!busy) FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Secondary("Scan photo"){photo()}
        if(j.draft.isNotBlank()) Secondary("Suggest two lines"){modelTask("Split",j.draft)}
    }
    if(suggestion.isNotBlank()) Panel {
        Label("Preview")
        Text(suggestion)
        Secondary(if(j.draft.isEmpty()) "Use text" else "Replace draft text"){
            save(journal.copy(draft=suggestion)); suggestion=""; message=""
        }
        Secondary("Dismiss"){suggestion=""; message=""}
    }
    if(b.isBlank()) Note("Add a second sentence or insert a line break.")
    else Panel { Label("Your two parts"); Text(a); HorizontalDivider(color=edge); Text(b) }
    Primary("Save script",Mark.Check,b.isNotBlank() && a.isNotBlank() && !busy) {
        val script = Lesson(id=j.editing ?: UUID.randomUUID().toString(),title=j.title.trim().ifBlank { a.take(45) },
            subtitle="${j.draft.split(Regex("""\s+""")).size} words",first=a,second=b)
        send(Change.Script(script))
        category="My scripts"
        navigate(Page.Library)
    }
    Secondary("Discard draft"){discard=true}
    if(j.editing!=null) Secondary("Delete script",Mark.Delete){remove=true}
    if(discard) Confirm("Discard this draft?","Saved scripts stay in the library.","Discard",{discard=false}){
        save(j.copy(draft="",title="",editing=null));navigate(Page.Library)
    }
    if(remove) Confirm("Delete this script?","Practice history and any saved recordings remain in Progress.","Delete",{remove=false}){
        j.editing?.let { send(Change.Remove(it)) };navigate(Page.Library)
    }
}

@Composable
fun MainActivity.Progress() {
    val log = journal.log
    var count by remember { mutableIntStateOf(12) }
    var deleting by remember { mutableIntStateOf(-1) }
    Panel {
        Label("LAST 7 DAYS")
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val sets = days.map { day -> log.count { it.date==day.toString() } }
        val daysPractised = sets.count { it > 0 }
        Title("${sets.sum()} ${if (sets.sum()==1) "set" else "sets"}  ·  $daysPractised practice ${if(daysPractised==1) "day" else "days"}")
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            days.forEachIndexed { i,date ->
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(sets[i].toString())
                    Box(Modifier.height(52.dp),contentAlignment=Alignment.BottomCenter) {
                        Surface(Modifier.width(14.dp).height((3+48*sets[i]/max(1,sets.max())).dp),
                            color=if(sets[i]==0) edge else ink,shape=MaterialTheme.shapes.small){}
                    }
                    Note(date.format(DateTimeFormatter.ofPattern("EEEEE")))
                }
            }
        }
    }
    if(log.isEmpty()) {
        Note("Finish a set to see your focus, reflection and any recordings you choose to keep.")
        Primary("Start daily practice"){daily()}
    } else {
        Title("History")
        log.indices.reversed().take(count).forEach { i ->
            val entry = log[i]
            Panel {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Label("${entry.date}  ·  ${entry.skill}")
                        Text(journal.find(entry.id)?.title ?: "Deleted script",fontWeight=FontWeight.Bold)
                    }
                    ActionIcon(Mark.Delete,"Delete set"){deleting=i}
                }
                Note(listOfNotNull(entry.level.title,entry.pitch,entry.gap?.let{"$it ms pause"},
                    entry.wpm?.let{"$it wpm"},entry.reflection.ifBlank { null }).joinToString("  ·  "))
                if(entry.example.isNotBlank()) { Label("My example"); Text(entry.example) }
                entry.clip?.let { clip -> Row { Secondary("Replay",Mark.Play){replaySaved(clip)}; ActionIcon(Mark.Stop,"Stop playback"){stopAudio()} } }
            }
        }
        if(log.size>count) Secondary("Show older sets"){count+=12}
        if(deleting>=0) Confirm("Delete set?","Its summary and any saved audio will be removed.","Delete",{deleting=-1}){
            removeSet(deleting);deleting=-1
        }
    }
}

@Composable
fun MainActivity.Settings() {
    Panel {
        Title("On-device speech")
        Note("Optional transcription adds estimated pace, word timing and filler hints. Models may need a download. Audio stays on the device.")
        Choices(listOf("English (US)","German"),if(journal.german) 1 else 0) {
            if (!busy && (it==1)!=journal.german) save(journal.copy(german=it==1,speech=false))
        }
        if (journal.speech) Secondary("Turn off transcription"){save(journal.copy(speech=false))}
        else if (!busy) Secondary("Set up transcription"){modelTask("Speech")}
        Note("Use Gemini Nano for shorter versions, questions and script suggestions on supported devices.")
        if(!busy) Secondary("Set up Gemini Nano"){modelTask("Nano")}
    }
    Panel {
        Title("Practice")
        Toggle("Haptic feedback",journal.haptics){save(journal.copy(haptics=it))}
        Label("Today cards")
        Choices(listOf("Full","Medium","Simple"),journal.cards-1){save(journal.copy(cards=it+1))}
        Note("Bookmarks return for recall after 1, 3, 7 and 14 days of practice. Delete saved takes from Progress.")
    }
    Secondary("Hear the difference",Mark.Play){navigate(Page.Compare)}
}

@Composable
fun MainActivity.Compare() {
    Note("Listen to “bread” and the space before “spread”. These are synthetic examples. The gaps are illustrations, not targets.")
    listOf("Rising ending" to "650 ms","Falling ending" to "650 ms","Short pause" to "120 ms").forEachIndexed { i,(title,gap) ->
        Panel(click={sample(i)}) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Title(title); Note("$gap between thoughts") }
                Symbol(Mark.Play)
            }
        }
    }
    Primary("Try the warm-up"){choose(lessons[11])}
}
