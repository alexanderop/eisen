package io.github.alexanderop.eisen.feature.food

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/*
 * The picture a food shows next to its name: milk a milk carton, a scanned Skyr a cup of yogurt. Pure. Which picture a
 * thing shows is decided here, in one order: the food's own icon (from Open Food Facts' category, the plain foods' asset,
 * or the lifter's choice), else a guess from its name ([guessIcon]), else [FoodIcon.PLATE]. The pictures themselves are
 * resources of the app (`res/drawable-nodpi/food_<name>.webp`); `feature/food/ui/FoodIcons.kt` maps each value to its
 * drawable, so a value without a picture does not compile.
 */

/**
 * One picture. The name in the file is the [SerialName], which is also the picture's file `food_<name>.webp` (see
 * [fileName]) and its row in `scripts/food-icons/cut.py`. [label] is what the picker and TalkBack say.
 */
@Serializable
enum class FoodIcon(val label: String, internal val family: FoodIcon? = null) {
    @SerialName("milk") MILK("Milk"),
    @SerialName("egg") EGG("Egg"),
    @SerialName("poultry") POULTRY("Chicken"),
    @SerialName("rice") RICE("Rice"),
    @SerialName("banana") BANANA("Banana"),
    @SerialName("nuts") NUTS("Nuts"),
    @SerialName("yogurt") YOGURT("Yogurt"),
    @SerialName("andechser_skyr") ANDECHSER_SKYR("Andechser Skyr"),
    @SerialName("andechser_vanilla") ANDECHSER_VANILLA("Andechser Vanilla"),
    @SerialName("andechser_jar") ANDECHSER_JAR("Andechser Skyr jar"),
    @SerialName("protein_pudding") PROTEIN_PUDDING("Protein pudding"),
    @SerialName("milchreis_zimt") MILCHREIS_ZIMT("Milchreis Zimt"),
    @SerialName("ehrmann_chocolate") EHRMANN_CHOCOLATE("Ehrmann Chocolate"),
    @SerialName("ehrmann_vanilla") EHRMANN_VANILLA("Ehrmann Vanilla"),
    @SerialName("ehrmann_caramel") EHRMANN_CARAMEL("Ehrmann Caramel"),
    @SerialName("ehrmann_hazelnut") EHRMANN_HAZELNUT("Ehrmann Hazelnut"),
    @SerialName("ehrmann_pistachio") EHRMANN_PISTACHIO("Ehrmann Pistachio"),
    @SerialName("ehrmann_white_choc") EHRMANN_WHITE_CHOC("Ehrmann White Choc"),
    @SerialName("cheese") CHEESE("Cheese"),
    @SerialName("butter") BUTTER("Butter"),
    @SerialName("oil") OIL("Oil"),
    @SerialName("tofu") TOFU("Tofu"),
    @SerialName("shake") SHAKE("Protein shake"),
    @SerialName("meat") MEAT("Meat"),
    @SerialName("sausage") SAUSAGE("Sausage"),
    @SerialName("fish") FISH("Fish"),
    @SerialName("beans") BEANS("Beans"),
    @SerialName("bar") BAR("Protein bar"),
    @SerialName("plate") PLATE("Plate"),
    @SerialName("bread") BREAD("Bread"),
    @SerialName("pasta") PASTA("Pasta"),
    @SerialName("cereal") CEREAL("Oats and muesli"),
    @SerialName("potato") POTATO("Potato"),
    @SerialName("pastry") PASTRY("Pastry"),
    @SerialName("pizza") PIZZA("Pizza"),
    // Keep the original file keys so saved picture choices survive updates.
    @SerialName("gustavo_margherita") PIZZA_MARGHERITA("Pizza Margherita"),
    @SerialName("gustavo_salame") PIZZA_SALAMI("Pizza Salami"),
    @SerialName("gustavo_prosciutto") PIZZA_PROSCIUTTO("Pizza Prosciutto"),
    @SerialName("gustavo_tonno") PIZZA_TONNO("Pizza Tonno"),
    @SerialName("gustavo_spinaci") PIZZA_SPINACI("Pizza Spinaci"),
    @SerialName("gustavo_piccante") PIZZA_DIAVOLA("Pizza Diavola"),
    @SerialName("gustavo_formaggi") PIZZA_FORMAGGI("Pizza Quattro Formaggi"),
    @SerialName("gustavo_due_salame") PIZZA_SPECIALE("Pizza Speciale"),
    @SerialName("gustavo_new_york") PIZZA_PEPPERONI("Pizza Pepperoni"),
    @SerialName("gustavo_tricolore") PIZZA_VEGGIE("Pizza Veggie"),
    @SerialName("pizza_hawaii") PIZZA_HAWAII("Pizza Hawaii"),
    @SerialName("pizza_funghi") PIZZA_FUNGHI("Pizza Funghi"),
    @SerialName("fruit") FRUIT("Fruit"),
    @SerialName("berries") BERRIES("Berries"),
    @SerialName("vegetable") VEGETABLE("Vegetables"),
    @SerialName("salad") SALAD("Salad"),
    @SerialName("soup") SOUP("Soup"),
    @SerialName("burger") BURGER("Burger"),
    @SerialName("chocolate") CHOCOLATE("Chocolate"),
    @SerialName("ice_cream") ICE_CREAM("Ice cream"),
    @SerialName("chips") CHIPS("Chips"),
    @SerialName("spread") SPREAD("Jam and spreads"),
    @SerialName("sauce") SAUCE("Sauce"),
    @SerialName("cookie") COOKIE("Cookie"),
    @SerialName("water") WATER("Water"),
    @SerialName("juice") JUICE("Juice"),
    @SerialName("soda") SODA("Soda"),
    @SerialName("coffee") COFFEE("Coffee and tea"),
    @SerialName("beer") BEER("Beer and wine"),
    @SerialName("meal") MEAL("Meal"),
    @SerialName("boiled_egg") BOILED_EGG("Boiled egg", EGG),
    @SerialName("fried_egg") FRIED_EGG("Fried egg", EGG),
    @SerialName("scrambled_eggs") SCRAMBLED_EGGS("Scrambled eggs", EGG),
    @SerialName("omelette") OMELETTE("Omelette", EGG),
    @SerialName("egg_white") EGG_WHITE("Egg white", EGG),
    @SerialName("chicken_breast") CHICKEN_BREAST("Chicken breast", POULTRY),
    @SerialName("steak") STEAK("Steak", MEAT),
    @SerialName("ground_beef") GROUND_BEEF("Minced meat", MEAT),
    @SerialName("turkey") TURKEY("Turkey", POULTRY),
    @SerialName("schnitzel") SCHNITZEL("Schnitzel", MEAT),
    @SerialName("bacon") BACON("Bacon", MEAT),
    @SerialName("salmon") SALMON("Salmon", FISH),
    @SerialName("tuna") TUNA("Tuna", FISH),
    @SerialName("white_fish") WHITE_FISH("White fish", FISH),
    @SerialName("shrimp") SHRIMP("Shrimp", FISH),
    @SerialName("fish_fingers") FISH_FINGERS("Fish fingers", FISH),
    @SerialName("apple") APPLE("Apple", FRUIT),
    @SerialName("orange") ORANGE("Orange", FRUIT),
    @SerialName("grapes") GRAPES("Grapes", FRUIT),
    @SerialName("mango") MANGO("Mango", FRUIT),
    @SerialName("kiwi") KIWI("Kiwi", FRUIT),
    @SerialName("watermelon") WATERMELON("Watermelon", FRUIT),
    @SerialName("pineapple") PINEAPPLE("Pineapple", FRUIT),
    @SerialName("avocado") AVOCADO("Avocado", FRUIT),
    @SerialName("broccoli") BROCCOLI("Broccoli", VEGETABLE),
    @SerialName("cucumber") CUCUMBER("Cucumber", VEGETABLE),
    @SerialName("tomato") TOMATO("Tomato", VEGETABLE),
    @SerialName("carrot") CARROT("Carrot", VEGETABLE),
    @SerialName("pepper") PEPPER("Bell pepper", VEGETABLE),
    @SerialName("mushroom") MUSHROOM("Mushrooms", VEGETABLE),
    @SerialName("spinach") SPINACH("Spinach", VEGETABLE),
    @SerialName("pear") PEAR("Pear", FRUIT),
    @SerialName("oatmeal") OATMEAL("Porridge", CEREAL),
    @SerialName("overnight_oats") OVERNIGHT_OATS("Overnight oats", CEREAL),
    @SerialName("granola") GRANOLA("Granola", CEREAL),
    @SerialName("muesli") MUESLI("Muesli", CEREAL),
    @SerialName("cornflakes") CORNFLAKES("Cornflakes", CEREAL),
    @SerialName("oats") OATS("Rolled oats", CEREAL),
    @SerialName("skyr") SKYR("Skyr", YOGURT),
    @SerialName("quark") QUARK("Quark", YOGURT),
    @SerialName("cottage_cheese") COTTAGE_CHEESE("Cottage cheese", CHEESE),
    @SerialName("greek_yogurt") GREEK_YOGURT("Greek yogurt", YOGURT),
    @SerialName("roll") ROLL("Brötchen", BREAD),
    @SerialName("pretzel") PRETZEL("Brezel", BREAD),
    @SerialName("toast") TOAST("Toast", BREAD),
    @SerialName("whole_grain") WHOLE_GRAIN("Wholegrain bread", BREAD),
    @SerialName("bagel") BAGEL("Bagel", BREAD),
    @SerialName("wrap") WRAP("Wrap", BREAD),
    @SerialName("croissant") CROISSANT("Croissant", PASTRY),
    @SerialName("bolognese") BOLOGNESE("Bolognese", PASTA),
    @SerialName("carbonara") CARBONARA("Carbonara", PASTA),
    @SerialName("pesto_pasta") PESTO_PASTA("Pesto pasta", PASTA),
    @SerialName("lasagna") LASAGNA("Lasagne", PASTA),
    @SerialName("tortellini") TORTELLINI("Tortellini", PASTA),
    @SerialName("mac_cheese") MAC_CHEESE("Mac and cheese", PASTA),
    @SerialName("espresso") ESPRESSO("Espresso", COFFEE),
    @SerialName("cappuccino") CAPPUCCINO("Cappuccino", COFFEE),
    @SerialName("latte") LATTE("Latte", COFFEE),
    @SerialName("matcha") MATCHA("Matcha", COFFEE),
    @SerialName("tea") TEA("Tea", COFFEE),
    @SerialName("almonds") ALMONDS("Almonds", NUTS),
    @SerialName("cashews") CASHEWS("Cashews", NUTS),
    @SerialName("walnuts") WALNUTS("Walnuts", NUTS),
    @SerialName("peanut_butter") PEANUT_BUTTER("Peanut butter", SPREAD),
    @SerialName("shake_chocolate") SHAKE_CHOCOLATE("Chocolate shake", SHAKE),
    @SerialName("shake_vanilla") SHAKE_VANILLA("Vanilla shake", SHAKE),
    @SerialName("shake_strawberry") SHAKE_STRAWBERRY("Strawberry shake", SHAKE),
    @SerialName("shake_banana") SHAKE_BANANA("Banana shake", SHAKE),
    @SerialName("shake_pistachio") SHAKE_PISTACHIO("Pistachio shake", SHAKE),
    @SerialName("bar_chocolate") BAR_CHOCOLATE("Chocolate bar", BAR),
    @SerialName("bar_cookie") BAR_COOKIE("Cookies & cream bar", BAR),
    @SerialName("bar_caramel") BAR_CARAMEL("Caramel bar", BAR),
    @SerialName("bar_peanut") BAR_PEANUT("Peanut bar", BAR),
    @SerialName("almond_butter") ALMOND_BUTTER("Almond butter", SPREAD),
    @SerialName("chicken_rice") CHICKEN_RICE("Chicken rice bowl", MEAL),
    @SerialName("beef_rice") BEEF_RICE("Beef rice bowl", MEAL),
    @SerialName("salmon_rice") SALMON_RICE("Salmon rice bowl", MEAL),
    @SerialName("veggie_rice") VEGGIE_RICE("Vegetable rice bowl", MEAL),
    @SerialName("doener") DOENER("Döner", BURGER),
    @SerialName("leberkaese") LEBERKAESE("Leberkässemmel", MEAL),
    @SerialName("currywurst") CURRYWURST("Currywurst", SAUSAGE),
    @SerialName("weisswurst") WEISSWURST("Weißwurst", SAUSAGE),
    @SerialName("potato_salad") POTATO_SALAD("Kartoffelsalat", SALAD),
    @SerialName("fries") FRIES("Fries", POTATO),
    @SerialName("strawberry") STRAWBERRY("Strawberries", BERRIES),
    @SerialName("blueberry") BLUEBERRY("Blueberries", BERRIES),
    @SerialName("raspberry") RASPBERRY("Raspberries", BERRIES),
    @SerialName("peanuts") PEANUTS("Peanuts", NUTS),
    @SerialName("mozzarella") MOZZARELLA("Mozzarella", CHEESE),
    @SerialName("feta") FETA("Feta", CHEESE),
    @SerialName("parmesan") PARMESAN("Parmesan", CHEESE),
    @SerialName("gouda") GOUDA("Gouda", CHEESE),
    @SerialName("chickpeas") CHICKPEAS("Chickpeas", BEANS),
    @SerialName("lentils") LENTILS("Lentils", BEANS),
    @SerialName("sweet_potato") SWEET_POTATO("Sweet potato", POTATO),
    @SerialName("hummus") HUMMUS("Hummus", BEANS),
}

