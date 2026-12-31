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
 * The pictures themselves are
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
    @SerialName("andechser_skyr") ANDECHSER_SKYR("Skyr tub"),
    @SerialName("andechser_vanilla") ANDECHSER_VANILLA("Vanilla skyr"),
    @SerialName("andechser_jar") ANDECHSER_JAR("Skyr in a jar"),
    @SerialName("protein_pudding") PROTEIN_PUDDING("Protein pudding"),
    @SerialName("milchreis_zimt") MILCHREIS_ZIMT("Cinnamon rice pudding"),
    @SerialName("ehrmann_chocolate") EHRMANN_CHOCOLATE("Chocolate protein pudding"),
    @SerialName("ehrmann_vanilla") EHRMANN_VANILLA("Vanilla protein pudding"),
    @SerialName("ehrmann_caramel") EHRMANN_CARAMEL("Caramel protein pudding"),
    @SerialName("ehrmann_hazelnut") EHRMANN_HAZELNUT("Hazelnut protein pudding"),
    @SerialName("ehrmann_pistachio") EHRMANN_PISTACHIO("Pistachio protein pudding"),
    @SerialName("ehrmann_white_choc") EHRMANN_WHITE_CHOC("White chocolate pudding"),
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

    // The keys and names of single products stay as they were saved. Labels and pictures carry no brand.
    @SerialName("berchtesgadener_milch") BERCHTESGADENER_MILCH("Lactose-free milk", MILK),
    @SerialName("ruehl_snickerdoodles") RUEHL_SNICKERDOODLES("Protein powder", SHAKE),
    @SerialName("bergader_protein") BERGADER_PROTEIN("Soft protein cheese", CHEESE),
    @SerialName("koelln_basis") KOELLN_BASIS("Porridge mix", CEREAL),
    @SerialName("weihenstephan_milch") WEIHENSTEPHAN_MILCH("Low-fat milk", MILK),
    @SerialName("edeka_beeren") EDEKA_BEEREN("Frozen berries", BERRIES),
    @SerialName("rapunzel_erdnuss") RAPUNZEL_ERDNUSS("Peanut butter jar", SPREAD),
    @SerialName("rewe_mandarinen") REWE_MANDARINEN("Canned mandarins", FRUIT),
    @SerialName("koelln_keks") KOELLN_KEKS("Chocolate cookie muesli", CEREAL),
    @SerialName("oetker_milchcreme") OETKER_MILCHCREME("Chocolate nut dessert", PROTEIN_PUDDING),
    @SerialName("oetker_milchreis") OETKER_MILCHREIS("Protein rice pudding", RICE),
    @SerialName("edeka_stollen") EDEKA_STOLLEN("Stollen", PASTRY),
    @SerialName("maxmilk") MAXMILK("Protein milk", MILK),
    @SerialName("golden_toast_lebkuchen") GOLDEN_TOAST_LEBKUCHEN("Chocolate gingerbread slices", BREAD),
    @SerialName("gustavo_diavola") GUSTAVO_DIAVOLA("Boxed Pizza Diavola", PIZZA),
    @SerialName("stauds_himbeere") STAUDS_HIMBEERE("Raspberry jam", SPREAD),
    @SerialName("alnatura_lebkuchen") ALNATURA_LEBKUCHEN("Gingerbread", COOKIE),
    @SerialName("alnatura_kakao") ALNATURA_KAKAO("Cocoa porridge", CEREAL),
    @SerialName("bergader_mild") BERGADER_MILD("Mild protein cheese", CHEESE),
    @SerialName("zillertal_honigmilch") ZILLERTAL_HONIGMILCH("Honey milk", MILK),
    @SerialName("salakis_light") SALAKIS_LIGHT("Light feta", CHEESE),
    @SerialName("esn_almond") ESN_ALMOND("Salted almond bar", BAR),
    @SerialName("krone_lachs") KRONE_LACHS("Smoked salmon", FISH),
    @SerialName("gustavo_cipolla") GUSTAVO_CIPOLLA("Pizza Tonno e Cipolla", PIZZA),
    @SerialName("esn_cookie") ESN_COOKIE("Cookie cream bar", BAR),
    @SerialName("esn_brownie") ESN_BROWNIE("Brownie bar", BAR),
    @SerialName("koro_cups") KORO_CUPS("Salted peanut cups", CHOCOLATE),
    @SerialName("yfood_coconut") YFOOD_COCONUT("Coconut drink", SHAKE),
    @SerialName("milka_zartherb") MILKA_ZARTHERB("Dark chocolate", CHOCOLATE),
    @SerialName("koelln_schoko") KOELLN_SCHOKO("Chocolate porridge mix", CEREAL),
    @SerialName("toffifee") TOFFIFEE("Hazelnut caramel cups", CHOCOLATE),
    @SerialName("powerx_cookie") POWERX_COOKIE("Protein cookie", COOKIE),
    @SerialName("koro_raspberry") KORO_RASPBERRY("Raspberry chocolate bar", BAR),
    @SerialName("sportness_cups") SPORTNESS_CUPS("Peanut butter cups", CHOCOLATE),
    @SerialName("milka_milkinis") MILKA_MILKINIS("Milk cream sticks", CHOCOLATE),
    @SerialName("milka_knusper") MILKA_KNUSPER("Chocolate figure", CHOCOLATE),
    @SerialName("milka_oreo") MILKA_OREO("Cookie cream chocolate", CHOCOLATE),
    @SerialName("handl_speck") HANDL_SPECK("Smoked bacon", SAUSAGE),
    @SerialName("koro_peanut") KORO_PEANUT("Peanut butter bar", BAR),
    @SerialName("snickers_protein") SNICKERS_PROTEIN("Caramel peanut bar", BAR),
    @SerialName("alnatura_eiweissbrot") ALNATURA_EIWEISSBROT("Protein bread", BREAD),
    @SerialName("zwergenwiese_bete") ZWERGENWIESE_BETE("Beetroot spread", SPREAD),
    @SerialName("body_attack_strawberry") BODY_ATTACK_STRAWBERRY("Strawberry protein drink", SHAKE),
    @SerialName("ben_jerrys_peanut") BEN_JERRYS_PEANUT("Peanut butter ice cream", ICE_CREAM),
    @SerialName("augustiner_hell") AUGUSTINER_HELL("Alcohol-free beer", BEER),
    @SerialName("ironmaxx_creme") IRONMAXX_CREME("Chocolate protein cream", SPREAD),
    @SerialName("ofenfrische_diavolo") OFENFRISCHE_DIAVOLO("Thick-crust Pizza Diavolo", PIZZA),
    @SerialName("skyr_cheese") SKYR_CHEESE("Skyr cheese", CHEESE),
    @SerialName("oreo_double") OREO_DOUBLE("Cream sandwich cookies", COOKIE),
    @SerialName("enerbio_cashew") ENERBIO_CASHEW("Cashew oat bar", BAR),
    @SerialName("rapunzel_mandel") RAPUNZEL_MANDEL("Roasted almond butter", SPREAD),
    @SerialName("ruehl_crispies") RUEHL_CRISPIES("Protein crispies", CEREAL),
    @SerialName("bohlsener_vanillekipferl") BOHLSENER_VANILLEKIPFERL("Vanilla crescents", COOKIE),
    @SerialName("followfood_kurbis") FOLLOWFOOD_KURBIS("Pumpkin cubes", VEGETABLE),
    @SerialName("dmbio_mandel_tonka") DMBIO_MANDEL_TONKA("Almond tonka spread", SPREAD),
    @SerialName("alnatura_ahornsirup") ALNATURA_AHORNSIRUP("Maple syrup", SAUCE),
    @SerialName("kathi_butterplatzchen") KATHI_BUTTERPLATZCHEN("Butter cookie mix", COOKIE),
    @SerialName("oetker_haselnuss") OETKER_HASELNUSS("Hazelnut protein shake", SHAKE),
    @SerialName("yfood_pistachio") YFOOD_PISTACHIO("Pistachio meal drink", SHAKE),
    @SerialName("bens_original_langkorn") BENS_ORIGINAL_LANGKORN("Long-grain rice pouch", RICE),
    @SerialName("raw_potatoes") RAW_POTATOES("Raw potatoes", POTATO),
    @SerialName("raw_egg") RAW_EGG("Raw whole egg", EGG),
    @SerialName("allos_mandeldrink") ALLOS_MANDELDRINK("Unsweetened almond drink", MILK),
    @SerialName("alnatura_olivenoel") ALNATURA_OLIVENOEL("Extra virgin olive oil bottle", OIL),
    @SerialName("ironmaxx_cookie_bar") IRONMAXX_COOKIE_BAR("Cookies & cream protein bar", BAR),
    @SerialName("aldi_protein_bites") ALDI_PROTEIN_BITES("Hazelnut cocoa protein bites", CHOCOLATE),
    @SerialName("sauerkraut") SAUERKRAUT("Sauerkraut", VEGETABLE),
    @SerialName("sportness_fruit_gums") SPORTNESS_FRUIT_GUMS("Protein fruit gummies", FRUIT),
    @SerialName("olive_oil") OLIVE_OIL("Olive oil", OIL),
    @SerialName("ferrero_kuesschen") FERRERO_KUESSCHEN("Hazelnut chocolate pralines", CHOCOLATE),
    @SerialName("iglo_spaetzle") IGLO_SPAETZLE("Chicken spätzle skillet", MEAL),
    @SerialName("mandarin") MANDARIN("Mandarin", FRUIT),
    @SerialName("nutriluv_sour_gummies") NUTRILUV_SOUR_GUMMIES("Sour fruit gummies", FRUIT),
    @SerialName("kupfer_nuernberger") KUPFER_NUERNBERGER("Nürnberger Rostbratwürste", SAUSAGE),
    @SerialName("barebells_lemon_cheesecake") BAREBELLS_LEMON_CHEESECAKE("Lemon cheesecake protein bar", BAR),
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

