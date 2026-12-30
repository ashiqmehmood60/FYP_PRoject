package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralStop
import com.example.ui.theme.DemoDeep
import com.example.ui.theme.DemoPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDarkPill
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WaterBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatTimeShort(epochMs: Long?): String {
    if (epochMs == null) return "Never"
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epochMs))
}

fun formatTimeCompact(epochMs: Long?): String {
    if (epochMs == null) return "Waiting"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
}

fun formatDateTimeTable(epochMs: Long?): String {
    if (epochMs == null) return "--"
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(epochMs))
}

@Composable
fun ConnectionStatusPill(
    isOnline: Boolean,
    lastUpdatedText: String,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (isOnline) EmeraldDarkPill else CoralDeep
    val fgColor = if (isOnline) EmeraldBright else CoralStop
    val label = if (isOnline) "Connected · Updated $lastUpdatedText" else "Offline · Last seen $lastUpdatedText"

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, fgColor.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
            contentDescription = if (isOnline) "Device connected" else "Device offline",
            tint = fgColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fgColor,
        )
    }
}

@Composable
fun StatusBadge(
    label: String,
    dotColor: Color,
    containerColor: Color,
    textColor: Color = dotColor,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
        )
    }
}

@Composable
fun DemoDataBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(DemoDeep)
            .border(1.dp, DemoPurple.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Science,
            contentDescription = "Simulated demo data",
            tint = DemoPurple,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = "Demo data",
            style = MaterialTheme.typography.labelMedium,
            color = DemoPurple,
        )
    }
}

@Composable
fun MiniSparkline(
    values: List<Float>,
    lineColor: Color = WaterBlue,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) {
            drawLine(
                color = EmeraldBright.copy(alpha = 0.35f),
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
            return@Canvas
        }
        val minVal = (values.minOrNull() ?: 0f)
        val maxVal = (values.maxOrNull() ?: 100f)
        val range = (maxVal - minVal).coerceAtLeast(10f)
        val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width

        val linePath = Path()
        val fillPath = Path()
        values.forEachIndexed { index, value ->
            val x = index * stepX
            val normalized = ((value - minVal) / range).coerceIn(0f, 1f)
            val y = size.height - (normalized * (size.height * 0.82f)) - (size.height * 0.08f)
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (index == values.lastIndex) {
                fillPath.lineTo(x, size.height)
                fillPath.close()
            }
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun SensorLineChart(
    title: String,
    unit: String,
    values: List<Float>,
    minBound: Float,
    maxBound: Float,
    lineColor: Color,
    startThresholdLine: Float? = null,
    stopThresholdLine: Float? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurfaceElevated,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                val latest = values.lastOrNull()
                Text(
                    text = if (latest != null) {
                        if (unit == "°C") String.format(Locale.getDefault(), "%.1f%s", latest, unit)
                        else "${latest.toInt()}$unit"
                    } else "--",
                    style = MaterialTheme.typography.titleLarge,
                    color = lineColor,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (values.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Need at least 2 readings to draw chart.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val range = (maxBound - minBound).coerceAtLeast(1f)
                    // Subtle gridlines
                    listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                        val gy = size.height * fraction
                        drawLine(
                            color = ObsidianBorder.copy(alpha = 0.7f),
                            start = Offset(0f, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = 1.5f,
                        )
                    }
                    // Optional threshold reference lines
                    startThresholdLine?.let { t ->
                        val ty = size.height - ((t - minBound) / range).coerceIn(0f, 1f) * size.height
                        drawLine(
                            color = AmberWarn.copy(alpha = 0.7f),
                            start = Offset(0f, ty),
                            end = Offset(size.width, ty),
                            strokeWidth = 2.5f,
                        )
                    }
                    stopThresholdLine?.let { t ->
                        val ty = size.height - ((t - minBound) / range).coerceIn(0f, 1f) * size.height
                        drawLine(
                            color = EmeraldBright.copy(alpha = 0.7f),
                            start = Offset(0f, ty),
                            end = Offset(size.width, ty),
                            strokeWidth = 2.5f,
                        )
                    }

                    val stepX = size.width / (values.size - 1)
                    val path = Path()
                    val fill = Path()
                    values.forEachIndexed { idx, v ->
                        val x = idx * stepX
                        val norm = ((v - minBound) / range).coerceIn(0f, 1f)
                        val y = size.height - (norm * size.height)
                        if (idx == 0) {
                            path.moveTo(x, y)
                            fill.moveTo(x, size.height)
                            fill.lineTo(x, y)
                        } else {
                            path.lineTo(x, y)
                            fill.lineTo(x, y)
                        }
                        if (idx == values.lastIndex) {
                            fill.lineTo(x, size.height)
                            fill.close()
                        }
                    }
                    drawPath(
                        path = fill,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    // Highlight latest reading dot
                    val lastX = size.width
                    val lastNorm = ((values.last() - minBound) / range).coerceIn(0f, 1f)
                    val lastY = size.height - (lastNorm * size.height)
                    drawCircle(color = lineColor, radius = 9f, center = Offset(lastX, lastY))
                    drawCircle(color = TextPrimary, radius = 4f, center = Offset(lastX, lastY))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Low: ${values.min().toInt()}$unit",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    if (startThresholdLine != null && stopThresholdLine != null) {
                        Text(
                            text = "Water ${startThresholdLine.toInt()}–${stopThresholdLine.toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldSoftText,
                        )
                    }
                    Text(
                        text = "High: ${values.max().toInt()}$unit",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun LoadingStateCard(message: String = "Loading your farm data…") {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = EmeraldBright, strokeWidth = 3.dp)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )
        }
    }
}

@Composable
fun ErrorStateCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, CoralStop.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = CoralDeep.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = "Error",
                tint = CoralStop,
                modifier = Modifier.size(28.dp),
            )
            Column {
                Text(
                    text = "Something went wrong",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    icon: ImageVector = Icons.Outlined.Eco,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(EmeraldDarkPill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = EmeraldBright,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onPrimaryAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text(
                        text = primaryActionLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF06210F),
                    )
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onSecondaryAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DemoDeep,
                        contentColor = DemoPurple,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = secondaryActionLabel,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
