package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlin.math.*

/**
 * Computes an authentic 2D tangent-circle metaball / gooey liquid bridge Path
 * connecting two droplets (center1, r1) and (center2, r2) with realistic surface tension.
 * Runs crisply at 60fps on every Android API level (24–37+) with zero blur artifacts.
 */
fun buildMetaballBridgePath(
    center1: Offset,
    radius1: Float,
    center2: Offset,
    radius2: Float,
    maxDistance: Float,
    v: Float = 0.54f,
    handleLenRate: Float = 2.3f
): Path? {
    val dx = center2.x - center1.x
    val dy = center2.y - center1.y
    val d = hypot(dx, dy)
    if (d <= 0.001f || radius1 <= 0.001f || radius2 <= 0.001f) return null
    if (d > maxDistance || d <= abs(radius1 - radius2)) return null

    val u1: Float
    val u2: Float
    if (d < radius1 + radius2) {
        u1 = acos(((radius1 * radius1 + d * d - radius2 * radius2) / (2f * radius1 * d)).coerceIn(-1f, 1f))
        u2 = acos(((radius2 * radius2 + d * d - radius1 * radius1) / (2f * radius2 * d)).coerceIn(-1f, 1f))
    } else {
        u1 = 0f
        u2 = 0f
    }

    val angleBetween = atan2(dy, dx)
    val maxSpread = acos(((radius1 - radius2) / d).coerceIn(-1f, 1f))

    val angle1a = angleBetween + u1 + (maxSpread - u1) * v
    val angle1b = angleBetween - u1 - (maxSpread - u1) * v
    val angle2a = angleBetween + PI.toFloat() - u2 - (PI.toFloat() - u2 - maxSpread) * v
    val angle2b = angleBetween - PI.toFloat() + u2 + (PI.toFloat() - u2 - maxSpread) * v

    val p1a = Offset(center1.x + cos(angle1a) * radius1, center1.y + sin(angle1a) * radius1)
    val p1b = Offset(center1.x + cos(angle1b) * radius1, center1.y + sin(angle1b) * radius1)
    val p2a = Offset(center2.x + cos(angle2a) * radius2, center2.y + sin(angle2a) * radius2)
    val p2b = Offset(center2.x + cos(angle2b) * radius2, center2.y + sin(angle2b) * radius2)

    val totalRadius = radius1 + radius2
    val d2Base = min(v * handleLenRate, hypot(p1a.x - p2a.x, p1a.y - p2a.y) / totalRadius)
    val d2 = d2Base * min(1f, d * 2f / totalRadius)

    val r1h = radius1 * d2
    val r2h = radius2 * d2

    val h1a = Offset(p1a.x + cos(angle1a - PI.toFloat() / 2f) * r1h, p1a.y + sin(angle1a - PI.toFloat() / 2f) * r1h)
    val h2a = Offset(p2a.x + cos(angle2a + PI.toFloat() / 2f) * r2h, p2a.y + sin(angle2a + PI.toFloat() / 2f) * r2h)
    val h2b = Offset(p2b.x + cos(angle2b - PI.toFloat() / 2f) * r2h, p2b.y + sin(angle2b - PI.toFloat() / 2f) * r2h)
    val h1b = Offset(p1b.x + cos(angle1b + PI.toFloat() / 2f) * r1h, p1b.y + sin(angle1b + PI.toFloat() / 2f) * r1h)

    return Path().apply {
        moveTo(p1a.x, p1a.y)
        cubicTo(h1a.x, h1a.y, h2a.x, h2a.y, p2a.x, p2a.y)
        lineTo(p2b.x, p2b.y)
        cubicTo(h2b.x, h2b.y, h1b.x, h1b.y, p1b.x, p1b.y)
        close()
    }
}

/**
 * Draws a crystal-clear 3D water surface-tension droplet field (pure optical water over white,
 * zero opaque purple fill!). Every menu anchor holds a tiny stationary dew drop; the active
 * transparent lens magnetically pulls nearby dew drops and forms curved clear-water bridges.
 */