/** Resolve on read so old diary entries benefit from new matches without a scan or a save migration.
 * Plain foods already come from the installed catalog. Older own foods only stored an icon when picked.
 * An imported picture can still tell us a category or a translated label absent from the saved name.
 */
internal fun resolvedPicture(food: Food): ProductPicture {
    val saved = food.icon
    if (saved != null && (food.pictureOrigin == PictureOrigin.CHOSEN || food.source != FoodSource.SCANNED)) {
        return ProductPicture(saved, food.pictureOrigin)
    }
    packageIcon(food.name, food.brand, food.barcode)?.let { return ProductPicture(it, PictureOrigin.PRODUCT) }
    val category = saved.takeIf { food.pictureOrigin == PictureOrigin.CATEGORY }
    labelIcon(food.name, category)?.let { return ProductPicture(it, PictureOrigin.LABEL) }
    if (saved != null && food.pictureOrigin != null && saved != FoodIcon.PLATE) {
        return ProductPicture(saved, food.pictureOrigin)
    }
    guessCategory(food.name)?.let { return ProductPicture(it, null) }
    return ProductPicture(saved ?: FoodIcon.PLATE, null)
}

fun iconOf(food: Food): FoodIcon = resolvedPicture(food).icon

/**
 * The picture of an [entry] (of the log or the plate): the icon of its food while the phone knows that food ([food],
 * found by the entry's food id), else a guess from the entry's own name, else the plate. Quick kcal has no food: the
 * plate, unless its name says what it was.
 */
fun iconOfEntry(entry: FoodEntry, food: Food?): FoodIcon = food?.let(::iconOf) ?: guessIcon(entry.name) ?: FoodIcon.PLATE

/** A meal shows the lunch box. */
val MEAL_ICON = FoodIcon.MEAL
