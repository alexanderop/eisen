package io.github.alexanderop.eisen.feature.timer.boxing

import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import kotlinx.serialization.Serializable

/** Shared across presets. A custom combination is identified by its moves, since each preset reuses own-1, own-2, ... */
@Serializable
data class KnownCombos(
    val ids: List<String> = emptyList(),
    val custom: List<List<String>> = emptyList(),
    val enabled: Boolean = false,
) {
    val size: Int get() = ids.size + custom.size

    fun validated(): KnownCombos {
        val catalog = BOXING_COMBOS.map { it.id }.filter { it in ids }
        val moves = custom.filter(::ownMovesValid).distinct().take(MAX_OWN_COMBOS)
        return KnownCombos(catalog, moves, enabled && (catalog.isNotEmpty() || moves.isNotEmpty()))
    }

    /** Keep saved sequences available in the picker even when this preset has different custom combinations. */
    fun choices(own: List<OwnCombo>): List<OwnCombo> =
        (custom + own.map { it.moves }).distinct().mapIndexed { index, moves -> OwnCombo("own-${index + 1}", moves) }

    /** Resolve once for the run, leaving the editable plan and saved presets untouched. */
    fun forSession(config: TimerConfig): TimerConfig {
        if (!enabled || config.mode != TimerMode.BOXING) return config
        val plan = config.boxing ?: return config
        val own = choices(emptyList())
        val all = ids + own.map { it.id }
        if (all.isEmpty()) return config
        val rounds = plan.rounds.map { round ->
            if (round.theme == BoxingTheme.FREESTYLE) return@map round
            // A build-up may introduce unselected steps. Use the whole selection instead, as for an empty intersection.
            val mix = round.copy(theme = BoxingTheme.MIX, pick = all, cues = cueLevel(round))
            if (round.theme == BoxingTheme.BUILD || (round.theme == BoxingTheme.MIX && round.pick.isEmpty())) return@map mix
            val matches = roundCombos(round, plan.own).mapNotNull { combo ->
                if (combo.moves == null) combo.id.takeIf { it in ids }
                else own.firstOrNull { it.moves == combo.moves }?.id
            }.distinct()
            if (matches.isEmpty()) mix else round.copy(pick = matches)
        }
        return config.copy(boxing = plan.copy(rounds = rounds, own = own))
    }
}
