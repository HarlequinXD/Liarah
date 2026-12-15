package com.harlequinxd.liarah.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.harlequinxd.liarah.brain.Mood

/**
 * Liarah, drawn procedurally: lavender hair, soft face, a little pink hair clip.
 * Her eyes, blush and mouth follow her mood, she blinks, and she sways while talking.
 */
@Composable
fun LiarahAvatar(mood: Mood, size: Dp, modifier: Modifier = Modifier, talking: Boolean = false, ring: Boolean = true) {
    val tr = rememberInfiniteTransition(label = "avatar")
    val blink by tr.animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(keyframes {
            durationMillis = 4200
            1f at 0; 1f at 3900; 0.1f at 4000; 1f at 4100
        }),
        label = "blink",
    )
    val bob by tr.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(if (talking) 380 else 2400), RepeatMode.Reverse), label = "bob",
    )

    Canvas(modifier.size(size).semantics { contentDescription = "Liarah looks ${mood.label.lowercase()}" }) {
        val w = this.size.width
        val h = this.size.height
        fun x(f: Float) = w * f
        fun y(f: Float) = h * f

        if (ring) drawCircle(Color(0xFFEADFFF), w / 2f)

        translate(0f, bob * h * (if (talking) 0.012f else 0.006f)) {
            // back hair
            drawPath(Path().apply {
                moveTo(x(.19f), y(.63f))
                cubicTo(x(.14f), y(.28f), x(.33f), y(.12f), x(.5f), y(.12f))
                cubicTo(x(.69f), y(.12f), x(.86f), y(.28f), x(.81f), y(.63f))
                cubicTo(x(.79f), y(.8f), x(.72f), y(.88f), x(.69f), y(.91f))
                lineTo(x(.31f), y(.91f))
                cubicTo(x(.28f), y(.88f), x(.21f), y(.8f), x(.19f), y(.63f))
                close()
            }, Lia.Hair)
            // face
            drawOval(Lia.Skin, Offset(x(.28f), y(.28f)), Size(x(.44f), y(.5f)))
            // bangs
            drawPath(Path().apply {
                moveTo(x(.27f), y(.48f))
                cubicTo(x(.3f), y(.27f), x(.47f), y(.2f), x(.6f), y(.24f))
                cubicTo(x(.7f), y(.27f), x(.74f), y(.37f), x(.72f), y(.47f))
                cubicTo(x(.63f), y(.37f), x(.47f), y(.34f), x(.27f), y(.48f))
                close()
            }, Lia.HairShade)
            // hair clip
            drawPath(Path().apply {
                moveTo(x(.69f), y(.17f)); lineTo(x(.74f), y(.13f)); lineTo(x(.79f), y(.18f)); lineTo(x(.74f), y(.23f)); close()
            }, Lia.Pink)

            val eyeY = y(.55f)
            val lx = x(.4f)
            val rx = x(.6f)
            val stroke = Stroke(width = w * 0.03f, cap = StrokeCap.Round)
            val happyEyes = mood == Mood.BUBBLY || mood == Mood.LOVING || mood == Mood.HAPPY

            if (happyEyes && blink > 0.5f) {
                // ^^ smiling eyes
                for (cx in listOf(lx, rx)) {
                    drawPath(Path().apply {
                        moveTo(cx - x(.045f), eyeY + y(.01f)); quadraticTo(cx, eyeY - y(.04f), cx + x(.045f), eyeY + y(.01f))
                    }, Lia.Plum, style = stroke)
                }
            } else {
                for (cx in listOf(lx, rx)) {
                    val eh = y(.06f) * blink.coerceAtLeast(0.12f) * (if (mood == Mood.SAD) 0.8f else 1f)
                    drawOval(Lia.Plum, Offset(cx - x(.03f), eyeY - eh / 2), Size(x(.06f), eh))
                    if (blink > 0.5f) drawCircle(Color.White, x(.011f), Offset(cx + x(.012f), eyeY - eh * 0.2f))
                }
            }
            if (mood == Mood.POUTY || mood == Mood.SAD) {
                // worried brows
                drawLine(Lia.HairShade, Offset(lx - x(.05f), eyeY - y(.07f)), Offset(lx + x(.04f), eyeY - y(.09f)), w * 0.022f, StrokeCap.Round)
                drawLine(Lia.HairShade, Offset(rx - x(.04f), eyeY - y(.09f)), Offset(rx + x(.05f), eyeY - y(.07f)), w * 0.022f, StrokeCap.Round)
            }

            // blush (stronger when shy / loving)
            val blushA = when (mood) { Mood.SHY, Mood.LOVING -> 0.95f; Mood.BUBBLY -> 0.75f; else -> 0.5f }
            drawOval(Lia.Cheek.copy(alpha = blushA), Offset(x(.31f), y(.6f)), Size(x(.09f), y(.05f)))
            drawOval(Lia.Cheek.copy(alpha = blushA), Offset(x(.6f), y(.6f)), Size(x(.09f), y(.05f)))

            // mouth
            val my = y(.68f)
            when (mood) {
                Mood.POUTY -> drawLine(Lia.Rose, Offset(x(.46f), my), Offset(x(.54f), my - y(.005f)), w * 0.025f, StrokeCap.Round)
                Mood.SAD -> drawPath(Path().apply { moveTo(x(.45f), my + y(.015f)); quadraticTo(x(.5f), my - y(.02f), x(.55f), my + y(.015f)) }, Lia.Rose, style = stroke)
                Mood.BUBBLY -> drawPath(Path().apply {
                    moveTo(x(.44f), my - y(.01f)); quadraticTo(x(.5f), my + y(.06f), x(.56f), my - y(.01f)); close()
                }, Lia.Rose)
                Mood.SHY -> drawPath(Path().apply { moveTo(x(.47f), my); quadraticTo(x(.5f), my + y(.02f), x(.53f), my) }, Lia.Rose, style = stroke)
                else -> drawPath(Path().apply { moveTo(x(.45f), my - y(.005f)); quadraticTo(x(.5f), my + y(.035f), x(.55f), my - y(.005f)) }, Lia.Rose, style = stroke)
            }
            if (mood == Mood.LOVING) {
                translate(x(.74f), y(.36f)) { drawPath(heartPath(Size(x(.12f), y(.11f))), Lia.Pink) }
            }
        }
    }
}
