package io.github.alexanderop.eisen.core.ui

import androidx.compose.ui.platform.testTag
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.TypedAffixes
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.stepFor
import io.github.alexanderop.eisen.core.typedWeightSnap
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.typedAffixes
import io.github.alexanderop.eisen.core.NumberEntry
import io.github.alexanderop.eisen.core.NumberEntryEvent
import io.github.alexanderop.eisen.core.numberEntryAfter
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * An icon from SVG path data on a 24×24 grid. `filled` paths are filled, the others are
 * drawn as 2px round strokes, which is how the Lucide icons of the PWA are made.
 */
fun pathIcon(name: String, vararg paths: String, filled: Boolean = false): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        for (data in paths) {
            val nodes = PathParser().parsePathString(data).toNodes()
            if (filled) addPath(nodes, fill = SolidColor(Color.Black))
            else addPath(
                nodes,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
            )
        }
    }.build()

/** Pair with visible text. Compact controls keep the label at large font scales. */
@Composable
fun LeadingIcon(icon: ImageVector, tint: Color = LocalContentColor.current) {
    if (!largeText()) Icon(icon, null, Modifier.padding(end = 6.dp).size(18.dp), tint = tint)
}

/** Icons shared by actions, metrics and navigation. */
object Icons {
    val Play = pathIcon("Play", "M7 4.5v15l12-7.5z")
    val Resume = pathIcon("Resume", "M3 9a9 9 0 1 1 1 9 M3 4v5h5 M10 8v8l6-4z")
    val Calendar = pathIcon("Calendar", "M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2 M7 3v4 M17 3v4 M3 10h18")
    val Activity = pathIcon("Activity", "M2 12h5l3-9 4 18 3-9h5")
    val Undo = pathIcon("Undo", "M8 4l-6 6 6 6 M2 10h12q7 0 7 9")
    val Skip = pathIcon("Skip", "M5 5v14l11-7z M19 5v14")
    val Finish = pathIcon("Finish", "M5 22V4q4-3 8 0t8 0v10q-4 3-8 0t-8 0 M5 9q4-3 8 0t8 0 M13 4v10")
    val AddSet = pathIcon("AddSet", "M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20 M7 12h10 M12 7v10")
    val AddExercise = pathIcon("AddExercise", "M2 14h2m0-4v8m3-10v12m0-6h10m0-3v9m3-8v6m0-4h2 M14 5h7 M17.5 1.5v7")
    val Later = pathIcon("Later", "M3 12a9 9 0 1 1 3 7 M12 7v5l3 2 M2 16h6v6 M8 16l-6 6")
    val Previous = pathIcon("Previous", "M3 10a9 9 0 1 1 1 7 M3 5v5h5 M12 7v5l4 2")
    val First = pathIcon("First", "M10 4q1 8 8 9-7 1-8 9-1-8-8-9 7-1 8-9Z M19 2v6 M16 5h6")
    val Goal = pathIcon("Goal", "M20 8a9 9 0 1 0 1 5 M15 8a5 5 0 1 0 2 5 M9 11l3 3 9-10")
    val Streak = pathIcon("Streak", "M12 2q2 7-3 10l-2-5Q3 12 4 16a8 8 0 0 0 16-2q0-6-8-12Z M9 20q-1-3 3-6 4 3 3 6")
    val Trend = pathIcon("Trend", "M3 17l6-6 4 4 8-9 M14 6h7v7")
    val Up = pathIcon("Up", "M12 20V4 M5 11l7-7 7 7")
    val Sets = pathIcon("Sets", "M3 7l9-4 9 4-9 4z M3 12l9 4 9-4 M3 17l9 4 9-4")
    val Plan = pathIcon("Plan", "M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2 M7 3v4 M17 3v4 M3 10h18 M9 15h6 M12 12v6")
    val Trophy = pathIcon("Trophy", "M6 3H18V9A6 6 0 0 1 6 9Z", "M6 5H2V7Q2 11 6 11M18 5H22V7Q22 11 18 11M12 15V21M7 21H17")
    val Home = pathIcon("Home", "M3 11.5 12 4l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z", filled = true)
    val Workouts = pathIcon("Workouts", "M2 10h2v4H2zM5 7h3v10H5zM9 11h6v2H9zM16 7h3v10h-3zM20 10h2v4h-2z", filled = true)
    val History = pathIcon("History", "M5 4h14v3H5zM5 10.5h14v3H5zM5 17h14v3H5z", filled = true)
    val Progress = pathIcon("Progress", "M4 20V10h3.5v10zM10.25 20V4h3.5v16zM16.5 20v-7H20v7z", filled = true)
    val Timer = pathIcon(
        "Timer",
        "M12 5a8.5 8.5 0 1 1 0 17a8.5 8.5 0 1 1 0-17zM12 7.5a6 6 0 1 0 0 12a6 6 0 1 0 0-12z",
        "M9.5 1.5h5v2.2h-5z",
        "M11 9.5h2v4.5h-2z",
        filled = true,
    )
    val Settings = pathIcon("Settings", "M4 6h9v2H4zM17 6h3v2h-3zM13 4.5h3v5h-3zM4 16h3v2H4zM11 16h9v2h-9zM7 14.5h3v5H7z", filled = true)
    // A fork and a knife, filled like the other tabs.
    val Food = pathIcon(
        "Food",
        "M5 3h1.5v5.5H5zM7.75 3h1.5v5.5h-1.5zM10.5 3H12v5.5h-1.5zM5 8h7v1.5a2.5 2.5 0 0 1-2.5 2.5H9.25V21h-1.5v-9H7.5A2.5 2.5 0 0 1 5 9.5z",
        "M15.5 3C18 3 19 6 19 9.5V13h-1.75v8H15.5z",
        filled = true,
    )
    // Lucide's settings: the gear that opens Settings from Home.
    val Gear = pathIcon(
        "Gear",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
    )
    val Minus = pathIcon("Minus", "M5 12h14")
    val Scale = pathIcon("Scale", "M5 3h14q2 0 2 2v14q0 2-2 2H5q-2 0-2-2V5q0-2 2-2Z", "M7 9q5-4 10 0", "m12 13 2-4")
    val Plus = pathIcon("Plus", "M5 12h14", "M12 5v14")
    val Close = pathIcon("Close", "M18 6 6 18", "m6 6 12 12")
    val Search = pathIcon("Search", "m21 21-4.34-4.34", "M11 3a8 8 0 1 0 0 16 8 8 0 1 0 0-16z")
    // Lucide's hourglass.
    val Hourglass = pathIcon(
        "Hourglass",
        "M5 22h14",
        "M5 2h14",
        "M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22",
        "M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2",
    )
    val Back = pathIcon("Back", "m12 19-7-7 7-7", "M19 12H5")
    val ChevronLeft = pathIcon("ChevronLeft", "m15 18-6-6 6-6")
    val ChevronRight = pathIcon("ChevronRight", "m9 18 6-6-6-6")
    val ChevronUp = pathIcon("ChevronUp", "m18 15-6-6-6 6")
    val ChevronDown = pathIcon("ChevronDown", "m6 9 6 6 6-6")
    /** A list being ticked off: the habits. */
    val Habits = pathIcon("Habits", "M11 6h10M11 12h10M11 18h10M3 6l1.5 1.5L7.5 4.5M3 12l1.5 1.5 3-3M3 18l1.5 1.5 3-3")
    val Check = pathIcon("Check", "M20 6 9 17l-5-5")
    val Trash = pathIcon("Trash", "M3 6h18", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
    val Pencil = pathIcon("Pencil", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4")
}

private val images = HashMap<String, ImageBitmap?>()

/** The picture of an exercise from the shared assets. Null when it has none. */
@Composable
fun exerciseBitmap(image: String?): ImageBitmap? {
    if (image?.startsWith("figure:") == true) return figureStill(image.removePrefix("figure:"))
    if (image == null) return null
    val context = LocalContext.current
    return remember(image) {
        images.getOrPut(image) {
            runCatching { context.assets.open("exercises/$image.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
}

/** A list thumbnail, or the first letter for a custom exercise. */
@Composable
fun ExerciseTile(image: String?, name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val bitmap = exerciseBitmap(image)
    Box(
        modifier.size(size).testTag("exercise-picture:$name").clip(RoundedCornerShape(10.dp)).background(if (bitmap != null) EisenColors.Card else EisenColors.Muted),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(1.dp))
        } else {
            Text(name.take(1).uppercase(), color = EisenColors.MutedForeground, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
        }
    }
}

/** A wide picture of an exercise as the header of a card. Draws nothing without an image. */
@Composable
fun ExerciseBanner(image: String?, modifier: Modifier = Modifier) {
    val bitmap = exerciseBitmap(image) ?: return
    Box(
        modifier.fillMaxWidth().aspectRatio(16f / 7f).clip(RoundedCornerShape(12.dp)).background(EisenColors.Card),
        contentAlignment = Alignment.Center,
    ) {
        Image(bitmap, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.padding(8.dp))
    }
}

/**
 * Changes a number with thumb-sized buttons: weights, sets, reps, seconds. Like the number
 * controls of other apps it also takes a typed value (tap the number), repeats while + or − is
 * held, and moves step by step when the number is dragged sideways.
 *
 * - [snap]: the grid a typed number is rounded to. The buttons always move by [step].
 * - [large]: the big number of the settings sheets.
 * - [typedSuffix]: shown after the typed number when [format] does not show the plain number,
 *   such as a time "1:30" that is typed in seconds.
 * - [autoFocus]: starts with the keyboard open. [onDone] gets the final value after the keyboard's Done key.
 */
@Composable
fun Stepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    step: Double,
    label: String,
    modifier: Modifier = Modifier,
    min: Double = 0.0,
    max: Double = Double.POSITIVE_INFINITY,
    format: (Double) -> String = { formatNumber(it) },
    snap: Double = step,
    large: Boolean = false,
    typedSuffix: String? = null,
    autoFocus: Boolean = false,
    onDone: ((Double) -> Unit)? = null,
) = NumberStepper(value, onValueChange, step, label, modifier, min, max, format, snap, large, typedSuffix, autoFocus, onDone, whole = false)

/** A stepper for whole numbers: sets, reps, seconds. */
@Composable
fun IntStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    step: Int = 1,
    min: Int = 0,
    max: Int = Int.MAX_VALUE,
    format: (Int) -> String = { it.toString() },
    snap: Int = step,
    large: Boolean = false,
    typedSuffix: String? = null,
    autoFocus: Boolean = false,
    onDone: ((Int) -> Unit)? = null,
) = NumberStepper(
    value = value.toDouble(),
    onValueChange = { onValueChange(it.roundToInt()) },
    step = step.toDouble(),
    label = label,
    modifier = modifier,
    min = min.toDouble(),
    max = max.toDouble(),
    format = { format(it.roundToInt()) },
    snap = snap.toDouble(),
    large = large,
    typedSuffix = typedSuffix,
    autoFocus = autoFocus,
    onDone = onDone?.let { done -> { done(it.roundToInt()) } },
    whole = true,
)

const val ADDED_WEIGHT_HINT = "For a dip belt or a weight vest. Counts on top of your bodyweight."

/** The weight added to a bodyweight exercise. 0 is "None": the lifter adds nothing by default. */
@Composable
fun AddedWeightStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
    label: String = "added weight",
    large: Boolean = false,
    autoFocus: Boolean = false,
    onDone: ((Double) -> Unit)? = null,
) =
    Stepper(
        value = value,
        onValueChange = onValueChange,
        step = stepFor(Equipment.BODYWEIGHT, unit),
        label = label,
        modifier = modifier,
        min = 0.0,
        max = MAX_WEIGHT,
        format = { fmtAdded(it, unit) },
        snap = typedWeightSnap(Equipment.BODYWEIGHT, unit),
        large = large,
        autoFocus = autoFocus,
        onDone = onDone,
    )

private const val FIRST_REPEAT_MS = 400L
private const val SECOND_REPEAT_MS = 250L
private const val FASTEST_REPEAT_MS = 60L
private const val MAX_TYPED_LENGTH = 8
private val ScrubDistance = 24.dp
private val NumberShape = RoundedCornerShape(12.dp)
private val SmallNumber = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
private val LargeNumber = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.68).sp, textAlign = TextAlign.Center)

