package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Subtle physical drop-shadow that lifts text slightly off white cast-porcelain surfaces
 * so labels, titles, and figures read as 3D raised / embossed lettering.
 */
fun raisedTextShadow(elevation: Float = 3.2f): Shadow = Shadow(
    color = Color(0x3642506B),
    offset = Offset(0f, elevation * 0.65f),
    blurRadius = elevation * 1.35f
)

/**
 * Renders a Material vector icon with realistic 3D raised relief:
 * a soft cool drop shadow below-right, a faint pearl specular bevel above-left,
 * and the crisp tinted foreground glyph perched proud on top.
 */
@Composable
fun Raised3DIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    depth: Dp = 1.4.dp
) {
    Box(
        modifier = modifier.size(size + depth * 1.6f),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = Color(0x382D3B55),
            modifier = Modifier
                .size(size)
                .offset(x = depth * 0.4f, y = depth * 0.9f)
        )
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size)
        )
    }
}

/**
 * Full-screen luminous milky-pearl background subtly lit from top-left
 * so raised cast-porcelain 3D cards pop with true physical depth.
 */
@Composable
fun MilkyCanvasBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.canvasTop, palette.canvasBottom)
                )
            ),
        content = content
    )
}

/**
 * Realistic 3D cast-porcelain skeuomorphic card with double-bevel molded rim,
 * top-left white specular lip, subtle diagonal liquid sheen swoosh, and soft cool ambient shadow.
 */
@Composable
fun MilkyCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevation: Dp = 14.dp,
    showGlossSwoosh: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val outerShape = RoundedCornerShape(cornerRadius)
    val innerCorner = (cornerRadius - 3.dp).coerceAtLeast(10.dp)
    val innerShape = RoundedCornerShape(innerCorner)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.975f else 1f,
        animationSpec = spring(stiffness = 580f, dampingRatio = 0.68f),
        label = "cardScale"
    )
    val dynElevation by animateDpAsState(
        targetValue = if (onClick != null && pressed) (elevation * 0.3f) else elevation,
        animationSpec = spring(stiffness = 580f, dampingRatio = 0.72f),
        label = "cardElev"
    )
    val view = LocalView.current

    val palette = LocalAppPalette.current
    val shadowAmbient = if (palette.isDark) Color(0xFF05080F) else ShadowAmbient
    val shadowKey = if (palette.isDark) Color(0xFF020408) else ShadowKey
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = palette.accent.copy(alpha = 0.16f)),
            role = Role.Button
        ) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onClick()
        }
    } else Modifier

    // Outer molded porcelain bezel frame
    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = dynElevation,
                shape = outerShape,
                ambientColor = shadowAmbient,
                spotColor = shadowKey
            )
            .clip(outerShape)
            .background(
                Brush.verticalGradient(
                    colors = if (pressed && onClick != null) {
                        listOf(palette.cardBottom, palette.cardTop)
                    } else {
                        listOf(palette.cardTop, palette.cardMid, palette.cardBottom)
                    }
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.cardRimTop, palette.cardRimBottom)
                ),
                shape = outerShape
            )
            .then(clickableModifier)
            .padding(3.dp)
    ) {
        // Inner sculpted cushion pillow surface
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(innerShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.cardTop, palette.cardMid, palette.cardBottom)
                    )
                )
                .drawBehind {
                    // Molded top inner highlight rim
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                if (palette.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.96f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.35f
                        ),
                        cornerRadius = CornerRadius(innerCorner.toPx(), innerCorner.toPx()),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    // Optional subtle glossy wave reflection matching hero cards
                    if (showGlossSwoosh) {
                        val swoosh = Path().apply {
                            moveTo(0f, size.height * 0.15f)
                            cubicTo(
                                size.width * 0.38f, size.height * 0.02f,
                                size.width * 0.56f, size.height * 0.62f,
                                size.width, size.height * 0.42f
                            )
                            lineTo(size.width, 0f)
                            lineTo(0f, 0f)
                            close()
                        }
                        drawPath(
                            path = swoosh,
                            brush = Brush.linearGradient(
                                colors = if (palette.isDark) {
                                    listOf(Color.White.copy(alpha = 0.08f), palette.accent.copy(alpha = 0.08f))
                                } else {
                                    listOf(Color.White.copy(alpha = 0.85f), palette.cardBottom.copy(alpha = 0.42f))
                                },
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height * 0.55f)
                            )
                        )
                    }
                    // Bottom subtle concave shelf shadow inside the bezel
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, if (palette.isDark) Color(0x38000000) else Color(0x14485266)),
                            startY = size.height * 0.82f,
                            endY = size.height
                        ),
                        cornerRadius = CornerRadius(innerCorner.toPx(), innerCorner.toPx())
                    )
                }
                .border(
                    width = 0.9.dp,
                    brush = Brush.verticalGradient(
                        listOf(palette.cardRimTop.copy(alpha = if (palette.isDark) 0.55f else 1f), palette.cardRimBottom)
                    ),
                    shape = innerShape
                )
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Pure white 3D crystal-pearl skeuomorphic dome (or squircle).
 * Surface stays airy white porcelain; ONLY the inner icon glyph carries color.
 */
