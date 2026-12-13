package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.gramsText

/** Custom sport names are plain table text. Never include a diary entry, a private note or an identifier. */
private fun sportText(name: String) = name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\\", "\\\\").replace("|", "\\|").replace("[", "\\[").replace("*", "\\*").replace("_", "\\_").replace("`", "\\`")

fun recapMarkdown(report: Recap): String = with(report) {
    buildString {
        appendLine("# Eisen · ${range.title}")
        appendLine()
        appendLine("- ${summary.joinToString(" · ")}")
        appendLine("- ${counted(sessions, "session")} · ${recapTime(seconds)} training")
        lifting?.let { appendLine("- $it") }
        distance?.let { appendLine("- Distance logged · $it") }
        if (measured.isNotEmpty()) {
            appendLine("- ${counted(measured.size, "weigh-in")} · average $average")
            change?.let { appendLine("- First to last · ${measured.first().weight} → ${measured.last().weight} ($it)") }
        }
        food?.let { appendLine("- $it") }
        if (sports.isNotEmpty()) {
            appendLine()
            appendLine("## Training time")
            appendLine()
            sports.forEach { (name, time) -> appendLine("- ${sportText(name)} · ${recapTime(time)}") }
        }
        if (range.period != RecapPeriod.WEEK) {
            appendLine()
            appendLine(if (range.period == RecapPeriod.MONTH) "## By week" else "## By month")
            appendLine()
            val scale = if (measured.isEmpty()) "" else " Last weight | First to last |"
            appendLine("| Period |$scale Sessions | Time |")
            appendLine("| --- |" + (if (measured.isEmpty()) "" else " ---: | ---: |") + " ---: | ---: |")
            rows.forEach {
                val values = if (measured.isEmpty()) "" else " ${it.weight ?: "—"} | ${it.change ?: "—"} |"
                appendLine("| ${it.label} |$values ${it.sessions} | ${recapTime(it.seconds)} |")
            }
        }
        appendLine()
        appendLine("## Daily log")
        appendLine()
        if (measured.isNotEmpty()) {
            appendLine("Change compares consecutive calendar days. A dash means no reading or comparison.")
            appendLine()
        }
        val columns = buildList<Pair<String, (RecapDay) -> String>> {
            add("Date" to { "${it.date} (${it.label.take(3)})" })
            if (measured.isNotEmpty()) {
                add("Weight" to { it.weight ?: "—" })
                add("Change" to { it.change ?: "—" })
            }
            add("Workouts" to { it.workouts.toString() })
            add("Timers" to { it.timers.toString() })
            add("Activities" to { it.activities.toString() })
            add("Time" to { recapTime(it.seconds) })
            add("Sports" to { day ->
                day.sports.entries.joinToString(", ") { (name, time) -> "${sportText(name)} ${recapTime(time)}" }
            })
            if (food != null) {
                add("kcal" to { it.kcal?.toString() ?: "—" })
                add("Protein" to { it.protein?.let(::gramsText) ?: "—" })
            }
        }
        fun row(values: List<String>) = appendLine(values.joinToString(" | ", "| ", " |"))
        row(columns.map { it.first })
        row(columns.map { if (it.first == "Date" || it.first == "Sports") "---" else "---:" })
        days.forEach { day -> row(columns.map { (_, value) -> value(day) }) }
    }
}
