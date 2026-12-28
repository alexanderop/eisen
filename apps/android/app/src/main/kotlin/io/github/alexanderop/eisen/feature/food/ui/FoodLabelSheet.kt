package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodLabel
import io.github.alexanderop.eisen.feature.food.FoodUnit
import io.github.alexanderop.eisen.feature.food.LabelSource
import io.github.alexanderop.eisen.feature.food.LabelContext
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.labelNumber
import io.github.alexanderop.eisen.feature.food.macroShares
import io.github.alexanderop.eisen.feature.food.numberText
import io.github.alexanderop.eisen.feature.food.gradeRequests
import io.github.alexanderop.eisen.feature.food.needsGrade
import io.github.alexanderop.eisen.feature.food.scoreRequest

@Composable
internal fun MacroBar(values: List<Double>, colors: List<Color>) {
    val total = values.sum()
    Row(
        Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(EisenColors.Border),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (total > 0) values.forEachIndexed { index, value ->
            val weight = (value / total).toFloat()
            if (weight > 0f) Box(Modifier.weight(weight).fillMaxHeight().background(colors[index]))
        }
    }
}

@Composable
internal fun PortionMacros(food: Food, entry: FoodEntry, knownProtein: Boolean) {
    val shares = macroShares(food, knownProtein)
    val colors = listOf(EisenColors.Primary, EisenColors.Rest, EisenColors.Warn)
    val grams = listOf(entry.protein.takeIf { knownProtein }, entry.carbs, entry.fat)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EisenColors.Muted).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("${kcalText(entry.kcal)} kcal · ${amountText(entry.amount ?: 0.0, food.unit)}", fontWeight = FontWeight.Bold)
        if (shares != null) {
            MacroBar(shares, colors)
            Text(stringResource(R.string.ui_estimated_share_of_macro_calories), color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        listOf("Protein", "Carbs", "Fat").forEachIndexed { i, name ->
            val amount = grams[i]?.let { "${numberText(it)} g" } ?: "unknown"
            val percent = shares?.let { " · ${numberText(it[i] * 100)}%" }.orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(colors[i]))
                Text("$name $amount$percent")
            }
        }
        if (shares == null) Text(
            if (null in grams) "Split unavailable · missing values" else "No macro calories to split",
            color = EisenColors.MutedForeground,
        )
    }
}

