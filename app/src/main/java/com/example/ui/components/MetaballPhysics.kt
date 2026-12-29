package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlin.math.*

/**
 * Generates a smooth, closed organic amorphous water-droplet Path (cubic-Bézier spline via
 * Catmull-Rom conversion) with subtle natural asymmetry and metaball morphing deformation
 * driven by travel [stretchRatio] and [morphPhase] — never a rigid oval or pill!
 */
fun buildOrganicLiquidBlobPath(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    stretchRatio: Float = 1f,
    morphPhase: Float = 0f,
    verticalAxis: Boolean = false,
    samples: Int = 20
): Path {
    val travelFactor = (stretchRatio - 1f).coerceIn(0f, 0.35f)
    val rxBase = if (verticalAxis) radiusX / (1f + travelFactor * 0.42f) else radiusX * (1f + travelFactor * 0.85f)
    val ryBase = if (verticalAxis) radiusY * (1f + travelFactor * 0.85f) else radiusY / (1f + travelFactor * 0.42f)

    // Asymmetric organic amplitude intensifies smoothly while morphing between menu items
    val organicAmp = 0.055f + (travelFactor * 0.24f).coerceAtMost(0.085f)

    val pts = Array(samples) { i ->
        val theta = (i.toFloat() / samples) * (2f * PI.toFloat())
        // Multi-harmonic contour produces a lifelike amorphous liquid droplet with soft lobes
        val wave2 = 0.42f * sin(2f * theta + morphPhase * 1.15f + 0.6f)
        val wave3 = 0.38f * cos(3f * theta - morphPhase * 1.45f + 1.1f)
        val wave4 = 0.20f * sin(4f * theta + morphPhase * 0.85f - 0.4f)
        // Slight natural top-left fullness / organic gravity settle
        val settle = 0.025f * sin(theta - 0.55f)
        val mod = 1f + organicAmp * (wave2 + wave3 + wave4) + settle
        Offset(
            x = center.x + cos(theta) * rxBase * mod,
            y = center.y + sin(theta) * ryBase * mod
        )
    }

    // Closed Catmull-Rom spline converted cleanly to cubic Bézier segments
    val path = Path()
    path.moveTo(pts[0].x, pts[0].y)
    val tension = 1f / 6f
    for (i in 0 until samples) {
        val p0 = pts[(i - 1 + samples) % samples]
        val p1 = pts[i]
        val p2 = pts[(i + 1) % samples]
        val p3 = pts[(i + 2) % samples]

        val c1 = Offset(p1.x + (p2.x - p0.x) * tension, p1.y + (p2.y - p0.y) * tension)
        val c2 = Offset(p2.x - (p3.x - p1.x) * tension, p2.y - (p3.y - p1.y) * tension)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    path.close()
    return path
}

/**
 * Computes an authentic 2D tangent-circle metaball / gooey liquid bridge Path
 * connecting two droplets (center1, r1) and (center2, r2) with realistic surface tension.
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
 * Draws a 3D liquid glass organic droplet (amorphous metaball blob) with zero resting dots or tracking marks.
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
    drawClearWaterLensOverlay(
        anchorCenters = anchorCenters,
        activeCenter = activeCenter,
        lensRadiusX = activeRadius,
        lensRadiusY = activeRadius,
        magneticReach = magneticReach,
        stretchRatio = stretchRatio,
        verticalAxis = verticalAxis
    )
}

/**
 * Renders the unified **3D Liquid Glass Organic Blob** across the entire app:
 * - Amorphous organic water-droplet silhouette (smooth cubic-Bézier metaball contour)
 * - Refractive glassmorphism with crystal-clear translucent center so icons & text stay razor sharp
 * - Subtle chromatic aberration (delicate cyan & magenta-violet prismatic rim offsets)
 * - Glossy studio specular edge highlights, internal caustic glow & pinpoint catchlights
 * - Zero resting dots, zero background tracking marks!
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
    val axisCoord = if (verticalAxis) activeCenter.y else activeCenter.x
    val morphPhase = (axisCoord / 72f) + (stretchRatio - 1f) * 3.8f

    val blobPath = buildOrganicLiquidBlobPath(
        center = activeCenter,
        radiusX = lensRadiusX,
        radiusY = lensRadiusY,
        stretchRatio = stretchRatio,
        morphPhase = morphPhase,
        verticalAxis = verticalAxis
    )

    val maxR = max(lensRadiusX, lensRadiusY)
    val minR = min(lensRadiusX, lensRadiusY)

    // 1. Soft refractive shadow / caustic pool beneath the organic droplet for floating 3D lift
    translate(left = 0.8.dp.toPx(), top = 2.6.dp.toPx()) {
        drawPath(
            path = blobPath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2843557A), Color(0x145B6E94), Color.Transparent),
                center = Offset(activeCenter.x, activeCenter.y + lensRadiusY * 0.25f),
                radius = maxR * 1.18f
            )
        )
    }

    // 2. Subtle chromatic aberration fringes (cyan-blue top-left, soft magenta-violet bottom-right)
    val caOffset = 1.15.dp.toPx()
    translate(left = -caOffset, top = -caOffset * 0.55f) {
        drawPath(
            path = blobPath,
            color = Color(0x4200C8FF),
            style = Stroke(width = 1.25.dp.toPx())
        )
    }
    translate(left = caOffset, top = caOffset * 0.55f) {
        drawPath(
            path = blobPath,
            color = Color(0x38D946EF),
            style = Stroke(width = 1.25.dp.toPx())
        )
    }

    // 3. Crystal-clear translucent refractive glass body (clear center, slightly thicker icy-lavender meniscus rim)
    drawPath(
        path = blobPath,
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color(0x0EEBF4FF),
                Color(0x26C9DCF5),
                Color(0x46B8A8EA)
            ),
            center = Offset(activeCenter.x - lensRadiusX * 0.14f, activeCenter.y - lensRadiusY * 0.18f),
            radius = maxR * 1.12f
        )
    )

    // 4. Inside-blob refractive caustics, inner glass depth & upper specular sheen clipped cleanly to organic contour
    clipPath(blobPath) {
        // Lower bright refracted caustic pool
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.72f), Color(0x2800D4FF), Color.Transparent),
                center = Offset(activeCenter.x + lensRadiusX * 0.08f, activeCenter.y + lensRadiusY * 0.68f),
                radius = maxR * 0.64f
            ),
            topLeft = Offset(activeCenter.x - lensRadiusX * 0.68f, activeCenter.y + lensRadiusY * 0.28f),
            size = Size(lensRadiusX * 1.36f, lensRadiusY * 0.72f)
        )

        // Subtle cool-cyan refracted edge bounce on the bottom-left interior curve
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2E7CE8FF), Color.Transparent),
                center = Offset(activeCenter.x - lensRadiusX * 0.56f, activeCenter.y + lensRadiusY * 0.44f),
                radius = minR * 0.72f
            ),
            topLeft = Offset(activeCenter.x - lensRadiusX * 0.96f, activeCenter.y + lensRadiusY * 0.02f),
            size = Size(lensRadiusX * 0.9f, lensRadiusY * 0.9f)
        )

        // Subtle soft purple-magenta glass dispersion bounce on the upper-right interior curve
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x26C084FC), Color.Transparent),
                center = Offset(activeCenter.x + lensRadiusX * 0.58f, activeCenter.y - lensRadiusY * 0.36f),
                radius = minR * 0.70f
            ),
            topLeft = Offset(activeCenter.x + lensRadiusX * 0.08f, activeCenter.y - lensRadiusY * 0.86f),
            size = Size(lensRadiusX * 0.92f, lensRadiusY * 0.92f)
        )

        // Glossy top-left overhead glass reflection sheen band
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.82f), Color.White.copy(alpha = 0.14f), Color.Transparent),
                startY = activeCenter.y - lensRadiusY * 0.98f,
                endY = activeCenter.y - lensRadiusY * 0.08f
            ),
            topLeft = Offset(activeCenter.x - lensRadiusX * 0.76f, activeCenter.y - lensRadiusY * 0.94f),
            size = Size(lensRadiusX * 1.48f, lensRadiusY * 0.78f)
        )

        // Thick inner white meniscus highlight following the organic blob contour
        drawPath(
            path = blobPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.98f),
                    Color.White.copy(alpha = 0.28f),
                    Color(0x66A5F3FC),
                    Color.White.copy(alpha = 0.86f)
                ),
                start = Offset(activeCenter.x - lensRadiusX, activeCenter.y - lensRadiusY),
                end = Offset(activeCenter.x + lensRadiusX, activeCenter.y + lensRadiusY)
            ),
            style = Stroke(width = 2.6.dp.toPx())
        )
    }

    // 5. Crisp outer optical refraction hairline defining glass thickness clearly against light surfaces
    drawPath(
        path = blobPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0x748296B8),
                Color(0x886E659E),
                Color(0x665EA8C8)
            ),
            start = Offset(activeCenter.x - lensRadiusX, activeCenter.y - lensRadiusY),
            end = Offset(activeCenter.x + lensRadiusX, activeCenter.y + lensRadiusY)
        ),
        style = Stroke(width = 1.25.dp.toPx())
    )

    // 6. Primary curved studio specular highlight arc on the upper-left edge
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.98f), Color.White.copy(alpha = 0.0f)),
            start = Offset(activeCenter.x - lensRadiusX * 0.72f, activeCenter.y - lensRadiusY * 0.82f),
            end = Offset(activeCenter.x + lensRadiusX * 0.42f, activeCenter.y - lensRadiusY * 0.16f)
        ),
        startAngle = 196f,
        sweepAngle = 104f,
        useCenter = false,
        topLeft = Offset(activeCenter.x - lensRadiusX * 0.76f, activeCenter.y - lensRadiusY * 0.78f),
        size = Size((lensRadiusX * 1.52f).coerceAtLeast(1f), (lensRadiusY * 0.94f).coerceAtLeast(1f)),
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
    )

    // 7. Dual pinpoint specular catchlights mimicking real curved liquid glass
    drawCircle(
        color = Color.White.copy(alpha = 0.98f),
        radius = 2.0.dp.toPx(),
        center = Offset(activeCenter.x - lensRadiusX * 0.46f, activeCenter.y - lensRadiusY * 0.44f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = 1.15.dp.toPx(),
        center = Offset(activeCenter.x - lensRadiusX * 0.28f, activeCenter.y - lensRadiusY * 0.56f)
    )
}

/**
 * Sculpted segmented menu with the 3D liquid glass organic blob morphing smoothly between options.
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
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.58f),
        label = "gooeySegPos"
    )
    val speed = abs(selectedIndex.toFloat() - animatedIndex)
    val stretch = 1f + (speed * 0.22f).coerceAtMost(0.28f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(11.dp, RoundedCornerShape(24.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF6F7FB), Color(0xFFECEFF6))))
            .border(1.3.dp, Brush.verticalGradient(listOf(Color.White, Color(0xFFC5CEE0))), RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        val count = options.size
        val itemWidthPx = constraints.maxWidth.toFloat() / count
        val heightPx = constraints.maxHeight.toFloat()
        val dropY = heightPx / 2f

        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = { onSelect(idx) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (isSelected) GlassPurpleDeep else Color(0xFF515E75),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 12.sp,
                            shadow = raisedTextShadow(if (isSelected) 3.5f else 2.0f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3D liquid glass organic blob morphing cleanly ON TOP of the selected option
        Canvas(modifier = Modifier.fillMaxSize()) {
            val activeX = animatedIndex * itemWidthPx + itemWidthPx / 2f
            drawClearWaterLensOverlay(
                anchorCenters = emptyList(),
                activeCenter = Offset(activeX, dropY),
                lensRadiusX = (itemWidthPx * 0.45f).coerceAtMost(48.dp.toPx()),
                lensRadiusY = (heightPx * 0.47f).coerceAtMost(21.dp.toPx()),
                magneticReach = 0f,
                stretchRatio = stretch,
                verticalAxis = false
            )
        }
    }
}