@Composable
fun LiquidOrbIcon(
    icon: ImageVector,
    lightColor: Color,
    coreColor: Color,
    deepColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 21.dp,
    isCircle: Boolean = true,
    contentDescription: String? = null
) {
    val shape = if (isCircle) CircleShape else RoundedCornerShape(size * 0.3f)
    val cr = if (isCircle) size / 2 else size * 0.3f

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 7.dp,
                shape = shape,
                ambientColor = ShadowAmbient,
                spotColor = ShadowKey
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF6F7FA), Color(0xFFE7EBF2)),
                    center = Offset(32f, 22f),
                    radius = 125f
                )
            )
            .drawWithContent {
                // Soft inner lower caustic bounce light inside the white crystal dome
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(this.size.width * 0.55f, this.size.height * 0.9f),
                        radius = this.size.width * 0.55f
                    )
                )
                drawContent()
                // Subtle glossy convex meniscus arc on top of the white pearl dome
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.04f)),
                        startY = 0f,
                        endY = this.size.height * 0.42f
                    ),
                    topLeft = Offset(this.size.width * 0.16f, this.size.height * 0.06f),
                    size = Size(this.size.width * 0.68f, this.size.height * 0.32f),
                    cornerRadius = CornerRadius(cr.toPx(), cr.toPx())
                )
                // Pinpoint specular catchlight dot
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f),
                    radius = this.size.width * 0.065f,
                    center = Offset(this.size.width * 0.28f, this.size.height * 0.19f)
                )
            }
            .border(
                width = 1.15.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White, PearlRim)
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Raised3DIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = coreColor,
            size = iconSize,
            depth = 1.3.dp
        )
    }
}

/**
 * White porcelain micro-pearl bead with subtle colored rim & center glint for chart legends.
 */
@Composable
fun GlassMarbleDot(
    lightColor: Color,
    coreColor: Color,
    deepColor: Color,
    size: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .shadow(3.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFF3F5F9), Color(0xFFE6EAF2)),
                    center = Offset(8f, 6f),
                    radius = 30f
                )
            )
            .drawBehind {
                // Tiny colored center glint strictly inside the white pearl bead
                drawCircle(
                    color = coreColor.copy(alpha = 0.88f),
                    radius = this.size.width * 0.23f,
                    center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = this.size.width * 0.13f,
                    center = Offset(this.size.width * 0.34f, this.size.height * 0.3f)
                )
            }
            .border(1.dp, coreColor.copy(alpha = 0.38f), CircleShape)
    )
}

/**
 * Chunky molded 3D white skeuomorphic push button (inspired by the calculator keycaps).
 */
