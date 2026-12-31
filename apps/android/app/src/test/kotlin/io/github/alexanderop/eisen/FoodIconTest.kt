package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.PictureOrigin
import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.SearchAnswer
import io.github.alexanderop.eisen.feature.food.fileName
import io.github.alexanderop.eisen.feature.food.matchingPictures
import io.github.alexanderop.eisen.feature.food.guessIcon
import io.github.alexanderop.eisen.feature.food.iconOf
import io.github.alexanderop.eisen.feature.food.iconOfCategories
import io.github.alexanderop.eisen.feature.food.iconOfEntry
import io.github.alexanderop.eisen.feature.food.iconOfHit
import io.github.alexanderop.eisen.feature.food.key
import io.github.alexanderop.eisen.feature.food.parsePlainFoods
import io.github.alexanderop.eisen.feature.food.productAnswer
import io.github.alexanderop.eisen.feature.food.quickEntry
import io.github.alexanderop.eisen.feature.food.searchAnswer
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The picture of a food: the guess from its name (English and German, and the traps of German words), Open Food Facts'
 * categories against real answers saved in `src/test/resources/off` (fetched on 2026-11-27 with the app's `fields=`,
 * Edeka and Gut & Günstig products), the order of the three sources, the file, the plain foods' asset, and that the enum,
 * the pictures and the script that cut them agree.
 */
class FoodIconTest {
    private fun saved(path: String): String = File("src/test/resources/off/$path").readText()

    private fun guesses(vararg cases: Pair<String, FoodIcon?>) {
        for ((name, icon) in cases) assertEquals("\"$name\"", icon, guessIcon(name))
    }

    // The guess from the name

    @Test fun `English names say what they are`() = guesses(
        "Milk" to FoodIcon.MILK,
        "Banana" to FoodIcon.BANANA,
        "Chicken breast, grilled" to FoodIcon.CHICKEN_BREAST,
        "Rice, white, cooked" to FoodIcon.RICE,
        "Oats, rolled" to FoodIcon.OATS,
        "Whey protein powder" to FoodIcon.SHAKE,
        "Protein bar" to FoodIcon.BAR,
        "Blueberries" to FoodIcon.BLUEBERRY,
        "Broccoli, cooked" to FoodIcon.BROCCOLI,
        "Salmon fillet" to FoodIcon.SALMON,
        "Kidney beans" to FoodIcon.BEANS,
        "Potato chips" to FoodIcon.CHIPS,
        "Orange juice" to FoodIcon.JUICE,
        "Coffee, black" to FoodIcon.COFFEE,
        "Pizza, cheese" to FoodIcon.PIZZA,
        "Ice cream, vanilla" to FoodIcon.ICE_CREAM,
        "Sparkling water" to FoodIcon.WATER,
        "Eggs" to FoodIcon.EGG,
    )

    @Test fun `German names say what they are`() = guesses(
        "Milch" to FoodIcon.MILK,
        "H-Vollmilch 3,5%" to FoodIcon.MILK,
        "Joghurt mild" to FoodIcon.YOGURT,
        "Skyr Natur" to FoodIcon.SKYR,
        "Magerquark" to FoodIcon.QUARK,
        "Bergkäse" to FoodIcon.CHEESE,
        "Ei" to FoodIcon.EGG,
        "Eier Freiland" to FoodIcon.EGG,
        "Hähnchenbrustfilet" to FoodIcon.CHICKEN_BREAST,
        "Putenbrust" to FoodIcon.TURKEY,
        "Rinderhack" to FoodIcon.GROUND_BEEF,
        "Schweineschnitzel" to FoodIcon.SCHNITZEL,
        "Leberwurst" to FoodIcon.SAUSAGE,
        "Kochschinken" to FoodIcon.SAUSAGE,
        "Salami" to FoodIcon.SAUSAGE,
        "Lachsfilet" to FoodIcon.SALMON,
        "Thunfisch" to FoodIcon.TUNA,
        "Vollkornbrot" to FoodIcon.WHOLE_GRAIN,
        "Weizenbrötchen" to FoodIcon.ROLL,
        "Toast" to FoodIcon.TOAST,
        "Reis" to FoodIcon.RICE,
        "Basmatireis" to FoodIcon.RICE,
        "Bandnudeln" to FoodIcon.PASTA,
        "Pasta" to FoodIcon.PASTA,
        "Haferflocken" to FoodIcon.OATS,
        "Früchtemüsli" to FoodIcon.MUESLI,
        "Kartoffeln" to FoodIcon.POTATO,
        "Apfel" to FoodIcon.APPLE,
        "Obst" to FoodIcon.FRUIT,
        "Himbeeren" to FoodIcon.RASPBERRY,
        "Beeren" to FoodIcon.BERRIES,
        "Beerenmix" to FoodIcon.BERRIES,
        "Beer" to FoodIcon.BEER,
        "Barebells" to FoodIcon.BAR,
        "Barebells Milkshake" to FoodIcon.SHAKE,
        "Shake mit Milch" to FoodIcon.SHAKE,
        "Shakemandel" to FoodIcon.SHAKE,
        "Rühl’s Protein Crispies" to FoodIcon.CEREAL,
        "Haferporridge" to FoodIcon.OATMEAL,
        "Peanut butter cups" to FoodIcon.CHOCOLATE,
        "Gemüse" to FoodIcon.VEGETABLE,
        "Brokkoli" to FoodIcon.BROCCOLI,
        "Salat" to FoodIcon.SALAD,
        "Kidney Bohnen" to FoodIcon.BEANS,
        "Rote Linsen" to FoodIcon.LENTILS,
        "Haselnüsse" to FoodIcon.NUTS,
        "Mandeln" to FoodIcon.ALMONDS,
        "Erdnüsse geröstet" to FoodIcon.PEANUTS,
        "Zartbitterschokolade" to FoodIcon.CHOCOLATE,
        "Eis" to FoodIcon.ICE_CREAM,
        "Kartoffelchips" to FoodIcon.CHIPS,
        "Orangensaft" to FoodIcon.JUICE,
        "Mineralwasser" to FoodIcon.WATER,
        "Kaffee" to FoodIcon.COFFEE,
        "Pils" to FoodIcon.BEER,
        "Weißbier" to FoodIcon.BEER,
        "Whey Protein" to FoodIcon.SHAKE,
        "Protein" to FoodIcon.SHAKE,
        "Eiweißpulver Vanille" to FoodIcon.SHAKE_VANILLA,
        "Müsliriegel" to FoodIcon.BAR,
        "Erdbeer Konfitüre" to FoodIcon.SPREAD,
        "Tomatensuppe" to FoodIcon.SOUP,
    )

