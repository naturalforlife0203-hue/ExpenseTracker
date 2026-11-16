package com.example.expensetracker

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val fontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

val PatrickHandFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Patrick Hand"), fontProvider = fontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Patrick Hand"), fontProvider = fontProvider, weight = FontWeight.Bold)
)

// Bảng màu Theme Thường (Xanh Ngọc Lục Bảo & Vàng Hổ Phách thanh lịch)
val MbGoldTop = Color(0xFFFDE68A)
val MbGoldBottom = Color(0xFFFEF3C7)
val MbPrimaryBlue = Color(0xFF0F766E)     // Teal sang trọng thay xanh dương chói
val MbAmberAccent = Color(0xFFD97706)
val MbLimeBadge = Color(0xFFDCFCE7)
val MbLimeText = Color(0xFF166534)
val MbCrimsonPill = Color(0xFF0F766E)

// Bảng màu Theme Tết Đinh Mùi 2027 (Đỏ Trầm Lễ Hội & Vàng Kim)
val TetRedPrimary = Color(0xFF991B1B)
val TetGoldAccent = Color(0xFFD97706)
val TetBgSoft = Color(0xFFFFF7F7)
val TetCardTint = Color(0xFFFFFBEB)
val TetBadgeBg = Color(0xFFFEF3C7)
val TetBadgeText = Color(0xFF991B1B)

// Alias tương thích
val PinkHeader = MbPrimaryBlue
val PinkHeaderDark = MbPrimaryBlue
val PinkSoftBg = MbGoldBottom
val PinkProgress = MbPrimaryBlue

val PageBg = Color(0xFFF8F8F6)
val CardWhite = Color(0xFFFFFFFF)
val BorderSoft = Color(0xFFE7E5E4)

val TextMain = Color(0xFF1C1917)
val TextSub = Color(0xFF78716C)
val MoneyGreen = Color(0xFF15803D)
val MoneyRed = Color(0xFFDC2626)

val ChartBarPalette = listOf(
    Color(0xFF0F766E),
    Color(0xFFF59E0B),
    Color(0xFF10B981),
    Color(0xFFEC4899),
    Color(0xFF8B5CF6),
    Color(0xFFEF4444),
    Color(0xFF06B6D4),
    Color(0xFFF97316)
)

fun getActiveThemeScheme(isTet: Boolean) = if (isTet) {
    lightColorScheme(
        primary = TetRedPrimary,
        onPrimary = Color.White,
        primaryContainer = TetBadgeBg,
        onPrimaryContainer = TetBadgeText,
        secondary = TetGoldAccent,
        background = TetBgSoft,
        surface = CardWhite
    )
} else {
    lightColorScheme(
        primary = MbPrimaryBlue,
        onPrimary = Color.White,
        primaryContainer = MbGoldTop,
        onPrimaryContainer = TextMain,
        secondary = MbAmberAccent,
        background = PageBg,
        surface = CardWhite
    )
}

fun formatTet2027Countdown(nowMillis: Long): String {
    val tet2027 = Calendar.getInstance().apply {
        set(2027, Calendar.FEBRUARY, 6, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val diff = (tet2027 - nowMillis).coerceAtLeast(0L)
    val days = diff / (1000L * 60 * 60 * 24)
    val hours = (diff / (1000L * 60 * 60)) % 24
    val minutes = (diff / (1000L * 60)) % 60
    val seconds = (diff / 1000L) % 60
    return String.format(Locale.getDefault(), "%d ngày %02d:%02d:%02d", days, hours, minutes, seconds)
}

// Vẽ Icon Bánh Chưng vuông lá dong + dây lạt vàng + tem đỏ chuẩn mẫu Việt Nam
@Composable
fun BanhChungIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = w * 0.12f
        val boxSize = w - pad * 2

        // Thân bánh chưng xanh lá dong bo góc
        drawRoundRect(
            color = Color(0xFF2E7D32),
            topLeft = Offset(pad, pad),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
        )
        // Viền lá sáng bên trong
        drawRoundRect(
            color = Color(0xFF43A047),
            topLeft = Offset(pad + w * 0.04f, pad + w * 0.04f),
            size = Size(boxSize - w * 0.08f, boxSize - w * 0.08f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )

        // Dây lạt tre vàng đan chéo 4 đường
        val latColor = Color(0xFFFDE047)
        val latThick = w * 0.055f
        val p1 = pad + boxSize * 0.33f
        val p2 = pad + boxSize * 0.67f

        drawRect(color = latColor, topLeft = Offset(p1 - latThick / 2, pad), size = Size(latThick, boxSize))
        drawRect(color = latColor, topLeft = Offset(p2 - latThick / 2, pad), size = Size(latThick, boxSize))
        drawRect(color = latColor, topLeft = Offset(pad, p1 - latThick / 2), size = Size(boxSize, latThick))
        drawRect(color = latColor, topLeft = Offset(pad, p2 - latThick / 2), size = Size(boxSize, latThick))

        // Tem đỏ hình thoi ở chính giữa bánh
        val cx = w / 2f
        val cy = h / 2f
        val r = w * 0.16f
        val diamond = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r, cy)
            close()
        }
        drawPath(path = diamond, color = Color(0xFFD32F2F))
    }
}