@Composable
fun SkeuoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = InkPrimary,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    cornerRadius: Dp = 18.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.955f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.65f),
        label = "btnScale"
    )
    val elev by animateDpAsState(
        targetValue = if (pressed || !enabled) 2.dp else 10.dp,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "btnElev"
    )
    val palette = LocalAppPalette.current
    val resolvedTint = if (tint == InkPrimary) palette.inkPrimary else tint
    val view = LocalView.current

    Box(
        modifier = modifier
            .heightIn(min = height)
            .scale(scale)
            .shadow(elev, shape, ambientColor = if (palette.isDark) Color(0xFF04070E) else ShadowAmbient, spotColor = if (palette.isDark) Color(0xFF020408) else ShadowKey)
            .clip(shape)
            .background(
                if (pressed) {
                    Brush.verticalGradient(listOf(palette.cardBottom, palette.cardMid))
                } else {
                    Brush.verticalGradient(listOf(palette.cardTop, palette.cardMid, palette.cardBottom))
                }
            )
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    colors = if (pressed) listOf(palette.cardRimBottom, palette.cardRimTop)
                    else listOf(palette.cardRimTop, palette.cardRimBottom)
                ),
                shape = shape
            )
            .drawBehind {
                if (!pressed) {
                    // Molded keycap top specular strip
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.92f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.48f
                        ),
                        topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), size.height * 0.42f),
                        cornerRadius = CornerRadius((cornerRadius - 3.dp).toPx(), (cornerRadius - 3.dp).toPx())
                    )
                }
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.16f)),
                role = Role.Button
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Raised3DIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) resolvedTint else palette.inkMuted,
                    size = 18.dp,
                    depth = 1.1.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (enabled) resolvedTint else palette.inkMuted,
                    fontWeight = FontWeight.SemiBold,
                    shadow = if (palette.isDark) null else raisedTextShadow(2.8f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Sculpted pure-white crystal glass primary button.
 * Keeps the physical button milky white while tinting ONLY text, icon, and a hairline bevel edge.
 */
@Composable
fun LiquidGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    cornerRadius: Dp = 18.dp,
    accentStart: Color = GlassPurpleTop,
    accentEnd: Color = GlassPurpleDeep
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.955f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.65f),
        label = "glassScale"
    )
    val elev by animateDpAsState(
        targetValue = if (pressed || !enabled) 2.dp else 10.dp,
        label = "glassElev"
    )
    val palette = LocalAppPalette.current
    val resolvedAccent = if (accentEnd == GlassPurpleDeep) palette.accentDeep else accentEnd
    val view = LocalView.current
    val contentTint = if (enabled) resolvedAccent else palette.inkMuted

    Box(
        modifier = modifier
            .heightIn(min = height)
            .scale(scale)
            .shadow(elev, shape, ambientColor = if (palette.isDark) Color(0xFF04070E) else ShadowAmbient, spotColor = if (palette.isDark) Color(0xFF020408) else ShadowKey)
            .clip(shape)
            .background(
                if (!enabled) {
                    Brush.verticalGradient(listOf(palette.cardMid, palette.cardBottom))
                } else if (pressed) {
                    Brush.verticalGradient(listOf(palette.cardBottom, palette.cardTop))
                } else {
                    Brush.verticalGradient(listOf(palette.cardTop, palette.cardMid, palette.cardBottom))
                }
            )
            .drawBehind {
                // Bright clear-glass meniscus top specular highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.14f else if (pressed) 0.45f else 0.94f),
                            Color.White.copy(alpha = if (palette.isDark) 0.02f else 0.08f)
                        ),
                        startY = 0f,
                        endY = size.height * 0.5f
                    ),
                    topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                    size = Size(size.width - 6.dp.toPx(), size.height * 0.42f),
                    cornerRadius = CornerRadius((cornerRadius - 3.dp).toPx(), (cornerRadius - 3.dp).toPx())
                )
                // Soft inner lower sheen rim
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, resolvedAccent.copy(alpha = if (enabled) 0.10f else 0.02f)),
                        startY = size.height * 0.72f,
                        endY = size.height
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
            }
            .border(
                width = 1.35.dp,
                brush = Brush.verticalGradient(
                    if (enabled) listOf(palette.cardRimTop, resolvedAccent.copy(alpha = 0.42f))
                    else listOf(palette.cardRimTop, palette.cardRimBottom)
                ),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = resolvedAccent.copy(alpha = 0.16f)),
                role = Role.Button
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Raised3DIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentTint,
                    size = 18.dp,
                    depth = 1.15.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = contentTint,
                    fontWeight = FontWeight.Bold,
                    shadow = if (palette.isDark) null else raisedTextShadow(3.1f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tactile sculpted circular white icon button (or water-filled purple when selected).
 * Strictly enforces 48.dp minimum touch target.
 */
@Composable
fun SkeuoIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = InkPrimary,
    selected: Boolean = false,
    visualSize: Dp = 44.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.91f else 1f, label = "iconScale")
    val palette = LocalAppPalette.current
    val resolvedTint = if (tint == InkPrimary) palette.inkPrimary else tint
    val view = LocalView.current

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 24.dp, color = palette.accent.copy(alpha = 0.18f)),
                role = Role.Button
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .scale(scale)
                .shadow(
                    elevation = if (pressed) 2.dp else if (selected) 10.dp else 7.dp,
                    shape = CircleShape,
                    ambientColor = if (palette.isDark) Color(0xFF04070E) else ShadowAmbient,
                    spotColor = if (palette.isDark) Color(0xFF020408) else ShadowKey
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(listOf(palette.cardTop, palette.cardMid, palette.cardBottom))
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.94f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.5f
                        ),
                        radius = size.width * 0.36f,
                        center = Offset(size.width * 0.5f, size.height * 0.25f)
                    )
                }
                .border(
                    width = if (selected) 1.5.dp else 1.25.dp,
                    brush = Brush.verticalGradient(
                        if (selected) listOf(palette.cardRimTop, palette.accent.copy(alpha = 0.52f))
                        else listOf(palette.cardRimTop, palette.cardRimBottom)
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Raised3DIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) palette.accentDeep else resolvedTint,
                size = 20.dp,
                depth = 1.2.dp
            )
        }
    }
}