fun DrawScope.drawMetaballDropletField(
    anchorCenters: List<Offset>,
    activeCenter: Offset,
    stationaryRadius: Float,
    activeRadius: Float,
    magneticReach: Float,
    stretchRatio: Float = 1f,
    verticalAxis: Boolean = false
) {
    val pulledAnchors = anchorCenters.map { anchor ->
        val dist = hypot(anchor.x - activeCenter.x, anchor.y - activeCenter.y)
        val pull = (1f - (dist / magneticReach)).coerceIn(0f, 1f)
        val pulledPos = Offset(
            anchor.x + (activeCenter.x - anchor.x) * (pull * 0.42f),
            anchor.y + (activeCenter.y - anchor.y) * (pull * 0.42f)
        )
        val r = stationaryRadius * (1f + pull * 0.45f)
        Triple(pulledPos, r, pull)
    }

    // 1. Soft optical drop shadows underneath dew drops & active clear-water lens
    pulledAnchors.forEach { (pos, r, pull) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(WaterClearShadow.copy(alpha = 0.2f + pull * 0.14f), Color.Transparent),
                center = Offset(pos.x, pos.y + 2.dp.toPx()),
                radius = r * 1.45f
            ),
            radius = r * 1.45f,
            center = Offset(pos.x, pos.y + 2.dp.toPx())
        )
    }
    val rx = if (verticalAxis) activeRadius / stretchRatio.coerceIn(0.88f, 1.18f) else activeRadius * stretchRatio.coerceIn(0.88f, 1.24f)
    val ry = if (verticalAxis) activeRadius * stretchRatio.coerceIn(0.88f, 1.24f) else activeRadius / stretchRatio.coerceIn(0.88f, 1.18f)

    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(WaterClearShadow.copy(alpha = 0.28f), Color.Transparent),
            center = Offset(activeCenter.x, activeCenter.y + 3.dp.toPx()),
            radius = max(rx, ry) * 1.35f
        ),
        topLeft = Offset(activeCenter.x - rx * 1.18f, activeCenter.y - ry * 0.92f + 3.dp.toPx()),
        size = Size(rx * 2.36f, ry * 2.08f)
    )

    // 2. Clear surface-tension water bridges pulling magnetically during travel
    val bridgeBrush = Brush.linearGradient(
        colors = listOf(Color(0x52E6EEF8), Color(0x28FFFFFF), Color(0x4AD4DFEE))
    )
    pulledAnchors.forEach { (pos, r, pull) ->
        if (pull > 0.05f) {
            val bridge = buildMetaballBridgePath(
                center1 = activeCenter,
                radius1 = activeRadius * (0.94f + 0.05f * stretchRatio),
                center2 = pos,
                radius2 = r,
                maxDistance = magneticReach * 1.05f,
                v = 0.56f,
                handleLenRate = 2.3f
            )
            if (bridge != null) {
                drawPath(path = bridge, brush = bridgeBrush)
                drawPath(
                    path = bridge,
                    color = WaterClearEdge.copy(alpha = 0.55f),
                    style = Stroke(width = 0.85.dp.toPx())
                )
            }
        }
    }

    // 3. Stationary transparent dew beads on every item anchor
    pulledAnchors.forEach { (pos, r, pull) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.65f),
                    Color(0x18E4ECF7),
                    Color(0x52BCCADF).copy(alpha = 0.28f + pull * 0.16f)
                ),
                center = Offset(pos.x - r * 0.26f, pos.y - r * 0.30f),
                radius = r * 1.45f
            ),
            radius = r,
            center = pos
        )
        drawCircle(
            color = WaterClearEdge.copy(alpha = 0.55f + pull * 0.25f),
            radius = r,
            center = pos,
            style = Stroke(width = 0.75.dp.toPx())
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = r * 0.26f,
            center = Offset(pos.x - r * 0.32f, pos.y - r * 0.34f)
        )
    }

    // 4. Primary 3D clear-water convex droplet
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.52f),
                Color.White.copy(alpha = 0.08f),
                Color(0x38D6E1F0),
                Color(0x66AEBDD4)
            ),
            center = Offset(activeCenter.x - rx * 0.22f, activeCenter.y - ry * 0.28f),
            radius = max(rx, ry) * 1.38f
        ),
        topLeft = Offset(activeCenter.x - rx, activeCenter.y - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    // Bright caustic light refraction pool at bottom inside
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.65f), Color.Transparent),
            center = Offset(activeCenter.x + rx * 0.12f, activeCenter.y + ry * 0.58f),
            radius = rx * 0.65f
        ),
        topLeft = Offset(activeCenter.x - rx * 0.55f, activeCenter.y + ry * 0.15f),
        size = Size(rx * 1.2f, ry * 0.72f)
    )
    // Glossy convex upper meniscus arc
    drawOval(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.88f), Color.Transparent),
            startY = activeCenter.y - ry,
            endY = activeCenter.y - ry * 0.1f
        ),
        topLeft = Offset(activeCenter.x - rx * 0.68f, activeCenter.y - ry * 0.86f),
        size = Size(rx * 1.36f, ry * 0.62f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.96f),
        radius = min(rx, ry) * 0.16f,
        center = Offset(activeCenter.x - rx * 0.34f, activeCenter.y - ry * 0.36f)
    )
    drawOval(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.95f), Color(0x889EB0CA))
        ),
        topLeft = Offset(activeCenter.x - rx, activeCenter.y - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = 1.05.dp.toPx())
    )
}

