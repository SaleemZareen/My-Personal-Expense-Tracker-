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
 * Vibrant cohesive chart palette used for spending categories & account segments
 * when a slice doesn't specify a distinct color.
 */
private val vibrantChartPalette = listOf(
    Color(0xFF2563EB), // Royal Blue
    Color(0xFF059669), // Emerald Green
    Color(0xFFE11D48), // Rose Crimson
    Color(0xFFD97706), // Amber Gold
    Color(0xFF7C3AED), // Violet
    Color(0xFF0891B2), // Ocean Teal
    Color(0xFFEA580C), // Vivid Orange
    Color(0xFF4F46E5)  // Indigo
)

private fun rampFromColor(base: Color): Triple<Color, Color, Color> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    val lightHsv = floatArrayOf(hsv[0], (hsv[1] * 0.58f).coerceIn(0f, 1f), (hsv[2] * 1.25f).coerceIn(0f, 1f))
    val deepHsv = floatArrayOf(hsv[0], (hsv[1] * 1.08f).coerceIn(0f, 1f), (hsv[2] * 0.68f).coerceIn(0f, 1f))
    return Triple(
        Color(android.graphics.Color.HSVToColor(lightHsv)),
        base,
        Color(android.graphics.Color.HSVToColor(deepHsv))
    )
}

private fun cohesiveIrisRamp(idx: Int): Triple<Color, Color, Color> =
    rampFromColor(vibrantChartPalette[idx % vibrantChartPalette.size])

private fun isColorTooNeutral(color: Color): Boolean {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[1] < 0.18f || hsv[2] > 0.94f
}

private fun sliceDisplayColor(raw: Color, idx: Int): Color =
    if (isColorTooNeutral(raw)) vibrantChartPalette[idx % vibrantChartPalette.size] else raw

private fun onColorFor(bg: Color): Color {
    val lum = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
    return if (lum > 0.62f) Color(0xFF1A1C24) else Color.White
}

data class AccountSegmentDatum(
    val name: String,
    val amount: Double,
    val color: Color
)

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

    val topSlices = remember(slices) { slices.take(5) }
    val sliceColors = remember(topSlices) {
        topSlices.mapIndexed { idx, s -> sliceDisplayColor(s.color, idx) }
    }
    var selectedIdx by remember(topSlices) { mutableIntStateOf(0) }
    val palette = LocalAppPalette.current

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
                    color = Color(0x262B3550),
                    topLeft = Offset(8.dp.toPx(), extrusion + 9.dp.toPx()),
                    size = Size(pieSize.width - 16.dp.toPx(), pieSize.height - 12.dp.toPx())
                )

                // Extruded lower 3D wall
                var startWall = -90f
                topSlices.forEachIndexed { idx, s ->
                    val sweep = ((s.amount / total) * 360f).toFloat().coerceAtLeast(10f)
                    val (_, _, deep) = rampFromColor(sliceColors[idx])
                    val pop = if (idx == selectedIdx) 3.dp.toPx() else 0f
                    val midRad = Math.toRadians((startWall + sweep / 2f).toDouble())
                    val dx = (cos(midRad) * pop).toFloat()
                    val dy = (sin(midRad) * pop).toFloat()

                    for (step in extrusion.toInt() downTo 1 step 2) {
                        drawArc(
                            color = deep.copy(alpha = 0.92f),
                            startAngle = startWall,
                            sweepAngle = (sweep - 2.4f).coerceAtLeast(2f),
                            useCenter = true,
                            topLeft = Offset(dx, dy + step.toFloat()),
                            size = pieSize
                        )
                    }
                    startWall += sweep
                }

                // Top glossy vibrant wedges matching category colors
                var startTop = -90f
                topSlices.forEachIndexed { idx, s ->
                    val sweep = ((s.amount / total) * 360f).toFloat().coerceAtLeast(10f)
                    val (light, core, deep) = rampFromColor(sliceColors[idx])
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
                        color = Color.White.copy(alpha = 0.75f),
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

            // High-contrast percentage labels inside wedges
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
                        color = onColorFor(sliceColors[idx]),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.offset(x = xOff, y = yOff)
                    )
                }
                accumAngle += sweep
            }

            // Raised center hub adapted to active theme
            Box(
                modifier = Modifier
                    .offset(y = (-5).dp)
                    .size(44.dp)
                    .shadow(8.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom)))
                    .border(1.6.dp, palette.cardRimTop, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = sliceColors.getOrElse(selectedIdx) { palette.accent }, modifier = Modifier.size(21.dp))
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Vibrant color-matched legend rows
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            topSlices.forEachIndexed { idx, slice ->
                val isSelected = idx == selectedIdx
                val baseColor = sliceColors[idx]
                val (light, core, deep) = rampFromColor(baseColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) core.copy(alpha = if (palette.isDark) 0.22f else 0.11f) else Color.Transparent)
                        .border(if (isSelected) 1.dp else 0.dp, if (isSelected) core.copy(alpha = 0.40f) else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassMarbleDot(light, core, deep, size = 12.dp)
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = slice.categoryName,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (isSelected) (if (palette.isDark) light else deep) else palette.inkPrimary,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = Formatters.formatCompactAmount(slice.amount, currencySymbol),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (palette.isDark) light else deep,
                            fontFamily = NumericFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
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
    val colored = remember(segments) {
        segments.mapIndexed { idx, (name, bal) ->
            AccountSegmentDatum(name, bal, vibrantChartPalette[idx % vibrantChartPalette.size])
        }
    }
    AccountDistributionBarColored(colored, currencySymbol, modifier)
}

