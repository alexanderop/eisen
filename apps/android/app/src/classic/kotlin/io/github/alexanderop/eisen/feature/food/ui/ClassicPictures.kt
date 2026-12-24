package io.github.alexanderop.eisen.feature.food.ui

import androidx.annotation.DrawableRes
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.feature.food.FoodIcon

/** The original picture of a packaged food, which shows its real package. Null: the food has one picture for both styles. */
@DrawableRes
internal fun classicDrawableOf(icon: FoodIcon): Int? = when (icon) {
    FoodIcon.ALNATURA_EIWEISSBROT -> R.drawable.classic_alnatura_eiweissbrot
    FoodIcon.ALNATURA_KAKAO -> R.drawable.classic_alnatura_kakao
    FoodIcon.ALNATURA_LEBKUCHEN -> R.drawable.classic_alnatura_lebkuchen
    FoodIcon.ANDECHSER_JAR -> R.drawable.classic_andechser_jar
    FoodIcon.ANDECHSER_SKYR -> R.drawable.classic_andechser_skyr
    FoodIcon.ANDECHSER_VANILLA -> R.drawable.classic_andechser_vanilla
    FoodIcon.AUGUSTINER_HELL -> R.drawable.classic_augustiner_hell
    FoodIcon.BEN_JERRYS_PEANUT -> R.drawable.classic_ben_jerrys_peanut
    FoodIcon.BERCHTESGADENER_MILCH -> R.drawable.classic_berchtesgadener_milch
    FoodIcon.BERGADER_MILD -> R.drawable.classic_bergader_mild
    FoodIcon.BERGADER_PROTEIN -> R.drawable.classic_bergader_protein
    FoodIcon.BODY_ATTACK_STRAWBERRY -> R.drawable.classic_body_attack_strawberry
    FoodIcon.EDEKA_BEEREN -> R.drawable.classic_edeka_beeren
    FoodIcon.EDEKA_STOLLEN -> R.drawable.classic_edeka_stollen
    FoodIcon.EHRMANN_CARAMEL -> R.drawable.classic_ehrmann_caramel
    FoodIcon.EHRMANN_CHOCOLATE -> R.drawable.classic_ehrmann_chocolate
    FoodIcon.EHRMANN_HAZELNUT -> R.drawable.classic_ehrmann_hazelnut
    FoodIcon.EHRMANN_PISTACHIO -> R.drawable.classic_ehrmann_pistachio
    FoodIcon.EHRMANN_VANILLA -> R.drawable.classic_ehrmann_vanilla
    FoodIcon.EHRMANN_WHITE_CHOC -> R.drawable.classic_ehrmann_white_choc
    FoodIcon.ENERBIO_CASHEW -> R.drawable.classic_enerbio_cashew
    FoodIcon.ESN_ALMOND -> R.drawable.classic_esn_almond
    FoodIcon.ESN_BROWNIE -> R.drawable.classic_esn_brownie
    FoodIcon.ESN_COOKIE -> R.drawable.classic_esn_cookie
    FoodIcon.GOLDEN_TOAST_LEBKUCHEN -> R.drawable.classic_golden_toast_lebkuchen
    FoodIcon.GUSTAVO_CIPOLLA -> R.drawable.classic_gustavo_cipolla
    FoodIcon.GUSTAVO_DIAVOLA -> R.drawable.classic_gustavo_diavola
    FoodIcon.HANDL_SPECK -> R.drawable.classic_handl_speck
    FoodIcon.IRONMAXX_CREME -> R.drawable.classic_ironmaxx_creme
    FoodIcon.KOELLN_BASIS -> R.drawable.classic_koelln_basis
    FoodIcon.KOELLN_KEKS -> R.drawable.classic_koelln_keks
    FoodIcon.KOELLN_SCHOKO -> R.drawable.classic_koelln_schoko
    FoodIcon.KORO_CUPS -> R.drawable.classic_koro_cups
    FoodIcon.KORO_PEANUT -> R.drawable.classic_koro_peanut
    FoodIcon.KORO_RASPBERRY -> R.drawable.classic_koro_raspberry
    FoodIcon.KRONE_LACHS -> R.drawable.classic_krone_lachs
    FoodIcon.MAXMILK -> R.drawable.classic_maxmilk
    FoodIcon.MILCHREIS_ZIMT -> R.drawable.classic_milchreis_zimt
    FoodIcon.MILKA_KNUSPER -> R.drawable.classic_milka_knusper
    FoodIcon.MILKA_MILKINIS -> R.drawable.classic_milka_milkinis
    FoodIcon.MILKA_OREO -> R.drawable.classic_milka_oreo
    FoodIcon.MILKA_ZARTHERB -> R.drawable.classic_milka_zartherb
    FoodIcon.OETKER_MILCHCREME -> R.drawable.classic_oetker_milchcreme
    FoodIcon.OETKER_MILCHREIS -> R.drawable.classic_oetker_milchreis
    FoodIcon.OFENFRISCHE_DIAVOLO -> R.drawable.classic_ofenfrische_diavolo
    FoodIcon.OREO_DOUBLE -> R.drawable.classic_oreo_double
    FoodIcon.POWERX_COOKIE -> R.drawable.classic_powerx_cookie
    FoodIcon.PROTEIN_PUDDING -> R.drawable.classic_protein_pudding
    FoodIcon.RAPUNZEL_ERDNUSS -> R.drawable.classic_rapunzel_erdnuss
    FoodIcon.RAPUNZEL_MANDEL -> R.drawable.classic_rapunzel_mandel
    FoodIcon.REWE_MANDARINEN -> R.drawable.classic_rewe_mandarinen
    FoodIcon.RUEHL_CRISPIES -> R.drawable.classic_ruehl_crispies
    FoodIcon.RUEHL_SNICKERDOODLES -> R.drawable.classic_ruehl_snickerdoodles
    FoodIcon.SALAKIS_LIGHT -> R.drawable.classic_salakis_light
    FoodIcon.SKYR_CHEESE -> R.drawable.classic_skyr_cheese
    FoodIcon.SNICKERS_PROTEIN -> R.drawable.classic_snickers_protein
    FoodIcon.SPORTNESS_CUPS -> R.drawable.classic_sportness_cups
    FoodIcon.STAUDS_HIMBEERE -> R.drawable.classic_stauds_himbeere
    FoodIcon.TOFFIFEE -> R.drawable.classic_toffifee
    FoodIcon.WEIHENSTEPHAN_MILCH -> R.drawable.classic_weihenstephan_milch
    FoodIcon.YFOOD_COCONUT -> R.drawable.classic_yfood_coconut
    FoodIcon.ZILLERTAL_HONIGMILCH -> R.drawable.classic_zillertal_honigmilch
    FoodIcon.ZWERGENWIESE_BETE -> R.drawable.classic_zwergenwiese_bete
    FoodIcon.BOHLSENER_VANILLEKIPFERL -> R.drawable.classic_bohlsener_vanillekipferl
    FoodIcon.FOLLOWFOOD_KURBIS -> R.drawable.classic_followfood_kurbis
    FoodIcon.DMBIO_MANDEL_TONKA -> R.drawable.classic_dmbio_mandel_tonka
    FoodIcon.ALNATURA_AHORNSIRUP -> R.drawable.classic_alnatura_ahornsirup
    FoodIcon.KATHI_BUTTERPLATZCHEN -> R.drawable.classic_kathi_butterplatzchen
    FoodIcon.OETKER_HASELNUSS -> R.drawable.classic_oetker_haselnuss
    FoodIcon.YFOOD_PISTACHIO -> R.drawable.classic_yfood_pistachio
    FoodIcon.BENS_ORIGINAL_LANGKORN -> R.drawable.classic_bens_original_langkorn
    else -> null
}
