package io.github.alexanderop.landing

import android.content.pm.PackageManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.*

@Composable
private fun Line(text: String) {
    val split = text.lastIndexOf(' ') + 1
    Text(buildAnnotatedString {
        append(text.take(split))
        withStyle(SpanStyle(textDecoration=TextDecoration.Underline)) { append(text.drop(split)) }
    },style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,
        modifier=Modifier.semantics { contentDescription="$text  Ending word: ${text.drop(split)}" })
}

@Composable
fun MainActivity.Speaking() {
    val item = lesson
    val level = selected.level
    var reveal by remember { mutableStateOf(false) }
    val guided = level <= Level.Read || reveal
    val live = recording || processing
    Label("${level.title}  ·  ${item.group}")
    if (guided) {
        Line(item.first)
        Line(item.second)
    } else {
        Title(if(level == Level.Recall) item.subtitle else suggestion.ifBlank { item.prompt })
        Note(if(level == Level.Recall) "Recall the idea in two sentences. Use the phrase if it helps." else "Make one point. Follow it with an example.")
    }
    if (!live) {
        if (item.phrase && level >= Level.Recall) {
            OutlinedTextField(selected.example,{rememberExample(it)},Modifier.fillMaxWidth(),
                label={Text("My example (optional)")},minLines=2,maxLines=5)
            Note("Keep your own version in Progress when you finish the set.")
        }
        Note(if(selected.skill==Skill.Landing && guided) item.cue else selected.skill.tip)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            if (level >= Level.Recall) Secondary(if(reveal) "Hide words" else "Show words"){reveal=!reveal}
            if (guided) {
                Secondary("Read aloud",Mark.Play){speak(item.words)}
                ActionIcon(Mark.Stop,"Stop playback"){stopAudio()}
                if (item.url.isNotEmpty()) Secondary("Original talk",Mark.Open){openTalk(item.url)}
            }
            if(level == Level.Speak && !busy) Secondary("New question"){modelTask("Question",item.prompt)}
        }
        Panel {
            Note("Say both thoughts in one take. Pause and breathe comfortably between them. Up to 60 seconds.")
            Note("Audio stays temporary unless you keep it. ${if(journal.speech) "On-device transcription on." else "Transcription off."}")
            Primary("Record",Mark.Mic,!busy){record()}
            Secondary("Practise without recording"){selfReview()}
        }
        if(latest!=null) Secondary("Return to last take"){navigate(Page.Review)}
    }
}

@Composable
fun MainActivity.RecordingControls() {
    Column(Modifier.widthIn(max=640.dp).fillMaxWidth().padding(16.dp)) {
        Panel {
            Title(if (processing) "Analysing…" else "Recording  ·  ${elapsed/1000} / 60 s")
            LinearProgressIndicator(progress={kotlin.math.sqrt(volume)},modifier=Modifier.fillMaxWidth(),
                color=ink,trackColor=edge)
            if(recording) Primary("Stop recording",Mark.Stop){stopRecording()}
            Secondary("Discard take"){navigate(Page.Practice)}
        }
    }
}

@Composable
private fun Trace(a: Analysis) {
    val center = a.boundary ?: a.duration/2
    val from = ((center-1300)/20).coerceAtLeast(0)
    val until = minOf((center+1600)/20,a.levels.size)
    val max = a.levels.maxOrNull()?.coerceAtLeast(1f) ?: 1f
    val notes = a.pitches.filterNotNull().sorted()
    val mid = notes.getOrNull(notes.size/2) ?: 160f
    Canvas(Modifier.fillMaxWidth().height(104.dp).semantics {
        contentDescription="Pitch ${a.trend ?: "unclear"}. ${a.gap?.let { "Gap $it milliseconds" } ?: "No clear gap"}"
    }) {
        val step = size.width/(until-from).coerceAtLeast(1)
        if(a.boundary!=null && a.gap!=null) drawRect(edge,Offset((a.boundary/20-from)*step,0f),Size(a.gap/20*step,size.height))
        var previous: Offset? = null
        for(i in from until until) {
            val x=(i-from)*step
            val h=a.levels[i]/max*size.height*.25f
            drawLine(quiet,Offset(x,size.height-h),Offset(x,size.height),step*.65f)
            val point = a.pitches[i]?.let { Offset(x,(.38f-(it/mid-1)*.65f).coerceIn(.03f,.7f)*size.height) }
            if(previous!=null && point!=null) drawLine(ink,previous,point,2.dp.toPx(),StrokeCap.Round)
            previous=point
        }
    }
}