@Composable
fun AccountDistributionBarColored(
    segments: List<AccountSegmentDatum>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val positive = segments.filter { it.amount > 0.0 }
    val total = positive.sumOf { it.amount }
    if (positive.isEmpty() || total <= 0.0) return
    val palette = LocalAppPalette.current

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(CircleShape)
                .background(palette.wellBg)
                .border(1.dp, palette.wellBorder, CircleShape)
                .padding(2.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                var x = 0f
                val gap = 2.dp.toPx()
                positive.forEachIndexed { idx, seg ->
                    val (light, core, _) = rampFromColor(sliceDisplayColor(seg.color, idx))
                    val rawW = ((seg.amount / total) * size.width).toFloat()
                    val segW = if (positive.size > 1) (rawW - gap).coerceAtLeast(4f) else rawW
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(light, core)),
                        topLeft = Offset(x, 0f),
                        size = Size(segW, size.height),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                    x += rawW
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            positive.take(6).chunked(3).forEachIndexed { rowIdx, rowSegs ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowSegs.forEachIndexed { colIdx, seg ->
                        val idx = rowIdx * 3 + colIdx
                        val (light, core, deep) = rampFromColor(sliceDisplayColor(seg.color, idx))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            GlassMarbleDot(light, core, deep, size = 10.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${seg.name} (${String.format("%.0f", seg.amount / total * 100)}%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (palette.isDark) light else deep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(3 - rowSegs.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Sculpted horizontal ranked progress bar chart for comparing top categories or items.
 */
@Composable
fun HorizontalRankedBarChart(
    items: List<CategorySliceDatum>,
    currencySymbol: String,
    accentColor: Color = GlassPurpleCore,
    modifier: Modifier = Modifier
) {
    val positive = items.filter { it.amount > 0.0 }.sortedByDescending { it.amount }.take(6)
    val total = positive.sumOf { it.amount }
    if (positive.isEmpty() || total <= 0.0) {
        Box(
            modifier = modifier.fillMaxWidth().height(110.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Record transactions to view ranked breakdown",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
        return
    }

    val maxAmount = positive.maxOf { it.amount }.coerceAtLeast(1.0)
    var selectedIdx by remember(positive) { mutableIntStateOf(0) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        positive.forEachIndexed { idx, item ->
            val isSelected = idx == selectedIdx
            val ratio = (item.amount / maxAmount).toFloat().coerceIn(0.05f, 1f)
            val pct = (item.amount / total * 100.0).toInt()
            val barTint = if (item.color != Color.Transparent) item.color else accentColor

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) Color(0xFFF6F8FC) else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) PearlRim else Color.Transparent,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { selectedIdx = idx }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .shadow(3.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF1F4F9))))
                            .border(0.9.dp, if (isSelected) barTint.copy(alpha = 0.55f) else PearlBorderSubtle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) barTint else InkSecondary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) InkPrimary else InkSecondary,
                            shadow = raisedTextShadow(1.6f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = barTint,
                            fontFamily = NumericFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Formatters.formatCompactAmount(item.amount, currencySymbol),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = InkPrimary,
                            fontFamily = NumericFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFFEDF0F6), Color(0xFFFFFFFF))))
                        .border(0.9.dp, SoftWellBorder, CircleShape)
                        .padding(1.5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(ratio)
                            .shadow(2.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White,
                                        barTint.copy(alpha = if (isSelected) 0.28f else 0.18f),
                                        barTint.copy(alpha = if (isSelected) 0.42f else 0.28f)
                                    )
                                )
                            )
                            .border(0.9.dp, barTint.copy(alpha = if (isSelected) 0.65f else 0.42f), CircleShape)
                    )
                }
            }
        }
    }
}

