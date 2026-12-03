/*
 * Components.kt — MatQuest
 *
 * Tekrar kullanılan cam bileşenler: kart, buton, hap (pill), parlayan ilerleme çubuğu,
 * istatistik kutusu, bölüm başlığı, ekran başlığı, cüzdan çubuğu ve bildirim (toast).
 */
package com.matquest.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matquest.app.game.AcademicRank
import com.matquest.app.game.GameEngine

/** Basılınca hafifçe içe göçen (cam "jöle" hissi) tıklanabilir alan. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.5f), label = "press")
    return this
        .scale(s)
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    padding: Dp = 18.dp,
    radius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().glass(tint, radius).padding(padding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Cam buton. [prominent] → dolu renkli "ana eylem" butonu. */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Palette.cyan,
    prominent: Boolean = false,
    enabled: Boolean = true,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val base = modifier
        .alpha(if (enabled) 1f else 0.45f)
        .pressable(enabled, onClick)
        .then(
            if (prominent) Modifier.clip(shape)
                .background(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0.72f))))
                .glass(null, 50.dp, 0.7f)
            else Modifier.glass(tint.copy(alpha = 0.6f), 50.dp)
        )
        .padding(if (small) PaddingValues(horizontal = 14.dp, vertical = 8.dp) else PaddingValues(horizontal = 20.dp, vertical = 13.dp))
    Box(base, contentAlignment = Alignment.Center) {
        Text(
            text,
            style = Type.title(if (small) 13.sp else 15.sp).copy(
                color = if (prominent) Color(0xFF0B0B1E) else Color.White,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
fun SectionLabel(text: String, color: Color = Palette.cyan, modifier: Modifier = Modifier) {
    Text("// ${text.uppercase()}", style = Type.mono(12.sp).copy(color = color), modifier = modifier.padding(top = 6.dp))
}

@Composable
fun Pill(text: String, color: Color = Palette.cyan, modifier: Modifier = Modifier) {
    Text(
        text,
        style = Type.mono(11.sp).copy(color = color),
        modifier = modifier.glass(color, 50.dp).padding(horizontal = 10.dp, vertical = 4.dp),
        maxLines = 1,
    )
}

/** Parlayan ilerleme çubuğu */
@Composable
fun GlowBar(value: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val v by animateFloatAsState(value.coerceIn(0f, 1f), label = "bar")
    Box(
        modifier.fillMaxWidth().height(height).drawBehind {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = r)
            if (v > 0f) {
                val w = size.width * v
                drawRoundRect(color.copy(alpha = 0.35f), size = size.copy(width = w), cornerRadius = r,
                    topLeft = androidx.compose.ui.geometry.Offset(0f, 0f))
                drawRoundRect(
                    Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color), endX = w),
                    size = size.copy(width = w, height = size.height * 0.7f),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * 0.15f),
                    cornerRadius = r,
                )
            }
        }
    )
}

@Composable
fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.glass(color, 18.dp).padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = Type.title(20.sp).copy(color = color), maxLines = 1)
        Text(label, style = Type.caption, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Oyun ekranlarının üst çubuğu: kapat (×), başlık, sağda isteğe bağlı içerik. */
@Composable
fun ScreenHeader(
    title: String,
    accent: Color,
    onClose: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(42.dp).glass(null, 21.dp).pressable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Text("✕", style = Type.title(16.sp)) }
        Spacer(Modifier.width(12.dp))
        Text(
            title, style = Type.mono(13.sp).copy(color = accent), maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/** Üstteki cüzdan: seri · XP · altın · unvan seviyesi */
@Composable
fun WalletBar(engine: GameEngine, modifier: Modifier = Modifier) {
    val p = engine.profile
    Row(
        modifier.glass(null, 50.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🔥 ${p.streak}", style = Type.mono(13.sp).copy(color = Palette.orange))
        Text("⚡ ${p.xp}", style = Type.mono(13.sp).copy(color = Palette.gold))
        Text("🪙 ${p.coins}", style = Type.mono(13.sp).copy(color = Palette.gold))
        Text("Lv.${AcademicRank.level(p.xp)}", style = Type.mono(13.sp).copy(color = Palette.cyan))
    }
}

@Composable
fun ToastView(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = Type.body(14.sp).copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        modifier = modifier
            .padding(horizontal = 16.dp)
            .glass(color, 22.dp)
            .background(Color(0xCC0B0B1E))
            .padding(horizontal = 18.dp, vertical = 12.dp),
    )
}

/** Bir satır: ikon + metin + sağda içerik */
@Composable
fun InfoRow(icon: String, title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 26.sp, modifier = Modifier.width(44.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.title(15.sp))
            if (subtitle != null) Text(subtitle, style = Type.caption)
        }
        trailing()
    }
}
