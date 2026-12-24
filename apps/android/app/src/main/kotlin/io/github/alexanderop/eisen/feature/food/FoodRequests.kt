package io.github.alexanderop.eisen.feature.food

/** Keep each product whole. Very large diaries need multiple clipboard writes to stay within Android IPC limits. */
internal fun <T> requestPages(header: String, foods: List<T>, describe: (T) -> String): List<String> {
    val parts = mutableListOf<String>()
    val page = StringBuilder(header)
    for (food in foods) {
        val item = describe(food)
        if (page.length + item.length > 100_000 && page.length > header.length) {
            parts.add(page.toString())
            page.clear().append(header)
        }
        page.append("\n\n").append(item)
    }
    if (page.length > header.length) parts.add(page.toString())
    return parts
}
