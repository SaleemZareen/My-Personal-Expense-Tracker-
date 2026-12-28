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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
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
 * Full-screen luminous milky-pearl background subtly lit from top-left
 * so raised cast-porcelain 3D cards pop with true physical depth.
 */
@Composable
fun MilkyCanvasBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF6F7FD), Color(0xFFF0F2FA))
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

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = GlassPurpleCore.copy(alpha = 0.16f)),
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
                ambientColor = ShadowAmbient,
                spotColor = ShadowKey
            )
            .clip(outerShape)
            .background(
                Brush.verticalGradient(
                    colors = if (pressed && onClick != null) {
                        listOf(Color(0xFFE7EAF6), Color(0xFFFFFFFF))
                    } else {
                        listOf(Color(0xFFFFFFFF), Color(0xFFF6F8FE), Color(0xFFE7EBF7))
                    }
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, Color(0xFFD2D8EC))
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
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFFAFBFD), Color(0xFFF1F4FC))
                    )
                )
                .drawBehind {
                    // Molded top inner white highlight rim
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.95f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.35f
                        ),
                        cornerRadius = CornerRadius(innerCorner.toPx(), innerCorner.toPx()),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    // Optional subtle glossy wave reflection matching Total Balance & Recent Transactions cards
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
                                colors = listOf(Color.White.copy(alpha = 0.8f), Color(0xFFE8EDFA).copy(alpha = 0.45f)),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height * 0.55f)
                            )
                        )
                    }
                    // Bottom subtle concave shelf shadow inside the bezel
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0x186974A6)),
                            startY = size.height * 0.82f,
                            endY = size.height
                        ),
                        cornerRadius = CornerRadius(innerCorner.toPx(), innerCorner.toPx())
                    )
                }
                .border(
                    width = 0.9.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White, Color(0xFFDDE2F1))
                    ),
                    shape = innerShape
                )
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * 3D Water-Filled Glossy Jelly Orb (or Squircle) for rich tactile iconography
 * exactly like the green Income, red Expense, purple Net Saving, blue Bill, orange Shopping orbs.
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
                elevation = 8.dp,
                shape = shape,
                ambientColor = coreColor.copy(alpha = 0.55f),
                spotColor = deepColor.copy(alpha = 0.5f)
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(lightColor, coreColor, deepColor),
                    center = Offset(32f, 22f),
                    radius = 120f
                )
            )
            .drawWithContent {
                // Bottom inner luminous caustic water glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(lightColor.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(this.size.width * 0.55f, this.size.height * 0.92f),
                        radius = this.size.width * 0.55f
                    )
                )
                drawContent()
                // Crisp top glossy water-drop crescent reflection
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.08f)),
                        startY = 0f,
                        endY = this.size.height * 0.44f
                    ),
                    topLeft = Offset(this.size.width * 0.14f, this.size.height * 0.06f),
                    size = Size(this.size.width * 0.72f, this.size.height * 0.34f),
                    cornerRadius = CornerRadius(cr.toPx(), cr.toPx())
                )
                // Tiny bright specular catchlight dot
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = this.size.width * 0.075f,
                    center = Offset(this.size.width * 0.28f, this.size.height * 0.2f)
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.8f), deepColor.copy(alpha = 0.3f))
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Tiny glossy 3D glass marble bead for chart legends & status dots.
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
            .shadow(4.dp, CircleShape, ambientColor = coreColor.copy(alpha = 0.5f), spotColor = deepColor.copy(alpha = 0.45f))
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(lightColor, coreColor, deepColor),
                    center = Offset(8f, 6f),
                    radius = 30f
                )
            )
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.82f),
                    radius = this.size.width * 0.19f,
                    center = Offset(this.size.width * 0.32f, this.size.height * 0.28f)
                )
            }
            .border(0.6.dp, Color.White.copy(alpha = 0.65f), CircleShape)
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
    val view = LocalView.current

    Box(
        modifier = modifier
            .heightIn(min = height)
            .scale(scale)
            .shadow(elev, shape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
            .clip(shape)
            .background(
                if (pressed) {
                    Brush.verticalGradient(listOf(Color(0xFFE3E7F4), Color(0xFFF8F9FE)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF5F7FD), Color(0xFFE3E7F4)))
                }
            )
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    colors = if (pressed) listOf(Color(0xFFCED4E8), Color.White)
                    else listOf(Color.White, Color(0xFFCCD2E6))
                ),
                shape = shape
            )
            .drawBehind {
                if (!pressed) {
                    // Molded keycap top specular strip
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.92f), Color.Transparent),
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
                indication = ripple(color = GlassPurpleCore.copy(alpha = 0.16f)),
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
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) tint else InkMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (enabled) tint else InkMuted,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Water-Filled Glossy Purple Liquid-Glass Button (matches calculator +/−/÷/×/= keys and active Home tile!).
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
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.65f),
        label = "glassScale"
    )
    val elev by animateDpAsState(
        targetValue = if (pressed || !enabled) 3.dp else 12.dp,
        label = "glassElev"
    )
    val view = LocalView.current

    Box(
        modifier = modifier
            .heightIn(min = height)
            .scale(scale)
            .shadow(elev, shape, ambientColor = accentEnd.copy(alpha = 0.55f), spotColor = accentEnd.copy(alpha = 0.5f))
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.verticalGradient(
                        colors = listOf(accentStart, accentEnd.copy(alpha = 0.92f), accentEnd)
                    )
                } else {
                    Brush.verticalGradient(listOf(Color(0xFFC4B5FD), Color(0xFFA78BFA)))
                }
            )
            .drawBehind {
                // Bright water-filled meniscus top specular highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (pressed) 0.25f else 0.58f),
                            Color.White.copy(alpha = 0.06f)
                        ),
                        startY = 0f,
                        endY = size.height * 0.52f
                    ),
                    topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                    size = Size(size.width - 6.dp.toPx(), size.height * 0.44f),
                    cornerRadius = CornerRadius((cornerRadius - 3.dp).toPx(), (cornerRadius - 3.dp).toPx())
                )
                // Glowing lower water caustic bounce rim
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, accentStart.copy(alpha = 0.55f)),
                        startY = size.height * 0.72f,
                        endY = size.height
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
            }
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.85f), accentEnd.copy(alpha = 0.35f))
                ),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.28f)),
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
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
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
    val view = LocalView.current

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 24.dp, color = GlassPurpleCore.copy(alpha = 0.16f)),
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
                    elevation = if (pressed) 2.dp else 9.dp,
                    shape = CircleShape,
                    ambientColor = if (selected) ShadowPurpleGlow else ShadowAmbient,
                    spotColor = if (selected) ShadowPurpleGlow else ShadowKey
                )
                .clip(CircleShape)
                .background(
                    if (selected) {
                        Brush.verticalGradient(listOf(GlassPurpleTop, GlassPurpleCore, GlassPurpleDeep))
                    } else {
                        Brush.verticalGradient(listOf(Color.White, Color(0xFFF3F5FC), Color(0xFFE3E7F4)))
                    }
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (selected) 0.58f else 0.92f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.5f
                        ),
                        radius = size.width * 0.36f,
                        center = Offset(size.width * 0.5f, size.height * 0.25f)
                    )
                }
                .border(
                    width = 1.4.dp,
                    brush = Brush.verticalGradient(
                        if (selected) listOf(Color.White.copy(alpha = 0.8f), GlassPurpleDeep)
                        else listOf(Color.White, Color(0xFFCDD3E7))
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) Color.White else tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Water-filled selection pill chip (raised glossy white unselected, water-filled purple selected).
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
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, label = "chipScale")
    val textColor by animateColorAsState(if (selected) Color.White else InkSecondary, label = "chipInk")
    val view = LocalView.current

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = GlassPurpleCore.copy(alpha = 0.14f)),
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
                    elevation = if (pressed) 2.dp else if (selected) 10.dp else 7.dp,
                    shape = shape,
                    ambientColor = if (selected) ShadowPurpleGlow else ShadowAmbient,
                    spotColor = if (selected) ShadowPurpleGlow else ShadowKey
                )
                .clip(shape)
                .background(
                    if (selected) {
                        Brush.verticalGradient(listOf(GlassPurpleTop, GlassPurpleCore, GlassPurpleDeep))
                    } else {
                        Brush.verticalGradient(listOf(Color.White, Color(0xFFF3F5FC), Color(0xFFE6EAF7)))
                    }
                )
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (selected) 0.54f else 0.9f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.52f
                        ),
                        topLeft = Offset(3.dp.toPx(), 1.5.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), size.height * 0.44f),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    )
                }
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        if (selected) listOf(Color.White.copy(alpha = 0.85f), GlassPurpleDeep.copy(alpha = 0.4f))
                        else listOf(Color.White, Color(0xFFCDD3E7))
                    ),
                    shape = shape
                )
                .padding(horizontal = 15.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = textColor,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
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
    val shape = RoundedCornerShape(16.dp)
    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(color = InkSecondary, fontWeight = FontWeight.SemiBold),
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
                        listOf(Color(0xFFE7EBF6), Color(0xFFF6F7FD), Color(0xFFFFFFFF))
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFCDD3E7), Color.White)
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
                    tint = GlassPurpleCore,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge.copy(color = InkMuted)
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
                        color = InkPrimary,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(GlassPurpleCore),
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
 * Recessed glass tube progress bar with glowing water-filled liquid column.
 */
