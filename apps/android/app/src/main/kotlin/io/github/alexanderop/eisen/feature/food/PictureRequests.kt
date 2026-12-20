package io.github.alexanderop.eisen.feature.food

// A general image represents a group of foods. Some original icons (e.g. banana) are already specific.
private val generalPictures = setOf(
    FoodIcon.PLATE, FoodIcon.MEAL, FoodIcon.MEAT, FoodIcon.POULTRY, FoodIcon.SAUSAGE, FoodIcon.FISH,
    FoodIcon.BEANS, FoodIcon.CHEESE, FoodIcon.YOGURT, FoodIcon.NUTS, FoodIcon.BAR, FoodIcon.SHAKE,
    FoodIcon.BREAD, FoodIcon.PASTA, FoodIcon.CEREAL, FoodIcon.PASTRY, FoodIcon.PIZZA, FoodIcon.FRUIT,
    FoodIcon.BERRIES, FoodIcon.VEGETABLE, FoodIcon.SALAD, FoodIcon.SOUP, FoodIcon.BURGER, FoodIcon.SPREAD,
    FoodIcon.SAUCE, FoodIcon.JUICE, FoodIcon.SODA, FoodIcon.COFFEE, FoodIcon.BEER, FoodIcon.CHIPS,
    FoodIcon.COOKIE, FoodIcon.CHOCOLATE, FoodIcon.ICE_CREAM, FoodIcon.OIL, FoodIcon.RICE, FoodIcon.POTATO,
    FoodIcon.MILK, FoodIcon.EGG,
)

/** Only fields needed for a picture request. The key stays local, including for personal foods. */
internal data class FoodPicture(
    val key: String,
    val name: String,
    val brand: String,
    val source: FoodSource?,
    val barcode: String?,
    val icon: FoodIcon,
    val reason: String,
    val explanation: String,
    val suggestion: FoodIcon?,
    val editable: Boolean,
) {
    val general get() = icon in generalPictures
}

internal fun describePicture(key: String, entryName: String, food: Food?): FoodPicture {
    val name = food?.name ?: entryName
    val resolved = food?.let(::resolvedPicture)
    val icon = resolved?.icon ?: guessIcon(name) ?: FoodIcon.PLATE
    val saved = food?.icon == icon
    val origin = resolved?.origin
    val general = icon in generalPictures
    val reason = when {
        origin == PictureOrigin.CHOSEN -> "Your choice"
        saved && origin == null && food?.source != FoodSource.PLAIN -> "Saved picture"
        !saved && icon == FoodIcon.PLATE -> "No match"
        general -> "General picture"
        origin == PictureOrigin.PRODUCT -> "Product match"
        food?.source == FoodSource.PLAIN -> "Built-in picture"
        else -> "Specific match"
    }
    val explanation = when {
        origin == PictureOrigin.CHOSEN -> "You chose this picture for this food."
        origin == PictureOrigin.CATEGORY -> "The product was filed under ${icon.label} in Open Food Facts. Eisen saved that category picture."
        origin == PictureOrigin.PRODUCT -> "Eisen recognized the product from its barcode or brand."
        origin == PictureOrigin.LABEL -> "Eisen matched this picture using the product label."
        food?.source == FoodSource.PLAIN -> "This picture comes with the built-in food."
        saved -> "This food was saved before Eisen recorded how its picture was picked."
        icon == FoodIcon.PLATE -> "Eisen found no matching picture and used the default plate."
        general -> "The name matched the ${icon.label} group. Eisen found no more specific picture."
        else -> "Eisen matched this picture using the food name or product details."
    }
    val suggestion = if (saved && food != null && (origin == null || origin == PictureOrigin.CHOSEN || general)) guessIcon(name, food.brand, food.barcode)?.takeUnless { it == icon } else null
    return FoodPicture(key, name, food?.brand.orEmpty(), food?.source, food?.barcode, icon, reason,
        explanation + if (food == null) " Only the logged name is available." else "", suggestion, food != null)
}

/** The most recent occurrence supplies the name. Never merge different products just because they share a label. */
internal fun loggedPictures(entries: List<FoodEntry>, foods: List<Food>): List<FoodPicture> {
    val byId = foods.associateBy { it.id }
    val seen = mutableSetOf<String>()
    return entries.sortedByDescending { it.at }.mapNotNull { entry ->
        if (entry.name.isBlank() || entry.foodId == null && entry.name == QUICK_NAME) return@mapNotNull null
        val key = entry.foodId ?: "name:" + entry.name.trim().lowercase()
        if (!seen.add(key)) return@mapNotNull null
        describePicture(key, entry.name, entry.foodId?.let(byId::get))
    }
}

private fun String.oneLine() = replace(Regex("\\s+"), " ").trim()

/** Keep each product whole. Very large diaries need multiple clipboard writes to stay within Android IPC limits. */
internal fun pictureRequests(pictures: List<FoodPicture>, barcodes: Boolean, note: String, build: String): List<String> {
    val parts = mutableListOf<String>()
    val header = "Eisen food picture requests · $build"
    val page = StringBuilder(header)
    for (picture in pictures) {
        val item = with(picture) {
            buildString {
                fun field(value: String) = if (!barcodes && barcode != null) value.replace(barcode, "").oneLine() else value.oneLine()
                appendLine(field(name).ifBlank { "Unnamed food" })
                if (field(brand).isNotBlank()) appendLine("Brand: ${field(brand)}")
                appendLine(when (source) {
                    FoodSource.SCANNED -> "Source: Open Food Facts"
                    FoodSource.PLAIN -> "Source: FoodData Central"
                    FoodSource.OWN -> "Source: Entered by hand"
                    null -> "Source: Diary name only"
                })
                if (barcodes && barcode != null) appendLine("Barcode: $barcode")
                if (source == FoodSource.PLAIN && key.startsWith("fdc:")) {
                    key.removePrefix("fdc:").toLongOrNull()?.let { appendLine("FDC ID: $it") }
                }
                append("Showing: ${icon.label} ($reason)")
                if (suggestion != null) append("\nCurrent suggestion: ${suggestion.label}")
                if (pictures.size == 1 && note.isNotBlank()) append("\nRequested: ${note.oneLine()}")
            }
        }
        if (page.length + item.length > 100_000 && page.length > header.length) {
            parts.add(page.toString())
            page.clear().append(header)
        }
        page.append("\n\n").append(item)
    }
    if (page.length > header.length) parts.add(page.toString())
    return parts
}