/**
 * White-suited porcelain selection pill chip.
 * Unselected & selected chips stay white; selected gains crisp water-edge depth and colored text/icon.
 * Strictly guarantees 48.dp minimum touch target height.
 */
@Composable
fun SkeuoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "chipScale")
    val palette = LocalAppPalette.current
    val textColor by animateColorAsState(if (selected) palette.accentDeep else palette.inkSecondary, label = "chipInk")
    val view = LocalView.current

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = palette.accent.copy(alpha = 0.16f)),
                role = Role.Tab
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .scale(scale)
                .shadow(
                    elevation = if (pressed) 2.dp else if (selected) 9.dp else 5.dp,
                    shape = shape,
                    ambientColor = if (palette.isDark) Color(0xFF04070E) else ShadowAmbient,
                    spotColor = if (palette.isDark) Color(0xFF020408) else ShadowKey
                )
                .clip(shape)
                .background(
                    if (selected) {
                        Brush.verticalGradient(listOf(palette.accentSoft, palette.cardMid))
                    } else {
                        Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom))
                    }
                )
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.94f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.52f
                        ),
                        topLeft = Offset(3.dp.toPx(), 1.5.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), size.height * 0.44f),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    )
                }
                .border(
                    width = if (selected) 1.35.dp else 1.1.dp,
                    brush = Brush.verticalGradient(
                        if (selected) listOf(palette.accent.copy(alpha = 0.55f), palette.accentDeep.copy(alpha = 0.45f))
                        else listOf(palette.cardRimTop, palette.cardRimBottom)
                    ),
                    shape = shape
                )
                .padding(horizontal = 15.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Raised3DIcon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    size = 15.dp,
                    depth = 0.9.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = textColor,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    shadow = if (palette.isDark) null else raisedTextShadow(if (selected) 3.0f else 2.0f)
                ),
                maxLines = 1
            )
        }
    }
}

/**
 * Recessed porcelain-glass input well (deep realistic molded inner shadow like the LCD bezel).
 */
@Composable
fun SkeuoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(color = palette.inkSecondary, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(palette.wellBg, palette.cardMid, palette.cardTop)
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        listOf(palette.wellBorder, palette.cardRimTop)
                    ),
                    shape = shape
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge.copy(color = palette.inkMuted)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    keyboardOptions = keyboardOptions,
                    visualTransformation = visualTransformation,
                    textStyle = TextStyle(
                        fontFamily = BodyFontFamily,
                        fontSize = 15.sp,
                        color = palette.inkPrimary,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(6.dp))
                trailing()
            }
        }
    }
}

/**
 * Recessed porcelain glass tube progress bar with whisper-soft frosted pearl column.
 */