@Composable
fun TetFireworksOverlay(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "tet_fireworks")
    val b1 by infiniteTransition.animateFloat(0f, 1f, infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "b1")
    val b2 by infiniteTransition.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, delayMillis = 450, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "b2")
    val b3 by infiniteTransition.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, delayMillis = 900, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "b3")
    val b4 by infiniteTransition.animateFloat(0f, 1f, infiniteRepeatable(tween(2500, delayMillis = 1350, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "b4")
    val b5 by infiniteTransition.animateFloat(0f, 1f, infiniteRepeatable(tween(2300, delayMillis = 1750, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "b5")
    val b6 by infiniteTransition.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, delayMillis = 2050, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "b6")

    Canvas(modifier = modifier) {
        fun drawBurst(center: Offset, progress: Float, maxRadius: Float, mainColor: Color, subColor: Color) {
            val alpha = (1f - progress).coerceIn(0f, 1f)
            val radius = maxRadius * progress
            val sparkCount = 16
            for (i in 0 until sparkCount) {
                val angle = (2.0 * Math.PI * i) / sparkCount
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()

                val pOuter = Offset(center.x + dx * radius, center.y + dy * radius + (progress * progress * 20f))
                val pInner = Offset(center.x + dx * (radius * 0.55f), center.y + dy * (radius * 0.55f))

                drawCircle(color = mainColor.copy(alpha = alpha), radius = 3.2.dp.toPx() * (1f - progress * 0.35f), center = pOuter)
                drawCircle(color = subColor.copy(alpha = alpha * 0.9f), radius = 2.dp.toPx(), center = pInner)
            }
        }

        drawBurst(Offset(size.width * 0.16f, size.height * 0.10f), b1, 64.dp.toPx(), Color(0xFFFFD54F), Color(0xFFFF5252))
        drawBurst(Offset(size.width * 0.84f, size.height * 0.12f), b2, 72.dp.toPx(), Color(0xFFFF4081), Color(0xFFFFEE58))
        drawBurst(Offset(size.width * 0.48f, size.height * 0.08f), b3, 58.dp.toPx(), Color(0xFFFFAB40), Color(0xFFFFFFFF))
        drawBurst(Offset(size.width * 0.25f, size.height * 0.28f), b4, 66.dp.toPx(), Color(0xFFFF5252), Color(0xFFFFD54F))
        drawBurst(Offset(size.width * 0.78f, size.height * 0.32f), b5, 62.dp.toPx(), Color(0xFFFFEE58), Color(0xFFFF6E40))
        drawBurst(Offset(size.width * 0.52f, size.height * 0.42f), b6, 54.dp.toPx(), Color(0xFFFFD54F), Color(0xFFFF4081))
    }
}

@Composable
fun LunarFadeBackgroundWrapper(
    isTetTheme: Boolean,
    content: @Composable () -> Unit
) {
    val baseBg = if (isTetTheme) TetBgSoft else PageBg
    val bgResId = if (isTetTheme) R.drawable.tet else R.drawable.vn

    Box(modifier = Modifier.fillMaxSize().background(baseBg)) {
        Image(
            painter = painterResource(id = bgResId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .alpha(0.95f)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to (if (isTetTheme) Color(0xFF991B1B).copy(alpha = 0.12f) else Color.Transparent),
                        0.28f to baseBg.copy(alpha = 0.25f),
                        0.46f to baseBg.copy(alpha = 0.86f),
                        0.60f to baseBg,
                        1.0f to baseBg
                    )
                )
        )

        if (isTetTheme) {
            TetFireworksOverlay(modifier = Modifier.fillMaxSize())
        }

        content()
    }
}

fun bitmapToBase64(bitmap: Bitmap): String {
    val side = min(bitmap.width, bitmap.height)
    val xOffset = (bitmap.width - side) / 2
    val yOffset = (bitmap.height - side) / 2
    val square = Bitmap.createBitmap(bitmap, xOffset, yOffset, side, side)
    val scaled = Bitmap.createScaledBitmap(square, 200, 200, true)
    val stream = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 85, stream)
    return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
}