    @Test fun `a word matches only as a word or the start of one, never inside another`() = guesses(
        // "Reis" is not in "Preis", "Eis" not in "Reis" or "Eiweiß", "Ei" not in "Eis".
        "Preis" to null,
        "Reis" to FoodIcon.RICE,
        "Eiweiß" to FoodIcon.SHAKE,
        "Eiweißbrot" to FoodIcon.BREAD,
        "Milchreis" to FoodIcon.RICE,
        "Vanilleeis" to FoodIcon.ICE_CREAM,
        "Wassereis" to FoodIcon.ICE_CREAM,
        "Barilla Spaghetti" to FoodIcon.PASTA,
        "Saftige Hähnchenbrust" to FoodIcon.CHICKEN_BREAST,
        "Schweine Filet" to FoodIcon.MEAT,
        "Eggplant" to FoodIcon.VEGETABLE,
        "Hamburger" to FoodIcon.BURGER,
    )

    @Test fun `case and accents do not matter`() = guesses(
        "KÄSE" to FoodIcon.CHEESE,
        "Kase" to FoodIcon.CHEESE,
        "Kaese" to FoodIcon.CHEESE,
        "Muesli" to FoodIcon.MUESLI,
        "Hähnchen" to FoodIcon.POULTRY,
        "Haehnchen" to FoodIcon.POULTRY,
        "Brötchen" to FoodIcon.ROLL,
    )

    @Test fun `of several words the strongest wins, then the head of the name`() = guesses(
        // A whole compound or phrase that would read wrong by its parts.
        "Erdnussbutter" to FoodIcon.PEANUT_BUTTER,
        "Peanut butter" to FoodIcon.PEANUT_BUTTER,
        "Hafermilch" to FoodIcon.MILK,
        "Oat drink" to FoodIcon.MILK,
        "Wassermelone" to FoodIcon.WATERMELON,
        "Eistee Pfirsich" to FoodIcon.SODA,
        // A dish beats what it holds, a product its flavour, an animal its cut.
        "Pizza Salami" to FoodIcon.PIZZA_SALAMI,
        "Mini Pizza Salami" to FoodIcon.PIZZA_SALAMI,
        "Proteinriegel" to FoodIcon.BAR,
        "Joghurt Erdbeere" to FoodIcon.YOGURT,
        "Schoko Müsli" to FoodIcon.MUESLI,
        "Hähnchen Schnitzel" to FoodIcon.SCHNITZEL,
        "Protein Pudding" to FoodIcon.YOGURT,
        // Of the same kind the last one, the head: in a compound and in English.
        "Vollmilchschokolade" to FoodIcon.CHOCOLATE,
        "Milk chocolate" to FoodIcon.CHOCOLATE,
        "Chocolate milk" to FoodIcon.MILK,
        "Apfelsaft" to FoodIcon.JUICE,
        "Butterkeks" to FoodIcon.COOKIE,
        "Erdnussflips" to FoodIcon.CHIPS,
        // What comes after a comma or a "mit", "im", "with" says how, not what.
        "Thunfisch Filets im eigenen Saft" to FoodIcon.TUNA,
        "Greek yogurt, plain, whole milk" to FoodIcon.GREEK_YOGURT,
        "Spaghetti mit Tomatensauce" to FoodIcon.PASTA,
    )

    @Test fun `a bar or a shake beats the flavour it is named for, wherever the flavour stands`() = guesses(
        "DESIGNER PROTEIN BAR Peanut Butter Pretzel" to FoodIcon.BAR_PEANUT,
        "Protein Bar Nougat Creme" to FoodIcon.BAR,
        "Erdnussbutter Proteinriegel" to FoodIcon.BAR_PEANUT,
        "Erdnussbutter Riegel" to FoodIcon.BAR_PEANUT,
        "Riegel Erdnussbutter" to FoodIcon.BAR_PEANUT,
        "Whey Peanut Butter" to FoodIcon.SHAKE,
        "Proteinpulver Schokocreme" to FoodIcon.SHAKE,
        "Eiweißpulver Eiskaffee" to FoodIcon.SHAKE,
    )

