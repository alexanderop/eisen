package io.github.alexanderop.eisen.feature.food

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/*
 * A barcode asks v2 for the whole product. v3.6 moved the numbers per 100 g out of
 * `nutriments` into a `nutrition` object, and v3
 * without a minor version leaves out `product_quantity`. A search: Search-a-licious at
 * `search.openfoodfacts.org`, the full-text search their API docs point to (the legacy `/cgi/search.pl` is "not
 * recommended for new integrations" and answered 503 to every request in November 2026), see [searchAnswer].
 * Saved real answers are in the tests' resources.
 */

/** Products per search: one page, the first that fits on the sheet. */
const val SEARCH_PAGE_SIZE = 20

/**
 * Requests per minute Open Food Facts allows one phone: 15 for products, 10 for searches. Search-a-licious states no
 * limit of its own; the search keeps the one their API docs give for every search.
 */
const val PRODUCT_REQUESTS_PER_MINUTE = 15
const val SEARCH_REQUESTS_PER_MINUTE = 10

/** What looking up a barcode came to. */
sealed interface ProductAnswer {
    data class Found(val food: Food) : ProductAnswer

    /** The product is there, but without its calories: the lifter adds them. [name] may be empty. */
    data class NoKcal(val name: String) : ProductAnswer

    data object NotFound : ProductAnswer

    /** No answer at all: no network, a timeout, or something that is not Open Food Facts. */
    data object Offline : ProductAnswer

    /** Open Food Facts asked to wait: too many requests (429), or too much load (503). */
    data object Busy : ProductAnswer
}

/**
 * A product the search found. [food] is null when the search does not carry its calories (its index leaves out
 * `nutriments` for many products): a tap then looks the product up by its [barcode], which has them. [icon]: the
 * picture of its categories, when the search carries them, also without its calories.
 */
data class SearchHit(val barcode: String, val name: String, val brand: String, val food: Food?, val icon: FoodIcon? = null) {
    val id: String get() = "off:$barcode"
}

/** The picture of a hit: its food's, else its categories', else the guess from its name, else the plate. */
fun iconOfHit(hit: SearchHit): FoodIcon = hit.food?.let(::iconOf) ?: hit.icon ?: guessIcon(hit.name, hit.brand, hit.barcode) ?: FoodIcon.PLATE

/** A food as a search hit with its numbers. */
fun hitOf(food: Food): SearchHit = SearchHit(food.barcode ?: food.id.removePrefix("off:"), food.name, food.brand, food, food.icon)

/** What a search came to. */
sealed interface SearchAnswer {
    data class Found(val hits: List<SearchHit>) : SearchAnswer
    data object Offline : SearchAnswer
    data object Busy : SearchAnswer
}

/**
 * The fields a search asks for: those of a product, with the name in the phone's [lang] ahead of the others.
 * [lang] is a two-letter code; anything else adds nothing.
 */
fun searchFields(lang: String): String {
    val local = lang.lowercase().takeIf { it.matches(Regex("[a-z]{2}")) && it != "en" && it != "de" }?.let { "product_name_$it," }.orEmpty()
    return "code,product_name,${local}product_name_de,product_name_en,generic_name,brands,quantity,product_quantity,product_quantity_unit," +
        "serving_quantity,serving_quantity_unit,nutrition_data_per,nutriments,categories"
}

/** The languages a search looks in: the phone's, then English. */
fun searchLangs(lang: String): String = listOf(lang.lowercase(), "en").filter { it.matches(Regex("[a-z]{2}")) }.distinct().joinToString(",")

/**
 * The query Search-a-licious gets: the words typed, with the characters of its query syntax (Lucene) taken out so a
 * typed "Ben & Jerry's: Cookie" is words and never a broken query, and the products sold in the phone's country
 * ([country], an Open Food Facts tag such as `en:germany`, see [countryTag]) when it is known.
 */
fun searchQuery(query: String, country: String?): String {
    val words = query.replace(Regex("""[+\-&|!(){}\[\]^"~*?:\\/]"""), " ").trim().split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        // AND, OR and NOT are operators in capitals: a typed one is a word.
        .map { if (it == "AND" || it == "OR" || it == "NOT") it.lowercase() else it }
    val terms = words.joinToString(" ")
    return if (country == null || terms.isEmpty()) terms else "$terms countries:\"$country\""
}

