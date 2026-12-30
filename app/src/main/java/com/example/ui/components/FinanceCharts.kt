package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFinancePalette
import com.example.util.CategoryBreakdownItem
import com.example.util.ChartBucket
import com.example.util.FormatUtils
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun InteractiveCashflowBarChart(
    buckets: List<ChartBucket>,
    modifier: Modifier = Modifier,
    chartHeightDp: Int = 185
) {
    val palette = LocalFinancePalette.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val selectedBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    var selectedIndex by remember(buckets.size) {
        mutableIntStateOf((buckets.size - 1).coerceAtLeast(0))
    }
    val safeIndex = selectedIndex.coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
    val activeBucket = buckets.getOrNull(safeIndex)
    val maxVal = remember(buckets) {
        buckets.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1L) ?: 1L
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend + Interactive Tooltip Header
        if (activeBucket != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = activeBucket,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "bucket_tooltip"
                ) { bucket ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bucket.subtitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Selisih: ${FormatUtils.formatRupiah(bucket.net, showPlus = true)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (bucket.net >= 0L) palette.income else palette.expense,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${FormatUtils.formatCompactRupiah(bucket.income)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.income
                            )
                            Text(
                                text = "-${FormatUtils.formatCompactRupiah(bucket.expense)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.expense
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeightDp.dp)
                .testTag("interactive_bar_chart")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(buckets) {
                        detectTapGestures { offset ->
                            if (buckets.isNotEmpty()) {
                                val slotWidth = size.width / buckets.size.toFloat()
                                val tapped = (offset.x / slotWidth).toInt().coerceIn(0, buckets.lastIndex)
                                selectedIndex = tapped
                            }
                        }
                    }
            ) {
                if (buckets.isEmpty()) return@Canvas
                val horizontalPad = 8.dp.toPx()
                val usableWidth = (size.width - horizontalPad * 2).coerceAtLeast(1f)
                val slotWidth = usableWidth / buckets.size.toFloat()
                val chartTop = 8.dp.toPx()
                val chartBottom = size.height - 6.dp.toPx()
                val usableHeight = (chartBottom - chartTop).coerceAtLeast(1f)

                // Horizontal guide lines
                repeat(4) { i ->
                    val y = chartTop + (usableHeight * (i / 3f))
                    drawLine(
                        color = gridColor,
                        start = Offset(horizontalPad, y),
                        end = Offset(size.width - horizontalPad, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                buckets.forEachIndexed { index, bucket ->
                    val slotStart = horizontalPad + index * slotWidth
                    val isSelected = index == safeIndex
                    if (isSelected) {
                        drawRoundRect(
                            color = selectedBg,
                            topLeft = Offset(slotStart + 3.dp.toPx(), chartTop - 4.dp.toPx()),
                            size = Size(slotWidth - 6.dp.toPx(), usableHeight + 8.dp.toPx()),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }

                    val barWidth = (slotWidth * 0.28f).coerceIn(6.dp.toPx(), 18.dp.toPx())
                    val gap = 3.dp.toPx()
                    val groupCenter = slotStart + slotWidth / 2f

                    val incRatio = (bucket.income.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val expRatio = (bucket.expense.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)

                    val incHeight = if (bucket.income > 0L) (incRatio * usableHeight).coerceAtLeast(6.dp.toPx()) else 2.dp.toPx()
                    val expHeight = if (bucket.expense > 0L) (expRatio * usableHeight).coerceAtLeast(6.dp.toPx()) else 2.dp.toPx()

                    drawRoundRect(
                        color = if (isSelected) palette.income else palette.income.copy(alpha = 0.72f),
                        topLeft = Offset(groupCenter - barWidth - gap / 2f, chartBottom - incHeight),
                        size = Size(barWidth, incHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = if (isSelected) palette.expense else palette.expense.copy(alpha = 0.72f),
                        topLeft = Offset(groupCenter + gap / 2f, chartBottom - expHeight),
                        size = Size(barWidth, expHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            buckets.forEachIndexed { index, bucket ->
                val isSelected = index == safeIndex
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedIndex = index }
                        .padding(vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = palette.income, label = "Pemasukan")
            Spacer(modifier = Modifier.width(18.dp))
            LegendDot(color = palette.expense, label = "Pengeluaran")
        }
    }
}

@Composable
fun InteractiveCategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    centerLabel: String,
    totalAmount: Long,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(items) { mutableIntStateOf(-1) }
    val activeItem = items.getOrNull(selectedIdx)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val centerTitle = activeItem?.categoryName ?: centerLabel
    val centerValue = activeItem?.total ?: totalAmount
    val centerSubtitle = activeItem?.let {
        "${it.percentage.toInt()}% • ${it.count} transaksi"
    } ?: "Ketuk irisan grafik"

    val sweepProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "donut_sweep"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(210.dp)
                .testTag("interactive_donut_chart"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(items) {
                        detectTapGestures { offset ->
                            if (items.isEmpty()) return@detectTapGestures
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val distance = sqrt(dx * dx + dy * dy)
                            val minDim = minOf(size.width, size.height).toFloat()
                            val innerR = minDim * 0.25f
                            val outerR = minDim * 0.50f
                            if (distance !in innerR..outerR) {
                                selectedIdx = -1
                                return@detectTapGestures
                            }
                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                            angle = (angle + 90f + 360f) % 360f
                            var acc = 0f
                            val hit = items.indexOfFirst { item ->
                                val sweep = (item.percentage / 100f) * 360f
                                val found = angle in acc..(acc + sweep)
                                acc += sweep
                                found
                            }
                            selectedIdx = if (hit == selectedIdx) -1 else hit
                        }
                    }
            ) {
                val strokeBase = 24.dp.toPx()
                val inset = strokeBase + 6.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeBase)
                )

                var startAngle = -90f
                val gap = if (items.size > 1) 2.5f else 0f
                items.forEachIndexed { idx, item ->
                    val rawSweep = (item.percentage / 100f) * 360f * sweepProgress
                    val drawSweep = (rawSweep - gap).coerceAtLeast(1f)
                    val isSelected = idx == selectedIdx
                    val baseColor = FormatUtils.parseColor(item.colorHex)
                    val strokeW = if (isSelected) strokeBase + 7.dp.toPx() else strokeBase
                    drawArc(
                        color = if (selectedIdx == -1 || isSelected) baseColor else baseColor.copy(alpha = 0.35f),
                        startAngle = startAngle + gap / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                    startAngle += rawSweep
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 36.dp)
            ) {
                Text(
                    text = centerTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = FormatUtils.formatCompactRupiah(centerValue),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = centerSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Interactive Legend Rows
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIdx
                val badgeColor = FormatUtils.parseColor(item.colorHex)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        badgeColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            selectedIdx = if (selectedIdx == idx) -1 else idx
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(badgeColor.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FormatUtils.categoryIcon(item.iconKey),
                                contentDescription = item.categoryName,
                                tint = badgeColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.categoryName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.count} transaksi • ${String.format("%.1f", item.percentage)}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupiah(item.total),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