    @Test fun `the cinnamon rice cup needs the right dessert and flavour`() = guesses(
        "Dr. Oetker High Protein Milchreis Zimt" to FoodIcon.MILCHREIS_ZIMT,
        "High Protein Rice Pudding Cinnamon" to FoodIcon.MILCHREIS_ZIMT,
        "Dr. Oetker Zimt-Milchreis" to FoodIcon.MILCHREIS_ZIMT,
        "Dr. Oetker Milchreis Vanille" to FoodIcon.RICE,
        "Zimt Milchreis" to FoodIcon.RICE,
    )

    @Test fun `the Schoko cup is specific to chocolate protein pudding`() = guesses(
        "Dr. Oetker High Protein Pudding Schoko 400 g" to FoodIcon.PROTEIN_PUDDING,
        "High Proteinpudding Schokolade" to FoodIcon.PROTEIN_PUDDING,
        "High Protein Schokopudding" to FoodIcon.PROTEIN_PUDDING,
        "Chocolate protein pudding" to FoodIcon.PROTEIN_PUDDING,
        "High Protein Pudding Vanille" to FoodIcon.YOGURT,
        "Schokopudding" to FoodIcon.YOGURT,
        "High Protein Shake Schoko" to FoodIcon.SHAKE_CHOCOLATE,
    )

    @Test fun `Ehrmann pudding flavours work in German and English without changing other products`() = guesses(
        "Ehrmann High Protein Pudding Schoko" to FoodIcon.EHRMANN_CHOCOLATE,
        "Ehrmann High Protein Pudding Schoko mit Vanillesoße" to FoodIcon.EHRMANN_CHOCOLATE,
        "Ehrmann High Protein Shake mit Schokopudding" to FoodIcon.SHAKE,
        "Ehrmann High Protein Chocolate Pudding" to FoodIcon.EHRMANN_CHOCOLATE,
        "Ehrmann High Protein Vanillepudding" to FoodIcon.EHRMANN_VANILLA,
        "Ehrmann High Protein Pudding, Vanilla" to FoodIcon.EHRMANN_VANILLA,
        "Ehrmann High Protein Pudding Karamell" to FoodIcon.EHRMANN_CARAMEL,
        "Ehrmann High Protein Caramel Style Pudding" to FoodIcon.EHRMANN_CARAMEL,
        "Ehrmann High Protein Pudding Milky Haselnuss" to FoodIcon.EHRMANN_HAZELNUT,
        "Ehrmann High Protein Hazelnut Pudding" to FoodIcon.EHRMANN_HAZELNUT,
        "EHRMANN Proteinpudding Pistazie" to FoodIcon.EHRMANN_PISTACHIO,
        "Ehrmann High Protein Pudding Pistachio Style" to FoodIcon.EHRMANN_PISTACHIO,
        "Ehrmann High Protein Pudding Weiße Schokolade" to FoodIcon.EHRMANN_WHITE_CHOC,
        "Ehrmann High Protein White-Choc Style Pudding" to FoodIcon.EHRMANN_WHITE_CHOC,
        "Ehrmann High Protein Pudding" to FoodIcon.YOGURT,
        "Ehrmann High Protein Shake Schoko" to FoodIcon.SHAKE_CHOCOLATE,
        "Dr. Oetker High Protein Pudding Schoko" to FoodIcon.PROTEIN_PUDDING,
    )

    @Test fun `a cup barcode works without a flavour and a separate brand works without a known barcode`() {
        val cups = mapOf(
            "4002971243703" to FoodIcon.EHRMANN_CHOCOLATE,
            "4002971243802" to FoodIcon.EHRMANN_VANILLA,
            "4002971243901" to FoodIcon.EHRMANN_CARAMEL,
            "4002971244403" to FoodIcon.EHRMANN_HAZELNUT,
            "4002971280906" to FoodIcon.EHRMANN_PISTACHIO,
            "4002971275902" to FoodIcon.EHRMANN_WHITE_CHOC,
        )
        val body = """{"product":{"product_name":"High Protein Pudding","categories_tags":["en:dairy-desserts"],"nutriments":{"energy-kcal_100g":76}}}"""
        for ((code, picture) in cups) {
            val food = (productAnswer(code, 200, body) as ProductAnswer.Found).food
            assertEquals(code, picture, iconOf(food))
            assertEquals(picture, iconOf(food.copy(icon = null)))
            assertEquals(FoodIcon.YOGURT, iconOf(food.copy(icon = FoodIcon.YOGURT, pictureOrigin = PictureOrigin.CHOSEN)))
        }
        val search = """{"hits":[{"code":"4056489000006","brands":["xx:ehrmann"],"product_name":"High Protein Pudding Schoko","categories":["en:dairy-desserts"]}]}"""
        val hit = (searchAnswer(200, search) as SearchAnswer.Found).hits.single()
        assertEquals(FoodIcon.EHRMANN_CHOCOLATE, iconOfHit(hit))
        assertEquals(FoodIcon.EHRMANN_VANILLA, iconOf(skyr.copy(brand = "Ehrmann", name = "High Protein Pudding Vanilla")))
    }

