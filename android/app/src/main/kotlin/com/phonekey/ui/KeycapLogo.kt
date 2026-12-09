package com.phonekey.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The app name spelled on keycaps, like a keycap keychain: one character per cap on a clear acrylic base. */
@Composable
fun KeycapLogo(text: String, modifier: Modifier = Modifier, capSize: Dp = 44.dp) {
    val base = RoundedCornerShape(capSize * 0.32f)
    Row(
        modifier
            .clip(base)
            .background(ACRYLIC)
            .border(1.dp, ACRYLIC_EDGE, base)
            .padding(capSize * 0.12f),
        horizontalArrangement = Arrangement.spacedBy(capSize * 0.1f),
    ) {
        text.forEach { Keycap(it.toString(), capSize) }
    }
}

@Composable
private fun Keycap(label: String, size: Dp) {
    Box(
        Modifier
            .size(size)
            .drawBehind {
                val r = this.size.width * 0.2f
                // The skirt, then the top face sitting a little up and in from it.
                drawRoundRect(CAP_SIDE, cornerRadius = CornerRadius(r))
                val inset = this.size.width * 0.1f
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White, CAP_TOP_LOW)),
                    topLeft = Offset(inset, inset * 0.4f),
                    size = Size(this.size.width - inset * 2, this.size.height - inset * 2.3f),
                    cornerRadius = CornerRadius(r * 0.8f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, color = LEGEND, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp,
            modifier = Modifier.offset(y = -size * 0.05f),
        )
    }
}

private val ACRYLIC = Color(0x33A5B8D6)
private val ACRYLIC_EDGE = Color(0x66A5B8D6)
private val CAP_SIDE = Color(0xFFCBD2DC)
private val CAP_TOP_LOW = Color(0xFFEEF1F5)
private val LEGEND = Color(0xFF2A2F38)
