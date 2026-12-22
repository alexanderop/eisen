package io.github.alexanderop.eisen.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How packaged foods are drawn. Foods without a package look the same in both. */
@Serializable
enum class FoodPictures(val label: String, val description: String) {
    @SerialName("plain") PLAIN("Plain packs", "Simple colours, no brand names"),
    @SerialName("original") ORIGINAL("Original packs", "The package pictures from before"),
}