    @Test fun `Andechser tubs and returnable glass are distinct from other skyr and yogurt`() = guesses(
        "Andechs Skyr" to FoodIcon.ANDECHSER_SKYR,
        "Andechser Natur Bio-Skyr Natur fettfrei 400g" to FoodIcon.ANDECHSER_SKYR,
        "ANDECHSER BioSkyr Vanille 400 g" to FoodIcon.ANDECHSER_VANILLA,
        "Andechser Skyr Natur 500 g" to FoodIcon.ANDECHSER_JAR,
        "Andechser Natur Bio-Skyr im Pfandglas" to FoodIcon.ANDECHSER_JAR,
        "Skyr Natur 500 g" to FoodIcon.SKYR,
        "Andechser Natur Joghurt Vanille" to FoodIcon.YOGURT,
    )

    @Test fun `pizza toppings work across brands languages and word order`() {
        val toppings = mapOf(
            FoodIcon.PIZZA_MARGHERITA to listOf("Margherita", "Margarita", "Mozzarella"),
            FoodIcon.PIZZA_SALAMI to listOf("Salami", "Salame"),
            FoodIcon.PIZZA_PROSCIUTTO to listOf("Prosciutto e Funghi", "Schinken", "Ham & Mushroom"),
            FoodIcon.PIZZA_TONNO to listOf("Tonno e Cipolla", "Thunfisch", "Tunfisch", "Tuna", "Toonfish"),
            FoodIcon.PIZZA_SPINACI to listOf("Spinaci e Ricotta", "Spinat", "Spinach"),
            FoodIcon.PIZZA_DIAVOLA to listOf("Diavolo", "Diavola", "Salame Piccante", "Spicy Pepperoni"),
            FoodIcon.PIZZA_FORMAGGI to listOf("Quattro Formaggi", "Vier Käse", "4-Kaese", "Four Cheese"),
            FoodIcon.PIZZA_SPECIALE to listOf("Speziale", "Speciale", "Salami & Schinken"),
            FoodIcon.PIZZA_PEPPERONI to listOf("New York Style", "Pepperoni", "Peperoni Salami"),
            FoodIcon.PIZZA_VEGGIE to listOf("Tricolore", "Veggie", "Vegetariana", "Gemüse"),
            FoodIcon.PIZZA_HAWAII to listOf("Hawaii", "Schinken-Ananas", "Ham & Pineapple"),
            FoodIcon.PIZZA_FUNGHI to listOf("Funghi", "Champignons", "Mushrooms"),
        )
        for ((icon, names) in toppings) for (name in names) {
            guesses("Pizza $name" to icon, "$name-PIZZA" to icon, "Mini Pizza mit $name" to icon, "Pizza, $name" to icon)
        }
        guesses(
            "Thunfischpizza" to FoodIcon.PIZZA_TONNO,
            "PizzaDiavolo" to FoodIcon.PIZZA_DIAVOLA,
            "Tiefkühlpizza Salami" to FoodIcon.PIZZA_SALAMI,
            "Pizza ohne Salami" to FoodIcon.PIZZA,
            "Pizza Surprise" to FoodIcon.PIZZA,
            "Pizzamehl" to FoodIcon.BREAD,
            "Thunfisch im eigenen Saft" to FoodIcon.TUNA,
            "Salami" to FoodIcon.SAUSAGE,
            "Diavolo" to null,
        )
    }

    @Test fun `barcodes and separate brand fields identify packaged foods even with broad categories`() {
        val codes = mapOf(
            "4023600017236" to FoodIcon.MILCHREIS_ZIMT,
            "4104060030772" to FoodIcon.ANDECHSER_SKYR,
            "4104060030789" to FoodIcon.ANDECHSER_VANILLA,
            "4104060031196" to FoodIcon.ANDECHSER_JAR,
            "4104060032196" to FoodIcon.ANDECHSER_JAR,
            "4260414150449" to FoodIcon.PIZZA_MARGHERITA,
            "4260414150470" to FoodIcon.PIZZA_SALAMI,
            "4260414150456" to FoodIcon.PIZZA_PROSCIUTTO,
            "4260414150487" to FoodIcon.GUSTAVO_CIPOLLA,
            "4260414150500" to FoodIcon.PIZZA_SPINACI,
            "4260414151422" to FoodIcon.PIZZA_DIAVOLA,
            "4260414150531" to FoodIcon.PIZZA_FORMAGGI,
            "4260414153099" to FoodIcon.PIZZA_SPECIALE,
            "4260414153068" to FoodIcon.PIZZA_PEPPERONI,
        )
        val body = """{"product":{"product_name":"Product","categories_tags":["en:frozen-pizzas"],"nutriments":{"energy-kcal_100g":100}}}"""
        val tonno = productAnswer("4311501078471", 200, body.replace("Product", "Tonno")) as ProductAnswer.Found
        assertEquals(FoodIcon.PIZZA_TONNO, tonno.food.icon)
        for ((code, picture) in codes) {
            val food = (productAnswer(code, 200, body) as ProductAnswer.Found).food
            assertEquals(code, picture, iconOf(food))
            assertEquals(code, FoodIcon.PLATE, iconOf(food.copy(icon = FoodIcon.PLATE, pictureOrigin = PictureOrigin.CHOSEN)))
        }
        val result = """{"hits":[
            {"code":"4056489000006","brands":["xx:andechser-natur"],"product_name":"Bio Skyr Vanille","categories":["en:skyrs"]},
            {"code":"4311501078471","product_name":"Pizza Tricolore","categories":["en:frozen-pizzas"]}
        ]}"""
        val hits = (searchAnswer(200, result) as SearchAnswer.Found).hits
        assertEquals(listOf(FoodIcon.ANDECHSER_VANILLA, FoodIcon.PIZZA_VEGGIE), hits.map(::iconOfHit))
    }