/**
 * Draws a crystal-clear 3D WATER SURFACE TENSION dome RIGHT ON TOP of the selected menu item.
 * Designed as a transparent optical overlay so the selected icon & label shine clearly through
 * a realistic curved water meniscus with specular glint, refractive rim, bottom caustic bounce,
 * and magnetic dew-drop surface tension bridges while gliding between tabs.
 */
fun DrawScope.drawClearWaterLensOverlay(
    anchorCenters: List<Offset>,
    activeCenter: Offset,
    lensRadiusX: Float,
    lensRadiusY: Float,
    magneticReach: Float,
    stretchRatio: Float = 1f,
    verticalAxis: Boolean = false
) {
    val rx = if (verticalAxis) lensRadiusX / stretchRatio.coerceIn(0.9f, 1.12f)
    else lensRadiusX * stretchRatio.coerceIn(0.9f, 1.22f)
    val ry = if (verticalAxis) lensRadiusY * stretchRatio.coerceIn(0.9f, 1.22f)
    else lensRadiusY / stretchRatio.coerceIn(0.9f, 1.1f)
    val cornerR = min(rx, ry)

    val topLeft = Offset(activeCenter.x - rx, activeCenter.y - ry)
    val lensSize = Size(rx * 2f, ry * 2f)

    // 1. Soft refractive shadow ring right beneath the water dome edge
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x04000000), Color(0x1E33425C), Color.Transparent),
            center = Offset(activeCenter.x, activeCenter.y + 3.dp.toPx()),
            radius = max(rx, ry) * 1.18f
        ),
        topLeft = Offset(topLeft.x - 3.dp.toPx(), topLeft.y + 2.dp.toPx()),
        size = Size(lensSize.width + 6.dp.toPx(), lensSize.height + 5.dp.toPx()),
        cornerRadius = CornerRadius(cornerR + 3.dp.toPx(), cornerR + 3.dp.toPx())
    )

    // 2. Tiny clear dew beads resting gently near unselected items + magnetic tension bridge when approaching
    val dewRadius = 2.8.dp.toPx()
    anchorCenters.forEach { anchor ->
        val dist = hypot(anchor.x - activeCenter.x, anchor.y - activeCenter.y)
        val pull = (1f - (dist / magneticReach)).coerceIn(0f, 1f)
        val isUnderLens = dist < max(rx, ry) * 0.62f
        if (!isUnderLens) {
            val pulled = Offset(
                anchor.x + (activeCenter.x - anchor.x) * (pull * 0.36f),
                anchor.y + (activeCenter.y - anchor.y) * (pull * 0.36f)
            )
            val beadR = dewRadius * (1f + pull * 0.45f)
            if (pull > 0.08f) {
                val bridge = buildMetaballBridgePath(
                    center1 = activeCenter,
                    radius1 = min(rx, ry) * 0.88f,
                    center2 = pulled,
                    radius2 = beadR,
                    maxDistance = magneticReach * 1.05f,
                    v = 0.56f,
                    handleLenRate = 2.15f
                )
                if (bridge != null) {
                    drawPath(
                        path = bridge,
                        brush = Brush.linearGradient(
                            listOf(Color(0x36FFFFFF), Color(0x2EAFC0D9), Color(0x26FFFFFF))
                        )
                    )
                    drawPath(
                        path = bridge,
                        color = Color(0x72A6B8D2),
                        style = Stroke(width = 0.75.dp.toPx())
                    )
                }
            }
            // Stationary clear dew drop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.7f), Color(0x14FFFFFF), Color(0x45B3C2D8)),
                    center = Offset(pulled.x - beadR * 0.25f, pulled.y - beadR * 0.28f),
                    radius = beadR * 1.35f
                ),
                radius = beadR,
                center = pulled
            )
            drawCircle(
                color = Color(0x66A9B9D0),
                radius = beadR,
                center = pulled,
                style = Stroke(width = 0.6.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = beadR * 0.28f,
                center = Offset(pulled.x - beadR * 0.3f, pulled.y - beadR * 0.32f)
            )
        }
    }

    // 3. Crystal-clear water dome volume: transparent center so icon & text read 100% sharp,
    // thickening slightly at the curved meniscus perimeter like real surface tension!
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.02f),
                Color(0x22DAE4F2),
                Color(0x42B4C4DC)
            ),
            center = Offset(activeCenter.x, activeCenter.y - ry * 0.06f),
            radius = max(rx, ry) * 1.05f
        ),
        topLeft = topLeft,
        size = lensSize,
        cornerRadius = CornerRadius(cornerR, cornerR)
    )

    // 4. Lower internal bright caustic pool (sunlight refracted through convex water onto white dock)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.56f), Color.Transparent),
            center = Offset(activeCenter.x, activeCenter.y + ry * 0.72f),
            radius = rx * 0.68f
        ),
        topLeft = Offset(activeCenter.x - rx * 0.62f, activeCenter.y + ry * 0.42f),
        size = Size(rx * 1.24f, ry * 0.46f)
    )

    // 5. Outer optical dark-cool refraction hairline (gives convincing 3D thickness against pure white!)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0x55C0CCE0), Color(0x6E8FA1BE), Color(0x887C8FA9))
        ),
        topLeft = topLeft,
        size = lensSize,
        cornerRadius = CornerRadius(cornerR, cornerR),
        style = Stroke(width = 1.15.dp.toPx())
    )

    // 6. Crisp inner white meniscus highlight rim (just inside outer edge)
    val inset = 1.4.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.78f))
        ),
        topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
        size = Size((lensSize.width - inset * 2f).coerceAtLeast(1f), (lensSize.height - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius((cornerR - inset).coerceAtLeast(1f), (cornerR - inset).coerceAtLeast(1f)),
        style = Stroke(width = 1.35.dp.toPx())
    )

    // 7. Curved upper-left studio specular crescent arc on the dome surface
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.0f)),
            start = Offset(topLeft.x + rx * 0.25f, topLeft.y + 3.dp.toPx()),
            end = Offset(topLeft.x + rx * 1.45f, topLeft.y + ry * 0.75f)
        ),
        startAngle = 198f,
        sweepAngle = 108f,
        useCenter = false,
        topLeft = Offset(topLeft.x + 5.dp.toPx(), topLeft.y + 3.5.dp.toPx()),
        size = Size((lensSize.width - 10.dp.toPx()).coerceAtLeast(1f), (lensSize.height * 0.56f).coerceAtLeast(1f)),
        style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
    )

    // 8. Secondary pinpoint specular catchlight dot
    drawCircle(
        color = Color.White.copy(alpha = 0.95f),
        radius = 1.8.dp.toPx(),
        center = Offset(topLeft.x + rx * 0.36f, topLeft.y + ry * 0.26f)
    )
}

