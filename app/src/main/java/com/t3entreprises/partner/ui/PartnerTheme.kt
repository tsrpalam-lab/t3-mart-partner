package com.t3entreprises.partner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t3entreprises.partner.studio.PhotoStudio

object PartnerColors {
    val SkyTop = Color(0xFF8CCAE8)
    val SkyBottom = Color(0xFFD6EEF8)
    val OceanDeep = Color(0xFF0B4F71)
    val OceanMid = Color(0xFF15658A)
    val OceanLight = Color(0xFFE6F4FA)
    val Canvas = Color(0xFFF3F4F6)
    val CardWhite = Color(0xFFFFFFFF)
    val Border = Color(0xFFE5E7EB)
    val TextDark = Color(0xFF111827)
    val TextMuted = Color(0xFF4B5563)
    val TextSubtle = Color(0xFF6B7280)
    val YellowCta = Color(0xFFFFD814)
    val OrangeCta = Color(0xFFFFA41C)
    val Danger = Color(0xFFDC2626)
    val DangerLight = Color(0xFFFEE2E2)
    val Amber = Color(0xFFB45309)
    val AmberLight = Color(0xFFFEF3C7)
    val PaidBlue = Color(0xFF0369A1)
    val PaidBlueLight = Color(0xFFE0F2FE)

    val HeaderGradient = Brush.verticalGradient(
        colors = listOf(SkyTop, SkyBottom)
    )
}

val PRESET_MART_CATEGORIES = listOf(
    "Staples & Rice",
    "Oil & Ghee",
    "Snacks & Biscuits",
    "Beverages",
    "Dairy & Bakery",
    "Personal Care",
    "Home & Cleaning",
    "Spices & Masala",
    "Wholesale Bulk"
)

@Composable
fun PartnerStatusBadge(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProductPhotoBox(
    photoData: String,
    modifier: Modifier = Modifier
) {
    val bmp = remember(photoData) {
        PhotoStudio.decodePhotoString(photoData)
    }
    Box(
        modifier = modifier.background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        } else {
            CategoryLineIcon(
                category = "Wholesale Bulk",
                size = 28.dp,
                tint = PartnerColors.TextSubtle
            )
        }
    }
}

@Composable
fun CategoryLineIcon(
    category: String,
    size: Dp = 20.dp,
    tint: Color = PartnerColors.TextDark
) {
    val key = category.lowercase()
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(
            width = w * 0.085f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        when {
            key == "all" -> {
                val g = w * 0.14f
                val cell = w * 0.30f
                val r = CornerRadius(w * 0.06f, w * 0.06f)
                drawRoundRect(tint, Offset(g, g), Size(cell, cell), r, style = stroke)
                drawRoundRect(tint, Offset(w - g - cell, g), Size(cell, cell), r, style = stroke)
                drawRoundRect(tint, Offset(g, h - g - cell), Size(cell, cell), r, style = stroke)
                drawRoundRect(tint, Offset(w - g - cell, h - g - cell), Size(cell, cell), r, style = stroke)
            }

            key.contains("rice") || key.contains("staple") -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.34f)
                    lineTo(w * 0.78f, h * 0.34f)
                    lineTo(w * 0.84f, h * 0.86f)
                    lineTo(w * 0.16f, h * 0.86f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.32f, h * 0.20f), Offset(w * 0.68f, h * 0.20f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.20f), Offset(w * 0.34f, h * 0.34f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.62f, h * 0.20f), Offset(w * 0.66f, h * 0.34f), stroke.width, StrokeCap.Round)
            }

            key.contains("oil") || key.contains("ghee") -> {
                drawRoundRect(
                    tint,
                    Offset(w * 0.28f, h * 0.36f),
                    Size(w * 0.44f, h * 0.50f),
                    CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.40f, h * 0.18f), Offset(w * 0.60f, h * 0.18f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.43f, h * 0.18f), Offset(w * 0.43f, h * 0.36f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.57f, h * 0.18f), Offset(w * 0.57f, h * 0.36f), stroke.width, StrokeCap.Round)
            }

            key.contains("snack") || key.contains("biscuit") -> {
                drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.40f, h * 0.42f))
                drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.60f, h * 0.44f))
                drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.48f, h * 0.60f))
            }

            key.contains("beverage") || key.contains("drink") -> {
                val cup = Path().apply {
                    moveTo(w * 0.26f, h * 0.32f)
                    lineTo(w * 0.74f, h * 0.32f)
                    lineTo(w * 0.66f, h * 0.86f)
                    lineTo(w * 0.34f, h * 0.86f)
                    close()
                }
                drawPath(cup, tint, style = stroke)
                drawLine(tint, Offset(w * 0.52f, h * 0.32f), Offset(w * 0.60f, h * 0.14f), stroke.width, StrokeCap.Round)
            }

            key.contains("dairy") || key.contains("bakery") -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.34f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.72f, h * 0.34f)
                    lineTo(w * 0.72f, h * 0.86f)
                    lineTo(w * 0.28f, h * 0.86f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.28f, h * 0.34f), Offset(w * 0.72f, h * 0.34f), stroke.width, StrokeCap.Round)
            }

            key.contains("personal") || key.contains("care") -> {
                drawRoundRect(
                    tint,
                    Offset(w * 0.30f, h * 0.36f),
                    Size(w * 0.40f, h * 0.50f),
                    CornerRadius(w * 0.12f, w * 0.12f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.50f, h * 0.36f), Offset(w * 0.50f, h * 0.18f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.42f, h * 0.18f), Offset(w * 0.66f, h * 0.18f), stroke.width, StrokeCap.Round)
            }

            key.contains("home") || key.contains("clean") -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.48f)
                    lineTo(w * 0.82f, h * 0.86f)
                    lineTo(w * 0.18f, h * 0.86f)
                    close()
                }
                drawPath(p, tint, style = stroke)
            }

            key.contains("spice") || key.contains("masala") -> {
                val bowl = Path().apply {
                    moveTo(w * 0.18f, h * 0.48f)
                    lineTo(w * 0.82f, h * 0.48f)
                    lineTo(w * 0.72f, h * 0.82f)
                    lineTo(w * 0.28f, h * 0.82f)
                    close()
                }
                drawPath(bowl, tint, style = stroke)
                drawLine(tint, Offset(w * 0.54f, h * 0.48f), Offset(w * 0.72f, h * 0.20f), stroke.width, StrokeCap.Round)
            }

            else -> {
                drawRoundRect(
                    tint,
                    Offset(w * 0.18f, h * 0.24f),
                    Size(w * 0.64f, h * 0.60f),
                    CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.18f, h * 0.44f), Offset(w * 0.82f, h * 0.44f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.44f), stroke.width, StrokeCap.Round)
            }
        }
    }
}