@Composable
private fun MainActivity.AudioReview(take: Take) {
    val r = take.report
    Panel {
        Label("ESTIMATE  /  ${selected.skill.name.uppercase()}")
        Text(r.advice(selected.skill),style=MaterialTheme.typography.titleLarge)
        if (r.warning == null) {
            Trace(r)
            Note(listOfNotNull(r.trend?.let{"$it pitch"},r.gap?.let{"$it ms gap"},r.wpm?.let{"$it wpm"}).joinToString("  ·  ").ifBlank { "No clear ending" })
            Note("Line shows pitch. Bars show volume. Shading marks a possible pause. Judge breath and meaning by ear.")
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            r.boundary?.let { at -> Secondary("Replay gap",Mark.Play){listen(take,at-1300,at+(r.gap ?: 0)+1000)} }
            Secondary("Full take",Mark.Play){listen(take)}
            ActionIcon(Mark.Stop,"Stop playback"){stopAudio()}
            if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE))
                Secondary("Floating replay"){listen(take);mini()}
        }
        val original=first
        if(original!=null && original!==take) {
            Label("Compare attempts")
            Note("First · ${original.report.trend ?: "Unclear pitch"}  /  Latest · ${r.trend ?: "Unclear pitch"}")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Secondary("First",Mark.Play){listen(original)}
                Secondary("Latest",Mark.Play){listen(take)}
            }
        }
    }
    val text=r.transcript.text
    if(text.isNotBlank()) Panel {
        Title("What you said")
        Text(text)
        Note("Possible fillers · ${r.transcript.fillers.size}. Transcripts can miss hesitations.")
        val shorter = shorten(text)
        if(shorter!=text && shorter.isNotBlank()) {
            Label("Try without filler words")
            Text(shorter)
        }
        val words = r.transcript.words
        if(words.isNotEmpty()) {
            Note("Tap a word to hear it in context.")
            FlowRow {
                words.take(120).forEach { word ->
                    TextButton({listen(take,word.ms-350,word.ms+950)},colors=ButtonDefaults.textButtonColors(contentColor=ink)) { Text(word.text) }
                }
            }
        }
        if(!busy) Secondary("Suggest a shorter version"){modelTask("Rewrite",text)}
        if(suggestion.isNotBlank()) { Label("Gemini Nano · Check the meaning");Text(suggestion) }
    } else if(journal.speech) Note("No transcript returned. Audio review still works.")
}

@Composable
fun MainActivity.Review() {
    val take = latest
    var keep by remember { mutableStateOf(false) }
    var reflection by remember { mutableIntStateOf(-1) }
    val options = listOf("Felt natural","Needs work")
    if(take!=null) AudioReview(take)
    else Panel {
        Label("SELF-REVIEW")
        Title(if(selected.skill==Skill.Landing) "Did your voice come down before the pause?" else selected.skill.tip)
        Note("Could you hear where one idea ended? Did you take a comfortable breath?")
    }
    if (lesson.phrase) Note("Did the phrase help you get to the point? Try the sentence once without it.")
    Title("How did it feel?")
    Choices(options,reflection){reflection=it}
    if(take!=null) Toggle("Keep this take on my device",keep){keep=it}
    if (!busy) {
        Primary("Finish set",Mark.Check){finishSet(keep,options.getOrNull(reflection).orEmpty())}
        Secondary("Try again"){navigate(Page.Practice)}
    }
}

@Composable
fun MainActivity.Complete() {
    val next = journal.active?.let { journal.find(it.id) }
    Panel {
        Label(selected.level.title)
        Title(lesson.title)
        Note(if(journal.log.lastOrNull()?.clip!=null) "Recording kept in Progress." else "Summary added to Progress. No audio kept.")
        if(next!=null) {
            Label("NEXT IN DAILY PRACTICE")
            Text(next.subtitle,style=MaterialTheme.typography.titleLarge)
            Primary("Next set"){
                journal.active?.let { pending -> choose(next,pending.level,pending.routine) }
            }
        } else {
            Title(if(selected.level==Level.Speak) "Bring it to your next conversation" else "Take it one step further")
            Note(lesson.prompt)
            if(selected.level!=Level.Speak) {
                val level=Level.entries[selected.level.ordinal+1]
                Primary(level.title){begin(selected.copy(level=level))}
            }
        }
    }
    Secondary("Back to Today"){navigate(Page.Today)}
    Secondary("Undo last set"){undo()}
}