@Composable
fun SkeuoProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    colorStart: Color = Color(0xFFECEFF6),
    colorEnd: Color = Color(0xFFBCC4D6),
    height: Dp = 14.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.85f),
        label = "barProgress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(listOf(Color(0xFFE4E8F0), Color(0xFFF5F7FA), Color.White))
            )
            .border(1.dp, Color(0xFFD5DAE6), CircleShape)
            .padding(2.dp)
    ) {
        if (animated > 0.01f) {
            val softStart = androidx.compose.ui.graphics.lerp(Color.White, colorStart, 0.24f)
            val softEnd = androidx.compose.ui.graphics.lerp(Color(0xFFF1F3F8), colorEnd, 0.34f)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated)
                    .shadow(3.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(softStart, softEnd)))
                    .border(0.75.dp, colorEnd.copy(alpha = 0.38f), CircleShape)
                    .drawBehind {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.82f), Color.Transparent),
                                startY = 0f,
                                endY = size.height * 0.55f
                            ),
                            cornerRadius = CornerRadius(size.height / 2, size.height / 2)
                        )
                    }
            )
        }
    }
}

/**
 * Pure white glossy porcelain badge pill with subtle tinted rim and colored text.
 */
@Composable
fun SkeuoBadge(
    text: String,
    color: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .shadow(3.dp, RoundedCornerShape(12.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF6F7FA))))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontWeight = FontWeight.Bold,
                shadow = raisedTextShadow(2.2f)
            )
        )
    }
}

/**
 * Crisp tabular mono financial figure text with subtle 3D embossed relief.
 */
