package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.FinishHighlight
import io.github.alexanderop.eisen.app.elm.FinishStyle
import io.github.alexanderop.eisen.core.ui.*
import kotlin.math.cos
import kotlin.math.sin

private val trophy = pathIcon("Trophy", "M6 3H18V9A6 6 0 0 1 6 9Z", "M6 5H2V7Q2 11 6 11M18 5H22V7Q22 11 18 11M12 15V21M7 21H17")
private val bolt = pathIcon("Bolt", "M14 2 4 14H11L10 22 20 10H13Z")

@Composable
internal fun FinishHero(highlight: FinishHighlight, poster: Boolean = false) {
    val quiet = highlight.style == FinishStyle.QUIET
    val accent = when (highlight.style) {
        FinishStyle.QUIET -> Color(0xffc7d7ff)
        FinishStyle.INTERVALS -> Color(0xffffb074)
        else -> EisenColors.Primary
    }
    val still = rememberReducedMotion() || poster
    val reveal = remember(highlight, still) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(reveal) { if (!still) reveal.animateTo(1f, tween(650)) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(if (poster) 174.dp else 208.dp), contentAlignment = Alignment.Center) {
            if (quiet) {
                Image(painterResource(R.drawable.today_night), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(.42f), Color.Transparent, EisenColors.Background))))
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    val radius = size.height * .44f
                    val origin = center + Offset(0f, 10.dp.toPx())
                    drawCircle(Brush.radialGradient(listOf(accent.copy(.32f), Color.Transparent), origin, radius * 2.15f), radius * 2.15f, origin)
                    val progress = reveal.value
                    for (ring in listOf(.88f, 1f)) {
                        drawCircle(accent.copy(.25f), radius * ring * (.75f + progress * .25f), origin, style = Stroke(1.dp.toPx()))
                    }
                    if (highlight.style == FinishStyle.INTERVALS) {
                        for (row in -1..1) {
                            val y = origin.y + radius * row * .54f
                            drawLine(accent.copy(.2f), Offset(0f, y + 24.dp.toPx()), Offset(size.width, y - 24.dp.toPx()), 2.dp.toPx())
                        }
                    }
                    if (highlight.style != FinishStyle.STANDARD) repeat(46) { i ->
                        val angle = i * 2.4f
                        val vector = Offset(cos(angle), sin(angle) * .59f)
                        val point = origin + vector * (radius * (.6f + progress * (.52f + (i * 13 % 15) / 18f)))
                        val color = (if (i % 5 == 0) Color.White else accent).copy(alpha = progress * (.35f + .1f * (i % 6)))
                        drawLine(color, point, point + vector * (3 + i % 6).dp.toPx(), 2.dp.toPx())
                    }
                }
                val image = exerciseBitmap(highlight.image ?: sessionPicture(highlight.sport))
                val art = Modifier.padding(top = 34.dp).fillMaxHeight(.95f).fillMaxWidth(.65f).graphicsLayer {
                    scaleX = .74f + .26f * reveal.value
                    scaleY = scaleX
                    rotationZ = (1 - reveal.value) * -10
                    alpha = .3f + .7f * reveal.value
                }
                if (image != null) {
                    val filter = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(1.38f, 1.38f, 1.38f, 1f) }) }
                    Image(image, null, art, colorFilter = filter)
                } else Icon(sportIcon(highlight.sport), null, art.padding(30.dp), tint = accent)
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val icon = when (highlight.style) {
                FinishStyle.RECORD -> trophy
                FinishStyle.INTERVALS -> bolt
                else -> null
            }
            if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = accent)
            Text(highlight.label.uppercase(), fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, color = accent)
        }
        FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.Center) {
            Text(highlight.value, Modifier.alignByBaseline(), fontSize = if (largeText()) 39.sp else 58.sp, lineHeight = 66.sp,
                letterSpacing = (-2).sp, fontWeight = FontWeight.Black)
            if (highlight.unit.isNotEmpty()) Text(highlight.unit, Modifier.alignByBaseline().padding(start = 5.dp),
                fontSize = if (largeText()) 21.sp else 29.sp, fontWeight = FontWeight.Bold)
        }
        Text(highlight.detail, Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
            textAlign = TextAlign.Center, color = EisenColors.Foreground)
    }
}