/** The value as last sent, so steps that come faster than the next recomposition still add up. */
private class Latest(var value: Double)

private fun typedText(value: Double, whole: Boolean): String = if (whole) value.roundToLong().toString() else formatNumber(value)

@Composable
private fun NumberStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    step: Double,
    label: String,
    modifier: Modifier,
    min: Double,
    max: Double,
    format: (Double) -> String,
    snap: Double,
    large: Boolean,
    typedSuffix: String?,
    autoFocus: Boolean,
    onDone: ((Double) -> Unit)?,
    whole: Boolean,
) {
    val haptics = rememberHaptics()
    val latest = remember { Latest(value) }
    latest.value = value
    val change by rememberUpdatedState(onValueChange)
    // Showing the number, or typing over it: see `NumberEntry`.
    var entry by remember { mutableStateOf(if (autoFocus) NumberEntry.Typing(value, typedText(value, whole)) else NumberEntry.Showing) }

    fun send(next: Double) {
        latest.value = next
        change(next)
    }

    fun enter(event: NumberEntryEvent) {
        val step = numberEntryAfter(entry, event, latest.value, min, max, snap)
        entry = step.entry
        step.send?.let(::send)
    }

    // Every valid keystroke is sent right away. Tapping "Save" does not take the focus from the
    // field, so a value kept back until the keyboard closes would be lost on the way.
    fun type(typed: String) = enter(NumberEntryEvent.Type(typed))

    fun finishTyping() = enter(NumberEntryEvent.Finish)

    fun startTyping() = enter(NumberEntryEvent.Start(latest.value, typedText(latest.value, whole)))

    /** One step from the latest value. False at the limit, so a held button stops. */
    fun stepBy(direction: Int): Boolean {
        finishTyping()
        val next = (latest.value + direction * step).coerceIn(min, max)
        if (next == latest.value) return false
        send(next)
        haptics.perform(Haptic.STEP)
        return true
    }
    val stepNow by rememberUpdatedState<(Int) -> Boolean> { stepBy(it) }

    val shown = format(value)
    // "+5kg" is typed as 5 between "+" and "kg". A value shown as a word ("None") borrows them from one step away.
    val probe = if (value + step <= max) value + step else value - step
    val (prefix, suffix) = if (typedSuffix != null) TypedAffixes("", typedSuffix)
    else typedAffixes(value, probe, format) { typedText(it, whole) }
    val style = if (large) LargeNumber else SmallNumber
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val typing = entry as? NumberEntry.Typing
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        RepeatButton(Icons.Minus, "Decrease $label", enabled = value > min) { stepNow(-1) }
        Box(
            Modifier
                .widthIn(min = if (large) 132.dp else 84.dp)
                .heightIn(min = 48.dp)
                .clip(NumberShape)
                .then(
                    if (typing != null) {
                        Modifier.background(EisenColors.Muted)
                    } else {
                        Modifier
                            .semantics {
                                contentDescription = "$label $shown"
                                customActions = listOf(
                                    CustomAccessibilityAction("Increase $label") { stepNow(1) },
                                    CustomAccessibilityAction("Decrease $label") { stepNow(-1) },
                                )
                            }
                            .clickable(role = Role.Button, onClickLabel = "Edit value") { startTyping() }
                            // Sideways only, so a vertical drag still scrolls the page or pulls the sheet down.
                            .pointerInput(rtl) {
                                val distance = ScrubDistance.toPx()
                                var travelled = 0f
                                detectHorizontalDragGestures(onDragStart = { travelled = 0f }) { change, dx ->
                                    change.consume()
                                    travelled += if (rtl) -dx else dx
                                    while (abs(travelled) >= distance) {
                                        val direction = if (travelled > 0) 1 else -1
                                        travelled -= direction * distance
                                        stepNow(direction)
                                    }
                                }
                            }
                    },
                )
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (typing != null) {
                NumberField(
                    initial = typing.text,
                    prefix = prefix,
                    suffix = suffix,
                    style = style,
                    label = label,
                    whole = whole,
                    allowMinus = min < 0,
                    onType = ::type,
                    onFinish = ::finishTyping,
                    onDone = { typed ->
                        type(typed)
                        finishTyping()
                        onDone?.invoke(latest.value)
                    },
                )
            } else {
                Text(shown, style = style, maxLines = 1)
            }
        }
        RepeatButton(Icons.Plus, "Increase $label", enabled = value < max) { stepNow(1) }
    }
}

