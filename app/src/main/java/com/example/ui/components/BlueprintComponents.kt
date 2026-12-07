package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.data.model.SteelProfile
import com.example.domain.ConcreteResult
import com.example.domain.MaterialOptionComparison
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SteelCyan
import com.example.ui.theme.WarningAmber

fun Modifier.blueprintGridBackground(gridColor: Color): Modifier = this.drawBehind {
    val step = 28.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

@Composable
fun SyncStatusBadge(isOnline: Boolean, manualOffline: Boolean) {
    val activeOnline = isOnline && !manualOffline
    val bgColor = if (activeOnline) Color(0xFFE6F4F1) else Color(0xFFF6EEDB)
    val fgColor = if (activeOnline) Color(0xFF135E59) else Color(0xFF7D5A18)
    val borderCol = if (activeOnline) Color(0xFF8CD3C9) else Color(0xFFD6B97A)
    val label = when {
        manualOffline -> "Offline Lokal"
        isOnline -> "Cloud Aktif"
        else -> "Offline"
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (activeOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SniStatusChip(status: String, safetyRatio: Double) {
    val (bg, fg, borderCol) = when (status) {
        "AMAN" -> Triple(Color(0xFFE2F5EE), Color(0xFF0E5A42), Color(0xFF93D4BC))
        "PERHATIAN" -> Triple(Color(0xFFF7EED9), Color(0xFF815B12), Color(0xFFD9BE7B))
        else -> Triple(Color(0xFFFCE8E6), Color(0xFF8C1D18), Color(0xFFE5A49F))
    }
    val label = when (status) {
        "AMAN" -> "AMAN (${Formatters.formatDecimal(safetyRatio * 100, 0)}%)"
        "PERHATIAN" -> "BATAS (${Formatters.formatDecimal(safetyRatio * 100, 0)}%)"
        else -> "TIDAK AMAN (${Formatters.formatDecimal(safetyRatio * 100, 0)}%)"
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderCol)
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun ConcreteSectionCanvas(
    widthMm: Double,
    heightMm: Double,
    result: ConcreteResult,
    modifier: Modifier = Modifier
) {
    val concreteFill = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.primary
    val rebarColor = when (result.status) {
        "AMAN" -> SafeGreen
        "PERHATIAN" -> WarningAmber
        else -> DangerRed
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .blueprintGridBackground(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            val aspect = (widthMm / heightMm).toFloat().coerceIn(0.35f, 2.2f)
            val rectH = size.height * 0.82f
            val rectW = (rectH * aspect).coerceAtMost(size.width * 0.72f)
            val left = (size.width - rectW) / 2f
            val top = (size.height - rectH) / 2f

            // Concrete block
            drawRoundRect(
                color = concreteFill,
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 3.5f)
            )

            // Stirrup inner cage
            val pad = rectW.coerceAtMost(rectH) * 0.13f
            drawRoundRect(
                color = SteelCyan,
                topLeft = Offset(left + pad, top + pad),
                size = Size(rectW - 2 * pad, rectH - 2 * pad),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 3f)
            )

            // Top bars
            val topCount = result.barCountTop.coerceIn(2, 7)
            val innerLeft = left + pad + 8f
            val innerRight = left + rectW - pad - 8f
            for (i in 0 until topCount) {
                val frac = if (topCount == 1) 0.5f else i.toFloat() / (topCount - 1)
                val cx = innerLeft + frac * (innerRight - innerLeft)
                drawCircle(
                    color = rebarColor,
                    radius = 6.5f,
                    center = Offset(cx, top + pad + 8f)
                )
            }

            // Bottom bars
            val botCount = result.barCountBottom.coerceIn(2, 8)
            for (i in 0 until botCount) {
                val frac = if (botCount == 1) 0.5f else i.toFloat() / (botCount - 1)
                val cx = innerLeft + frac * (innerRight - innerLeft)
                drawCircle(
                    color = rebarColor,
                    radius = 7.5f,
                    center = Offset(cx, top + rectH - pad - 8f)
                )
            }
        }

        Text(
            text = "${widthMm.toInt()}×${heightMm.toInt()} mm",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

@Composable
fun SteelProfileCanvas(
    profile: SteelProfile,
    safetyRatio: Double,
    status: String,
    modifier: Modifier = Modifier
) {
    val fillColor = when (status) {
        "AMAN" -> MaterialTheme.colorScheme.primary
        "PERHATIAN" -> WarningAmber
        else -> DangerRed
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .blueprintGridBackground(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            val h = size.height * 0.84f
            val w = (h * (profile.bfMm / profile.dMm).toFloat()).coerceIn(60f, size.width * 0.6f)
            val cx = size.width / 2f
            val top = (size.height - h) / 2f
            val tf = (h * (profile.tfMm / profile.dMm).toFloat()).coerceIn(10f, 22f)
            val tw = (w * (profile.twMm / profile.bfMm).toFloat()).coerceIn(8f, 18f)

            if (profile.family == "CNP") {
                val path = Path().apply {
                    moveTo(cx - w / 2f, top)
                    lineTo(cx + w / 2f, top)
                    lineTo(cx + w / 2f, top + tf * 1.4f)
                    lineTo(cx + w / 2f - tw, top + tf * 1.4f)
                    lineTo(cx + w / 2f - tw, top + tf)
                    lineTo(cx - w / 2f + tw, top + tf)
                    lineTo(cx - w / 2f + tw, top + h - tf)
                    lineTo(cx + w / 2f - tw, top + h - tf)
                    lineTo(cx + w / 2f - tw, top + h - tf * 1.4f)
                    lineTo(cx + w / 2f, top + h - tf * 1.4f)
                    lineTo(cx + w / 2f, top + h)
                    lineTo(cx - w / 2f, top + h)
                    close()
                }
                drawPath(path, color = fillColor)
            } else {
                // Top flange
                drawRect(fillColor, Offset(cx - w / 2f, top), Size(w, tf))
                // Web
                drawRect(fillColor, Offset(cx - tw / 2f, top + tf), Size(tw, h - 2 * tf))
                // Bottom flange
                drawRect(fillColor, Offset(cx - w / 2f, top + h - tf), Size(w, tf))
            }
        }
        Text(
            text = "${profile.name} • Utilisasi ${Formatters.formatDecimal(safetyRatio * 100, 0)}%",
            style = MaterialTheme.typography.labelMedium,
            color = fillColor,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

@Composable
fun MaterialComparisonBarChart(
    items: List<MaterialOptionComparison>,
    modifier: Modifier = Modifier
) {
    val maxCost = items.maxOfOrNull { it.totalCostIdr }?.coerceAtLeast(1.0) ?: 1.0
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Grafik Perbandingan Total Biaya", style = MaterialTheme.typography.titleSmall)
        items.forEachIndexed { idx, item ->
            val frac = (item.totalCostIdr / maxCost).toFloat().coerceIn(0.05f, 1f)
            val barColor = colors[idx % colors.size]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.optionName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = Formatters.formatCompactIdr(item.totalCostIdr),
                        style = MaterialTheme.typography.labelMedium,
                        color = barColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(12.dp)
                            .background(barColor, CircleShape)
                    )
                }
            }
        }
    }
}