@Composable
internal fun LabelCheck(label: FoodLabel?, open: () -> Unit) {
    val grade = label?.grade
    val title = if (grade == null) "Why no grade?" else "How we got this grade"
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EisenColors.Muted)
            .clickable(role = Role.Button, onClick = open).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(stringResource(R.string.ui_eisen_food_grade, grade ?: stringResource(R.string.ui_eisen_food_ungraded)), fontWeight = FontWeight.Bold)
        if (grade != null) {
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                "ABCDE".forEachIndexed { index, letter ->
                    val selected = letter.toString() == grade
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                            .background(if (selected) gradeColors[index] else EisenColors.Card).padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(letter.toString(), color = if (selected) EisenColors.Background else EisenColors.Foreground, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        val counts = listOfNotNull(
            label?.ingredients?.let { "Ingredients: $it" },
            label?.additives?.let { "Additives: $it" },
            label?.processing?.let { "NOVA $it" },
        )
        if (counts.isNotEmpty()) Text(counts.joinToString(" · "), fontSize = 14.sp)
        label?.context?.forEach { Text(contextName(it), fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
        if (grade != null) {
            Text(stringResource(R.string.ui_eisen_food_grade_scope), color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (grade != null) Text(if (label.source == LabelSource.REVIEWED) stringResource(R.string.ui_label_checked) else stringResource(R.string.ui_automatic), color = EisenColors.MutedForeground)
            Text(title, color = EisenColors.Primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun LabelSheet(food: Food, label: FoodLabel?, dispatch: (Msg) -> Unit, comparison: @Composable () -> Unit = {}, close: () -> Unit) {
    var request by rememberSaveable(food.id) { mutableStateOf(false) }
    BackHandler { if (request) request = false else close() }
    FoodSheet(if (label?.grade == null) "Why no grade?" else "How we got this grade", close) {
        Text(food.name, fontWeight = FontWeight.Bold)
        comparison()
        if (label != null) LabelExplanation(food, label) else Text(stringResource(R.string.ui_no_nutrition_label_available_for_this_product))
        val action = when {
            label.needsGrade() -> "Request a grade"
            label?.source == LabelSource.REVIEWED -> "Report a label change"
            else -> "Request a score review"
        }
        SecondaryButton(action) { request = true }
    }
    if (!request) return
    if (label.needsGrade()) GradeRequestPreview(listOf(food), dispatch) { request = false }
    else RequestSheet("Score review", 1, food.barcode != null, "What should we check? (optional)", dispatch, { request = false }) { barcode, note ->
        listOf(scoreRequest(food, label, barcode, note))
    }
}

@Composable
internal fun GradeRequestPreview(foods: List<Food>, dispatch: (Msg) -> Unit, close: () -> Unit) {
    RequestSheet(
        if (foods.size == 1) "Grade request" else "Grade requests",
        foods.size, foods.any { it.barcode != null }, "What should we check? (optional)", dispatch, close,
    ) { barcode, note -> gradeRequests(foods, barcode, note) }
}

@Composable
private fun LabelExplanation(food: Food, label: FoodLabel) {
    val source = when (label.source) {
        LabelSource.USDA -> "USDA FoodData Central · ${food.id.removePrefix("fdc:")}. Salt is sodium × 2.5." +
            if (label.unit == FoodUnit.ML) " Values per 100 g approximate 100 ml." else ""
        LabelSource.OFF -> "Open Food Facts · matched by barcode ${food.barcode}. Community data can differ from the pack."
        LabelSource.REVIEWED -> "Manufacturer’s German label · ${food.barcode}. Checked December 2026 using the same scoring rules."
        LabelSource.EXCLUDED -> "Alcoholic drinks above 1.2% vol are outside this check; drinks with unconfirmed alcohol content may also be excluded."
    }
    Text(source)
    val url = when (label.source) {
        LabelSource.USDA -> "https://fdc.nal.usda.gov/food-details/${food.id.removePrefix("fdc:")}/nutrients"
        LabelSource.OFF -> "https://world.openfoodfacts.org/product/${food.barcode}"
        LabelSource.REVIEWED -> when (food.barcode) {
            "4104060030772" -> "https://www.andechser-natur.de/de/bio-produkte/bio-skyr-natur-fettfrei-400g"
            "4014400400007" -> "https://www.toffifee.de/de/ueber-toffifee"
            "4104420230866" -> "https://www.alnatura.de/produkte/eiweissbrot-200337"
            "4066447893229" -> "https://www.dm.de/p/d/3066256/sportness-protein-fruit-gums"
            "4105250029002" -> "https://www.augustiner-braeu.de/unser-bier"
            else -> null
        }
        LabelSource.EXCLUDED -> null
    }
    if (url != null) {
        val style = TextLinkStyles(SpanStyle(color = EisenColors.Primary, textDecoration = TextDecoration.Underline))
        Text(buildAnnotatedString { withLink(LinkAnnotation.Url(url, style)) { append("View source") } }, Modifier.padding(vertical = 12.dp))
    }
    if (label.source != LabelSource.EXCLUDED) {
        Text("Per 100 ${label.unit.label}", fontWeight = FontWeight.Bold)
        for ((name, value) in label.nutrientNames.zip(label.values)) {
            Text("${name} · ${value?.let { labelNumber(it) + " g" } ?: "unknown"}", fontWeight = FontWeight.SemiBold)
        }
        label.scoreInputs?.let { inputs ->
            Text("Energy · ${inputs.energyKj?.let { labelNumber(it) + " kJ" } ?: "unknown"}")
            Text("Protein · ${inputs.protein?.let { labelNumber(it) + " g" } ?: "unknown"}")
            val fibre = inputs.fibre?.let { labelNumber(it) + " g" }
                ?: inputs.fibreUpperBound?.let { "≤${labelNumber(it)} g (reviewed upper bound)" } ?: "unknown"
            Text("Fibre · $fibre")
            Text("Fruit, vegetables, legumes · ${inputs.fruitVegLegumes?.let { labelNumber(it) + "%" } ?: "unknown"}")
            if (inputs.category == io.github.alexanderop.eisen.feature.food.ScoreCategory.FAT_NUT_SEED)
                Text("Total fat · ${inputs.fat?.let { labelNumber(it) + " g" } ?: "unknown"}")
        }
        Text(stringResource(R.string.shared_eisen_food_polyols, label.polyols?.let { labelNumber(it) + " g" } ?: stringResource(R.string.shared_eisen_food_unknown)))
        label.context.forEach { context ->
            Column {
                Text(contextName(context), fontWeight = FontWeight.SemiBold)
                Text(stringResource(when (context) {
                    LabelContext.HIGH_POLYOLS -> R.string.ui_eisen_food_high_polyols_explanation
                    LabelContext.SWEETENERS -> R.string.ui_eisen_food_sweeteners_explanation
                    LabelContext.ULTRA_PROCESSED -> R.string.ui_eisen_food_processing_explanation
                    LabelContext.COLLAGEN_OR_GELATIN -> R.string.ui_eisen_food_protein_explanation
                }), color = EisenColors.MutedForeground)
            }
        }
        if (label.grade != null) {
            Text("Eisen grade ${label.grade} · Points: ${label.points ?: "unknown"}", fontWeight = FontWeight.Bold)
            if (label.points == null) Text(stringResource(R.string.ui_eisen_food_grade_stable))
            if (label.nutritionScore?.fromOff == true) Text(stringResource(R.string.ui_eisen_food_off_score))
            if (label.nutritionScore?.estimated == true) Text(stringResource(R.string.ui_eisen_food_estimated_score))
        } else Text(stringResource(R.string.ui_all_three_values_are_needed_missing_values_don_t_count_as_zero))
        Text(stringResource(R.string.ui_uk_front_of_pack_thresholds_eisen_gives_low_0_points_medium_1_and))
        Text(stringResource(R.string.ui_compare_similar_foods_this_check_leaves_out_protein_fibre_additiv))
    }
    Text(stringResource(R.string.ui_macro_percentages_estimate_the_share_of_energy_from_protein_carbs))
    if (label.ingredients != null || label.additives != null || label.ingredientText != null || label.processing != null) {
        Text(stringResource(R.string.ui_open_food_facts_product_details), fontWeight = FontWeight.Bold)
        Text("Ingredients: ${label.ingredients ?: "unknown"} · Additives: ${label.additives ?: "unknown"}")
        label.processing?.let { Text("Processing · NOVA group $it of 4") }
        label.ingredientText?.let { Text(it) }
        Text(stringResource(R.string.ui_check_the_package_for_allergens_and_the_current_recipe), color = EisenColors.MutedForeground)
    }
}


@Composable
internal fun contextName(context: LabelContext): String = stringResource(when (context) {
    LabelContext.HIGH_POLYOLS -> R.string.ui_eisen_food_high_polyols
    LabelContext.SWEETENERS -> R.string.ui_eisen_food_sweeteners
    LabelContext.ULTRA_PROCESSED -> R.string.ui_eisen_food_processing
    LabelContext.COLLAGEN_OR_GELATIN -> R.string.ui_eisen_food_protein_source
})
