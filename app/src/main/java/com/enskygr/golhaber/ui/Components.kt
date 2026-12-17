package com.enskygr.golhaber.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.enskygr.golhaber.ui.theme.GH

val PanelShape = RoundedCornerShape(14.dp)
private val ControlShape = RoundedCornerShape(8.dp)

@Composable
fun pulse(): Float {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    return a
}

@Composable
fun LiveDot(size: Int = 8, color: Color = GH.Live) {
    val alpha = pulse()
    Box(Modifier.size(size.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
}

@Composable
fun HSpace(w: Int) = Spacer(Modifier.width(w.dp))

/** Çim zemini: biçilmiş şeritler, orta çizgi ve orta yuvarlak. */
fun Modifier.pitch(): Modifier = this.background(GH.Pitch).drawBehind {
    val n = 8
    val w = size.width / n
    for (i in 0 until n step 2) drawRect(GH.PitchStripe, Offset(i * w, 0f), Size(w, size.height))
    val line = Color.White.copy(alpha = 0.14f)
    val sw = 1.5.dp.toPx()
    val c = Offset(size.width / 2, size.height / 2)
    drawLine(line, Offset(c.x, 0f), Offset(c.x, size.height), sw)
    drawCircle(line, 58.dp.toPx(), c, style = Stroke(sw))
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(PanelShape).background(GH.Surface), content = content)
}

@Composable
fun Initial(name: String, size: Dp, color: Color = GH.Surface2, textColor: Color = GH.Text) {
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase(), color = textColor, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.45f).sp)
    }
}

@Composable
fun TeamLogo(url: String, name: String, size: Dp = 26.dp) {
    if (url.isBlank()) {
        Initial(name, size)
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = null,
            modifier = Modifier.size(size),
            error = { Initial(name, size) },
            loading = { Initial(name, size) },
        )
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, dot: Boolean = false, accent: Color = GH.Green) {
    Row(
        Modifier
            .clip(ControlShape)
            .background(if (selected) accent else GH.Surface)
            .border(1.dp, if (selected) accent else GH.Line, ControlShape)
            .clickable(onClick = onClick)
            .heightIn(min = 38.dp)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) { LiveDot(7, if (selected) GH.OnGreen else GH.Live); HSpace(7) }
        Text(
            label,
            color = if (selected) GH.OnGreen else GH.Text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(GH.Surface2).padding(3.dp)) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Text(
                label,
                modifier = Modifier
                    .weight(1f)
                    .clip(ControlShape)
                    .background(if (sel) GH.Surface else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp),
                color = if (sel) GH.Green else GH.Muted,
                fontSize = 14.sp,
                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/** Bölüm başlığı: dar ve kalın. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier, color: Color = GH.Text, size: Int = 20) {
    Text(
        text, modifier = modifier, color = color, fontFamily = GH.Display, fontSize = size.sp,
        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

/** Maç ayrıntısı, ayarlar gibi üste açılan sayfaların başlık satırı. */
@Composable
fun PageBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(GH.Bg).statusBarsPadding().padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = GH.Text)
        }
        Heading(title, Modifier.weight(1f), size = 22)
        actions()
    }
}

/** Son maçların G/B/M kutuları, eskiden yeniye. */
@Composable
fun ResultBox(result: Int, size: Int = 24) {
    val (letter, color) = when {
        result > 0 -> "G" to GH.Win
        result < 0 -> "M" to GH.Loss
        else -> "B" to GH.Draw
    }
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(6.dp)).background(color), contentAlignment = Alignment.Center) {
        Text(letter, color = Color.White, fontSize = (size * 0.54f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PlayingCard(color: Color, w: Int = 8, h: Int = 11) {
    Box(Modifier.size(width = w.dp, height = h.dp).clip(RoundedCornerShape(2.dp)).background(color))
}

@Composable
fun CenterMessage(
    @DrawableRes icon: Int, title: String, sub: String, action: String? = null, onAction: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = GH.Muted, modifier = Modifier.size(40.dp))
        Heading(title, size = 22)
        Text(sub, color = GH.Muted, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        if (action != null) {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GH.Green, contentColor = GH.OnGreen),
                modifier = Modifier.padding(top = 8.dp),
            ) { Text(action, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun LoadingBlock() {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = GH.Green, strokeWidth = 3.dp)
    }
}
