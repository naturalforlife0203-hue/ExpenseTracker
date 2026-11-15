package com.example.expensetracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

val NotionBg = Color(0xFFF7F6F3)
val NotionCard = Color(0xFFFFFFFF)
val NotionBorder = Color(0xFFE6E5E1)
val NotionTextPrimary = Color(0xFF37352F)
val NotionTextSecondary = Color(0xFF787774)
val NotionAccent = Color(0xFF2F3437)

val NotionGreenText = Color(0xFF0F7B6C)
val NotionGreenBg = Color(0xFFDDEDEA)
val NotionBlueText = Color(0xFF0B6E99)
val NotionBlueBg = Color(0xFFDDEBF1)
val NotionRedText = Color(0xFFE03E3E)
val NotionRedBg = Color(0xFFFBE4E4)
val NotionOrangeText = Color(0xFFD9730D)
val NotionOrangeBg = Color(0xFFFAEBDD)

val NotionColorScheme = lightColorScheme(
    primary = NotionAccent,
    onPrimary = Color.White,
    primaryContainer = NotionGreenBg,
    onPrimaryContainer = NotionTextPrimary,
    secondary = NotionGreenText,
    background = NotionBg,
    surface = NotionCard
)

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

// Thẻ Số dư khả dụng dùng cho StickyHeader (khi cuộn các mục bên dưới sẽ trượt đè lên)
@Composable
fun StickyBalanceHeaderCard(
    balance: Double,
    totalIncome: Double,
    totalExpense: Double,
    formatter: NumberFormat
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(NotionBg)
            .padding(vertical = 8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NotionCard,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NotionBorder),
            shadowElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NotionBg)
                            .border(1.dp, NotionBorder, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "User", tint = NotionTextPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Số dư khả dụng", color = NotionTextSecondary, fontSize = 12.sp)
                        Text("${formatter.format(balance)} VNĐ", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = NotionTextPrimary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = NotionBorder)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Surface(color = NotionGreenBg, shape = RoundedCornerShape(6.dp)) {
                        Text("Thu: +${formatter.format(totalIncome)} đ", color = NotionGreenText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    Surface(color = NotionRedBg, shape = RoundedCornerShape(6.dp)) {
                        Text("Chi: -${formatter.format(totalExpense)} đ", color = NotionRedText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
        }
    }
}