/** The number as a text field, with the whole text selected so typing replaces it. */
@Composable
private fun NumberField(
    initial: String,
    prefix: String,
    suffix: String,
    style: TextStyle,
    label: String,
    whole: Boolean,
    allowMinus: Boolean,
    onType: (String) -> Unit,
    onFinish: () -> Unit,
    onDone: (String) -> Unit,
) {
    val state = remember { TextFieldState(initial, TextRange(0, initial.length)) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val type by rememberUpdatedState(onType)
    val finish by rememberUpdatedState(onFinish)
    val done by rememberUpdatedState(onDone)

    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(state) { snapshotFlow { state.text.toString() }.collect { type(it) } }
    // Back closes the keyboard but leaves the field focused, so a closed keyboard ends the typing too.
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var keyboardSeen by remember { mutableStateOf(false) }
    LaunchedEffect(keyboardOpen) {
        if (keyboardOpen) keyboardSeen = true else if (keyboardSeen) finish()
    }
    // A sheet closed while typing keeps the typed number, or puts back the old one for garbage.
    DisposableEffect(Unit) { onDispose { finish() } }
    var hadFocus by remember { mutableStateOf(false) }

    val content = LocalContentColor.current
    val affix = style.copy(color = EisenColors.MutedForeground)
    BasicTextField(
        state = state,
        modifier = Modifier
            .focusRequester(focus)
            .onFocusChanged { if (it.isFocused) hadFocus = true else if (hadFocus) finish() }
            .semantics { contentDescription = label },
        textStyle = style.copy(color = content),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (whole) KeyboardType.Number else KeyboardType.Decimal,
            imeAction = ImeAction.Done,
            autoCorrectEnabled = false,
        ),
        onKeyboardAction = KeyboardActionHandler {
            keyboard?.hide()
            // The text as it is now: the last keystroke may not have reached onType yet.
            done(state.text.toString())
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = InputTransformation.maxLengthReject(MAX_TYPED_LENGTH).then(numberCharacters(whole, allowMinus)),
        cursorBrush = SolidColor(EisenColors.Primary),
        decorator = TextFieldDecorator { inner ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (prefix.isNotEmpty()) Text(prefix, style = affix, maxLines = 1)
                inner()
                if (suffix.isNotEmpty()) Text(suffix, style = affix, maxLines = 1)
            }
        },
    )
}

