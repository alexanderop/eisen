package io.github.alexanderop.eisen.feature.food

import io.github.alexanderop.eisen.feature.food.Ingredient.*

/** Only an explicit override is saved. The key stays stable when a label changes. */
enum class MealArt(val key: String, val label: String) {
    PROTEIN_SHAKE("protein_shake", "Protein shake"),
    CRISPIES_MILK("crispies_milk", "Crispies & milk"),
    PEANUT_OATS("peanut_oats", "Peanut butter oats"),
    CHOCOLATE_PORRIDGE("chocolate_porridge", "Chocolate porridge"),
    FRUIT_SKYR("fruit_skyr", "Skyr with fruit"),
    RICE_PUDDING("rice_pudding", "Milchreis & pudding"),
    CHEESE_BREAD("cheese_bread", "Bread & cheese"),
    BEAN_FETA("bean_feta", "Bean & feta salad"),
    SALMON_COTTAGE("salmon_cottage", "Salmon & cottage cheese"),
    CHICKEN_PUMPKIN("chicken_pumpkin", "Chicken & pumpkin"),
    BAR_MILK("bar_milk", "Bar & milk"),
    BAR_CUPS("bar_cups", "Bar & peanut cups"),
    BERRY_PUDDING("berry_pudding", "Pudding & berries"),
    OATS("oats", "Oats with Milk"),
    CHICKEN_RICE("chicken_rice", "Chicken & rice"),
    SKYR("skyr", "Skyr bowl"),
    TOMATO_PASTA("tomato_pasta", "Tomato pasta"),
    EGG_TOAST("egg_toast", "Eggs on toast"),
    AVOCADO_TOAST("avocado_toast", "Avocado toast"),
    BANANA_TOAST("banana_toast", "Peanut butter toast"),
    BERRY_YOGURT("berry_yogurt", "Berry yogurt"),
    SALMON_RICE("salmon_rice", "Salmon & rice"),
    TOFU_RICE("tofu_rice", "Tofu bowl"),
    BEANS_RICE("beans_rice", "Rice & beans"),
    CHICKEN_POTATOES("chicken_potatoes", "Chicken & potatoes"),
    PESTO("pesto", "Pesto pasta"),
    BEEF_PASTA("beef_pasta", "Beef & tomato pasta"),
    WRAP("wrap", "Chicken wrap"),
    SANDWICH("sandwich", "Ham & cheese sandwich"),
    CHICKEN_SALAD("chicken_salad", "Chicken salad"),
    FETA_SALAD("feta_salad", "Feta salad"),
    CHOCOLATE_SHAKE("chocolate_shake", "Chocolate protein shake"),
    SMOOTHIE("smoothie", "Banana smoothie"),
    VANILLA_SHAKE("vanilla_shake", "Vanilla protein shake"),
    BERRY_SHAKE("berry_shake", "Berry protein shake"),
    PEANUT_SHAKE("peanut_shake", "Peanut butter shake"),
    PROTEIN_COFFEE("protein_coffee", "Protein coffee"),
    OAT_SHAKE("oat_shake", "Protein oat shake"),
    BANANA_SHAKE("banana_shake", "Banana protein shake"),
    BANANA_YOGURT("banana_yogurt", "Banana yogurt"),
    PANCAKES("pancakes", "Pancakes"),
    OMELETTE("omelette", "Omelette"),
    STEAK("steak", "Steak & potatoes"),
    CURRY("curry", "Chicken curry"),
    CHILI("chili", "Chili con carne"),
    LENTILS("lentils", "Lentil soup"),
    PUDDING("pudding", "Chocolate pudding"),
    FRUIT_SALAD("fruit_salad", "Fruit salad"),
}

fun mealArt(key: String?): MealArt? = MealArt.entries.firstOrNull { it.key == key }

/** A picture category alone is too broad. Quinoa, rice and couscous all use the same picture. */
private enum class Ingredient {
    MILK, WATER, POWDER, COFFEE, BANANA, BERRY, PEANUT, OAT, COCOA, YOGURT, SKYR, FRUIT, SWEET, NUT,
    CRISPIES, CHOCOLATE_OAT, PUDDING, RICE_PUDDING, BAR, PEANUT_CUP,
    COTTAGE_CHEESE, TUNA, PUMPKIN, OLIVE,
    BREAD, WRAP, EGG, AVOCADO, HAM, CHEESE, FETA, PASTA, PESTO, TOMATO, CHICKEN, SALMON, TOFU,
    BEEF, STEAK, POTATO, RICE, BEAN, LETTUCE, CUCUMBER, VEGETABLE, SEASONING, CURRY, UNKNOWN,
}