    @Test fun `the Schoko cup wins over broad import categories but a chosen picture still wins`() {
        val fields = """"code":"4056489000006","product_name":"High Protein Pudding Schoko","categories_tags":["en:dairy-desserts"]"""
        val hit = (searchAnswer(200, """{"hits":[{$fields}]}""") as SearchAnswer.Found).hits.single()
        assertEquals(FoodIcon.PROTEIN_PUDDING, iconOfHit(hit))
        val body = """{"product":{$fields,"nutriments":{"energy-kcal_100g":80}}}"""
        val food = (productAnswer(hit.barcode, 200, body) as ProductAnswer.Found).food
        assertEquals(FoodIcon.PROTEIN_PUDDING, iconOf(food))
        assertEquals(FoodIcon.YOGURT, iconOf(food.copy(icon = FoodIcon.YOGURT, pictureOrigin = PictureOrigin.CHOSEN)))
    }

    @Test fun `a name that says nothing gives no guess`() = guesses(
        "" to null,
        "   " to null,
        "Quick kcal" to null,
        "Lunch at Anna's" to null,
        "4056489000006" to null,
    )

    // Open Food Facts' categories

    private fun found(barcode: String): Food = (productAnswer(barcode, 200, saved("product/$barcode.json")) as ProductAnswer.Found).food

    @Test fun `a product read gets the picture of its most specific category with one, from real answers`() {
        val expected = mapOf(
            "4311501065525" to FoodIcon.MILK, // Edeka Milch: …, milks, whole-milks, de:Molkereiprodukte
            "4311501384268" to FoodIcon.YOGURT, // Gut & Günstig Joghurt
            "4311501457023" to FoodIcon.SPREAD, // Erdbeer Konfitüre: fruit-based-foods, …, jams, strawberry-jams
            "4311596436040" to FoodIcon.SODA, // Gut & Günstig Cola: …, colas, sweetened-beverages
            "4311501705483" to FoodIcon.SALMON, // Lachs
            "4311501634295" to FoodIcon.MUESLI, // Schoko Müsli: …, chocolate-cereals, mueslis, mueslis-with-chocolate
            "4311501078471" to FoodIcon.PIZZA_SPECIALE, // Pizza Speziale: frozen-foods, meals, …, frozen-pizzas
            "4311596421640" to FoodIcon.CHIPS, // Chips Paprika
            "4313249419653" to FoodIcon.GROUND_BEEF, // Hackfleisch Gemischt
            "4311501133262" to FoodIcon.BAR, // Müsliriegel Schokolade: …, bars, cereal-bars, chocolate-cereal-bars
            "4311501099278" to FoodIcon.SPREAD, // Nuss Nougat Creme
            // The dish name beats the salmon tag.
            "4311501668252" to FoodIcon.LASAGNA,
        )
        for ((barcode, icon) in expected) assertEquals(barcode, icon, found(barcode).icon)
    }

    @Test fun `a specific name can identify a product even without categories`() {
        // Gut & Günstig Hähnchen Schnitzel has no categories at all.
        val schnitzel = found("4311501714768")
        assertEquals(FoodIcon.SCHNITZEL, schnitzel.icon)
        assertEquals(FoodIcon.SCHNITZEL, iconOf(schnitzel))
        // The answers saved before part E were asked without categories: no icon, the name's guess.
        val nutella = found("3017620422003")
        assertNull(nutella.icon)
        assertEquals(FoodIcon.SPREAD, iconOf(nutella))
    }

    @Test fun `the most specific tag with a picture wins, unknown tags and none say nothing`() {
        val nutella = listOf("en:breakfasts", "en:desserts", "en:spreads", "en:sweet-spreads", "fr:pates-a-tartiner", "en:chocolate-spreads", "en:hazelnut-spreads")
        assertEquals(FoodIcon.SPREAD, iconOfCategories(nutella))
        assertEquals(FoodIcon.BUTTER, iconOfCategories(listOf("en:dairies", "en:spreads", "en:fats", "en:spreadable-fats", "en:milkfat", "en:butters", "de:Butterzubereitung")))
        assertEquals(FoodIcon.MILK, iconOfCategories(listOf("en:beverages", "en:plant-based-milk-alternatives")))
        assertNull(iconOfCategories(listOf("en:beverages", "en:plant-based-foods", "en:snacks", "en:dairies", "de:getränke")))
        assertNull(iconOfCategories(emptyList()))
        // Gut & Günstig Kartoffelknödel: a broad "meals" says less than its name.
        assertNull(iconOfCategories(listOf("en:meals", "en:knodel")))
        assertEquals(FoodIcon.POTATO, guessIcon("Kartoffelknödel"))
    }

