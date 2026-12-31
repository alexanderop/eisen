package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.ui.res.stringResource
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.core.FoodPictures
import io.github.alexanderop.eisen.feature.food.MAX_FOOD_NAME
import io.github.alexanderop.eisen.feature.food.matchingPictures

/*
 * The pictures of the foods: the drawable of each [FoodIcon], and how a picture sits next to a name. Every value has its
 * picture in the `when` of [plainDrawableOf]: a new value without one does not compile.
 */

/** The style picked in Settings. */
val LocalFoodPictures = staticCompositionLocalOf { FoodPictures.PLAIN }

/** The picture of [icon] in the style [pictures]. A build without the original packs draws the plain ones. */
@DrawableRes
fun drawableOf(icon: FoodIcon, pictures: FoodPictures): Int =
    (if (pictures == FoodPictures.ORIGINAL) classicDrawableOf(icon) else null) ?: plainDrawableOf(icon)

@DrawableRes
private fun plainDrawableOf(icon: FoodIcon): Int = when (icon) {
    FoodIcon.MILK -> R.drawable.food_milk
    FoodIcon.EGG -> R.drawable.food_egg
    FoodIcon.POULTRY -> R.drawable.food_poultry
    FoodIcon.RICE -> R.drawable.food_rice
    FoodIcon.BANANA -> R.drawable.food_banana
    FoodIcon.NUTS -> R.drawable.food_nuts
    FoodIcon.YOGURT -> R.drawable.food_yogurt
    FoodIcon.ANDECHSER_SKYR -> R.drawable.food_andechser_skyr
    FoodIcon.ANDECHSER_VANILLA -> R.drawable.food_andechser_vanilla
    FoodIcon.ANDECHSER_JAR -> R.drawable.food_andechser_jar
    FoodIcon.PROTEIN_PUDDING -> R.drawable.food_protein_pudding
    FoodIcon.MILCHREIS_ZIMT -> R.drawable.food_milchreis_zimt
    FoodIcon.EHRMANN_CHOCOLATE -> R.drawable.food_ehrmann_chocolate
    FoodIcon.EHRMANN_VANILLA -> R.drawable.food_ehrmann_vanilla
    FoodIcon.EHRMANN_CARAMEL -> R.drawable.food_ehrmann_caramel
    FoodIcon.EHRMANN_HAZELNUT -> R.drawable.food_ehrmann_hazelnut
    FoodIcon.EHRMANN_PISTACHIO -> R.drawable.food_ehrmann_pistachio
    FoodIcon.EHRMANN_WHITE_CHOC -> R.drawable.food_ehrmann_white_choc
    FoodIcon.CHEESE -> R.drawable.food_cheese
    FoodIcon.BUTTER -> R.drawable.food_butter
    FoodIcon.OIL -> R.drawable.food_oil
    FoodIcon.TOFU -> R.drawable.food_tofu
    FoodIcon.SHAKE -> R.drawable.food_shake
    FoodIcon.MEAT -> R.drawable.food_meat
    FoodIcon.SAUSAGE -> R.drawable.food_sausage
    FoodIcon.FISH -> R.drawable.food_fish
    FoodIcon.BEANS -> R.drawable.food_beans
    FoodIcon.BAR -> R.drawable.food_bar
    FoodIcon.PLATE -> R.drawable.food_plate
    FoodIcon.BREAD -> R.drawable.food_bread
    FoodIcon.PASTA -> R.drawable.food_pasta
    FoodIcon.CEREAL -> R.drawable.food_cereal
    FoodIcon.POTATO -> R.drawable.food_potato
    FoodIcon.PASTRY -> R.drawable.food_pastry
    FoodIcon.PIZZA -> R.drawable.food_pizza
    FoodIcon.PIZZA_MARGHERITA -> R.drawable.food_gustavo_margherita
    FoodIcon.PIZZA_SALAMI -> R.drawable.food_gustavo_salame
    FoodIcon.PIZZA_PROSCIUTTO -> R.drawable.food_gustavo_prosciutto
    FoodIcon.PIZZA_TONNO -> R.drawable.food_gustavo_tonno
    FoodIcon.PIZZA_SPINACI -> R.drawable.food_gustavo_spinaci
    FoodIcon.PIZZA_DIAVOLA -> R.drawable.food_gustavo_piccante
    FoodIcon.PIZZA_FORMAGGI -> R.drawable.food_gustavo_formaggi
    FoodIcon.PIZZA_SPECIALE -> R.drawable.food_gustavo_due_salame
    FoodIcon.PIZZA_PEPPERONI -> R.drawable.food_gustavo_new_york
    FoodIcon.PIZZA_VEGGIE -> R.drawable.food_gustavo_tricolore
    FoodIcon.PIZZA_HAWAII -> R.drawable.food_pizza_hawaii
    FoodIcon.PIZZA_FUNGHI -> R.drawable.food_pizza_funghi
    FoodIcon.FRUIT -> R.drawable.food_fruit
    FoodIcon.BERRIES -> R.drawable.food_berries
    FoodIcon.VEGETABLE -> R.drawable.food_vegetable
    FoodIcon.SALAD -> R.drawable.food_salad
    FoodIcon.SOUP -> R.drawable.food_soup
    FoodIcon.BURGER -> R.drawable.food_burger
    FoodIcon.CHOCOLATE -> R.drawable.food_chocolate
    FoodIcon.ICE_CREAM -> R.drawable.food_ice_cream
    FoodIcon.CHIPS -> R.drawable.food_chips
    FoodIcon.SPREAD -> R.drawable.food_spread
    FoodIcon.SAUCE -> R.drawable.food_sauce
    FoodIcon.COOKIE -> R.drawable.food_cookie
    FoodIcon.WATER -> R.drawable.food_water
    FoodIcon.JUICE -> R.drawable.food_juice
    FoodIcon.SODA -> R.drawable.food_soda
    FoodIcon.COFFEE -> R.drawable.food_coffee
    FoodIcon.BEER -> R.drawable.food_beer
    FoodIcon.MEAL -> R.drawable.food_meal
    FoodIcon.BOILED_EGG -> R.drawable.food_boiled_egg
    FoodIcon.FRIED_EGG -> R.drawable.food_fried_egg
    FoodIcon.SCRAMBLED_EGGS -> R.drawable.food_scrambled_eggs
    FoodIcon.OMELETTE -> R.drawable.food_omelette
    FoodIcon.EGG_WHITE -> R.drawable.food_egg_white
    FoodIcon.CHICKEN_BREAST -> R.drawable.food_chicken_breast
    FoodIcon.STEAK -> R.drawable.food_steak
    FoodIcon.GROUND_BEEF -> R.drawable.food_ground_beef
    FoodIcon.TURKEY -> R.drawable.food_turkey
    FoodIcon.SCHNITZEL -> R.drawable.food_schnitzel
    FoodIcon.BACON -> R.drawable.food_bacon
    FoodIcon.SALMON -> R.drawable.food_salmon
    FoodIcon.TUNA -> R.drawable.food_tuna
    FoodIcon.WHITE_FISH -> R.drawable.food_white_fish
    FoodIcon.SHRIMP -> R.drawable.food_shrimp
    FoodIcon.FISH_FINGERS -> R.drawable.food_fish_fingers
    FoodIcon.APPLE -> R.drawable.food_apple
    FoodIcon.ORANGE -> R.drawable.food_orange
    FoodIcon.GRAPES -> R.drawable.food_grapes
    FoodIcon.MANGO -> R.drawable.food_mango
    FoodIcon.KIWI -> R.drawable.food_kiwi
    FoodIcon.WATERMELON -> R.drawable.food_watermelon
    FoodIcon.PINEAPPLE -> R.drawable.food_pineapple
    FoodIcon.AVOCADO -> R.drawable.food_avocado
    FoodIcon.BROCCOLI -> R.drawable.food_broccoli
    FoodIcon.CUCUMBER -> R.drawable.food_cucumber
    FoodIcon.TOMATO -> R.drawable.food_tomato
    FoodIcon.CARROT -> R.drawable.food_carrot
    FoodIcon.PEPPER -> R.drawable.food_pepper
    FoodIcon.MUSHROOM -> R.drawable.food_mushroom
    FoodIcon.SPINACH -> R.drawable.food_spinach
    FoodIcon.PEAR -> R.drawable.food_pear
    FoodIcon.OATMEAL -> R.drawable.food_oatmeal
    FoodIcon.OVERNIGHT_OATS -> R.drawable.food_overnight_oats
    FoodIcon.GRANOLA -> R.drawable.food_granola
    FoodIcon.MUESLI -> R.drawable.food_muesli
    FoodIcon.CORNFLAKES -> R.drawable.food_cornflakes
    FoodIcon.OATS -> R.drawable.food_oats
    FoodIcon.SKYR -> R.drawable.food_skyr
    FoodIcon.QUARK -> R.drawable.food_quark
    FoodIcon.COTTAGE_CHEESE -> R.drawable.food_cottage_cheese
    FoodIcon.GREEK_YOGURT -> R.drawable.food_greek_yogurt
    FoodIcon.ROLL -> R.drawable.food_roll
    FoodIcon.PRETZEL -> R.drawable.food_pretzel
    FoodIcon.TOAST -> R.drawable.food_toast
    FoodIcon.WHOLE_GRAIN -> R.drawable.food_whole_grain
    FoodIcon.BAGEL -> R.drawable.food_bagel
    FoodIcon.WRAP -> R.drawable.food_wrap
    FoodIcon.CROISSANT -> R.drawable.food_croissant
    FoodIcon.BOLOGNESE -> R.drawable.food_bolognese
    FoodIcon.CARBONARA -> R.drawable.food_carbonara
    FoodIcon.PESTO_PASTA -> R.drawable.food_pesto_pasta
    FoodIcon.LASAGNA -> R.drawable.food_lasagna
    FoodIcon.TORTELLINI -> R.drawable.food_tortellini
    FoodIcon.MAC_CHEESE -> R.drawable.food_mac_cheese
    FoodIcon.ESPRESSO -> R.drawable.food_espresso
    FoodIcon.CAPPUCCINO -> R.drawable.food_cappuccino
    FoodIcon.LATTE -> R.drawable.food_latte
    FoodIcon.MATCHA -> R.drawable.food_matcha
    FoodIcon.TEA -> R.drawable.food_tea
    FoodIcon.ALMONDS -> R.drawable.food_almonds
    FoodIcon.CASHEWS -> R.drawable.food_cashews
    FoodIcon.WALNUTS -> R.drawable.food_walnuts
    FoodIcon.PEANUT_BUTTER -> R.drawable.food_peanut_butter
    FoodIcon.SHAKE_CHOCOLATE -> R.drawable.food_shake_chocolate
    FoodIcon.SHAKE_VANILLA -> R.drawable.food_shake_vanilla
    FoodIcon.SHAKE_STRAWBERRY -> R.drawable.food_shake_strawberry
    FoodIcon.SHAKE_BANANA -> R.drawable.food_shake_banana
    FoodIcon.SHAKE_PISTACHIO -> R.drawable.food_shake_pistachio
    FoodIcon.BAR_CHOCOLATE -> R.drawable.food_bar_chocolate
    FoodIcon.BAR_COOKIE -> R.drawable.food_bar_cookie
    FoodIcon.BAR_CARAMEL -> R.drawable.food_bar_caramel
    FoodIcon.BAR_PEANUT -> R.drawable.food_bar_peanut
    FoodIcon.ALMOND_BUTTER -> R.drawable.food_almond_butter
    FoodIcon.CHICKEN_RICE -> R.drawable.food_chicken_rice
    FoodIcon.BEEF_RICE -> R.drawable.food_beef_rice
    FoodIcon.SALMON_RICE -> R.drawable.food_salmon_rice
    FoodIcon.VEGGIE_RICE -> R.drawable.food_veggie_rice
    FoodIcon.DOENER -> R.drawable.food_doener
    FoodIcon.LEBERKAESE -> R.drawable.food_leberkaese
    FoodIcon.CURRYWURST -> R.drawable.food_currywurst
    FoodIcon.WEISSWURST -> R.drawable.food_weisswurst
    FoodIcon.POTATO_SALAD -> R.drawable.food_potato_salad
    FoodIcon.FRIES -> R.drawable.food_fries
    FoodIcon.STRAWBERRY -> R.drawable.food_strawberry
    FoodIcon.BLUEBERRY -> R.drawable.food_blueberry
    FoodIcon.RASPBERRY -> R.drawable.food_raspberry
    FoodIcon.PEANUTS -> R.drawable.food_peanuts
    FoodIcon.MOZZARELLA -> R.drawable.food_mozzarella
    FoodIcon.FETA -> R.drawable.food_feta
    FoodIcon.PARMESAN -> R.drawable.food_parmesan
    FoodIcon.GOUDA -> R.drawable.food_gouda
    FoodIcon.CHICKPEAS -> R.drawable.food_chickpeas
    FoodIcon.LENTILS -> R.drawable.food_lentils
    FoodIcon.SWEET_POTATO -> R.drawable.food_sweet_potato
    FoodIcon.HUMMUS -> R.drawable.food_hummus
    FoodIcon.BERCHTESGADENER_MILCH -> R.drawable.food_berchtesgadener_milch
    FoodIcon.RUEHL_SNICKERDOODLES -> R.drawable.food_ruehl_snickerdoodles
    FoodIcon.BERGADER_PROTEIN -> R.drawable.food_bergader_protein
    FoodIcon.KOELLN_BASIS -> R.drawable.food_koelln_basis
    FoodIcon.WEIHENSTEPHAN_MILCH -> R.drawable.food_weihenstephan_milch
    FoodIcon.EDEKA_BEEREN -> R.drawable.food_edeka_beeren
    FoodIcon.RAPUNZEL_ERDNUSS -> R.drawable.food_rapunzel_erdnuss
    FoodIcon.REWE_MANDARINEN -> R.drawable.food_rewe_mandarinen
    FoodIcon.KOELLN_KEKS -> R.drawable.food_koelln_keks
    FoodIcon.OETKER_MILCHCREME -> R.drawable.food_oetker_milchcreme
    FoodIcon.OETKER_MILCHREIS -> R.drawable.food_oetker_milchreis
    FoodIcon.EDEKA_STOLLEN -> R.drawable.food_edeka_stollen
    FoodIcon.MAXMILK -> R.drawable.food_maxmilk
    FoodIcon.GOLDEN_TOAST_LEBKUCHEN -> R.drawable.food_golden_toast_lebkuchen
    FoodIcon.GUSTAVO_DIAVOLA -> R.drawable.food_gustavo_diavola
    FoodIcon.STAUDS_HIMBEERE -> R.drawable.food_stauds_himbeere
    FoodIcon.ALNATURA_LEBKUCHEN -> R.drawable.food_alnatura_lebkuchen
    FoodIcon.ALNATURA_KAKAO -> R.drawable.food_alnatura_kakao
    FoodIcon.BERGADER_MILD -> R.drawable.food_bergader_mild
    FoodIcon.ZILLERTAL_HONIGMILCH -> R.drawable.food_zillertal_honigmilch
    FoodIcon.SALAKIS_LIGHT -> R.drawable.food_salakis_light
    FoodIcon.ESN_ALMOND -> R.drawable.food_esn_almond
    FoodIcon.KRONE_LACHS -> R.drawable.food_krone_lachs
    FoodIcon.GUSTAVO_CIPOLLA -> R.drawable.food_gustavo_cipolla
    FoodIcon.ESN_COOKIE -> R.drawable.food_esn_cookie
    FoodIcon.ESN_BROWNIE -> R.drawable.food_esn_brownie
    FoodIcon.KORO_CUPS -> R.drawable.food_koro_cups
    FoodIcon.YFOOD_COCONUT -> R.drawable.food_yfood_coconut
    FoodIcon.MILKA_ZARTHERB -> R.drawable.food_milka_zartherb
    FoodIcon.KOELLN_SCHOKO -> R.drawable.food_koelln_schoko
    FoodIcon.TOFFIFEE -> R.drawable.food_toffifee
    FoodIcon.POWERX_COOKIE -> R.drawable.food_powerx_cookie
    FoodIcon.KORO_RASPBERRY -> R.drawable.food_koro_raspberry
    FoodIcon.SPORTNESS_CUPS -> R.drawable.food_sportness_cups
    FoodIcon.MILKA_MILKINIS -> R.drawable.food_milka_milkinis
    FoodIcon.MILKA_KNUSPER -> R.drawable.food_milka_knusper
    FoodIcon.MILKA_OREO -> R.drawable.food_milka_oreo
    FoodIcon.HANDL_SPECK -> R.drawable.food_handl_speck
    FoodIcon.KORO_PEANUT -> R.drawable.food_koro_peanut
    FoodIcon.SNICKERS_PROTEIN -> R.drawable.food_snickers_protein
    FoodIcon.ALNATURA_EIWEISSBROT -> R.drawable.food_alnatura_eiweissbrot
    FoodIcon.ZWERGENWIESE_BETE -> R.drawable.food_zwergenwiese_bete
    FoodIcon.BODY_ATTACK_STRAWBERRY -> R.drawable.food_body_attack_strawberry
    FoodIcon.BEN_JERRYS_PEANUT -> R.drawable.food_ben_jerrys_peanut
    FoodIcon.AUGUSTINER_HELL -> R.drawable.food_augustiner_hell
    FoodIcon.IRONMAXX_CREME -> R.drawable.food_ironmaxx_creme
    FoodIcon.OFENFRISCHE_DIAVOLO -> R.drawable.food_ofenfrische_diavolo
    FoodIcon.SKYR_CHEESE -> R.drawable.food_skyr_cheese
    FoodIcon.OREO_DOUBLE -> R.drawable.food_oreo_double
    FoodIcon.ENERBIO_CASHEW -> R.drawable.food_enerbio_cashew
    FoodIcon.RAPUNZEL_MANDEL -> R.drawable.food_rapunzel_mandel
    FoodIcon.RUEHL_CRISPIES -> R.drawable.food_ruehl_crispies
    FoodIcon.BOHLSENER_VANILLEKIPFERL -> R.drawable.food_bohlsener_vanillekipferl
    FoodIcon.FOLLOWFOOD_KURBIS -> R.drawable.food_followfood_kurbis
    FoodIcon.DMBIO_MANDEL_TONKA -> R.drawable.food_dmbio_mandel_tonka
    FoodIcon.ALNATURA_AHORNSIRUP -> R.drawable.food_alnatura_ahornsirup
    FoodIcon.KATHI_BUTTERPLATZCHEN -> R.drawable.food_kathi_butterplatzchen
    FoodIcon.OETKER_HASELNUSS -> R.drawable.food_oetker_haselnuss
    FoodIcon.YFOOD_PISTACHIO -> R.drawable.food_yfood_pistachio
    FoodIcon.BENS_ORIGINAL_LANGKORN -> R.drawable.food_bens_original_langkorn
    FoodIcon.RAW_POTATOES -> R.drawable.food_raw_potatoes
    FoodIcon.RAW_EGG -> R.drawable.food_raw_egg
    FoodIcon.ALLOS_MANDELDRINK -> R.drawable.food_allos_mandeldrink
    FoodIcon.ALNATURA_OLIVENOEL -> R.drawable.food_alnatura_olivenoel
    FoodIcon.IRONMAXX_COOKIE_BAR -> R.drawable.food_ironmaxx_cookie_bar
    FoodIcon.ALDI_PROTEIN_BITES -> R.drawable.food_aldi_protein_bites
    FoodIcon.SAUERKRAUT -> R.drawable.food_sauerkraut
    FoodIcon.SPORTNESS_FRUIT_GUMS -> R.drawable.food_sportness_fruit_gums
    FoodIcon.OLIVE_OIL -> R.drawable.food_olive_oil
    FoodIcon.FERRERO_KUESSCHEN -> R.drawable.food_ferrero_kuesschen
    FoodIcon.IGLO_SPAETZLE -> R.drawable.food_iglo_spaetzle
    FoodIcon.MANDARIN -> R.drawable.food_mandarin
    FoodIcon.NUTRILUV_SOUR_GUMMIES -> R.drawable.food_nutriluv_sour_gummies
    FoodIcon.KUPFER_NUERNBERGER -> R.drawable.food_kupfer_nuernberger
    FoodIcon.BAREBELLS_LEMON_CHEESECAKE -> R.drawable.food_barebells_lemon_cheesecake
}

