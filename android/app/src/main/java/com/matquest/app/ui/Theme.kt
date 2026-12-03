/*
 * Theme.kt — MatQuest
 *
 * "Liquid Glass" tasarım dili, Android için. Android'de sistem düzeyinde bir cam malzemesi
 * olmadığından cam görünümü katmanlarla kurulur:
 *   1) arka planda kıtanın renginde yavaşça dalgalanan ışık lekeleri (LiquidBackground)
 *   2) üstünde yarı saydam, üstten alta solan beyaz dolgu (camın gövdesi)
 *   3) üst kenarda ışık yansıması (specular highlight) ve iki tonlu parlak kenar çizgisi
 *   4) isteğe bağlı renk tonu (tint) — seçili/vurgulu kartlar için
 */
package com.matquest.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.data.Continent
import com.matquest.app.game.HonorLevel
import com.matquest.app.game.Tone
import kotlin.math.cos
import kotlin.math.sin

fun hex(s: String): Color {
    val v = s.removePrefix("#").toLong(16)
    return Color(0xFF000000 or v)
}

object Palette {
    val green = hex("#3ddc97")
    val red = hex("#ff5c7a")
    val gold = hex("#ffd166")
    val cyan = hex("#7cf7ff")
    val pink = hex("#ff6ad5")
    val orange = hex("#ff9f43")
    val violet = hex("#9b7bff")
    val home = listOf(hex("#06122e"), hex("#2a1670"), hex("#0d4f6b"))
    val bossBg = listOf(hex("#1a0208"), hex("#5c0a1e"), hex("#8f1d3a"))
    val text = Color.White
    val dim = Color.White.copy(alpha = 0.66f)
}

val Continent.accentColor: Color get() = hex(accent)
val Continent.palette: List<Color> get() = colors.map { hex(it) }
val HonorLevel.color: Color get() = Color(0xFF000000 or this.hex.removePrefix("#").toLong(16))

fun Tone.color(): Color = when (this) {
    Tone.NEUTRAL -> Color.White
    Tone.GOOD -> Palette.green
    Tone.BAD -> Palette.red
    Tone.GOLD -> Palette.gold
    Tone.COOL -> Palette.cyan
    Tone.WARN -> Palette.orange
    Tone.PINK -> Palette.pink
}

// ───────────────────────────── Yazı

object Type {
    fun mono(size: TextUnit, weight: FontWeight = FontWeight.SemiBold) =
        TextStyle(fontFamily = FontFamily.Monospace, fontWeight = weight, fontSize = size, color = Palette.text)

    fun title(size: TextUnit) = TextStyle(fontWeight = FontWeight.Bold, fontSize = size, color = Palette.text)
    fun body(size: TextUnit = 15.sp, color: Color = Palette.text) = TextStyle(fontSize = size, color = color, lineHeight = size * 1.35f)
    val caption = TextStyle(fontSize = 12.sp, color = Palette.dim)
}

@Composable
fun MatQuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.cyan,
            secondary = Palette.violet,
            tertiary = Palette.gold,
            background = Palette.home[0],
            surface = hex("#141233"),
            onPrimary = hex("#06122e"),
            error = Palette.red,
        ),
        content = content,
    )
}

// ───────────────────────────── Cam

/**
 * Sıvı cam yüzeyi. [tint] verilirse cam o renge bürünür (seçili / vurgulu durum).
 */
fun Modifier.glass(tint: Color? = null, radius: Dp = 24.dp, strength: Float = 1f): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.16f * strength), Color.White.copy(alpha = 0.05f * strength))
            )
        )
        .then(if (tint != null) Modifier.background(tint.copy(alpha = 0.20f)) else Modifier)
        .drawWithContent {
            drawContent()
            // üst kenardaki ışık yansıması
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.22f * strength),
                    0.18f to Color.Transparent,
                    endY = size.height,
                )
            )
        }
        .border(
            1.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.55f),
                    (tint ?: Color.White).copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.28f),
                )
            ),
            shape,
        )
}

/** Hareketli sıvı arka plan: koyu degrade + yavaşça dolaşan ışık lekeleri. */
@Composable
fun LiquidBackground(colors: List<Color>, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "bg")
    val phase by t.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val c0 = colors.getOrElse(0) { Palette.home[0] }
    val c1 = colors.getOrElse(1) { Palette.home[1] }
    val c2 = colors.getOrElse(2) { Palette.home[2] }
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(c0, c1.copy(alpha = 0.9f).compositeOver(c0), c0)))
        val w = size.width
        val h = size.height
        val r = maxOf(w, h)
        fun blob(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), Offset(cx, cy), radius),
                radius = radius,
                center = Offset(cx, cy),
            )
        }
        blob(c2, w * (0.25f + 0.15f * cos(phase)), h * (0.22f + 0.08f * sin(phase * 2)), r * 0.55f, 0.55f)
        blob(c1, w * (0.85f + 0.10f * sin(phase)), h * (0.55f + 0.10f * cos(phase)), r * 0.50f, 0.65f)
        blob(Palette.pink, w * (0.15f + 0.10f * sin(phase + 1f)), h * (0.88f + 0.05f * cos(phase)), r * 0.35f, 0.18f)
        blob(Palette.cyan, w * (0.70f + 0.12f * cos(phase + 2f)), h * (0.08f + 0.04f * sin(phase)), r * 0.30f, 0.14f)
    }
}

private fun Color.compositeOver(bg: Color): Color {
    val a = alpha
    return Color(
        red = red * a + bg.red * (1 - a),
        green = green * a + bg.green * (1 - a),
        blue = blue * a + bg.blue * (1 - a),
        alpha = 1f,
    )
}