/**
 * Diverging surplus vs deficit net cash-flow bar chart centered around a zero baseline.
 */
@Composable
fun CashFlowDivergingBarChart(
    data: List<MonthlyBarDatum>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    if (data.isEmpty() || data.all { it.income == 0.0 && it.expense == 0.0 }) {
        Box(
            modifier = modifier.fillMaxWidth().height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Record income and expenses to view net surplus or deficit",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
        return
    }

    val netValues = remember(data) { data.map { it.income - it.expense } }
    val maxAbs = max(1.0, netValues.maxOf { kotlin.math.abs(it) })
    var selectedIdx by remember(data) { mutableIntStateOf(data.lastIndex) }
    val active = data.getOrNull(selectedIdx) ?: data.last()
    val activeNet = active.income - active.expense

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
            Text(
                text = (if (activeNet >= 0) "Surplus +" else "Deficit -") +
                    Formatters.formatCompactAmount(kotlin.math.abs(activeNet), currencySymbol),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (activeNet >= 0) IncomeGreen else ExpenseRed,
                    fontFamily = NumericFontFamily,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(152.dp)) {
            // Subtle horizontal zero baseline
            Canvas(modifier = Modifier.fillMaxSize().padding(bottom = 22.dp)) {
                val midY = size.height / 2f
                drawLine(
                    color = Color(0xFFD7DCE6),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.4.dp.toPx()
                )
                drawLine(
                    color = Color(0xFFECEFF5),
                    start = Offset(0f, midY * 0.45f),
                    end = Offset(size.width, midY * 0.45f),
                    strokeWidth = 0.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
                drawLine(
                    color = Color(0xFFECEFF5),
                    start = Offset(0f, midY * 1.55f),
                    end = Offset(size.width, midY * 1.55f),
                    strokeWidth = 0.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
            }
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                data.forEachIndexed { idx, item ->
                    val net = item.income - item.expense
                    val isSurplus = net >= 0
                    val isSelected = idx == selectedIdx
                    val frac = (kotlin.math.abs(net) / maxAbs).toFloat().coerceIn(0f, 1f)
                    val accent = if (isSurplus) IncomeGreen else ExpenseRed

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) Color(0xFFF4F6FA) else Color.Transparent)
                            .border(
                                width = if (isSelected) 0.9.dp else 0.dp,
                                color = if (isSelected) PearlRim else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedIdx = idx }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Upper half (surplus)
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (isSurplus && frac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .fillMaxHeight(max(0.1f, frac * 0.94f))
                                        .shadow(3.dp, RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                        .background(Brush.horizontalGradient(listOf(Color(0xFFE5EFEA), Color.White, Color(0xFFEDF5F1))))
                                        .border(1.dp, accent.copy(alpha = if (isSelected) 0.72f else 0.45f), RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                )
                            }
                        }
                        // Lower half (deficit)
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            if (!isSurplus && frac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .fillMaxHeight(max(0.1f, frac * 0.94f))
                                        .shadow(2.dp, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 7.dp, bottomEnd = 7.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                                        .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 7.dp, bottomEnd = 7.dp))
                                        .background(Brush.horizontalGradient(listOf(Color(0xFFF0E4E6), Color.White, Color(0xFFF6ECEE))))
                                        .border(1.dp, accent.copy(alpha = if (isSelected) 0.72f else 0.45f), RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 7.dp, bottomEnd = 7.dp))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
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
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassMarbleDot(OrbGreenLight, IncomeGreen, OrbGreenDeep, size = 10.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Surplus", style = MaterialTheme.typography.labelSmall, color = IncomeGreen)
            Spacer(modifier = Modifier.width(20.dp))
            GlassMarbleDot(OrbRedLight, ExpenseRed, OrbRedDeep, size = 10.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Deficit", style = MaterialTheme.typography.labelSmall, color = ExpenseRed)
        }
    }
}

/**
 * Smooth cubic-bezier filled area rhythm chart for spending, income, or cash-flow trends.
 */
@Composable
fun DailySpendingAreaChart(
    points: List<NetWorthPoint>,
    currencySymbol: String,
    accentColor: Color = ExpenseRed,
    emptyMessage: String = "Add transactions in this period to view activity rhythm",
    modifier: Modifier = Modifier
) {
    if (points.size < 2 || points.all { it.value == 0.0 }) {
        Box(
            modifier = modifier.fillMaxWidth().height(126.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(emptyMessage, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        }
        return
    }

    val minV = points.minOf { it.value }.coerceAtMost(0.0)
    val maxV = points.maxOf { it.value }
    val span = max(1.0, maxV - minV)
    val peakPoint = points.maxByOrNull { it.value } ?: points.last()
    val avgVal = points.map { it.value }.average()
    val peakIdx = points.indexOfFirst { it === peakPoint }.coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF1F3F8), Color(0xFFFCFDFF))))
                .border(1.dp, SoftWellBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Peak (${peakPoint.label}): ${Formatters.formatCompactAmount(peakPoint.value, currencySymbol)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accentColor,
                    fontFamily = NumericFontFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = "Avg: ${Formatters.formatCompactAmount(avgVal, currencySymbol)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = InkSecondary,
                    fontFamily = NumericFontFamily,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(124.dp)) {
            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
            val padY = 14.dp.toPx()
            val chartH = (size.height - padY * 2).coerceAtLeast(12f)

            // Soft horizontal guide lines
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = padY + chartH * frac
                drawLine(
                    color = Color(0xFFE7EBF3),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (frac == 1f) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }

            val coords = points.mapIndexed { idx, p ->
                val norm = ((p.value - minV) / span).toFloat().coerceIn(0f, 1f)
                Offset(idx * stepX, padY + chartH * (1f - norm))
            }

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
                lineTo(coords.last().x, size.height - padY)
                lineTo(coords.first().x, size.height - padY)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.24f), accentColor.copy(alpha = 0.03f)),
                    startY = padY,
                    endY = size.height - padY
                )
            )
            // Raised glossy white halo beneath the stroke
            drawPath(
                path = linePath,
                color = Color.White.copy(alpha = 0.9f),
                style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = linePath,
                color = accentColor.copy(alpha = 0.88f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            coords.forEachIndexed { idx, c ->
                val isPeak = idx == peakIdx
                drawCircle(
                    color = Color.White,
                    radius = if (isPeak) 7.dp.toPx() else 4.2.dp.toPx(),
                    center = c
                )
                drawCircle(
                    color = accentColor,
                    radius = if (isPeak) 4.dp.toPx() else 2.4.dp.toPx(),
                    center = c
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, p ->
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (idx == peakIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == peakIdx) accentColor else InkMuted
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