/** The size of a picture next to a name in a row. */
val RowIconSize = 40.dp

/** The size of the picture on top of the add sheet. */
val HeaderIconSize = 64.dp

/** [icon] as decoration next to a name: no description, the row already reads the name. */
@Composable
fun FoodIconImage(icon: FoodIcon, modifier: Modifier = Modifier, size: Dp = RowIconSize) {
    Image(painterResource(drawableOf(icon, LocalFoodPictures.current)), contentDescription = null,
        modifier = modifier.size(size).testTag("food-picture:$icon"))
}

/**
 * The picture of a row at the phone's font scale and width: 40 dp up to a font of 1.3, 32 dp above it, and none where
 * the screen is narrow for the font (fewer than [MIN_ROW_EMS] "font dp" across: 320 dp at 2.0), so the name keeps its room
 * first. Null: no picture.
 */
@Composable
fun rowIconSize(): Dp? {
    val scale = LocalDensity.current.fontScale
    val width = LocalConfiguration.current.screenWidthDp
    return when {
        width / scale < MIN_ROW_EMS -> null
        scale > 1.3f -> 32.dp
        else -> RowIconSize
    }
}

/** The width in dp, divided by the font scale, under which a row leaves out its picture. */
private const val MIN_ROW_EMS = 200

/** A row's picture, or nothing at a font where the name needs the room. */
@Composable
fun RowIcon(icon: FoodIcon) {
    rowIconSize()?.let { FoodIconImage(icon, size = it) }
}

