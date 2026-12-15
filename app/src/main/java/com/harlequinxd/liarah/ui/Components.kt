package com.harlequinxd.liarah.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/** Heart path filling a w×h box. */
fun heartPath(size: Size): Path {
    val w = size.width
    val h = size.height
    return Path().apply {
        moveTo(w * 0.5f, h * 0.95f)
        cubicTo(w * 0.2f, h * 0.7f, w * 0.0f, h * 0.5f, w * 0.03f, h * 0.28f)
        cubicTo(w * 0.06f, h * 0.06f, w * 0.3f, h * 0.0f, w * 0.5f, h * 0.2f)
        cubicTo(w * 0.7f, h * 0.0f, w * 0.94f, h * 0.06f, w * 0.97f, h * 0.28f)
        cubicTo(w * 1.0f, h * 0.5f, w * 0.8f, h * 0.7f, w * 0.5f, h * 0.95f)
        close()
    }
}

@Composable
fun HeartIcon(color: Color, modifier: Modifier = Modifier, filled: Boolean = true, size: Dp = 20.dp) {
    Canvas(modifier.size(size)) {
        val p = heartPath(this.size)
        if (filled) drawPath(p, color) else drawPath(p, color, style = Stroke(width = 2.dp.toPx()))
    }
}

/** Soft pastel backdrop with slowly drifting sparkles and hearts. */
@Composable
fun DreamyBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val t by rememberInfiniteTransition(label = "bg").animateFloat(
        0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val sparkles = remember {
        List(14) { i -> Triple((i * 0.137f + 0.05f) % 1f, (i * 0.291f + 0.1f) % 1f, i % 3) }
    }
    Box(modifier.fillMaxSize().background(Lia.background)) {
        Canvas(Modifier.fillMaxSize()) {
            sparkles.forEachIndexed { i, (x, y, kind) ->
                val yy = ((y - t * (0.15f + (i % 4) * 0.04f)) % 1f + 1f) % 1f
                val alpha = 0.25f + 0.2f * sin((t * 2 * PI + i).toFloat())
                val pos = Offset(x * size.width, yy * size.height)
                if (kind == 0) {
                    translate(pos.x, pos.y) { drawPath(heartPath(Size(14f, 13f)), Lia.Pink.copy(alpha = alpha)) }
                } else {
                    drawSparkle(pos, if (kind == 1) 7f else 5f, (if (kind == 1) Lia.Orchid else Lia.Pink).copy(alpha = alpha))
                }
            }
        }
        content()
    }
}

private fun DrawScope.drawSparkle(c: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + r); quadraticTo(c.x, c.y, c.x - r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - r); close()
    }
    drawPath(p, color)
}

@Composable
fun SoftCard(modifier: Modifier = Modifier, padding: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Lia.PinkLine, RoundedCornerShape(20.dp))
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun PrettyButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (enabled) Lia.button else Brush.linearGradient(listOf(Lia.PinkTrack, Lia.PinkTrack)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Color.White else Lia.PlumSoft, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun OutlineButton(text: String, modifier: Modifier = Modifier, color: Color = Lia.Rose, onClick: () -> Unit) {
    Box(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(Color.White)
            .border(1.5.dp, Lia.PinkLine, RoundedCornerShape(23.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Chip(text: String, bg: Color = Lia.PinkSoft, fg: Color = Lia.Plum, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 12.dp, vertical = 6.dp),
        color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height / 2)).background(Lia.PinkTrack)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).background(Lia.button))
    }
}

// ---------------------------------------------------------------- drawn icons

enum class NavIcon { CHAT, HOME, HEART, BOOK, GEAR }

@Composable
fun DrawnIcon(icon: NavIcon, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val s = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height
        when (icon) {
            NavIcon.CHAT -> drawPath(Path().apply {
                moveTo(w * .15f, h * .2f); lineTo(w * .85f, h * .2f); lineTo(w * .85f, h * .68f)
                lineTo(w * .4f, h * .68f); lineTo(w * .17f, h * .86f); lineTo(w * .17f, h * .68f)
                lineTo(w * .15f, h * .68f); close()
            }, color, style = s)
            NavIcon.HOME -> {
                drawPath(Path().apply {
                    moveTo(w * .14f, h * .48f); lineTo(w * .5f, h * .16f); lineTo(w * .86f, h * .48f)
                }, color, style = s)
                drawPath(Path().apply {
                    moveTo(w * .24f, h * .42f); lineTo(w * .24f, h * .84f); lineTo(w * .76f, h * .84f); lineTo(w * .76f, h * .42f)
                }, color, style = s)
                drawLine(color, Offset(w * .44f, h * .84f), Offset(w * .44f, h * .62f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * .44f, h * .62f), Offset(w * .56f, h * .62f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * .56f, h * .62f), Offset(w * .56f, h * .84f), s.width, StrokeCap.Round)
            }
            NavIcon.HEART -> drawPath(heartPath(Size(w * .9f, h * .85f)).apply { translate(Offset(w * .05f, h * .08f)) }, color, style = s)
            NavIcon.BOOK -> {
                drawRoundRect(color, Offset(w * .2f, h * .14f), Size(w * .6f, h * .72f), androidx.compose.ui.geometry.CornerRadius(4f), style = s)
                drawLine(color, Offset(w * .36f, h * .38f), Offset(w * .64f, h * .38f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * .36f, h * .54f), Offset(w * .58f, h * .54f), s.width, StrokeCap.Round)
            }
            NavIcon.GEAR -> {
                drawCircle(color, w * .14f, center, style = s)
                for (k in 0 until 8) {
                    val a = k * PI / 4
                    val c = center
                    drawLine(
                        color,
                        Offset(c.x + (w * .27f * kotlin.math.cos(a)).toFloat(), c.y + (h * .27f * sin(a)).toFloat()),
                        Offset(c.x + (w * .4f * kotlin.math.cos(a)).toFloat(), c.y + (h * .4f * sin(a)).toFloat()),
                        s.width, StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
fun BottomNav(current: Int, onSelect: (Int) -> Unit) {
    val items = listOf("Chat" to NavIcon.CHAT, "Her Life" to NavIcon.HOME, "Heart" to NavIcon.HEART, "Memories" to NavIcon.BOOK, "Settings" to NavIcon.GEAR)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        items.forEachIndexed { i, (label, icon) ->
            val selected = i == current
            val color = if (selected) Lia.Rose else Lia.PlumSoft
            Column(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .semantics { contentDescription = label }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DrawnIcon(icon, color)
                Text(label, color = color, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
            }
        }
    }
}