/** The Open Food Facts tag of a country by its English name: "Germany" is `en:germany`, "United States" `en:united-states`. Null for none. */
fun countryTag(englishName: String): String? =
    englishName.trim().lowercase().replace(Regex("[^a-z]+"), "-").trim('-').takeIf { it.isNotEmpty() }?.let { "en:$it" }

private val Lenient = Json { ignoreUnknownKeys = true }

private fun parse(body: String?): JsonObject? = body?.let {
    try {
        Lenient.parseToJsonElement(it) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
}

// Full responses live in individual files. Keep only a small fallback in the size-limited backup.
private const val MAX_PRODUCT_JSON = 32_768
private val Pretty = Json { prettyPrint = true }

fun productJson(food: Food): String? = food.offProductJson
    ?.takeIf { it.length <= MAX_PRODUCT_JSON }
    ?.let(::parse)
    ?.let { Pretty.encodeToString(JsonObject.serializer(), it) }

fun savedFoodJson(food: Food): String = Pretty.encodeToString(Food.serializer(), food.copy(offProductJson = null))

/** The unfiltered product, including fields Eisen does not interpret. Never archive an error or another barcode. */
fun fullProduct(barcode: String, status: Int, body: String?): String? {
    if (status != 200) return null
    val json = parse(body) ?: return null
    if (json["status"].number() == 0.0) return null
    val product = json["product"] as? JsonObject ?: return null
    val code = product["code"].text() ?: json["code"].text() ?: return null
    if (normalBarcode(code) != normalBarcode(barcode) || product.isEmpty()) return null
    return Pretty.encodeToString(JsonObject.serializer(), product)
}

private fun busy(status: Int) = status == 429 || status == 503 || status == 502 || status == 504

/**
 * The answer to a lookup of [barcode]: the HTTP [status] and the [body]. Null [body]: no answer at all.
 * A product not found comes as 404 with `"status": 0`.
 */
fun productAnswer(barcode: String, status: Int, body: String?, lang: String = "en"): ProductAnswer {
    if (busy(status)) return ProductAnswer.Busy
    val json = parse(body) ?: return if (status == 404) ProductAnswer.NotFound else ProductAnswer.Offline
    val product = json["product"] as? JsonObject
    if (json["status"].number()?.toInt() == 0 || product == null) return ProductAnswer.NotFound
    val food = foodOf(product, barcode, lang)
    return if (food == null) ProductAnswer.NoKcal(nameOf(product, lang)) else ProductAnswer.Found(food)
}

/**
 * The answer of Search-a-licious to a search: its `hits`, each with a barcode and a name, in the order it ranked
 * them; with their numbers when the hit has its calories. A refused query (a 4xx other than 429) found nothing.
 * Names in the phone's [lang] come first.
 */
fun searchAnswer(status: Int, body: String?, lang: String = "en"): SearchAnswer {
    if (busy(status)) return SearchAnswer.Busy
    val json = parse(body)
    if (json == null || json["hits"] !is JsonArray) return if (status in 400..499 && json != null) SearchAnswer.Found(emptyList()) else SearchAnswer.Offline
    val hits = (json["hits"] as JsonArray).mapNotNull { element ->
        val product = element as? JsonObject ?: return@mapNotNull null
        val code = product["code"].text()?.let(::normalBarcode)?.takeIf { barcodeProblem(it) == null } ?: return@mapNotNull null
        val name = nameOf(product, lang).takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val food = foodOf(product, code, lang)
        if (food != null) hitOf(food) else SearchHit(code, name, brandOf(product), null, productIcon(product, name, code)?.icon)
    }
    return SearchAnswer.Found(hits.distinctBy { it.barcode }.take(SEARCH_PAGE_SIZE))
}

/** A product as a food, or null without its calories. Per 100 ml when the product is sold by volume. */
private fun foodOf(product: JsonObject, barcode: String, lang: String): Food? {
    val nutriments = product["nutriments"] as? JsonObject
    val kcal = nutriments?.get("energy-kcal_100g").number()
        ?: nutriments?.get("energy-kj_100g").number()?.let(::kcalFromKj)
        // `energy_100g` is in kilojoules.
        ?: nutriments?.get("energy_100g").number()?.let(::kcalFromKj)
        ?: return null
    val packUnit = product["product_quantity_unit"].text()?.lowercase()
    val servingUnit = product["serving_quantity_unit"].text()?.lowercase()
    val unit = if (packUnit == "ml" || servingUnit == "ml" || product["nutrition_data_per"].text() == "100ml") FoodUnit.ML else FoodUnit.G
    fun inUnit(amount: Double?, said: String?) = amount?.takeIf { it > 0 && (said == null || said == unit.label) }
    val code = normalBarcode(barcode)
    val name = nameOf(product, lang).ifEmpty { brandOf(product).ifEmpty { "Product $code" } }
    val picture = productIcon(product, name, code)
    return foodWithin(
        Food(
            id = "off:$code",
            name = name,
            brand = brandOf(product),
            barcode = code,
            kcal = kcal,
            protein = nutriments?.get("proteins_100g").number() ?: 0.0,
            carbs = nutriments?.get("carbohydrates_100g").number(),
            fat = nutriments?.get("fat_100g").number(),
            unit = unit,
            serving = inUnit(product["serving_quantity"].number(), servingUnit),
            pack = inUnit(product["product_quantity"].number(), packUnit),
            source = FoodSource.SCANNED,
            icon = picture?.icon,
            pictureOrigin = picture?.origin,
            offProductJson = product.toString().takeIf { it.length <= MAX_PRODUCT_JSON },
        ),
    )
}

private val dishFamilies = setOf(FoodIcon.MEAL, FoodIcon.PASTA, FoodIcon.BURGER, FoodIcon.SALAD)

internal data class ProductPicture(val icon: FoodIcon, val origin: PictureOrigin?)

private fun productIcon(product: JsonObject, name: String, code: String): ProductPicture? {
    packageIcon(name, brandOf(product), code)?.let { return ProductPicture(it, PictureOrigin.PRODUCT) }
    val category = iconOfCategories(categoriesOf(product))
    // Keep broad categories for ambiguous names (e.g. Chips Paprika). A specific dish can
    // be filed under an ingredient (Lachs Lasagne under salmon), so read the label too.
    val german = product["product_name_de"].text()?.trim()?.take(MAX_FOOD_NAME)
    for (label in listOfNotNull(name, german).distinct()) {
        labelIcon(label, category)?.let { return ProductPicture(it, PictureOrigin.LABEL) }
    }
    return category?.let { ProductPicture(it, PictureOrigin.CATEGORY) }
}

/** Apply the same dish and category rules at import and when the installed catalog changes. */
internal fun labelIcon(label: String, category: FoodIcon?): FoodIcon? {
    pizzaIcon(label, pizzaCategory = category == FoodIcon.PIZZA)?.let { return it }
    val picture = guessCategory(label) ?: return null
    if (picture == FoodIcon.PROTEIN_PUDDING) return picture
    val family = picture.family ?: return null
    return picture.takeIf { category == null || category == family || family in dishFamilies ||
        picture == FoodIcon.SCHNITZEL || picture == FoodIcon.COTTAGE_CHEESE }
}

/**
 * The categories of a product, broad to specific: `categories_tags` in a product read, `categories` in a search (which
 * Search-a-licious fills from `categories_tags`). Empty when the product has none.
 */
private fun categoriesOf(product: JsonObject): List<String> =
    ((product["categories_tags"] ?: product["categories"]) as? JsonArray).orEmpty().mapNotNull { it.text() }

private fun nameOf(product: JsonObject, lang: String): String =
    (listOfNotNull("product_name_${lang.lowercase()}".takeIf { lang.lowercase() != "en" }) + listOf("product_name", "product_name_en", "product_name_de", "generic_name"))
        .firstNotNullOfOrNull { key -> product[key].text()?.trim()?.takeIf { it.isNotEmpty() } }.orEmpty()
        .take(MAX_FOOD_NAME)

/**
 * The first brand. The product API lists them with commas ("Ferrero, Nutella"); the search as a list of tags
 * (`xx:k-classic`, `xx:Ehrmann`), whose prefix goes and whose slug becomes words ("K Classic").
 */
private fun brandOf(product: JsonObject): String {
    val brands = product["brands"]
    if (brands !is JsonArray) return brands.text()?.split(',')?.firstOrNull()?.trim().orEmpty().take(MAX_BRAND)
    val slug = brands.firstOrNull().text()?.trim().orEmpty().replace(Regex("^[a-z]{2}:"), "")
    val brand = if (slug.any(Char::isUpperCase)) slug else slug.split('-').filter { it.isNotEmpty() }.joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
    return brand.take(MAX_BRAND)
}

private fun JsonElement?.prim(): JsonPrimitive? = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }

/** A number, also one written as text ("0", "12,5"), as Open Food Facts sometimes does. */
private fun JsonElement?.number(): Double? {
    val value = prim() ?: return null
    val number = if (value.isString) value.content.trim().replace(',', '.').toDoubleOrNull() else value.doubleOrNull ?: value.intOrNull?.toDouble()
    return number?.takeIf { it.isFinite() && it >= 0 }
}

private fun JsonElement?.text(): String? = prim()?.content

/** Whether one more request fits the limit of [perMinute], given when the earlier ones went out. */
fun underLimit(sent: List<Long>, now: Long, perMinute: Int): Boolean = sent.count { now - it in 0 until MINUTE_MILLIS } < perMinute

/** The request times still within the last minute, with [now] added. */
fun withRequest(sent: List<Long>, now: Long): List<Long> = listOf(now) + sent.filter { now - it in 0 until MINUTE_MILLIS }

private const val MINUTE_MILLIS = 60_000L

// The plain foods shipped in the app

/**
 * The plain foods of the app's asset `foods/plain.json`, made by `scripts/plain-foods.py` from USDA FoodData
 * Central. Each entry: `id`, `name`, `kcal`, `protein`, `carbs`, `fat` per 100 g, an optional `serving`, and its `icon`.
 * A broken asset gives none, never a crash.
 */