@Composable
fun SkeuoProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    colorStart: Color = GlassPurpleTop,
    colorEnd: Color = GlassPurpleDeep,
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
                Brush.verticalGradient(listOf(Color(0xFFDDE2F1), Color(0xFFF3F5FC), Color.White))
            )
            .border(1.dp, Color(0xFFCDD3E7), CircleShape)
            .padding(2.dp)
    ) {
        if (animated > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated)
                    .shadow(4.dp, CircleShape, ambientColor = colorEnd.copy(alpha = 0.45f), spotColor = colorEnd.copy(alpha = 0.4f))
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(colorStart, colorEnd)))
                    .drawBehind {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.65f), Color.Transparent),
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
 * Glossy sculpted badge pill.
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
            .background(Brush.verticalGradient(listOf(Color.White, backgroundColor)))
            .border(1.dp, Color.White, RoundedCornerShape(12.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

/**
 * Crisp tabular mono financial figure text.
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
        fontFamily = NumericFontFamily,
        fontSize = fontSize,
        fontWeight = fontWeight,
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
 * Pure milky-white sculpted Bottom Navigation Tray with REAL Metaball Merging / Gooey Liquid Merge physics:
 * - Every menu button holds a small stationary water droplet beneath its icon.
 * - Switching tabs glides the active water-filled droplet via spring physics.
 * - Passing/target stationary drops magnetically pull toward the moving drop, form a live liquid bridge,
 *   and merge smoothly into one glossy water sphere with top specular meniscus highlight!
 */
@Composable
fun SkeuoBottomBar(
    items: List<NavDestinationItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.60f),
        label = "bottomMetaballPos"
    )
    val velocityApprox = kotlin.math.abs(selectedIndex.toFloat() - animatedIndex)
    val stretchRatio = 1f + (velocityApprox * 0.16f).coerceAtMost(0.24f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFFFFFFF))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF7F5FC), Color(0xFFEEEBF7))))
                .border(1.4.dp, Brush.verticalGradient(listOf(Color.White, Color(0xFFDAD5EB))), RoundedCornerShape(28.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val count = items.size.coerceAtLeast(1)
            val slotW = constraints.maxWidth.toFloat() / count
            val trayH = constraints.maxHeight.toFloat()
            val dropletY = trayH * 0.78f

            // Layer 1: Live 2D Metaball Merging water droplet track beneath all menu icons
            Canvas(modifier = Modifier.fillMaxSize()) {
                val anchors = (0 until count).map { idx ->
                    Offset(idx * slotW + slotW / 2f, dropletY)
                }
                val activeX = animatedIndex * slotW + slotW / 2f

                // Faint porcelain recessed channel guiding the liquid droplets
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFFE7E3F3), Color(0xFFFAF9FE))),
                    topLeft = Offset(slotW * 0.25f, dropletY - 6.dp.toPx()),
                    size = Size(size.width - slotW * 0.5f, 12.dp.toPx()),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )

                drawMetaballDropletField(
                    anchorCenters = anchors,
                    activeCenter = Offset(activeX, dropletY),
                    stationaryRadius = 4.2.dp.toPx(),
                    activeRadius = 9.2.dp.toPx(),
                    magneticReach = slotW * 1.18f,
                    stretchRatio = stretchRatio,
                    verticalAxis = false
                )
            }

            // Layer 2: Tactile pure-white menu items floating smoothly above the droplets
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) {
                items.forEachIndexed { idx, item ->
                    val active = idx == selectedIndex
                    val iconScale by animateFloatAsState(
                        targetValue = if (active) 1.14f else 0.96f,
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.58f),
                        label = "navIconBounce"
                    )
                    val iconOffsetY by animateDpAsState(
                        targetValue = if (active) (-2).dp else 2.dp,
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.62f),
                        label = "navIconLift"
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
                            }
                            .padding(top = 6.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.offset(y = iconOffsetY)
                        ) {
                            Icon(
                                imageVector = if (active) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                                tint = if (active) GlassPurpleDeep else InkMuted,
                                modifier = Modifier
                                    .size(22.dp)
                                    .scale(iconScale)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active) GlassPurpleDeep else InkSecondary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Adaptive tablet/foldable left navigation rail with vertical Metaball Merging water droplets.
 */
@Composable
fun SkeuoNavRail(
    items: List<NavDestinationItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.62f),
        label = "railMetaballPos"
    )
    val stretchRatio = 1f + (kotlin.math.abs(selectedIndex.toFloat() - animatedIndex) * 0.16f).coerceAtMost(0.22f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(92.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF5F3FA))))
            .border(width = 1.dp, color = PearlRim)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
            .padding(vertical = 24.dp, horizontal = 6.dp)
    ) {
        val count = items.size.coerceAtLeast(1)
        val slotH = 68.dp
        val totalH = with(androidx.compose.ui.platform.LocalDensity.current) { (slotH * count).toPx() }
        val stepPx = totalH / count
        val dropletX = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }

        Canvas(modifier = Modifier.fillMaxWidth().height(slotH * count)) {
            val anchors = (0 until count).map { idx ->
                Offset(dropletX, idx * stepPx + stepPx / 2f)
            }
            val activeY = animatedIndex * stepPx + stepPx / 2f
            drawMetaballDropletField(
                anchorCenters = anchors,
                activeCenter = Offset(dropletX, activeY),
                stationaryRadius = 3.8.dp.toPx(),
                activeRadius = 7.6.dp.toPx(),
                magneticReach = stepPx * 1.15f,
                stretchRatio = stretchRatio,
                verticalAxis = true
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { idx, item ->
                val active = idx == selectedIndex
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(slotH)
                        .clickable(
                            role = Role.Tab,
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onSelect(item.id) }
                        .padding(start = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (active) item.selectedIcon else item.icon,
                        contentDescription = item.label,
                        tint = if (active) GlassPurpleDeep else InkMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (active) GlassPurpleDeep else InkSecondary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
