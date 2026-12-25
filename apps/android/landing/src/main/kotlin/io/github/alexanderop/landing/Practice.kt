package io.github.alexanderop.landing

import kotlinx.serialization.Serializable
import java.time.LocalDate


@Serializable
data class Lesson(
    val id: String = "",
    val group: String = "My scripts",
    val title: String = "",
    val subtitle: String = "",
    val first: String = "",
    val second: String = "",
    val cue: String = "Let the first thought land. Leave a comfortable pause.",
    val prompt: String = "Explain both ideas to a friend in your own words.",
    val url: String = "",
    val draft: String = "",
    val speaker: String = "",
) {
    val phrase get() = group == "Phrasebook"
    val words get() = "$first $second"
}

enum class Skill(val tip: String) {
    Landing("Let your voice settle at the end of the thought."),
    Pauses("Leave enough space for someone to take in the first idea."),
    Pace("Keep a steady pace through the last few words."),
    Emphasis("Pick one important word. Give it a little more time and weight."),
    Variety("Change your pitch as you move to the second idea."),
    Fillers("Try a silent pause where you might usually say “um”."),
    Spontaneity("Answer in two sentences without reading. Lead with your point."),
}

enum class Level(val title: String) {
    Listen("Listen & repeat"), Read("Read aloud"), Recall("From memory"), Speak("Your own words")
}

@Serializable
data class SetLog(
    val id: String = "",
    val date: String = "",
    val level: Level = Level.Read,
    val skill: Skill = Skill.Landing,
    val clip: String? = null,
    val gap: Int? = null,
    val wpm: Int? = null,
    val seconds: Int = 0,
    val pitch: String? = null,
    val reflection: String = "",
    val example: String = "",
)

@Serializable
data class Practice(
    val id: String = "",
    val level: Level = Level.Read,
    val skill: Skill = Skill.Landing,
    val routine: List<String> = emptyList(),
    val example: String = "",
)

@Serializable
data class Journal(
    val scripts: List<Lesson> = emptyList(),
    val stars: Set<String> = emptySet(),
    val log: List<SetLog> = emptyList(),
    val active: Practice? = null,
    val haptics: Boolean = true,
    val german: Boolean = false,
    val cards: Int = 1,
    val speech: Boolean = false,
    val draft: String = "",
    val title: String = "",
    val editing: String? = null,
) {
    fun find(id: String) = (lessons + scripts).find { it.id == id }
    fun due(today: LocalDate): List<Lesson> = stars.mapNotNull(::find).filter { lesson ->
        val attempts = log.filter { it.id == lesson.id && it.level >= Level.Recall }.map { it.date }.distinct()
        val last = attempts.lastOrNull()?.let { LocalDate.parse(it) }
        last == null || !last.plusDays(listOf(1L, 3L, 7L, 14L)[(attempts.size - 1).coerceIn(0, 3)]).isAfter(today)
    }.sortedBy { item -> log.indexOfLast { it.id == item.id } }

    fun nextSet(current: Practice): Practice? {
        val next = current.routine.firstOrNull()?.let(::find) ?: return null
        val rest = current.routine.drop(1)
        return Practice(next.id, if(rest.isEmpty()) Level.Speak else Level.Read, routine=rest)
    }

    fun daily(today: LocalDate): List<String> {
        val n = today.toEpochDay().toInt()
        val phrases = lessons.filter { it.phrase }
        val phrase = phrases[n.mod(phrases.size)]
        val talk = lessons[n.mod(5)]
        val recall = due(today).firstOrNull { it.id != phrase.id && it.id != talk.id } ?: lessons[5 + n.mod(6)]
        return listOf(talk.id, phrase.id, recall.id)
    }
}

sealed interface Change {
    data class Start(val practice: Practice?) : Change
    data class Star(val id: String) : Change
    data class Finish(val entry: SetLog) : Change
    data class Script(val lesson: Lesson) : Change
    data class Remove(val id: String) : Change
    data object Undo : Change
}

fun update(j: Journal, msg: Change): Journal = when (msg) {
    is Change.Start -> j.copy(active = msg.practice)
    is Change.Star -> j.copy(stars = if (msg.id in j.stars) j.stars - msg.id else j.stars + msg.id)
    is Change.Finish -> if (j.active == null || msg.entry.id != j.active.id) j else j.copy(log = j.log + msg.entry, active = j.nextSet(j.active))
    is Change.Script -> j.copy(scripts = j.scripts.filterNot { it.id == msg.lesson.id } + msg.lesson,
        title = "", draft = "", editing = null)
    is Change.Remove -> j.copy(scripts = j.scripts.filterNot { it.id == msg.id }, stars = j.stars - msg.id,
        active = j.active?.takeUnless { it.id == msg.id }, editing = null, title = "", draft = "")
    Change.Undo -> j.copy(log = j.log.dropLast(1))
}

fun splitScript(text: String): Pair<String, String> {
    val clean = text.trim()
    val breaks = Regex("""\n+""").findAll(clean).toList()
    val boundaries = breaks.ifEmpty { Regex("""(?<=[.!?])\s+""").findAll(clean).toList() }
    val cut = boundaries.minByOrNull { kotlin.math.abs(it.range.first - clean.length / 2) }
    return if (cut == null) clean to "" else clean.take(cut.range.first).trim() to clean.drop(cut.range.last + 1).trim()
}

fun shorten(text: String) = text.replace(Regex("""(?i)\b(um+|uh+|basically|actually|literally|you know|I mean|sort of|kind of|ähm+|äh+)\b[, ]*"""), "")
    .replace(Regex("""\s+"""), " ").trim().replaceFirstChar { it.uppercase() }