fun parsePlainFoods(json: String): List<Food> {
    val array = try {
        Lenient.parseToJsonElement(json) as? JsonArray
    } catch (_: SerializationException) {
        null
    } ?: return emptyList()
    return array.mapNotNull { element ->
        val item = element as? JsonObject ?: return@mapNotNull null
        val id = item["id"].text() ?: return@mapNotNull null
        val name = item["name"].text() ?: return@mapNotNull null
        val kcal = item["kcal"].number() ?: return@mapNotNull null
        foodWithin(
            Food(
                id = "fdc:$id",
                name = name,
                kcal = kcal,
                protein = item["protein"].number() ?: 0.0,
                carbs = item["carbs"].number(),
                fat = item["fat"].number(),
                unit = if (item["unit"].text() == "ml") FoodUnit.ML else FoodUnit.G,
                serving = item["serving"].number(),
                source = FoodSource.PLAIN,
                icon = foodIconNamed(item["icon"].text()),
            ),
        )
    }.distinctBy { it.id }
}

/** Older scans used 0 for absent protein. Only show zero when the source confirms it. */
internal fun proteinReported(food: Food, details: String?): Boolean {
    if (food.source != FoodSource.SCANNED || food.protein > 0.0) return true
    val product = parse(food.offProductJson) ?: parse(details) ?: return false
    return (product["nutriments"] as? JsonObject)?.get("proteins_100g").number() == 0.0
}

