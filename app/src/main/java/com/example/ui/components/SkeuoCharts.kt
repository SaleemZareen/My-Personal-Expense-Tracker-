package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.util.Formatters
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class MonthlyBarDatum(
    val label: String,
    val income: Double,
    val expense: Double
)

data class CategorySliceDatum(
    val categoryName: String,
    val amount: Double,
    val color: Color
)

data class NetWorthPoint(
    val label: String,
    val value: Double
)

/**
 * Serene pure-white & cool porcelain-pearl monochromatic ramp (suited strictly with white).
 */
private fun cohesiveIrisRamp(idx: Int): Triple<Color, Color, Color> = when (idx % 5) {
    0 -> Triple(Color(0xFFFFFFFF), Color(0xFFE6EAF2), Color(0xFFBFC7D8)) // Sculpted Pearl
    1 -> Triple(Color(0xFFFCFDFF), Color(0xFFDDE3EE), Color(0xFFAEB8CC)) // Frosted Mist
    2 -> Triple(Color(0xFFF9FAFC), Color(0xFFD2D8E6), Color(0xFF9EA8BE)) // Cool Alabaster
    3 -> Triple(Color(0xFFF5F7FA), Color(0xFFC8D0E0), Color(0xFF909BB2)) // Silver Linen
    else -> Triple(Color(0xFFF2F4F8), Color(0xFFBCC5D7), Color(0xFF8490A8)) // Soft Slate Pearl
}

/**
 * Calm sculpted Income vs Expenses bar chart inside pure white porcelain frame.
 */
@Composable
fun IncomeExpenseBarChart(
    data: List<MonthlyBarDatum>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    if (data.isEmpty() || data.all { it.income == 0.0 && it.expense == 0.0 }) {
        Box(
            modifier = modifier.fillMaxWidth().height(136.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Record income or expenses to view comparisons",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
        return
    }

    var selectedIndex by remember(data) { mutableIntStateOf(data.lastIndex) }
    val active = data.getOrNull(selectedIndex) ?: data.last()
    val maxVal = max(1.0, data.maxOf { max(it.income, it.expense) })

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF1F3F8), Color(0xFFFCFDFF))))
                .border(1.dp, SoftWellBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(active.label, style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "In ${Formatters.formatCompactAmount(active.income, currencySymbol)}",
                    style = MaterialTheme.typography.labelMedium.copy(color = IncomeGreen, fontFamily = NumericFontFamily, fontWeight = FontWeight.Bold)
                )
                Text(
                    "Out ${Formatters.formatCompactAmount(active.expense, currencySymbol)}",
                    style = MaterialTheme.typography.labelMedium.copy(color = ExpenseRed, fontFamily = NumericFontFamily, fontWeight = FontWeight.Bold)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(144.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            data.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIndex
                val incFrac = (item.income / maxVal).toFloat().coerceIn(0f, 1f)
                val expFrac = (item.expense / maxVal).toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Color(0xFFF4F6FA) else Color.Transparent)
                        .border(if (isSelected) 0.9.dp else 0.dp, if (isSelected) PearlRim else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { selectedIndex = idx }
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Sculpted bright pearl-white cylinder for Income (hairline green edge indicator)
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .fillMaxHeight(max(0.06f, incFrac))
                                .shadow(3.dp, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFFE6ECE9), Color(0xFFFFFFFF), Color(0xFFEDF3F0))))
                                .border(0.9.dp, IncomeGreen.copy(alpha = 0.45f), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        // Soft cool-pearl cylinder for Expense (hairline muted red edge indicator)
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .fillMaxHeight(max(0.06f, expFrac))
                                .shadow(2.dp, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFFEBE4E5), Color(0xFFFFFFFF), Color(0xFFF3ECEC))))
                                .border(0.9.dp, ExpenseRed.copy(alpha = 0.42f), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isSelected) GlassPurpleDeep else InkMuted,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassMarbleDot(OrbGreenLight, IncomeGreen, OrbGreenDeep, size = 10.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Income", style = MaterialTheme.typography.labelSmall, color = IncomeGreen)
            Spacer(modifier = Modifier.width(20.dp))
            GlassMarbleDot(OrbRedLight, ExpenseRed, OrbRedDeep, size = 10.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Expense", style = MaterialTheme.typography.labelSmall, color = ExpenseRed)
        }
    }
}