/** Keeps out what cannot be part of a number, such as letters from a pasted text or a hardware keyboard. */
private fun numberCharacters(whole: Boolean, allowMinus: Boolean) = InputTransformation {
    val fits = asCharSequence().all { char ->
        char in '0'..'9' || (!whole && (char == '.' || char == ',')) || (allowMinus && char == '-')
    }
    if (!fits) revertAllChanges()
}

/**
 * A round + or − button. A tap is one step. Held, it repeats after [FIRST_REPEAT_MS], faster and
 * faster down to [FASTEST_REPEAT_MS], until the finger lifts, slides away or the limit is reached.
 *
 * The press is Pressed, then Repeating once the first repeat stepped. Both live in the gesture below,
 * which ends with the touch: a Repeating press takes its lift away from the click (it consumes it first),
 * so the hold's steps get no tap on top, and nothing of it is left for the next TalkBack or keyboard click.
 */
@Composable
private fun RepeatButton(icon: ImageVector, description: String, enabled: Boolean, onStep: () -> Boolean) {
    val colors = IconButtonDefaults.filledTonalIconButtonColors()
    val step by rememberUpdatedState(onStep)
    Box(
        Modifier
            .size(52.dp)
            // Watches the press next to the click below, which keeps tap, keyboard and TalkBack working as usual.
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var repeating = false
                        val repeat = launch {
                            delay(FIRST_REPEAT_MS)
                            var gap = SECOND_REPEAT_MS
                            while (step()) {
                                repeating = true
                                delay(gap)
                                gap = (gap * 4 / 5).coerceAtLeast(FASTEST_REPEAT_MS)
                            }
                        }
                        try {
                            while (true) {
                                // Before the click below sees it, so a lift after repeating can be taken from it.
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (repeating) change.consume()
                                    break
                                }
                                if (change.isOutOfBounds(size, extendedTouchPadding)) break
                                // A scroll around took the touch.
                                if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) break
                            }
                        } finally {
                            repeat.cancel()
                        }
                    }
                }
            }
            .clip(CircleShape)
            .background(if (enabled) colors.containerColor else colors.disabledContainerColor)
            .clickable(enabled = enabled, role = Role.Button, interactionSource = null, indication = ripple()) { step() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (enabled) colors.contentColor else colors.disabledContentColor)
    }
}