private fun ingredient(name: String, icon: FoodIcon): Ingredient {
    val text = normalName(name)
    fun has(vararg words: String) = words.any { it in text }
    // Scanned cereals and desserts can carry the broad category of protein supplements or rice.
    if (icon.isProteinPudding) return PUDDING
    if (icon == FoodIcon.MILCHREIS_ZIMT) return RICE_PUDDING
    if (has("crispies", "crispys", "krispies") && has("protein", "eiweiss") &&
        icon in setOf(FoodIcon.CEREAL, FoodIcon.SHAKE, FoodIcon.PLATE)) return CRISPIES
    if (has("milchreis", "rice pudding") && icon in setOf(FoodIcon.RICE, FoodIcon.YOGURT, FoodIcon.PLATE)) return RICE_PUDDING
    return when (icon) {
        FoodIcon.SHAKE -> when {
            has("pulver", "powder") -> POWDER
            has("drink", "shake", "pudding") -> UNKNOWN
            has("whey", "casein", "protein", "eiweiss") -> POWDER
            else -> UNKNOWN
        }
        FoodIcon.MILK -> if (has("cream", "sahne")) UNKNOWN else MILK
        FoodIcon.WATER -> WATER
        FoodIcon.COFFEE -> if (has("coffee", "kaffee", "espresso")) COFFEE else UNKNOWN
        FoodIcon.BANANA -> BANANA
        FoodIcon.BERRIES -> BERRY
        FoodIcon.CEREAL -> when {
            !has("oats", "oatmeal", "haferflocken", "porridge") -> UNKNOWN
            has("chocolate", "schoko", "cocoa", "kakao") -> CHOCOLATE_OAT
            else -> OAT
        }
        FoodIcon.SPREAD -> if (has("peanut", "erdnuss")) PEANUT else SWEET
        FoodIcon.NUTS -> NUT
        FoodIcon.BAR -> BAR
        FoodIcon.CHOCOLATE -> if (has("peanut butter cup", "erdnussbutter cup")) PEANUT_CUP else COCOA
        FoodIcon.ANDECHSER_SKYR, FoodIcon.ANDECHSER_VANILLA, FoodIcon.ANDECHSER_JAR -> SKYR
        FoodIcon.YOGURT -> when {
            has("skyr") -> SKYR
            has("pudding") -> PUDDING
            else -> YOGURT
        }
        FoodIcon.BREAD -> when {
            has("tortilla", "wrap") -> WRAP
            has("bread", "brot", "toast") -> BREAD
            else -> UNKNOWN
        }
        FoodIcon.EGG -> EGG
        FoodIcon.SAUSAGE -> if (has("ham", "schinken")) HAM else UNKNOWN
        FoodIcon.CHEESE -> when {
            has("feta") -> FETA
            has("cottage cheese", "huttenkase", "korniger frischkase", "kornige frischkase") -> COTTAGE_CHEESE
            else -> CHEESE
        }
        FoodIcon.PASTA -> if (has("noodle", "ramen")) UNKNOWN else PASTA
        FoodIcon.POULTRY -> if (has("chicken", "hahnchen", "huhn", "huhner", "poulet")) CHICKEN else UNKNOWN
        FoodIcon.FISH -> when {
            has("tuna", "thunfisch") -> TUNA
            has("seelachs") -> UNKNOWN
            has("salmon", "lachs") -> SALMON
            else -> UNKNOWN
        }
        FoodIcon.TOFU -> if (has("tofu")) TOFU else UNKNOWN
        FoodIcon.MEAT -> when {
            has("steak") -> STEAK
            has("beef", "rind") -> BEEF
            else -> UNKNOWN
        }
        FoodIcon.RICE -> if (has("rice", "reis") && !has("noodle", "cake", "waffel")) RICE else UNKNOWN
        FoodIcon.POTATO -> POTATO
        FoodIcon.BEANS -> if (has("bean", "bohnen")) BEAN else UNKNOWN
        FoodIcon.OIL, FoodIcon.BUTTER -> SEASONING
        FoodIcon.SALAD -> LETTUCE
        FoodIcon.PLATE, FoodIcon.VEGETABLE, FoodIcon.FRUIT, FoodIcon.SAUCE -> when {
            has("kurbis", "pumpkin") -> PUMPKIN
            has("olive") -> OLIVE
            has("avocado") -> AVOCADO
            has("pesto") -> PESTO
            has("tomat", "marinara") -> TOMATO
            has("lettuce", "romaine", "kopfsalat") -> LETTUCE
            has("cucumber", "gurke") -> CUCUMBER
            has("curry") -> CURRY
            has("cocoa", "kakao") -> COCOA
            has("cinnamon", "zimt", "honey", "honig", "chia") -> SWEET
            has("basil", "garlic", "knoblauch", "sesame", "sesam", "rosemary", "lime", "lemon") -> SEASONING
            icon == FoodIcon.FRUIT -> FRUIT
            icon == FoodIcon.VEGETABLE -> VEGETABLE
            icon == FoodIcon.SAUCE -> SEASONING
            else -> UNKNOWN
        }
        else -> UNKNOWN
    }
}

