@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package dev.mh.seerahpori

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

val Lang = compositionLocalOf { false }
@Composable fun tr(bn: String, en: String) = if (Lang.current) en else bn
val Ink @Composable get() = MaterialTheme.colorScheme.onBackground
val Pine @Composable get() = MaterialTheme.colorScheme.primary
val Soft @Composable get() = MaterialTheme.colorScheme.primaryContainer
val Paper @Composable get() = MaterialTheme.colorScheme.surface
val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val Backdrop @Composable get() = MaterialTheme.colorScheme.background
val Gold = Color(0xFFFFD68C)
val Forest = Color(0xFF084D42)
val Bengali = FontFamily(
    Font(R.font.noto_bengali, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.noto_bengali, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.noto_bengali, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.noto_bengali, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
)

@Composable
fun StudyTheme(english: Boolean, content: @Composable () -> Unit) {
    val palette = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFF94DBC5), onPrimary = Color(0xFF103E35),
        primaryContainer = Color(0xFF21483F), onPrimaryContainer = Color(0xFFCDF3E1),
        surface = Color(0xFF192924), background = Color(0xFF101C19),
        onSurface = Color(0xFFF6F7F2), onBackground = Color(0xFFF6F7F2),
        onSurfaceVariant = Color(0xFFB6C9C2), outlineVariant = Color(0xFF344740)
    ) else lightColorScheme(
        primary = Color(0xFF076455), onPrimary = Color.White, primaryContainer = Color(0xFFDDEFE7),
        onPrimaryContainer = Color(0xFF0A493D), background = Color(0xFFF8F8F2), surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF122F29), onBackground = Color(0xFF122F29),
        onSurfaceVariant = Color(0xFF576F66), outlineVariant = Color(0xFFE1E6DD)
    )
    CompositionLocalProvider(Lang provides english) {
        MaterialTheme(colorScheme = palette, content = content)
    }
}

@Composable
fun Label(text: String, size: Int = 15, weight: FontWeight = FontWeight.Normal,
          color: Color = Ink, modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE) {
    Text(text, modifier = modifier, color = color, fontSize = size.sp, fontWeight = weight,
        fontFamily = if (text.any { it.code in 0x980..0x9ff }) Bengali else FontFamily.SansSerif,
        lineHeight = (size * 1.36f).sp, maxLines = lines, overflow = TextOverflow.Ellipsis,
        letterSpacing = if (size >= 23) (-0.5f).sp else 0.sp)
}

enum class Glyph(val data: String) {
    FULL("M3 9V3H9M15 3H21V9M21 15V21H15M9 21H3V15"),
    DOWNLOAD("M12 3V15M6 9L12 15L18 9M3 17V21H21V17"),
    SEARCH("M17 10A7 7 0 1 1 3 10A7 7 0 1 1 17 10M15 15L21 21"),
    HOME("M3 10L12 3L21 10V20Q21 21 20 21H15V15H9V21H4Q3 21 3 20Z"),
    SAVE("M6 3H18Q19 3 19 4V21L12 16.5L5 21V4Q5 3 6 3Z"),
    GEAR("M10 3L10.6 1.9H13.4L14 3L14.5 4.1L17 5.2L19.2 4.7L21 7.2L19.9 9.1L20.4 11L22 12.2L21.6 15L19.3 15.8L18 18L18 20L15.5 21.2L13.6 20H10.4L8.5 21.2L6 20L6 18L4.7 15.8L2.4 15L2 12.2L3.6 11L4.1 9.1L3 7.2L4.8 4.7L7 5.2L9.5 4.1ZM15.6 12A3.6 3.6 0 1 1 8.4 12A3.6 3.6 0 1 1 15.6 12Z"),
    BOOK("M12 6Q8 3 2 4V19Q7 18 12 21Q17 18 22 19V4Q16 3 12 6V21"),
    PLAY("M8 5L19 12L8 19Z"),
    NEXT("M9 6L15 12L9 18"),
    BACK("M20 12H4M11 5L4 12L11 19"),
    GO("M4 12H20M13 5L20 12L13 19"),
    CLOSE("M6 6L18 18M6 18L18 6"),
    CHECK("M4 12L9 17L20 6"),
    EDIT("M4 15L15.5 3.5Q17 2 18.5 3.5L20.5 5.5Q22 7 20.5 8.5L9 20L3 21ZM14 5L19 10M14 21H21"),
    LOCK("M7 10V7A5 5 0 0 1 17 7V10M5 10H19V21H5ZM12 14V17"),
    REFRESH("M20 5V11H14M20 11A8 8 0 1 0 19.4 15"),
    GLOBE("M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12M2 12H22M12 2C6 7 6 17 12 22C18 17 18 7 12 2"),
    QUIZ("M3 4H21V18H14L9 22V18H3ZM9 9Q9 6 12 6Q15 6 15 8.5Q15 10 13 11Q12 11.5 12 12M12 15H12.1"),
    TRASH("M3 6H21M9 6V3H15V6M6 6L7 21H17L18 6M10 10V17M14 10V17"),
    HISTORY("M3 4V10H9M3 10A9 9 0 1 1 4 16M12 7V12L16 14"),
    EXIT("M11 4H4V20H11M9 12H21M16 7L21 12L16 17"),
    LINK("M10 5H4V20H19V14M14 4H20V10M20 4L10 14")
}

@Composable
fun Mark(icon: Glyph, tint: Color = Pine, side: Int = 22, fill: Boolean = false) {
    val path = remember(icon) { PathParser().parsePathString(icon.data).toPath() }
    Canvas(Modifier.size(side.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, tint, style = if (fill) Fill else Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun IconAction(icon: Glyph, description: String, color: Color = Pine, fill: Boolean = false,
               onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Mark(icon, color, fill = fill)
    }
}

@Composable
fun Action(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 50.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        shape = RoundedCornerShape(15.dp)) {
        Label(label, 15, FontWeight.SemiBold, MaterialTheme.colorScheme.onPrimary)
        Spacer(Modifier.width(10.dp))
        Mark(Glyph.GO, MaterialTheme.colorScheme.onPrimary, 19)
    }
}