@Composable
fun AmountText(
    text: String,
    color: Color = InkPrimary,
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = color,
        style = TextStyle(
            fontFamily = NumericFontFamily,
            fontSize = fontSize,
            fontWeight = fontWeight,
            shadow = raisedTextShadow(3.4f)
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Raised sculpted empty state card with 3D liquid orb emblem.
 */
@Composable
fun SkeuoEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    MilkyCard(
        modifier = modifier.fillMaxWidth(),
        showGlossSwoosh = true,
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidOrbIcon(
                icon = icon,
                lightColor = OrbPurpleLight,
                coreColor = OrbPurpleCore,
                deepColor = OrbPurpleDeep,
                size = 58.dp,
                iconSize = 28.dp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                LiquidGlassButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

data class NavDestinationItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

/**
 * Pure milky-white sculpted Bottom Navigation Tray with:
 * - 4 main destinations (2 left, 2 right)
 * - A larger, 3D raised crystal-porcelain center "+" Add Transaction button
 * - Crystal-clear 3D water surface-tension meniscus dome gliding cleanly over the selected tab
 *   with ZERO resting dots or tracking marks behind it!
 * - Raised 3D embossed icons & labels.
 */
@Composable
fun SkeuoBottomBar(
    items: List<NavDestinationItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onCenterAction: (() -> Unit)? = null,
    centerActionIcon: ImageVector? = null,
    centerActionDescription: String = "Add Transaction",
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val hasCenter = onCenterAction != null && centerActionIcon != null
    val slotCount = if (hasCenter) items.size + 1 else items.size
    val centerSlotIndex = if (hasCenter) items.size / 2 else -1

    val activeItemIdx = items.indexOfFirst { it.id == selectedId }
    val activeSlotIdx = when {
        activeItemIdx < 0 -> -1
        hasCenter && activeItemIdx >= centerSlotIndex -> activeItemIdx + 1
        else -> activeItemIdx
    }
    var lastValidSlot by remember { mutableIntStateOf(if (activeSlotIdx >= 0) activeSlotIdx else 0) }
    LaunchedEffect(activeSlotIdx) {
        if (activeSlotIdx >= 0) lastValidSlot = activeSlotIdx
    }
    val targetSlot = if (activeSlotIdx >= 0) activeSlotIdx else lastValidSlot
    val animatedSlot by animateFloatAsState(
        targetValue = targetSlot.toFloat(),
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.62f),
        label = "bottomWaterLensPos"
    )
    val velocityApprox = kotlin.math.abs(targetSlot.toFloat() - animatedSlot)
    val stretchRatio = 1f + (velocityApprox * 0.22f).coerceAtMost(0.28f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        val palette = LocalAppPalette.current
        // Outer grounded 3D plinth rim so the bottom bar stands out crisply against the canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .shadow(
                    elevation = 22.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = if (palette.isDark) Color(0xFF04070E) else Color(0xFF475577),
                    spotColor = if (palette.isDark) Color(0xFF020408) else palette.accent
                )
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.cardRimBottom,
                            palette.wellBorder,
                            palette.wellBg
                        )
                    )
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.verticalGradient(
                        listOf(palette.cardRimTop, palette.cardRimBottom)
                    ),
                    shape = RoundedCornerShape(30.dp)
                )
                .padding(start = 3.dp, end = 3.dp, top = 2.dp, bottom = 5.dp)
        ) {
            // Sculpted 3D floating tray deck
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(27.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.cardTop,
                                palette.cardMid,
                                palette.cardBottom
                            )
                        )
                    )
                    .border(
                        width = 1.15.dp,
                        brush = Brush.verticalGradient(
                            listOf(palette.cardRimTop, palette.cardRimBottom)
                        ),
                        shape = RoundedCornerShape(27.dp)
                    )
                    .drawWithContent {
                        drawContent()
                        // Subtle ceramic specular crown highlight along the top edge of the bar
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.85f), Color.Transparent),
                                startY = 0f,
                                endY = size.height * 0.34f
                            ),
                            cornerRadius = CornerRadius(26.dp.toPx(), 26.dp.toPx()),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                val count = slotCount.coerceAtLeast(1)
                val slotW = constraints.maxWidth.toFloat() / count
                val trayH = constraints.maxHeight.toFloat()
                val centerY = trayH * 0.5f

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (slot in 0 until count) {
                        if (hasCenter && slot == centerSlotIndex) {
                            Spacer(modifier = Modifier.weight(1f).fillMaxHeight())
                        } else {
                            val itemIdx = if (hasCenter && slot > centerSlotIndex) slot - 1 else slot
                            val item = items[itemIdx]
                            val active = activeItemIdx == itemIdx
                            val iconScale by animateFloatAsState(
                                targetValue = if (active) 1.10f else 0.96f,
                                animationSpec = spring(stiffness = 380f, dampingRatio = 0.60f),
                                label = "navIconBounce"
                            )
                            val interactionSource = remember { MutableInteractionSource() }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(
                                        role = Role.Tab,
                                        indication = null,
                                        interactionSource = interactionSource
                                    ) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onSelect(item.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.scale(iconScale)
                                ) {
                                    Raised3DIcon(
                                        imageVector = if (active) item.selectedIcon else item.icon,
                                        contentDescription = item.label,
                                        tint = if (active) palette.accentDeep else palette.inkSecondary,
                                        size = 22.dp,
                                        depth = if (active) 1.5.dp else 1.05.dp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (active) palette.accentDeep else palette.inkSecondary,
                                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                            shadow = if (palette.isDark) null else raisedTextShadow(if (active) 3.4f else 1.9f)
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Reference crystal-clear icy water puddle morphing cleanly over the active bottom tab
                if (activeSlotIdx >= 0) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val activeX = animatedSlot * slotW + slotW / 2f
                        drawClearWaterLensOverlay(
                            anchorCenters = emptyList(),
                            activeCenter = Offset(activeX, centerY),
                            lensRadiusX = (slotW * 0.43f).coerceAtMost(38.dp.toPx()),
                            lensRadiusY = (trayH * 0.47f).coerceAtMost(31.dp.toPx()),
                            magneticReach = 0f,
                            stretchRatio = stretchRatio,
                            verticalAxis = false
                        )
                    }
                }
            }
        }

        // Prominent 3D glossy floating center Add Transaction button sitting proud above the dock
        if (hasCenter) {
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val btnScale by animateFloatAsState(
                targetValue = if (pressed) 0.92f else 1f,
                animationSpec = spring(stiffness = 520f, dampingRatio = 0.62f),
                label = "centerAddScale"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-14).dp)
                    .size(68.dp)
                    .scale(btnScale)
                    .shadow(
                        elevation = if (pressed) 6.dp else 18.dp,
                        shape = CircleShape,
                        ambientColor = Color(0xFF3E247E),
                        spotColor = ShadowPurpleGlow
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(OrbPurpleLight, GlassPurpleCore, OrbPurpleDeep),
                            center = Offset(30f, 22f),
                            radius = 120f
                        )
                    )
                    .border(
                        width = 2.4.dp,
                        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.98f), Color(0xFFC5B4FA))),
                        shape = CircleShape
                    )
                    .drawWithContent {
                        drawContent()
                        // Subtle liquid glass dome glint across the top of the raised "+" orb
                        drawArc(
                            brush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.95f), Color.Transparent)
                            ),
                            startAngle = 198f,
                            sweepAngle = 108f,
                            useCenter = false,
                            topLeft = Offset(9.dp.toPx(), 6.dp.toPx()),
                            size = Size(size.width - 18.dp.toPx(), size.height * 0.46f),
                            style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f)),
                        role = Role.Button
                    ) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onCenterAction?.invoke()
                    }
                    .testTag("fab_add_transaction"),
                contentAlignment = Alignment.Center
            ) {
                Raised3DIcon(
                    imageVector = centerActionIcon!!,
                    contentDescription = centerActionDescription,
                    tint = Color.White,
                    size = 33.dp,
                    depth = 1.6.dp
                )
            }
        }
    }
}