private val sides = setOf(VEGETABLE, PUMPKIN, OLIVE, TOMATO, CUCUMBER, AVOCADO, LETTUCE, SEASONING, CHEESE, FETA)
private val toppings = setOf(SWEET, COCOA, NUT, BANANA, BERRY, FRUIT, PEANUT)
private val porridgeExtras = toppings + setOf(MILK, WATER)
private val skyrExtras = toppings + OAT
private val shakeExtras = toppings + setOf(MILK, WATER, OAT, COFFEE, POWDER)

fun mealExtras(art: MealArt, items: List<MealItem>, icon: (MealItem) -> FoodIcon): String? {
    val base = when (art) {
        MealArt.OATS -> setOf(OAT, CHOCOLATE_OAT, MILK)
        MealArt.CHICKEN_RICE -> setOf(CHICKEN, RICE)
        MealArt.SKYR -> setOf(SKYR)
        MealArt.EGG_TOAST -> setOf(EGG, BREAD)
        MealArt.PROTEIN_SHAKE -> setOf(POWDER, MILK, WATER)
        else -> return null
    }
    val extras = items.mapNotNull { item ->
        val picture = icon(item)
        val kind = ingredient(item.name, picture.family ?: picture)
        val text = normalName(item.name)
        when {
            kind in base -> null
            "ahornsirup" in text || "maple syrup" in text -> "Maple Syrup"
            kind == BERRY -> "Berries"
            kind == PEANUT -> "Peanut Butter"
            kind == BANANA -> "Banana"
            kind == COCOA -> "Chocolate"
            kind == POWDER -> "Protein Powder"
            "honig" in text -> "Honey"
            else -> item.name.substringBefore(',').take(24)
        }
    }.distinct().sorted()
    return when (extras.size) {
        0 -> null
        1 -> extras.first()
        2 -> extras.joinToString(" & ")
        3 -> "${extras[0]}, ${extras[1]} & ${extras[2]}"
        else -> "${extras[0]}, ${extras[1]} + ${extras.size - 2} more"
    }
}