internal fun productLabel(food: Food, details: String?, unit: FoodUnit): FoodLabel? {
    val product = parse(details) ?: return null
    val barcode = product["code"].text()
    if (barcode != null && normalBarcode(barcode) != food.barcode) return null
    val nutrients = product["nutriments"] as? JsonObject
    fun grams(key: String) = nutrients?.get("${key}_100g").number()?.takeIf { it <= 100 }
    fun count(key: String) = product[key].number()?.takeIf { it <= 10000 && it % 1.0 == 0.0 }?.toInt()
    val categories = (product["categories_tags"] as? JsonArray)?.mapNotNull { it.text() }.orEmpty()
    // OFF's taxonomy lists alcohol-free beer under both beers and alcoholic beverages.
    // The Nutri-Score scope excludes drinks ABOVE 1.2% vol, not every trace of ethanol.
    // With no alcohol content, only explicit non-alcoholic taxonomy overrules an alcoholic category.
    val alcoholicCategory = categories.any { it in setOf("en:alcoholic-beverages", "en:beers", "en:wines", "en:spirits") }
    val nonAlcoholicCategory = categories.any { it in setOf("en:non-alcoholic-beverages", "en:non-alcoholic-beers") }
    val alcohol = grams("alcohol")
    val excluded = if (alcohol != null) alcohol > 1.2 else alcoholicCategory && !nonAlcoholicCategory
    val ingredientText = product["ingredients_text"].text()?.take(4000)?.takeIf { it.isNotBlank() }
    val tags = (product["additives_tags"] as? JsonArray)?.mapNotNull { it.text()?.lowercase() }.orEmpty()
    val sweeteners = tags.any { sweetenerTag.matches(it) } || sweetenerIngredient.containsMatchIn(ingredientText.orEmpty())
    val collagen = collagenIngredient.containsMatchIn(ingredientText.orEmpty())
    // Only the explicit 2023 result for an applicable as-sold product. Never use the old 2021 grade
    // or a score for a prepared product with the as-sold nutrient values.
    val version = (product["nutriscore"] as? JsonObject)?.get("2023") as? JsonObject
    val scoreData = version?.get("data") as? JsonObject
    val category = scoreData?.let {
        fun flag(key: String) = it[key].number() == 1.0
        when {
            flag("is_water") -> ScoreCategory.WATER
            flag("is_beverage") -> ScoreCategory.BEVERAGE
            flag("is_fat_oil_nuts_seeds") -> ScoreCategory.FAT_NUT_SEED
            flag("is_cheese") -> ScoreCategory.CHEESE
            flag("is_red_meat_product") -> ScoreCategory.RED_MEAT
            it["is_beverage"].number() == 0.0 && it["is_fat_oil_nuts_seeds"].number() == 0.0 -> ScoreCategory.FOOD
            else -> null
        }
    }
    val points = version?.get("score").text()?.toIntOrNull()?.takeIf { it in -17..55 }
    val grade = version?.get("grade").text()?.uppercase()?.takeIf { it in listOf("A", "B", "C", "D", "E") }
    val score = if (version != null && version["nutriscore_computed"].number() == 1.0 &&
        version["nutriscore_applicable"].number() == 1.0 && version["category_available"].number() == 1.0 &&
        version["preparation"].text() == "as_sold" && category != null && points != null && grade != null && grade == nutritionGrade(category, points))
        NutritionScore(grade, points, fromOff = true, estimated = version["estimated"].number() != 0.0)
        else null
    val inputs = category?.let { ScoreInputs(it, nutrients?.get("energy-kj_100g").number(), grams("fat"), grams("proteins"),
        grams("fiber"), grams("fruits-vegetables-legumes-estimate-from-ingredients")) }
    return FoodLabel(
        if ("en:beverages" in categories) FoodUnit.ML else unit,
        grams("sugars"), grams("saturated-fat"), grams("salt"),
        if (excluded) LabelSource.EXCLUDED else LabelSource.OFF,
        count("ingredients_n"), count("additives_n"),
        ingredientText,
        count("nova_group")?.takeIf { it in 1..4 },
        polyols = grams("polyols"),
        sweeteners = true.takeIf { sweeteners },
        collagenOrGelatin = true.takeIf { collagen },
        scoreInputs = inputs.takeIf { score != null },
        offScore = score,
    )
}


// OFF taxonomy identifiers and explicit English/German ingredient names, not product-name guesses.
// Missing tags or incomplete ingredient text never establish absence.
private val sweetenerTag = Regex("""en:e(?:420|421|950|951|952|953|954|955|957|959|960|961|962|964|965|966|967|968|969)(?:[a-z][a-z0-9]*)?""")
private val sweetenerIngredient = Regex(
    """\b(?:acesulfam(?:e)?(?:[- ]k)?|aspartam(?:e)?|cyclamat(?:e)?|saccharin(?:e)?|sucralos(?:e)?|sukralose|steviolglycosides|steviolglykoside|steviol glycosides|stevia|sorbit(?:ol|sirup)?|mannit(?:ol)?|maltit(?:ol|sirup)?|lactit(?:ol)?|laktit(?:ol)?|xylit(?:ol)?|erythrit(?:ol)?|isomalt|thaumatin|neotam(?:e)?|advantam(?:e)?)\b""",
    RegexOption.IGNORE_CASE,
)
private val collagenIngredient = Regex("""\b(?:collagen(?: hydrolysate| peptides)?|kollagen(?:hydrolysat|peptide)?|gelatin(?:e)?)\b""", RegexOption.IGNORE_CASE)