fun base64ToBitmap(base64Str: String): Bitmap? {
    if (base64Str.isBlank()) return null
    return try {
        val bytes = Base64.decode(base64Str, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: Exception) {
        null
    }
}

class ThousandSeparatorTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val symbols = DecimalFormatSymbols(Locale("vi", "VN")).apply { groupingSeparator = '.' }
        val formatter = DecimalFormat("#,###", symbols)
        val formatted = raw.toLongOrNull()?.let { formatter.format(it) } ?: raw

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                val sub = raw.take(offset)
                val formattedSub = sub.toLongOrNull()?.let { formatter.format(it) } ?: sub
                return formattedSub.length
            }

            override fun transformedToOriginal(offset: Int): Int {
                return formatted.take(offset).count { it.isDigit() }.coerceIn(0, raw.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

fun getCategoryEmojiAndColor(category: String, isTetTheme: Boolean = false): Pair<String, Color> {
    val lower = category.trim().lowercase()
    if (isTetTheme) {
        return when {
            lower.contains("dư") -> "🧧" to Color(0xFFFFEBEE)
            lower.contains("dự phòng") || lower.contains("tiết kiệm") -> "🪙" to Color(0xFFFFF8E1)
            lower.contains("ăn") || lower.contains("uống") -> "BANH_CHUNG" to Color(0xFFE8F5E9)
            lower.contains("trọ") || lower.contains("nhà") -> "🏮" to Color(0xFFFFEBEE)
            lower.contains("mua") || lower.contains("sắm") -> "🌸" to Color(0xFFFCE4EC)
            lower.contains("pc") || lower.contains("lap") -> "💻" to Color(0xFFFFF8E1)
            else -> "🧨" to Color(0xFFFFEBEE)
        }
    }

    return when {
        lower.contains("dư") -> "💰" to Color(0xFFFEF3C7)
        lower.contains("dự phòng") || lower.contains("khẩn cấp") -> "🏦" to Color(0xFFDCFCE7)
        lower.contains("tiết kiệm") || lower.contains("tích") -> "🪙" to Color(0xFFFEF9C3)
        lower.contains("cà phê") || lower.contains("coffee") || lower.contains("trà") -> "🧋" to Color(0xFFF3E8FF)
        lower.contains("ăn") || lower.contains("uống") || lower.contains("cơm") -> "🍔" to Color(0xFFFFEDD5)
        lower.contains("trọ") || lower.contains("nhà") -> "🏡" to Color(0xFFDBEAFE)
        lower.contains("điện") || lower.contains("nước") || lower.contains("wifi") -> "⚡" to Color(0xFFFEF9C3)
        lower.contains("mua") || lower.contains("sắm") || lower.contains("đồ") -> "🛍️" to Color(0xFFFCE7F3)
        lower.contains("pc") || lower.contains("lap") || lower.contains("máy") -> "💻" to Color(0xFFE0E7FF)
        lower.contains("xe") || lower.contains("xăng") || lower.contains("di chuyển") -> "🛵" to Color(0xFFCCFBF1)
        lower.contains("du lịch") || lower.contains("chơi") -> "✈️" to Color(0xFFE0F2FE)
        lower.contains("học") || lower.contains("sách") -> "📚" to Color(0xFFFEF3C7)
        else -> {
            val fallbacks = listOf(
                "🌟" to Color(0xFFFEF3C7),
                "🎯" to Color(0xFFFCE7F3),
                "💎" to Color(0xFFE0F2FE),
                "🍀" to Color(0xFFDCFCE7)
            )
            fallbacks[abs(lower.hashCode()) % fallbacks.size]
        }
    }
}

@Composable
fun StickerIconBadge(
    category: String,
    isTetTheme: Boolean = false,
    size: Dp = 42.dp,
    fontSizeSp: Int = 20
) {
    val (emoji, bg) = getCategoryEmojiAndColor(category, isTetTheme)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, Color.White, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (emoji == "BANH_CHUNG") {
            BanhChungIcon(modifier = Modifier.size(size * 0.72f))
        } else {
            Text(emoji, fontSize = fontSizeSp.sp)
        }
    }
}