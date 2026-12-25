package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.MealLook
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.feature.food.*

@DrawableRes
internal fun drawableOf(art: MealArt): Int = when (art) {
    MealArt.CRISPIES_MILK -> R.drawable.meal_crispies_milk
    MealArt.PEANUT_OATS -> R.drawable.meal_peanut_oats
    MealArt.CHOCOLATE_PORRIDGE -> R.drawable.meal_chocolate_porridge
    MealArt.FRUIT_SKYR -> R.drawable.meal_fruit_skyr
    MealArt.RICE_PUDDING -> R.drawable.meal_rice_pudding
    MealArt.CHEESE_BREAD -> R.drawable.meal_cheese_bread
    MealArt.BEAN_FETA -> R.drawable.meal_bean_feta
    MealArt.SALMON_COTTAGE -> R.drawable.meal_salmon_cottage
    MealArt.CHICKEN_PUMPKIN -> R.drawable.meal_chicken_pumpkin
    MealArt.BAR_MILK -> R.drawable.meal_bar_milk
    MealArt.BAR_CUPS -> R.drawable.meal_bar_cups
    MealArt.BERRY_PUDDING -> R.drawable.meal_berry_pudding
    MealArt.OATS -> R.drawable.meal_oats
    MealArt.CHICKEN_RICE -> R.drawable.meal_chicken_rice
    MealArt.SKYR -> R.drawable.meal_skyr
    MealArt.TOMATO_PASTA -> R.drawable.meal_tomato_pasta
    MealArt.EGG_TOAST -> R.drawable.meal_egg_toast
    MealArt.AVOCADO_TOAST -> R.drawable.meal_avocado_toast
    MealArt.BANANA_TOAST -> R.drawable.meal_banana_toast
    MealArt.BERRY_YOGURT -> R.drawable.meal_berry_yogurt
    MealArt.SALMON_RICE -> R.drawable.meal_salmon_rice
    MealArt.TOFU_RICE -> R.drawable.meal_tofu_rice
    MealArt.BEANS_RICE -> R.drawable.meal_beans_rice
    MealArt.CHICKEN_POTATOES -> R.drawable.meal_chicken_potatoes
    MealArt.PESTO -> R.drawable.meal_pesto
    MealArt.BEEF_PASTA -> R.drawable.meal_beef_pasta
    MealArt.WRAP -> R.drawable.meal_wrap
    MealArt.SANDWICH -> R.drawable.meal_sandwich
    MealArt.CHICKEN_SALAD -> R.drawable.meal_chicken_salad
    MealArt.FETA_SALAD -> R.drawable.meal_feta_salad
    MealArt.CHOCOLATE_SHAKE -> R.drawable.meal_chocolate_shake
    MealArt.SMOOTHIE -> R.drawable.meal_smoothie
    MealArt.PROTEIN_SHAKE -> R.drawable.meal_protein_shake
    MealArt.VANILLA_SHAKE -> R.drawable.meal_vanilla_shake
    MealArt.BERRY_SHAKE -> R.drawable.meal_berry_shake
    MealArt.PEANUT_SHAKE -> R.drawable.meal_peanut_shake
    MealArt.PROTEIN_COFFEE -> R.drawable.meal_protein_coffee
    MealArt.OAT_SHAKE -> R.drawable.meal_oat_shake
    MealArt.BANANA_SHAKE -> R.drawable.meal_banana_shake
    MealArt.BANANA_YOGURT -> R.drawable.meal_banana_yogurt
    MealArt.PANCAKES -> R.drawable.meal_pancakes
    MealArt.OMELETTE -> R.drawable.meal_omelette
    MealArt.STEAK -> R.drawable.meal_steak
    MealArt.CURRY -> R.drawable.meal_curry
    MealArt.CHILI -> R.drawable.meal_chili
    MealArt.LENTILS -> R.drawable.meal_lentils
    MealArt.PUDDING -> R.drawable.meal_pudding
    MealArt.FRUIT_SALAD -> R.drawable.meal_fruit_salad
}

@Composable
internal fun MealPicture(look: MealLook, size: Dp? = rowIconSize()) {
    if (size == null) return
    val resource = look.art?.let { drawableOf(it) } ?: drawableOf(look.fallback, LocalFoodPictures.current)
    Image(painterResource(resource), null, Modifier.size(size).testTag("meal-picture:${look.art?.key ?: look.fallback}"))
}

@Composable
internal fun ChooseMealPicture(automatic: MealLook, key: String?, onPick: (String?) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chosen = mealArt(key)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }
        .semantics { contentDescription = "Change meal picture" }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        MealPicture(automatic.copy(art = chosen ?: automatic.art), 54.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ui_meal_picture), color = EisenColors.Primary)
            Text(chosen?.label ?: "Automatic", style = MaterialTheme.typography.bodyMedium)
        }
        Icon(if (expanded) Icons.ChevronUp else Icons.ChevronDown, null)
    }
    if (expanded) {
        TextButton(onClick = { onPick(null); expanded = false }) { Text(stringResource(R.string.ui_use_automatic_picture)) }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (art in MealArt.entries) {
                PictureCell(art.label, drawableOf(art), art == chosen, Modifier.width(88.dp)) {
                    onPick(art.key)
                    expanded = false
                }
            }
        }
    }
}