/**
 * Adaptive tablet/foldable left navigation rail with crystal-clear 3D water surface-tension dome
 * floating on top of the selected item (zero tracking marks!) + raised 3D icons/labels.
 */
@Composable
fun SkeuoNavRail(
    items: List<NavDestinationItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onCenterAction: (() -> Unit)? = null,
    centerActionIcon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val selectedIndex = items.indexOfFirst { it.id == selectedId }
    var lastValidIdx by remember { mutableIntStateOf(if (selectedIndex >= 0) selectedIndex else 0) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) lastValidIdx = selectedIndex
    }
    val targetIdx = if (selectedIndex >= 0) selectedIndex else lastValidIdx
    val animatedIndex by animateFloatAsState(
        targetValue = targetIdx.toFloat(),
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.62f),
        label = "railWaterLensPos"
    )
    val stretchRatio = 1f + (kotlin.math.abs(targetIdx.toFloat() - animatedIndex) * 0.22f).coerceAtMost(0.28f)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(92.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF6F8FB))))
            .border(width = 1.dp, color = PearlRim)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onCenterAction != null && centerActionIcon != null) {
            SkeuoIconButton(
                icon = centerActionIcon,
                contentDescription = "Add Transaction",
                tint = GlassPurpleDeep,
                selected = true,
                onClick = onCenterAction,
                visualSize = 52.dp,
                modifier = Modifier.size(56.dp).testTag("fab_add_transaction")
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val count = items.size.coerceAtLeast(1)
            val slotH = 68.dp
            val density = androidx.compose.ui.platform.LocalDensity.current
            val stepPx = with(density) { slotH.toPx() }
            val centerX = with(density) { constraints.maxWidth.toFloat() / 2f }

            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { idx, item ->
                    val active = idx == selectedIndex
                    val iconScale by animateFloatAsState(
                        targetValue = if (active) 1.08f else 0.96f,
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.60f),
                        label = "railIconScale"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(slotH)
                            .clickable(
                                role = Role.Tab,
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onSelect(item.id) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.scale(iconScale)
                        ) {
                            Raised3DIcon(
                                imageVector = if (active) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                                tint = if (active) GlassPurpleDeep else InkMuted,
                                size = 22.dp,
                                depth = if (active) 1.35.dp else 1.0.dp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active) GlassPurpleDeep else InkMuted,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.sp,
                                    shadow = raisedTextShadow(if (active) 3.0f else 1.8f)
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (selectedIndex >= 0) {
                Canvas(modifier = Modifier.fillMaxWidth().height(slotH * count)) {
                    val activeY = animatedIndex * stepPx + stepPx / 2f
                    drawClearWaterLensOverlay(
                        anchorCenters = emptyList(),
                        activeCenter = Offset(centerX, activeY),
                        lensRadiusX = (size.width * 0.43f).coerceAtMost(33.dp.toPx()),
                        lensRadiusY = (stepPx * 0.44f).coerceAtMost(28.dp.toPx()),
                        magneticReach = 0f,
                        stretchRatio = stretchRatio,
                        verticalAxis = true
                    )
                }
            }
        }
    }
}