/**
 * Bottom padding for the part of the keyboard that covers this layout. A tab sits above the bottom
 * bar, which the keyboard covers as well, so plain imePadding() would leave a gap of the bar's height.
 */
@Composable
fun Modifier.keyboardPadding(): Modifier {
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime.getBottom(density)
    var below by remember { mutableIntStateOf(0) }
    return onGloballyPositioned { layout ->
        val window = layout.findRootCoordinates().size.height
        below = (window - layout.positionInRoot().y - layout.size.height).roundToInt().coerceAtLeast(0)
    }.padding(bottom = with(density) { (keyboard - below).coerceAtLeast(0).toDp() })
}

enum class SetState { EMPTY, DONE, MISSED }

/** The corner of a pressed set, in percent: a circle is 50. */
private const val PRESSED_SET_CORNER = 30

/** How small a set starts when it is logged, before it springs to its size. */
private const val SETTLE_FROM = 0.82f

/**
 * One set of an exercise. Lime when all reps were done, an amber ring when reps were missed.
 * [badge] sits on its top-right edge: the reps in reserve of a rated set.
 *
 * Pressed, the circle squares its corners; logged, it pops and springs back into place. Both are
 * drawing only: the tap is handled on the frame it lands, and a second tap never waits for them.
 */
@Composable
fun SetButton(
    text: String,
    state: SetState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = text,
    badge: String? = null,
    hold: SetHold? = null,
) {
    val motion = MaterialTheme.motionScheme
    val background by animateColorAsState(
        when (state) {
            SetState.DONE -> EisenColors.Primary
            SetState.MISSED -> Color.Transparent
            SetState.EMPTY -> EisenColors.Muted
        },
        motion.fastEffectsSpec(),
        label = "set",
    )
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val corner by animateIntAsState(if (pressed) PRESSED_SET_CORNER else 50, motion.fastSpatialSpec(), label = "press")
    val shape = RoundedCornerShape(percent = corner)
    // Logged or changed: it starts a little small and springs to its size, so the set visibly lands.
    val settle = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(state) }
    LaunchedEffect(state) {
        if (state != shown && state != SetState.EMPTY) {
            settle.snapTo(SETTLE_FROM)
            settle.animateTo(1f, motion.defaultSpatialSpec())
        }
        shown = state
    }
    val content = when (state) {
        SetState.DONE -> EisenColors.OnPrimary
        SetState.MISSED -> EisenColors.Warn
        SetState.EMPTY -> EisenColors.MutedForeground
    }
    Box(modifier.widthIn(max = 68.dp).fillMaxWidth().aspectRatio(1f)) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { scaleX = settle.value; scaleY = settle.value }
                .clip(shape)
                .background(background)
                .then(if (state == SetState.MISSED) Modifier.border(2.dp, EisenColors.Warn, shape) else Modifier)
                .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .then(if (hold != null) Modifier.holdToPick(hold) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            // A hold such as "10:00" is longer than any count of reps.
            Text(text, color = content, fontWeight = FontWeight.Bold, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(10.sp, 20.sp), style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
        if (badge != null) {
            // Read as part of the description, not on its own.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-2).dp)
                    .clearAndSetSemantics { }
                    .heightIn(min = 20.dp)
                    .widthIn(min = 20.dp)
                    .clip(CircleShape)
                    .background(EisenColors.Background)
                    .border(1.5.dp, EisenColors.Primary, CircleShape)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge, color = EisenColors.Primary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 11.sp, maxLines = 1)
            }
        }
    }
}