    @Test fun `a search hit carries the picture of its categories, also without its calories`() {
        val hits = (searchAnswer(200, saved("search/cola.json"), "de") as SearchAnswer.Found).hits
        val first = hits.first { it.barcode == "41061817" }
        assertNull(first.food)
        assertEquals(FoodIcon.SODA, first.icon)
        assertEquals(FoodIcon.SODA, iconOfHit(first))
        // "Die Limo Limette-Zitrone" has no categories: its name says it.
        val limo = hits.first { it.barcode == "4048517734090" }
        assertNull(limo.icon)
        assertEquals(FoodIcon.SODA, iconOfHit(limo))
    }

    // The order of the three sources

    private val skyr = Food("off:4056489000006", "Skyr Natur", kcal = 60.0, source = FoodSource.SCANNED)

    @Test fun `a manual choice beats the current name match and unknown foods get the plate`() {
        assertEquals(FoodIcon.SKYR, iconOf(skyr))
        assertEquals(FoodIcon.BERRIES, iconOf(skyr.copy(icon = FoodIcon.BERRIES, pictureOrigin = PictureOrigin.CHOSEN)))
        assertEquals(FoodIcon.PLATE, iconOf(skyr.copy(name = "Lunch at Anna's")))
    }

    @Test fun `an entry shows its food's icon while the food exists, else its own name's, quick kcal the plate`() {
        val entry = FoodEntry("e", skyr.id, "Skyr Natur", 450.0, kcal = 270, at = 0, day = "2026-11-27")
        assertEquals(FoodIcon.BERRIES, iconOfEntry(entry, skyr.copy(icon = FoodIcon.BERRIES, pictureOrigin = PictureOrigin.CHOSEN)))
        assertEquals(FoodIcon.SKYR, iconOfEntry(entry, null))
        assertEquals(FoodIcon.PLATE, iconOfEntry(quickEntry(800, null, "", "q", 0, "2026-11-27"), null))
        assertEquals(FoodIcon.PIZZA, iconOfEntry(quickEntry(800, null, "Pizza at Luigi's", "q", 0, "2026-11-27"), null))
    }

    // The file

    @Test fun `a food's icon is saved by its name and read back, and without one it is left out of the file`() {
        val state = freshState(WeightUnit.KG).copy(foods = listOf(skyr.copy(icon = FoodIcon.ICE_CREAM), skyr.copy(id = "own:1", source = FoodSource.OWN)))
        val text = encodeState(state)
        val foods = StateJson.parseToJsonElement(text).jsonObject.getValue("foods").toString()
        assertTrue(foods, foods.contains("\"icon\":\"ice_cream\""))
        assertEquals(1, Regex("\"icon\"").findAll(foods).count())
        assertEquals(Loaded.Ok(state), loadState(text))
    }

    @Test fun `an icon a newer build wrote is read as none, and the file still loads`() {
        val text = encodeState(freshState(WeightUnit.KG).copy(foods = listOf(skyr))).replace("\"source\":\"scanned\"", "\"source\":\"scanned\",\"icon\":\"dragonfruit\"")
        assertTrue(text.contains("dragonfruit"))
        val loaded = loadState(text) as Loaded.Ok
        assertEquals(listOf(skyr), loaded.state.foods)
        val chosen = encodeState(freshState(WeightUnit.KG).copy(plainIcons = mapOf("fdc:1" to "banana", "fdc:2" to "dragonfruit")))
        assertEquals(mapOf("fdc:1" to "banana"), (loadState(chosen) as Loaded.Ok).state.plainIcons)
    }

    @Test fun `a file of build 25 loads unchanged, its foods have no icon and show their name's`() {
        val text = File("src/test/resources/state/build-25-food.json").readText()
        assertFalse(text.contains("icon"))
        val state = (loadState(text) as Loaded.Ok).state
        assertEquals(listOf(null), state.foods.map { it.icon })
        assertEquals(emptyMap<String, String>(), state.plainIcons)
        assertEquals(FoodIcon.SKYR, iconOf(state.foods.single()))
        // Saved again, it gains only the empty choices of plain foods and the accent it always had, lime.
        val again = StateJson.parseToJsonElement(encodeState(state)).jsonObject
        val before = StateJson.parseToJsonElement(text).jsonObject
        val settings = kotlinx.serialization.json.JsonObject(before.getValue("settings").jsonObject + ("accent" to StateJson.parseToJsonElement("\"lime\"")))
        assertEquals(before + ("settings" to settings) + ("plainIcons" to StateJson.parseToJsonElement("{}")), again)
    }

    // The plain foods

    private val plain = parsePlainFoods(File("src/main/assets/foods/plain.json").readText())