/** Match the whole group, including optional sides. A timestamp alone is never evidence of a dish. */
fun recognizeMeal(items: List<MealItem>, icon: (MealItem) -> FoodIcon = { guessIcon(it.name) ?: FoodIcon.PLATE }): MealArt? {
    if (items.size < 2) return null
    val kinds = items.map { item ->
        val picture = icon(item)
        ingredient(item.name, picture.family ?: picture)
    }
    val foods = kinds.toSet()
    // A named porridge keeps its recipe. Rolled oats and milk are a base even with unfamiliar toppings.
    if (MILK in foods && items.indices.any { i ->
            (kinds[i] == OAT || kinds[i] == CHOCOLATE_OAT) &&
                (!items[i].name.contains("porridge", ignoreCase = true) || items[i].name.contains("haferflocken", ignoreCase = true))
        }) return MealArt.OATS
    if (items.size > MAX_PLATE_ITEMS) return null
    if (UNKNOWN in foods || foods.size < 2) return null
    fun fits(vararg required: Ingredient, extras: Set<Ingredient> = emptySet()) =
        required.all { it in foods } && foods.all { it in required || it in extras }

    if (fits(CRISPIES, MILK, extras = toppings + POWDER)) return MealArt.CRISPIES_MILK
    // Whey, milk and rolled oats can be a shake. A product explicitly sold as porridge stays a bowl.
    val bowlExtras = if (POWDER in foods && items.any { it.name.contains("porridge", ignoreCase = true) }) {
        porridgeExtras + POWDER
    } else porridgeExtras
    if (fits(CHOCOLATE_OAT, extras = bowlExtras) || fits(OAT, COCOA, extras = bowlExtras)) return MealArt.CHOCOLATE_PORRIDGE
    if (fits(OAT, PEANUT, extras = bowlExtras)) return MealArt.PEANUT_OATS

    if (POWDER in foods && (MILK in foods || WATER in foods || COFFEE in foods) && foods.all { it in shakeExtras }) {
        val powder = items.filterIndexed { index, _ -> kinds[index] == POWDER }.joinToString(" ") { normalName(it.name) }
        return when {
            COFFEE in foods -> MealArt.PROTEIN_COFFEE
            OAT in foods -> MealArt.OAT_SHAKE
            PEANUT in foods -> MealArt.PEANUT_SHAKE
            BANANA in foods || "banana" in powder || "banane" in powder -> MealArt.BANANA_SHAKE
            BERRY in foods || "berry" in powder || "beere" in powder -> MealArt.BERRY_SHAKE
            COCOA in foods || "choco" in powder || "schoko" in powder -> MealArt.CHOCOLATE_SHAKE
            "vanill" in powder -> MealArt.VANILLA_SHAKE
            else -> MealArt.PROTEIN_SHAKE
        }
    }
    return when {
        fits(BAR, PEANUT_CUP) -> MealArt.BAR_CUPS
        fits(BAR, MILK) -> MealArt.BAR_MILK
        fits(PUDDING, RICE_PUDDING, extras = toppings) -> MealArt.RICE_PUDDING
        fits(PUDDING, BERRY, extras = toppings) -> MealArt.BERRY_PUDDING
        fits(SKYR, FRUIT, extras = skyrExtras) -> MealArt.FRUIT_SKYR
        fits(SKYR, BANANA) -> MealArt.BANANA_YOGURT
        fits(SKYR, extras = skyrExtras) -> MealArt.SKYR
        fits(YOGURT, BERRY, extras = toppings + OAT) -> MealArt.BERRY_YOGURT
        fits(YOGURT, BANANA, MILK, extras = toppings + OAT) -> MealArt.SMOOTHIE
        fits(YOGURT, BANANA, extras = toppings + OAT) -> MealArt.BANANA_YOGURT
        fits(OAT, MILK, extras = toppings) -> MealArt.OATS
        fits(BREAD, CHEESE, extras = setOf(TOMATO, CUCUMBER, SEASONING)) -> MealArt.CHEESE_BREAD
        fits(BEAN, TOMATO, FETA, extras = sides + setOf(EGG, TUNA)) -> MealArt.BEAN_FETA
        fits(SALMON, COTTAGE_CHEESE, extras = sides + BREAD) -> MealArt.SALMON_COTTAGE
        fits(CHICKEN, PUMPKIN, extras = sides) -> MealArt.CHICKEN_PUMPKIN
        fits(BREAD, EGG, extras = sides) -> MealArt.EGG_TOAST
        fits(BREAD, AVOCADO, extras = sides) -> MealArt.AVOCADO_TOAST
        fits(BREAD, PEANUT, extras = toppings) -> MealArt.BANANA_TOAST
        fits(BREAD, HAM, CHEESE, extras = sides) -> MealArt.SANDWICH
        fits(WRAP, CHICKEN, extras = sides + YOGURT) -> MealArt.WRAP
        fits(CHICKEN, RICE, CURRY, extras = sides) -> MealArt.CURRY
        fits(CHICKEN, RICE, extras = sides + BEAN) -> MealArt.CHICKEN_RICE
        fits(SALMON, RICE, extras = sides) -> MealArt.SALMON_RICE
        fits(TOFU, RICE, extras = sides) -> MealArt.TOFU_RICE
        fits(BEAN, RICE, extras = sides) -> MealArt.BEANS_RICE
        fits(CHICKEN, POTATO, extras = sides) -> MealArt.CHICKEN_POTATOES
        fits(STEAK, POTATO, extras = sides) -> MealArt.STEAK
        fits(PASTA, BEEF, TOMATO, extras = sides) -> MealArt.BEEF_PASTA
        fits(PASTA, PESTO, extras = sides + NUT) -> MealArt.PESTO
        fits(PASTA, TOMATO, extras = sides) -> MealArt.TOMATO_PASTA
        fits(CHICKEN, LETTUCE, extras = sides) -> MealArt.CHICKEN_SALAD
        fits(FETA, TOMATO, CUCUMBER, extras = sides) -> MealArt.FETA_SALAD
        fits(BEEF, BEAN, TOMATO, extras = sides) -> MealArt.CHILI
        foods.size >= 3 && foods.all { it in setOf(BANANA, BERRY, FRUIT) } -> MealArt.FRUIT_SALAD
        else -> null
    }
}

/** Match a saved recipe independent of order and serving size. Unidentified quick calories cannot match by accident. */
fun matchingMeal(items: List<MealItem>, meals: List<Meal>): Meal? {
    if (items.isEmpty() || items.size > MAX_MEAL_ITEMS || meals.isEmpty()) return null
    val ids = items.map { it.foodId ?: return null }.sorted()
    val matches = meals.filter { it.items.size == ids.size && it.items.mapNotNull { item -> item.foodId }.sorted() == ids }
    return matches.singleOrNull() ?: matches.singleOrNull { it.items.sortedBy(MealItem::foodId) == items.sortedBy(MealItem::foodId) }
}

val shakePictures = setOf(
    MealArt.PROTEIN_SHAKE, MealArt.VANILLA_SHAKE, MealArt.CHOCOLATE_SHAKE, MealArt.BERRY_SHAKE,
    MealArt.PEANUT_SHAKE, MealArt.PROTEIN_COFFEE, MealArt.OAT_SHAKE, MealArt.BANANA_SHAKE,
)
