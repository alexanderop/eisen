package io.github.alexanderop.eisen.feature.share.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.core.ui.EisenColors
import kotlinx.coroutines.launch

/** Record just the preview, never the underlying screen, the user's meals or the next visit. */
@Composable
internal fun FinishShare(card: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }) { card() }
    Text("Only this card will be shared. Food and plans stay private.", color = EisenColors.MutedForeground)
    if (failed) Text("Couldn’t share the card. Try again.", color = EisenColors.Destructive)
    Button(enabled = !busy, onClick = {
        busy = true
        scope.launch {
            failed = runCatching {
                val bitmap = layer.toImageBitmap().asAndroidBitmap()
                shareFile(context, "eisen-workout.png", "Workout recap", "image/png") { bitmap.writePng(it) }
            }.isFailure
            busy = false
        }
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Share card") }
}