    @Test fun `every plain food of the asset carries its icon, and few end on the plate`() {
        assertEquals(279, plain.size)
        assertEquals(emptyList<String>(), plain.filter { it.icon == null }.map { it.name })
        val plates = plain.filter { it.icon == FoodIcon.PLATE }.map { it.name }
        assertTrue("on the plate: $plates", plates.size <= 5)
        val names = plain.associate { it.name to it.icon }
        assertEquals(FoodIcon.BANANA, names["Banana"])
        assertEquals(FoodIcon.RAW_POTATOES, iconOf(plain.single { it.id == "fdc:170026" }))
        assertEquals(FoodIcon.RAW_EGG, iconOf(plain.single { it.id == "fdc:748967" }))
        assertEquals(FoodIcon.RICE, names["Rice, white, cooked"])
        assertEquals(FoodIcon.CHICKEN_BREAST, names["Chicken breast, grilled"])
        assertEquals(FoodIcon.SHAKE, names["Whey protein powder"])
    }

    @Test fun `a plain food in an asset without icons, or with an unknown one, has none`() {
        val foods = parsePlainFoods("""[{"id":"1","name":"Rice","kcal":130},{"id":"2","name":"Mystery","kcal":100,"icon":"dragonfruit"}]""")
        assertEquals(listOf(null, null), foods.map { it.icon })
        assertEquals(listOf(FoodIcon.RICE, FoodIcon.PLATE), foods.map(::iconOf))
    }

    @Test fun `German barcode names and categories from Edeka products`() {
        // Open Food Facts v2 responses saved in December 2026. Some omit categories or use a shorter default name.
        val expected = mapOf(
            "4311596412006" to FoodIcon.OATS,
            "4311501112250" to FoodIcon.CHICKEN_BREAST,
            "4311501114148" to FoodIcon.QUARK,
            "4311501115367" to FoodIcon.COTTAGE_CHEESE,
            "4311501072912" to FoodIcon.SHAKE_VANILLA,
            "4311501026281" to FoodIcon.TUNA,
            "4311501026311" to FoodIcon.TUNA,
            "4311501653333" to FoodIcon.TUNA,
            "4311596641604" to FoodIcon.BAR_CHOCOLATE,
            "4311596015719" to FoodIcon.SHAKE_VANILLA,
        )
        for ((code, picture) in expected) assertEquals(code, picture, iconOf(found(code)))
        val bar = productAnswer("4311596641604", 200, saved("product/4311596641604.json"), "de") as ProductAnswer.Found
        assertTrue(bar.food.name.startsWith("Active Protein Bar"))
        assertEquals(FoodIcon.BAR_CHOCOLATE, bar.food.icon)
    }

    @Test fun `German shelf names work on scans and search hits without calories`() {
        val examples = listOf(
            Triple("4311596412006", "Haferflocken extra zart", FoodIcon.OATS),
            Triple("4311501112250", "Hähnchenbrustfilets", FoodIcon.CHICKEN_BREAST),
            Triple("4311501114148", "Speisequark Magerstufe 250g", FoodIcon.QUARK),
            Triple("4311501115367", "Körniger Frischkäse 20% Fett i. Tr.", FoodIcon.COTTAGE_CHEESE),
        )
        for ((code, name, icon) in examples) {
            val fields = """"code":"$code","product_name_de":"$name","brands":"GUT&GÜNSTIG""""
            val scan = """{"product":{$fields,"nutriments":{"energy-kcal_100g":100}}}"""
            val food = (productAnswer(code, 200, scan) as ProductAnswer.Found).food
            assertEquals(name, food.name)
            assertEquals(name, icon, iconOf(food))
            val search = """{"hits":[{$fields,"product_name":"Product"}]}"""
            val hit = (searchAnswer(200, search, "de") as SearchAnswer.Found).hits.single()
            assertEquals(name, hit.name)
            assertEquals(name, icon, iconOfHit(hit))
        }
    }

    @Test fun `German meals and flavours keep their own picture`() = guesses(
        "GUT & GÜNSTIG Rührei" to FoodIcon.SCRAMBLED_EGGS,
        "Frische Haehnchenbrustfilets" to FoodIcon.CHICKEN_BREAST,
        "Joghurt griechischer Art" to FoodIcon.GREEK_YOGURT,
        "Hüttenkäse" to FoodIcon.COTTAGE_CHEESE,
        "Hähnchen mit Reis und Gemüse" to FoodIcon.CHICKEN_RICE,
        "Reis mit Rindfleisch" to FoodIcon.BEEF_RICE,
        "Lachs Reis Bowl" to FoodIcon.SALMON_RICE,
        "Gemüsereis" to FoodIcon.VEGGIE_RICE,
        "Nudeln mit Pesto" to FoodIcon.PESTO_PASTA,
        "Protein Drink Erdbeere" to FoodIcon.SHAKE_STRAWBERRY,
        "Whey Banane" to FoodIcon.SHAKE_BANANA,
        "Proteinshake Pistazie" to FoodIcon.SHAKE_PISTACHIO,
        "Eiweißriegel Schoko" to FoodIcon.BAR_CHOCOLATE,
        "Proteinriegel Cookies & Cream" to FoodIcon.BAR_COOKIE,
        "Protein Bar Salted Caramel" to FoodIcon.BAR_CARAMEL,
        "Döner Kebab" to FoodIcon.DOENER,
        "Leberkässemmel" to FoodIcon.LEBERKAESE,
        "Münchner Weißwürste" to FoodIcon.WEISSWURST,
        "Kartoffelsalat" to FoodIcon.POTATO_SALAD,
        "Currywurst" to FoodIcon.CURRYWURST,
        "Chips Paprika" to FoodIcon.CHIPS,
        "Erdbeer Joghurt" to FoodIcon.YOGURT,
        "Pizza Thunfisch" to FoodIcon.PIZZA_TONNO,
    )