/**
 * Pure-white sculpted segmented menu with crystal-clear 3D water droplet selection!
 */
@Composable
fun GooeySegmentedMenu(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(stiffness = 240f, dampingRatio = 0.60f),
        label = "gooeySegPos"
    )
    val speed = abs(selectedIndex.toFloat() - animatedIndex)
    val stretch = 1f + (speed * 0.18f).coerceAtMost(0.22f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF6F7FB))))
            .border(1.3.dp, Brush.verticalGradient(listOf(Color.White, PearlRim)), RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        val count = options.size
        val itemWidthPx = constraints.maxWidth.toFloat() / count
        val heightPx = constraints.maxHeight.toFloat()
        val dropY = heightPx / 2f

        // Labels sit inside the pure-white porcelain track
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            role = Role.Tab,
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (isSelected) GlassPurpleDeep else InkMuted,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Clear 3D water surface-tension meniscus lens floating cleanly ON TOP of selected option
        Canvas(modifier = Modifier.fillMaxSize()) {
            val anchors = (0 until count).map { idx ->
                Offset(idx * itemWidthPx + itemWidthPx / 2f, dropY)
            }
            val activeX = animatedIndex * itemWidthPx + itemWidthPx / 2f
            drawClearWaterLensOverlay(
                anchorCenters = anchors,
                activeCenter = Offset(activeX, dropY),
                lensRadiusX = (itemWidthPx * 0.44f).coerceAtMost(46.dp.toPx()),
                lensRadiusY = (heightPx * 0.44f).coerceAtMost(19.dp.toPx()),
                magneticReach = itemWidthPx * 1.15f,
                stretchRatio = stretch,
                verticalAxis = false
            )
        }
    }
}