/**
 * Refined 3D extruded porcelain & iris-lavender Pie Chart (cohesive, calm — zero rainbow!).
 */
@Composable
fun CategoryDonutChart(
    slices: List<CategorySliceDatum>,
    currencySymbol: String,
    numberFormat: String,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.amount }
    if (slices.isEmpty() || total <= 0.0) {
        Row(
            modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(106.dp)
                    .shadow(8.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color.White, Color(0xFFF1F3F8))))
                    .border(1.4.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = GlassPurpleCore.copy(alpha = 0.55f), modifier = Modifier.size(32.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "Record expenses to view\nyour spending breakdown",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
        return
    }

    val topSlices = remember(slices) { slices.take(4) }
    var selectedIdx by remember(topSlices) { mutableIntStateOf(0) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(152.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val pieSize = Size(size.width, size.height - 12.dp.toPx())
                val extrusion = 10.dp.toPx()

                drawOval(
                    color = Color(0x2659507A),
                    topLeft = Offset(8.dp.toPx(), extrusion + 9.dp.toPx()),
                    size = Size(pieSize.width - 16.dp.toPx(), pieSize.height - 12.dp.toPx())
                )

                // Extruded lower 3D wall
                var startWall = -90f
                topSlices.forEachIndexed { idx, s ->
                    val sweep = ((s.amount / total) * 360f).toFloat().coerceAtLeast(10f)
                    val (_, _, deep) = cohesiveIrisRamp(idx)
                    val pop = if (idx == selectedIdx) 3.dp.toPx() else 0f
                    val midRad = Math.toRadians((startWall + sweep / 2f).toDouble())
                    val dx = (cos(midRad) * pop).toFloat()
                    val dy = (sin(midRad) * pop).toFloat()

                    for (step in extrusion.toInt() downTo 1 step 2) {
                        drawArc(
                            color = deep.copy(alpha = 0.9f),
                            startAngle = startWall,
                            sweepAngle = (sweep - 2.4f).coerceAtLeast(2f),
                            useCenter = true,
                            topLeft = Offset(dx, dy + step.toFloat()),
                            size = pieSize
                        )
                    }
                    startWall += sweep
                }

                // Top glossy cohesive iris/lavender/pearl wedges
                var startTop = -90f
                topSlices.forEachIndexed { idx, s ->
                    val sweep = ((s.amount / total) * 360f).toFloat().coerceAtLeast(10f)
                    val (light, core, deep) = cohesiveIrisRamp(idx)
                    val pop = if (idx == selectedIdx) 3.dp.toPx() else 0f
                    val midRad = Math.toRadians((startTop + sweep / 2f).toDouble())
                    val dx = (cos(midRad) * pop).toFloat()
                    val dy = (sin(midRad) * pop).toFloat()

                    drawArc(
                        brush = Brush.radialGradient(
                            colors = listOf(light, core, deep),
                            center = Offset(pieSize.width * 0.35f + dx, pieSize.height * 0.24f + dy),
                            radius = pieSize.width * 0.72f
                        ),
                        startAngle = startTop,
                        sweepAngle = (sweep - 2.4f).coerceAtLeast(2f),
                        useCenter = true,
                        topLeft = Offset(dx, dy),
                        size = pieSize
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.7f),
                        startAngle = startTop,
                        sweepAngle = (sweep - 2.4f).coerceAtLeast(2f),
                        useCenter = true,
                        topLeft = Offset(dx, dy),
                        size = pieSize,
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                    startTop += sweep
                }
            }

            // Percentage labels inside wedges (crisp charcoal on light porcelain wedges)
            val pieTotal = topSlices.sumOf { it.amount }
            var accumAngle = -90f
            topSlices.forEachIndexed { idx, s ->
                val sweep = ((s.amount / pieTotal) * 360f).toFloat()
                val pct = ((s.amount / total) * 100.0).toInt()
                if (pct >= 8) {
                    val midRad = Math.toRadians((accumAngle + sweep / 2f).toDouble())
                    val xOff = (cos(midRad) * 43.0).dp
                    val yOff = (sin(midRad) * 39.0 - 4.0).dp
                    Text(
                        text = "$pct%",
                        color = if (idx == selectedIdx) GlassPurpleDeep else InkPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.offset(x = xOff, y = yOff)
                    )
                }
                accumAngle += sweep
            }

            // Raised pure white porcelain center hub
            Box(
                modifier = Modifier
                    .offset(y = (-5).dp)
                    .size(44.dp)
                    .shadow(8.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF1F3F8))))
                    .border(1.6.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = GlassPurpleDeep, modifier = Modifier.size(21.dp))
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Cohesive porcelain marble legend rows
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            topSlices.forEachIndexed { idx, slice ->
                val isSelected = idx == selectedIdx
                val (light, core, deep) = cohesiveIrisRamp(idx)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Color(0xFFF5F7FB) else Color.Transparent)
                        .border(if (isSelected) 1.dp else 0.dp, if (isSelected) PearlRim else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassMarbleDot(light, core, deep, size = 13.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = slice.categoryName,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (isSelected) GlassPurpleDeep else InkPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = Formatters.formatCompactAmount(slice.amount, currencySymbol),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isSelected) GlassPurpleDeep else InkPrimary,
                            fontFamily = NumericFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun TrendLineChart(
    points: List<NetWorthPoint>,
    currencySymbol: String,
    accentColor: Color = GlassPurpleCore,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        Box(modifier = modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
            Text("Add transactions across periods to track progression", style = MaterialTheme.typography.bodySmall, color = InkMuted)
        }
        return
    }
    val minV = points.minOf { it.value }
    val maxV = points.maxOf { it.value }
    val span = max(1.0, maxV - minV)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Low: ${Formatters.formatCompactAmount(minV, currencySymbol)}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = NumericFontFamily), color = InkMuted)
            Text("High: ${Formatters.formatCompactAmount(maxV, currencySymbol)}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = NumericFontFamily, color = accentColor, fontWeight = FontWeight.Bold))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
            val padY = 12.dp.toPx()
            val chartH = (size.height - padY * 2).coerceAtLeast(10f)
            val coords = points.mapIndexed { idx, p ->
                Offset(idx * stepX, padY + chartH * (1f - ((p.value - minV) / span).toFloat()))
            }
            drawLine(Color(0xFFE5E8F0), Offset(0f, size.height - padY), Offset(size.width, size.height - padY), strokeWidth = 1.dp.toPx())
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val curr = coords[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }
            drawPath(fillPath, Brush.verticalGradient(listOf(Color(0x18B5BECD), Color.Transparent)))
            drawPath(linePath, accentColor.copy(alpha = 0.85f), style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round))
            coords.forEachIndexed { idx, c ->
                drawCircle(Color.White, radius = if (idx == coords.lastIndex) 6.5.dp.toPx() else 4.dp.toPx(), center = c)
                drawCircle(accentColor, radius = if (idx == coords.lastIndex) 3.8.dp.toPx() else 2.4.dp.toPx(), center = c)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEach { p ->
                Text(p.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = InkMuted)
            }
        }
    }
}

@Composable
fun AccountDistributionBar(
    segments: List<Pair<String, Double>>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val positive = segments.filter { it.second > 0.0 }
    val total = positive.sumOf { it.second }
    if (positive.isEmpty() || total <= 0.0) return

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFECEFF5), Color(0xFFFFFFFF))))
                .border(1.dp, SoftWellBorder, CircleShape)
                .padding(2.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                var x = 0f
                positive.forEachIndexed { idx, seg ->
                    val (light, core, _) = cohesiveIrisRamp(idx)
                    val w = ((seg.second / total) * size.width).toFloat()
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(light, core)),
                        topLeft = Offset(x, 0f),
                        size = Size((w - 2.dp.toPx()).coerceAtLeast(3f), size.height),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    x += w
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            positive.take(3).forEachIndexed { idx, seg ->
                val (light, core, deep) = cohesiveIrisRamp(idx)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    GlassMarbleDot(light, core, deep, size = 10.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${seg.first} (${String.format("%.0f", seg.second / total * 100)}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