/** The name an icon has in the file, the asset and the picture's file: "milk", "ice_cream". */
val FoodIcon.key: String get() = FoodIcon.serializer().descriptor.getElementName(ordinal)

/** The picture's file in `res/drawable-nodpi`: `food_milk.webp`. */
val FoodIcon.fileName: String get() = "food_$key.webp"

private val ICON_NAMES: Map<String, FoodIcon> = FoodIcon.entries.associateBy { it.key }

/** The icon of a name in a file or the asset, or none for a name this build does not know. */
fun foodIconNamed(name: String?): FoodIcon? = name?.let { ICON_NAMES[it.trim()] }

/**
 * An icon in the file, or none. A name this build does not know (written by a newer one) is read as none, so one food
 * never makes the whole file unreadable.
 */
object FoodIconOrNone : KSerializer<FoodIcon?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("io.github.alexanderop.eisen.FoodIconOrNone", PrimitiveKind.STRING).nullable

    override fun serialize(encoder: Encoder, value: FoodIcon?) {
        val name = value?.key
        if (encoder is JsonEncoder) encoder.encodeJsonElement(if (name == null) JsonNull else JsonPrimitive(name)) else encoder.encodeString(name.orEmpty())
    }

    override fun deserialize(decoder: Decoder): FoodIcon? {
        val element = if (decoder is JsonDecoder) decoder.decodeJsonElement() else JsonPrimitive(decoder.decodeString())
        val name = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        return foodIconNamed(name)
    }
}

// Which picture a thing shows

/** The picture of [food]: its own icon, else a guess from its name, else the plate. */
fun iconOf(food: Food): FoodIcon = food.icon ?: guessIcon(food.name, food.brand, food.barcode) ?: FoodIcon.PLATE

/**
 * The picture of an [entry] (of the log or the plate): the icon of its food while the phone knows that food ([food],
 * found by the entry's food id), else a guess from the entry's own name, else the plate. Quick kcal has no food: the
 * plate, unless its name says what it was.
 */
fun iconOfEntry(entry: FoodEntry, food: Food?): FoodIcon = food?.let(::iconOf) ?: guessIcon(entry.name) ?: FoodIcon.PLATE

/** A meal shows the lunch box. */
val MEAL_ICON = FoodIcon.MEAL