    @Test fun `requested packages match even with vague names and respect saved choices`() {
        val codes = mapOf(
            "0003644017236" to FoodIcon.OETKER_MILCHREIS,
            "4104420266728" to FoodIcon.ALNATURA_KAKAO,
            "4006402104410" to FoodIcon.BERGADER_PROTEIN,
            "4006402104489" to FoodIcon.BERGADER_MILD,
            "4250519680279" to FoodIcon.ESN_ALMOND,
            "4068134223890" to FoodIcon.ENERBIO_CASHEW,
            "4260556635613" to FoodIcon.YFOOD_COCONUT,
            "4335619318663" to FoodIcon.BOHLSENER_VANILLEKIPFERL,
            "4250073455115" to FoodIcon.FOLLOWFOOD_KURBIS,
            "4070765046229" to FoodIcon.DMBIO_MANDEL_TONKA,
            "4104420021037" to FoodIcon.ALNATURA_AHORNSIRUP,
            "4013109015109" to FoodIcon.KATHI_BUTTERPLATZCHEN,
            "4023600019254" to FoodIcon.OETKER_HASELNUSS,
            "4260556638522" to FoodIcon.YFOOD_PISTACHIO,
            "3487400006318" to FoodIcon.BENS_ORIGINAL_LANGKORN,
        )
        for ((code, picture) in codes) {
            val food = skyr.copy(name = "Product $code", barcode = code, icon = null)
            assertEquals(code, picture, iconOf(food))
            assertEquals(picture, guessIcon(food.name, barcode = "0$code"))
            assertEquals(FoodIcon.MILK, iconOf(food.copy(icon = FoodIcon.MILK, pictureOrigin = PictureOrigin.CHOSEN)))
        }
        assertEquals(FoodIcon.SKYR_CHEESE, guessIcon("Skyr käse"))
        assertEquals(FoodIcon.SKYR, guessIcon("Skyr Natur"))
    }

    // The pictures


    @Test fun `FoodIcon, the pictures in res and the sheets of cut_py name the same pictures`() {
        val enum = FoodIcon.entries.map { it.key }.toSet()
        val files = File("src/main/res/drawable-nodpi").listFiles().orEmpty().map { it.name }.filter { it.startsWith("food_") }.toSet()
        val script = File("../scripts/food-icons/cut.py").readText()
        val sheets = Regex("""SHEETS = \[(.*?)\n\]""", RegexOption.DOT_MATCHES_ALL).find(script)?.groupValues?.get(1).orEmpty()
        val cut = Regex(""""([a-z_]+)"""").findAll(sheets).map { it.groupValues[1] }.toList()
        assertEquals(236, enum.size)
        assertEquals("cut.py names a picture twice", cut.size, cut.toSet().size)
        assertEquals(enum, cut.toSet())
        assertEquals(FoodIcon.entries.map { it.fileName }.toSet(), files)
    }

    @Test fun `every original pack has a plain picture of its own, and no label names its brand`() {
        val original = File("src/classic/res/drawable-nodpi").listFiles().orEmpty().map { it.name.removePrefix("classic_").removeSuffix(".webp") }.toSet()
        val script = File("../scripts/food-icons/unbranded.py").readText().substringAfter("SHEETS = [").substringBefore("\n]")
        val drawn = Regex("""\n        "(\w+)":""").findAll(script).map { it.groupValues[1] }.filterNot { it.startsWith("spare_") }.toSet()
        assertTrue(original.size >= 63)
        assertEquals("an original pack without a plain picture", emptySet<String>(), original - drawn)
        for (key in original) {
            val plain = File("src/main/res/drawable-nodpi/food_$key.webp").readBytes()
            assertFalse(key, plain.contentEquals(File("src/classic/res/drawable-nodpi/classic_$key.webp").readBytes()))
        }
        val brands = Regex("andechser|ehrmann|rühl|bergader|kölln|weihenstephan|edeka|rapunzel|rewe|oetker|golden toast|gustavo|staud|alnatura|" +
            "zillertal|salakis|esn|krone|koro|yfood|milka|toffifee|powerx|sportness|oreo|handl|snickers|zwergenwiese|body attack|" +
            "ben & jerry|augustiner|ironmaxx|ofenfrische|enerbio|berchtesgadener|maxmilk|kupfer|barebells", RegexOption.IGNORE_CASE)
        assertEquals(emptyList<String>(), FoodIcon.entries.map { it.label }.filter { brands.containsMatchIn(it) })
    }

    @Test fun `the picture picker still finds a product by its brand`() {
        assertTrue(FoodIcon.MILKA_OREO in matchingPictures("Milka"))
        assertTrue(FoodIcon.KUPFER_NUERNBERGER in matchingPictures("Kupfer"))
        assertTrue(FoodIcon.BAREBELLS_LEMON_CHEESECAKE in matchingPictures("Barebells"))
        assertTrue(FoodIcon.RUEHL_SNICKERDOODLES in matchingPictures("Protein powder"))
    }
}
