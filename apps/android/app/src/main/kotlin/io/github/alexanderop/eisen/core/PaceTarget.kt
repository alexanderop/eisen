package io.github.alexanderop.eisen.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class PaceTarget(val label: String) {
    @SerialName("last") LAST("Last"),
    @SerialName("best") BEST("Best"),
    @SerialName("off") OFF("Off"),
}
