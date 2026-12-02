package io.github.alexanderop.eisen.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The one loud colour of the app, which the lifter picks in Settings. Buttons, rings, the selected tab,
 * the widget's button and the share card follow it. Amber (get ready, missed reps), blue (rest) and red
 * (delete) are not among them: they mean something, and a timer must stay readable across the room.
 *
 * Colours are ARGB. [container] and [onContainer] are the tinted ground and text of chips and the tab
 * indicator, [subtle] the faint ground of a selected row. Each set is tuned for the dark background.
 */
@Serializable
enum class Accent(
    val label: String,
    val color: Long,
    val onColor: Long,
    val container: Long,
    val onContainer: Long,
    val subtle: Long,
) {
    @SerialName("lime") LIME("Lime", 0xFFC8F031, 0xFF11140A, 0xFF3A4610, 0xFFE4F99A, 0xFF2E3713),
    @SerialName("mint") MINT("Mint", 0xFF5EEBA5, 0xFF06170E, 0xFF1E4A33, 0xFFB8F7D5, 0xFF173A28),
    @SerialName("violet") VIOLET("Violet", 0xFFA99BFF, 0xFF0E0A24, 0xFF3B3473, 0xFFE2DDFF, 0xFF2A2550),
    @SerialName("pink") PINK("Pink", 0xFFFF7EC2, 0xFF24091A, 0xFF5E2547, 0xFFFFD8EC, 0xFF4A1E37),
    @SerialName("chalk") CHALK("Chalk", 0xFFE9E4D8, 0xFF16150F, 0xFF4A4740, 0xFFF5F2EA, 0xFF34322B),
}