/**
 * What holding a set does besides its tap. [start] is called with the set's bounds in the root once
 * the hold is long enough (with the finger down), or TalkBack's long press or [action] asks (without
 * one), and says whether numbers opened that follow the finger. Then every move goes to [move] (root,
 * and whether the finger is past the touch slop from where the hold began), and the end of the touch
 * to [lift] (where it let go) or [cancel] (the system took it). Either way the tap does not fire on
 * release. [label] is what TalkBack says a long press does, null for none; [action] the same as a custom action.
 */
class SetHold(
    val label: String?,
    val action: String?,
    val start: (anchor: Rect, fingerDown: Boolean) -> Boolean,
    val move: (at: Offset, slid: Boolean) -> Unit = { _, _ -> },
    val lift: (at: Offset) -> Unit = {},
    val cancel: () -> Unit = {},
)

/**
 * The hold of a set, next to its click: it watches the press without taking it, so the tap lands on the
 * frame it always did. The touch is claimed for the set ([LongPressClaim]), so the card around does not
 * lift itself for reordering; once the hold is long enough every touch is consumed here, before the
 * click, the card's swipe and the list's scroll see it. It only reports the touch: what it does is up to [SetHold].
 */
private fun Modifier.holdToPick(hold: SetHold): Modifier = composed {
    val current by rememberUpdatedState(hold)
    val claim = LocalLongPressClaim.current
    val holder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    fun bounds(): Rect? = holder[0]?.takeIf { it.isAttached }?.boundsInRoot()
    onPlaced { holder[0] = it }
        .semantics {
            hold.label?.let { label -> onLongClick(label) { bounds()?.let { current.start(it, false) } != null } }
            hold.action?.let { action -> customActions = listOf(CustomAccessibilityAction(action) { bounds()?.let { current.start(it, false) } != null }) }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                claim?.claim(down.id)
                val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                val layout = holder[0]?.takeIf { it.isAttached } ?: return@awaitEachGesture
                press.consume()
                val follows = current.start(layout.boundsInRoot(), true)
                var at = layout.localToRoot(press.position)
                // A touch that ends any other way than a lift (this gesture cut off, the set gone) is a cancel.
                var lifted = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == press.id } ?: break
                        // Compose reports a cancelled touch as a lift that is already consumed. Read before consuming below.
                        val cancelled = !change.pressed && change.isConsumed
                        event.changes.forEach { it.consume() }
                        if (layout.isAttached) at = layout.localToRoot(change.position)
                        if (cancelled) break
                        if (!change.pressed) {
                            lifted = true
                            if (follows) current.lift(at)
                            break
                        }
                        if (follows) current.move(at, (change.position - press.position).getDistance() > viewConfiguration.touchSlop)
                    }
                } finally {
                    if (follows && !lifted) current.cancel()
                }
            }
        }
}

@OptIn(ExperimentalMaterial3Api::class)
private val FULL_SHEET = setOf(SheetValue.Hidden, SheetValue.Expanded)

/**
 * The state of the app's bottom sheets: they open all the way and close all the way, never half.
 * What Material's deprecated `rememberModalBottomSheetState(skipPartiallyExpanded = true)` did: without
 * the half-open stop, the new flag about that stop changes nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberFullSheetState(): SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = FULL_SHEET)