/**
 * The grid of all the pictures: [selected] is the food's, a tap picks one. A sheet in the house style, over the add sheet
 * or the own food form; Back, its close button or a swipe down put it away without a choice. Each picture is a target of
 * at least 48 dp, said by TalkBack with its name and whether it is the one selected.
 */
@Composable
internal fun IconPickerSheet(selected: FoodIcon, onPick: (FoodIcon) -> Unit, onClose: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    FoodSheet("Picture", onClose) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(MAX_FOOD_NAME) },
            label = { Text(stringResource(R.string.ui_find_a_picture)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val pictures = matchingPictures(query)
        if (pictures.isEmpty()) Text(stringResource(R.string.ui_no_matching_pictures), color = EisenColors.MutedForeground)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // As many columns of about 80 dp as fit, three at least.
            val columns = (maxWidth / CellWidth).toInt().coerceIn(MIN_COLUMNS, MAX_COLUMNS)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pictures.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { icon -> PictureCell(icon.label, drawableOf(icon, LocalFoodPictures.current), icon == selected, Modifier.weight(1f)) { onPick(icon) } }
                        repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private val CellWidth = 80.dp
private const val MIN_COLUMNS = 3
private const val MAX_COLUMNS = 6
private val CellShape = RoundedCornerShape(14.dp)

@Composable
internal fun PictureCell(label: String, @DrawableRes resource: Int, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    Column(
        modifier
            .heightIn(min = 48.dp)
            .clip(CellShape)
            .then(if (selected) Modifier.border(BorderStroke(2.dp, EisenColors.Primary), CellShape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = "Choose") { onPick() }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                this.selected = selected
                stateDescription = if (selected) "Selected" else "Not selected"
            }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Image(painterResource(resource), null, Modifier.size(44.dp))
        Text(label, fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = EisenColors.Foreground, modifier = Modifier.fillMaxWidth())
    }
}
