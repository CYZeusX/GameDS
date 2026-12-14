package com.infinovus.gameds.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.controller_btn_a
import gameds.app.shared.generated.resources.controller_btn_b
import gameds.app.shared.generated.resources.controller_btn_ip
import gameds.app.shared.generated.resources.controller_btn_l1
import gameds.app.shared.generated.resources.controller_btn_r1
import gameds.app.shared.generated.resources.controller_btn_x
import gameds.app.shared.generated.resources.controller_btn_y
import gameds.app.shared.generated.resources.controller_cd_abxy
import gameds.app.shared.generated.resources.controller_cd_dpad
import gameds.app.shared.generated.resources.controller_cd_ip_btn
import gameds.app.shared.generated.resources.controller_cd_l1_trigger
import gameds.app.shared.generated.resources.controller_cd_menu_btn
import gameds.app.shared.generated.resources.controller_cd_r1_trigger
import gameds.app.shared.generated.resources.controller_cd_select_btn
import gameds.app.shared.generated.resources.controller_cd_sequence_btn
import gameds.app.shared.generated.resources.controller_cd_shoulders
import gameds.app.shared.generated.resources.toolbar_cd_orientation
import gameds.app.shared.generated.resources.toolbar_cd_pause
import gameds.app.shared.generated.resources.toolbar_cd_settings
import gameds.app.shared.generated.resources.toolbar_cd_theme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun ShoulderBumpersBar(
    onPress: (ControllerControlId) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shouldersDesc = stringResource(Res.string.controller_cd_shoulders)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = shouldersDesc },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShoulderBumperSegment(
                controlId = ControllerControlId.SHOULDER_L2,
                shape = RoundedCornerShape(bottomStart = 52.dp, bottomEnd = 6.dp),
                modifier = Modifier.width(102.dp).fillMaxHeight(),
                onPress = onPress,
                onRelease = onRelease,
            )
            ShoulderBumperSegment(
                controlId = ControllerControlId.SHOULDER_L1,
                shape = RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 28.dp),
                modifier = Modifier.width(96.dp).fillMaxHeight(),
                onPress = onPress,
                onRelease = onRelease,
            )
        }

        Row(
            modifier = Modifier.fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShoulderBumperSegment(
                controlId = ControllerControlId.SHOULDER_R1,
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 6.dp),
                modifier = Modifier.width(96.dp).fillMaxHeight(),
                onPress = onPress,
                onRelease = onRelease,
            )
            ShoulderBumperSegment(
                controlId = ControllerControlId.SHOULDER_R2,
                shape = RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 52.dp),
                modifier = Modifier.width(102.dp).fillMaxHeight(),
                onPress = onPress,
                onRelease = onRelease,
            )
        }
    }
}

/**
 * Landscape-exclusive extra shoulder triggers on the Handheld Console:
 * - Left trigger [ControllerControlId.SHOULDER_L1]: Rotate Anti-Clockwise (CCW)
 * - Right trigger [ControllerControlId.SHOULDER_R1]: Rotate Clockwise (CW)
 */
@Composable
fun LandscapeHandheldTriggersBar(
    onPress: (ControllerControlId) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val l1Label = stringResource(Res.string.controller_btn_l1)
    val r1Label = stringResource(Res.string.controller_btn_r1)
    val l1Cd = stringResource(Res.string.controller_cd_l1_trigger)
    val r1Cd = stringResource(Res.string.controller_cd_r1_trigger)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ShoulderBumperSegment(
            controlId = ControllerControlId.SHOULDER_L1,
            shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 24.dp),
            label = l1Label,
            accessibilityLabel = l1Cd,
            onPress = onPress,
            onRelease = onRelease,
            modifier = Modifier
                .width(114.dp)
                .fillMaxHeight(),
        )

        ShoulderBumperSegment(
            controlId = ControllerControlId.SHOULDER_R1,
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 18.dp),
            label = r1Label,
            accessibilityLabel = r1Cd,
            onPress = onPress,
            onRelease = onRelease,
            modifier = Modifier
                .width(114.dp)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun ShoulderBumperSegment(
    controlId: ControllerControlId,
    shape: RoundedCornerShape,
    onPress: (ControllerControlId) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    accessibilityLabel: String? = null,
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)

    Box(
        modifier = modifier
            .then(
                if (accessibilityLabel != null) {
                    Modifier.semantics { contentDescription = accessibilityLabel }
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(
                if (isPressed) GameDsPalette.ControlFillPressed else GameDsPalette.ControlFill
            )
            .border(width = 3.dp, color = GameDsPalette.ControlStrokeDark, shape = shape)
            .pointerInput(controlId) {
                awaitEachGesture {
                    var active = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyDown = event.changes.any { it.pressed }
                        event.changes.forEach { it.consume() }
                        if (anyDown && !active) {
                            active = true
                            isPressed = true
                            currentOnPress(controlId)
                        } else if (!anyDown) {
                            if (active) {
                                isPressed = false
                                currentOnRelease(controlId)
                            }
                            break
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(
                text = label,
                color = if (isPressed) GameDsPalette.TextPrimary else GameDsPalette.TextSecondary.copy(alpha = 0.72f),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/**
 * Handheld Console Utility Pill Bar matching the sample screens:
 * - On Start Menu (!isInGame): [Mini Handheld Orientation Icon | Light/Dark Sun-Moon Icon]
 * - During Gameplay (isInGame): [Mini Handheld Orientation Icon | Pause (||) Icon | Settings (≡) Icon]
 */
@Composable
fun HandheldUtilityPillBar(
    isLandscape: Boolean,
    isInGame: Boolean,
    isLightBackground: Boolean,
    onToggleOrientation: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenPause: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val orientationCd = stringResource(Res.string.toolbar_cd_orientation)
    val themeCd = stringResource(Res.string.toolbar_cd_theme)
    val pauseCd = stringResource(Res.string.toolbar_cd_pause)
    val settingsCd = stringResource(Res.string.toolbar_cd_settings)

    val pillShape = RoundedCornerShape(50)
    val fill = if (isLightBackground) {
        GameDsPalette.LightToolbarPillFill
    } else {
        GameDsPalette.DarkToolbarPillFill
    }
    val border = if (isLightBackground) {
        GameDsPalette.LightToolbarPillBorder
    } else {
        GameDsPalette.DarkToolbarPillBorder
    }

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(fill)
            .border(width = 2.dp, color = border, shape = pillShape)
            .padding(horizontal = 18.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 1. Mini Handheld Orientation Toggle Icon
        UtilityPillIconTarget(
            accessibilityLabel = orientationCd,
            onClick = onToggleOrientation,
        ) {
            MiniHandheldOrientationIcon(
                showVerticalTarget = isLandscape,
                modifier = Modifier.size(width = 32.dp, height = 24.dp),
            )
        }

        if (isInGame) {
            // 2. Pause (||) Icon
            UtilityPillIconTarget(
                accessibilityLabel = pauseCd,
                onClick = onOpenPause,
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val barW = size.width * 0.28f
                    val barH = size.height * 0.86f
                    val topY = (size.height - barH) / 2f
                    val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    drawRoundRect(
                        color = GameDsPalette.TextPrimary,
                        topLeft = Offset(size.width * 0.12f, topY),
                        size = Size(barW, barH),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = GameDsPalette.TextPrimary,
                        topLeft = Offset(size.width * 0.60f, topY),
                        size = Size(barW, barH),
                        cornerRadius = corner,
                    )
                }
            }

            // 3. Settings (≡) Hamburger Icon
            UtilityPillIconTarget(
                accessibilityLabel = settingsCd,
                onClick = onOpenSettings,
            ) {
                Canvas(modifier = Modifier.size(width = 22.dp, height = 18.dp)) {
                    val stroke = 3.2.dp.toPx()
                    for (idx in 0..2) {
                        val y = size.height * (0.14f + idx * 0.36f)
                        drawLine(
                            color = GameDsPalette.TextPrimary,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        } else {
            // Start Menu right action: Light / Dark Sun-Moon Toggle Icon
            UtilityPillIconTarget(
                accessibilityLabel = themeCd,
                onClick = onToggleTheme,
            ) {
                SunMoonThemeIcon(
                    isLightBackground = isLightBackground,
                    tint = GameDsPalette.TextPrimary,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
    }
}

@Composable
private fun UtilityPillIconTarget(
    accessibilityLabel: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 32.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = accessibilityLabel },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Draws the cute mini handheld device icon from the sample screenshots:
 * - When currently in Portrait (!showVerticalTarget), draws a mini horizontal console
 * - When currently in Landscape (showVerticalTarget), draws a mini vertical console
 */
@Composable
fun MiniHandheldOrientationIcon(
    showVerticalTarget: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (showVerticalTarget) {
            val bodyW = size.height * 0.66f
            val bodyH = size.height * 0.98f
            val left = (size.width - bodyW) / 2f
            val top = (size.height - bodyH) / 2f
            drawRoundRect(
                color = Color(0xFFEBEBF0),
                topLeft = Offset(left, top),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx()),
            )
            // Olive mini LCD at top
            drawRoundRect(
                color = GameDsPalette.LcdOliveEnd,
                topLeft = Offset(left + bodyW * 0.16f, top + bodyH * 0.12f),
                size = Size(bodyW * 0.68f, bodyH * 0.44f),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            )
            // Mini black stick dot + green/neon button dot at bottom
            drawCircle(
                color = Color(0xFF1A1A1A),
                radius = bodyW * 0.11f,
                center = Offset(left + bodyW * 0.30f, top + bodyH * 0.76f),
            )
            drawCircle(
                color = GameDsPalette.FaceButtonB,
                radius = bodyW * 0.10f,
                center = Offset(left + bodyW * 0.70f, top + bodyH * 0.76f),
            )
        } else {
            val bodyW = size.width * 0.96f
            val bodyH = size.height * 0.74f
            val left = (size.width - bodyW) / 2f
            val top = (size.height - bodyH) / 2f
            drawRoundRect(
                color = Color(0xFFEBEBF0),
                topLeft = Offset(left, top),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            // Olive mini LCD in center
            drawRoundRect(
                color = GameDsPalette.LcdOliveEnd,
                topLeft = Offset(left + bodyW * 0.28f, top + bodyH * 0.16f),
                size = Size(bodyW * 0.44f, bodyH * 0.68f),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            )
            // Left stick dot + Right button dot
            drawCircle(
                color = Color(0xFF1A1A1A),
                radius = bodyH * 0.12f,
                center = Offset(left + bodyW * 0.14f, top + bodyH * 0.50f),
            )
            drawCircle(
                color = GameDsPalette.FaceButtonB,
                radius = bodyH * 0.11f,
                center = Offset(left + bodyW * 0.86f, top + bodyH * 0.50f),
            )
        }
    }
}

/**
 * Draws the half-sun / half-eclipse theme toggle icon shown on both the Start Menu pill bar
 * and the Setting modal overlay.
 */
@Composable
fun SunMoonThemeIcon(
    isLightBackground: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val coreR = size.minDimension * 0.25f
        val stroke = 2.dp.toPx()

        // Outer circle
        drawCircle(
            color = tint,
            radius = coreR,
            center = center,
            style = Stroke(width = stroke),
        )

        // Half filled semicircle (flips side between Light & Dark mode)
        val halfPath = Path().apply {
            val startAngle = if (isLightBackground) -90f else 90f
            arcTo(
                rect = Rect(
                    left = center.x - coreR,
                    top = center.y - coreR,
                    right = center.x + coreR,
                    bottom = center.y + coreR,
                ),
                startAngleDegrees = startAngle,
                sweepAngleDegrees = 180f,
                forceMoveTo = true,
            )
            close()
        }
        drawPath(path = halfPath, color = tint)

        // 8 crisp sun rays around perimeter
        val rayInner = size.minDimension * 0.34f
        val rayOuter = size.minDimension * 0.46f
        for (i in 0 until 8) {
            val rad = (i * 45.0) * (kotlin.math.PI / 180.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = tint,
                start = Offset(center.x + cosA * rayInner, center.y + sinA * rayInner),
                end = Offset(center.x + cosA * rayOuter, center.y + sinA * rayOuter),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun RoundedCrossDpad(
    onPress: (ControllerControlId) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dpadDesc = stringResource(Res.string.controller_cd_dpad)
    var activeDirections by remember { mutableStateOf<Set<ControllerControlId>>(emptySet()) }
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)

    Canvas(
        modifier = modifier
            .semantics { contentDescription = dpadDesc }
            .pointerInput(Unit) {
                awaitEachGesture {
                    var previousDirs = emptySet<ControllerControlId>()
                    while (true) {
                        val event = awaitPointerEvent()
                        val activeChanges = event.changes.filter { it.pressed }
                        event.changes.forEach { it.consume() }

                        val nextDirs = mutableSetOf<ControllerControlId>()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val deadZone = minOf(size.width, size.height) * 0.13f

                        for (change in activeChanges) {
                            val dx = change.position.x - cx
                            val dy = change.position.y - cy
                            if (hypot(dx, dy) >= deadZone) {
                                if (abs(dx) >= abs(dy) * 0.6f) {
                                    nextDirs.add(
                                        if (dx < 0f) ControllerControlId.DPAD_LEFT
                                        else ControllerControlId.DPAD_RIGHT
                                    )
                                }
                                if (abs(dy) >= abs(dx) * 0.6f) {
                                    nextDirs.add(
                                        if (dy < 0f) ControllerControlId.DPAD_UP
                                        else ControllerControlId.DPAD_DOWN
                                    )
                                }
                            }
                        }

                        val newlyPressed = nextDirs - previousDirs
                        val newlyReleased = previousDirs - nextDirs

                        newlyReleased.forEach { currentOnRelease(it) }
                        newlyPressed.forEach { currentOnPress(it) }

                        previousDirs = nextDirs
                        activeDirections = nextDirs

                        if (activeChanges.isEmpty()) {
                            break
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val armThickness = minOf(w, h) * 0.34f
        val armLeft = (w - armThickness) / 2f
        val armTop = (h - armThickness) / 2f
        val corner = CornerRadius(armThickness * 0.24f, armThickness * 0.24f)
        val borderInset = 4.dp.toPx()

        // Outer dark bevel shadow/outline
        drawRoundRect(
            color = GameDsPalette.DpadOutline,
            topLeft = Offset(armLeft, 0f),
            size = Size(armThickness, h),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = GameDsPalette.DpadOutline,
            topLeft = Offset(0f, armTop),
            size = Size(w, armThickness),
            cornerRadius = corner,
        )

        // Inner body surface
        drawRoundRect(
            color = GameDsPalette.DpadBody,
            topLeft = Offset(armLeft + borderInset, borderInset),
            size = Size(armThickness - borderInset * 2, h - borderInset * 2),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = GameDsPalette.DpadBody,
            topLeft = Offset(borderInset, armTop + borderInset),
            size = Size(w - borderInset * 2, armThickness - borderInset * 2),
            cornerRadius = corner,
        )

        // Subtle directional press highlights
        if (ControllerControlId.DPAD_UP in activeDirections) {
            drawRoundRect(
                color = GameDsPalette.DpadBodyHighlight,
                topLeft = Offset(armLeft + borderInset, borderInset),
                size = Size(armThickness - borderInset * 2, armTop),
                cornerRadius = corner,
            )
        }
        if (ControllerControlId.DPAD_DOWN in activeDirections) {
            drawRoundRect(
                color = GameDsPalette.DpadBodyHighlight,
                topLeft = Offset(armLeft + borderInset, armTop + armThickness - borderInset),
                size = Size(armThickness - borderInset * 2, armTop),
                cornerRadius = corner,
            )
        }
        if (ControllerControlId.DPAD_LEFT in activeDirections) {
            drawRoundRect(
                color = GameDsPalette.DpadBodyHighlight,
                topLeft = Offset(borderInset, armTop + borderInset),
                size = Size(armLeft, armThickness - borderInset * 2),
                cornerRadius = corner,
            )
        }
        if (ControllerControlId.DPAD_RIGHT in activeDirections) {
            drawRoundRect(
                color = GameDsPalette.DpadBodyHighlight,
                topLeft = Offset(armLeft + armThickness - borderInset, armTop + borderInset),
                size = Size(armLeft, armThickness - borderInset * 2),
                cornerRadius = corner,
            )
        }

        // Subtle center concavity shading
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
                center = Offset(w / 2f, h / 2f),
                radius = armThickness * 0.55f,
            ),
            radius = armThickness * 0.55f,
            center = Offset(w / 2f, h / 2f),
        )

        // 4 crisp white directional triangles matching the XML prototype
        val triHalfBase = armThickness * 0.14f
        val triHeight = armThickness * 0.17f
        val marginFromEdge = armTop * 0.46f

        // UP triangle
        val upPath = Path().apply {
            moveTo(w / 2f, marginFromEdge - triHeight / 2f)
            lineTo(w / 2f - triHalfBase, marginFromEdge + triHeight / 2f)
            lineTo(w / 2f + triHalfBase, marginFromEdge + triHeight / 2f)
            close()
        }
        drawPath(upPath, GameDsPalette.DpadArrowWhite)

        // DOWN triangle
        val downCy = h - marginFromEdge
        val downPath = Path().apply {
            moveTo(w / 2f, downCy + triHeight / 2f)
            lineTo(w / 2f - triHalfBase, downCy - triHeight / 2f)
            lineTo(w / 2f + triHalfBase, downCy - triHeight / 2f)
            close()
        }
        drawPath(downPath, GameDsPalette.DpadArrowWhite)

        // LEFT triangle
        val leftPath = Path().apply {
            moveTo(marginFromEdge - triHeight / 2f, h / 2f)
            lineTo(marginFromEdge + triHeight / 2f, h / 2f - triHalfBase)
            lineTo(marginFromEdge + triHeight / 2f, h / 2f + triHalfBase)
            close()
        }
        drawPath(leftPath, GameDsPalette.DpadArrowWhite)

        // RIGHT triangle
        val rightCx = w - marginFromEdge
        val rightPath = Path().apply {
            moveTo(rightCx + triHeight / 2f, h / 2f)
            lineTo(rightCx - triHeight / 2f, h / 2f - triHalfBase)
            lineTo(rightCx - triHeight / 2f, h / 2f + triHalfBase)
            close()
        }
        drawPath(rightPath, GameDsPalette.DpadArrowWhite)
    }
}

private data class FaceButtonConfig(
    val id: ControllerControlId,
    val label: String,
    val color: Color,
    val normCenterX: Float,
    val normCenterY: Float,
)

@Composable
fun AbxyDiamondPad(
    onPress: (ControllerControlId) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val abxyDesc = stringResource(Res.string.controller_cd_abxy)
    val labelY = stringResource(Res.string.controller_btn_y)
    val labelX = stringResource(Res.string.controller_btn_x)
    val labelB = stringResource(Res.string.controller_btn_b)
    val labelA = stringResource(Res.string.controller_btn_a)

    val buttons = remember(labelY, labelX, labelB, labelA) {
        listOf(
            FaceButtonConfig(ControllerControlId.BTN_Y, labelY, GameDsPalette.FaceButtonY, 0.50f, 0.17f),
            FaceButtonConfig(ControllerControlId.BTN_X, labelX, GameDsPalette.FaceButtonX, 0.17f, 0.50f),
            FaceButtonConfig(ControllerControlId.BTN_B, labelB, GameDsPalette.FaceButtonB, 0.83f, 0.50f),
            FaceButtonConfig(ControllerControlId.BTN_A, labelA, GameDsPalette.FaceButtonA, 0.50f, 0.83f),
        )
    }

    var pressedButtons by remember { mutableStateOf<Set<ControllerControlId>>(emptySet()) }
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)

    Box(
        modifier = modifier
            .semantics { contentDescription = abxyDesc }
            .pointerInput(buttons) {
                awaitEachGesture {
                    var previousSet = emptySet<ControllerControlId>()
                    while (true) {
                        val event = awaitPointerEvent()
                        val activeChanges = event.changes.filter { it.pressed }
                        event.changes.forEach { it.consume() }

                        val hitRadius = minOf(size.width, size.height) * 0.21f
                        val nextSet = mutableSetOf<ControllerControlId>()

                        for (change in activeChanges) {
                            val nearest = buttons.minByOrNull { btn ->
                                hypot(
                                    change.position.x - btn.normCenterX * size.width,
                                    change.position.y - btn.normCenterY * size.height,
                                )
                            }
                            if (nearest != null) {
                                val dist = hypot(
                                    change.position.x - nearest.normCenterX * size.width,
                                    change.position.y - nearest.normCenterY * size.height,
                                )
                                if (dist <= hitRadius) {
                                    nextSet.add(nearest.id)
                                }
                            }
                        }

                        (previousSet - nextSet).forEach { currentOnRelease(it) }
                        (nextSet - previousSet).forEach { currentOnPress(it) }

                        previousSet = nextSet
                        pressedButtons = nextSet

                        if (activeChanges.isEmpty()) break
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val btnRadius = minOf(size.width, size.height) * 0.165f
            for (btn in buttons) {
                val center = Offset(btn.normCenterX * size.width, btn.normCenterY * size.height)
                val isPressed = btn.id in pressedButtons

                // Dark outer ring
                drawCircle(
                    color = GameDsPalette.ControlStrokeDark,
                    radius = btnRadius,
                    center = center,
                )
                // Inner button surface
                drawCircle(
                    color = if (isPressed) GameDsPalette.ControlFillPressed else GameDsPalette.ControlFill,
                    radius = btnRadius * 0.88f,
                    center = center,
                )
                // Neon radial glow matching XML reference
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            btn.color.copy(alpha = if (isPressed) 0.55f else 0.26f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = btnRadius * 0.78f,
                    ),
                    radius = btnRadius * 0.78f,
                    center = center,
                )
            }
        }

        // Crisp centered button glyphs
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                FaceGlyphText(text = labelY, color = GameDsPalette.FaceButtonY)
            }
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    FaceGlyphText(text = labelX, color = GameDsPalette.FaceButtonX)
                }
                Spacer(modifier = Modifier.weight(1f))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    FaceGlyphText(text = labelB, color = GameDsPalette.FaceButtonB)
                }
            }
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                FaceGlyphText(text = labelA, color = GameDsPalette.FaceButtonA)
            }
        }
    }
}

@Composable
private fun FaceGlyphText(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 21.sp,
    )
}

@Composable
fun AnalogThumbstick(
    controlId: ControllerControlId,
    accessibilityLabel: String,
    onMove: (ControllerControlId, Float, Float) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnRelease by rememberUpdatedState(onRelease)

    Canvas(
        modifier = modifier
            .semantics { contentDescription = accessibilityLabel }
            .pointerInput(controlId) {
                awaitEachGesture {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxTravel = (minOf(size.width, size.height) / 2f) * 0.56f

                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.pressed }
                        event.changes.forEach { it.consume() }

                        if (active != null) {
                            isDragging = true
                            val rawDx = active.position.x - cx
                            val rawDy = active.position.y - cy
                            val dist = hypot(rawDx, rawDy)
                            val clampedOffset = if (dist > maxTravel && dist > 0f) {
                                Offset(rawDx / dist * maxTravel, rawDy / dist * maxTravel)
                            } else {
                                Offset(rawDx, rawDy)
                            }
                            knobOffset = clampedOffset
                            val normX = (clampedOffset.x / maxTravel).coerceIn(-1f, 1f)
                            val normY = (clampedOffset.y / maxTravel).coerceIn(-1f, 1f)
                            currentOnMove(controlId, normX, normY)
                        } else {
                            if (isDragging) {
                                isDragging = false
                                knobOffset = Offset.Zero
                                currentOnRelease(controlId)
                            }
                            break
                        }
                    }
                }
            }
    ) {
        val radius = minOf(size.width, size.height) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val ringStroke = 3.2.dp.toPx()

        // Pure black circular well + crisp white border ring matching XML prototype
        drawCircle(
            color = GameDsPalette.StickWellBlack,
            radius = radius - ringStroke / 2f,
            center = center,
        )
        drawCircle(
            color = GameDsPalette.StickRingWhite,
            radius = radius - ringStroke / 2f,
            center = center,
            style = Stroke(width = ringStroke),
        )

        // Subtle movable thumb cap inside the black well
        val puckCenter = center + knobOffset
        drawCircle(
            color = if (isDragging) GameDsPalette.StickKnobActive else GameDsPalette.StickKnobFill,
            radius = radius * 0.56f,
            center = puckCenter,
        )
        if (isDragging) {
            drawCircle(
                color = GameDsPalette.StickRingWhite.copy(alpha = 0.65f),
                radius = radius * 0.56f,
                center = puckCenter,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}

@Composable
fun CenterFunctionPillGrid(
    isSequenceLoopRunning: Boolean,
    onPress: (ControllerControlId) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val seqCd = stringResource(Res.string.controller_cd_sequence_btn)
    val ipCd = stringResource(Res.string.controller_cd_ip_btn)
    val selectCd = stringResource(Res.string.controller_cd_select_btn)
    val menuCd = stringResource(Res.string.controller_cd_menu_btn)
    val ipLabel = stringResource(Res.string.controller_btn_ip)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Top-left: Sequence Crossover Icon (><)
            DarkFunctionPillButton(
                controlId = ControllerControlId.SYSTEM_SEQUENCE,
                accessibilityLabel = seqCd,
                isHighlighted = isSequenceLoopRunning,
                onPress = onPress,
                onRelease = onRelease,
            ) {
                Canvas(modifier = Modifier.size(width = 24.dp, height = 14.dp)) {
                    val stroke = 2.2.dp.toPx()
                    val color = if (isSequenceLoopRunning) {
                        GameDsPalette.AccentGreen
                    } else {
                        GameDsPalette.ControlSubtleIcon
                    }
                    val path = Path().apply {
                        moveTo(0f, 2f)
                        lineTo(size.width * 0.38f, size.height / 2f)
                        lineTo(0f, size.height - 2f)
                        moveTo(size.width, 2f)
                        lineTo(size.width * 0.62f, size.height / 2f)
                        lineTo(size.width, size.height - 2f)
                        moveTo(size.width * 0.34f, size.height / 2f)
                        lineTo(size.width * 0.66f, size.height / 2f)
                    }
                    drawPath(path, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
                }
            }

            // Top-right: IP Pill
            DarkFunctionPillButton(
                controlId = ControllerControlId.SYSTEM_IP_INFO,
                accessibilityLabel = ipCd,
                isHighlighted = false,
                onPress = onPress,
                onRelease = onRelease,
            ) {
                Text(
                    text = ipLabel,
                    color = GameDsPalette.ControlSubtleIcon,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Bottom-left: Overlapping Windows / Select Icon
            DarkFunctionPillButton(
                controlId = ControllerControlId.SYSTEM_SELECT,
                accessibilityLabel = selectCd,
                isHighlighted = false,
                onPress = onPress,
                onRelease = onRelease,
            ) {
                Canvas(modifier = Modifier.size(20.dp, 16.dp)) {
                    val stroke = 2.dp.toPx()
                    val rectW = size.width * 0.64f
                    val rectH = size.height * 0.64f
                    drawRoundRect(
                        color = GameDsPalette.ControlSubtleIcon,
                        topLeft = Offset(0f, 0f),
                        size = Size(rectW, rectH),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = stroke),
                    )
                    drawRoundRect(
                        color = GameDsPalette.ControlFill,
                        topLeft = Offset(size.width - rectW, size.height - rectH),
                        size = Size(rectW, rectH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawRoundRect(
                        color = GameDsPalette.ControlSubtleIcon,
                        topLeft = Offset(size.width - rectW, size.height - rectH),
                        size = Size(rectW, rectH),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = stroke),
                    )
                }
            }

            // Bottom-right: Menu Hamburger (≡) Icon
            DarkFunctionPillButton(
                controlId = ControllerControlId.SYSTEM_MENU,
                accessibilityLabel = menuCd,
                isHighlighted = false,
                onPress = onPress,
                onRelease = onRelease,
            ) {
                Canvas(modifier = Modifier.size(20.dp, 14.dp)) {
                    val stroke = 2.2.dp.toPx()
                    for (idx in 0..2) {
                        val y = (size.height / 2f) * idx
                        drawLine(
                            color = GameDsPalette.ControlSubtleIcon,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DarkFunctionPillButton(
    controlId: ControllerControlId,
    accessibilityLabel: String,
    isHighlighted: Boolean,
    onPress: (ControllerControlId) -> Unit,
    onRelease: (ControllerControlId) -> Unit,
    content: @Composable () -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val pillShape = RoundedCornerShape(50)
    val borderColor = when {
        isHighlighted -> GameDsPalette.AccentGreen
        else -> GameDsPalette.ControlStrokeDark
    }

    Box(
        modifier = Modifier
            .size(width = 86.dp, height = 38.dp)
            .clip(pillShape)
            .background(if (isPressed) GameDsPalette.ControlFillPressed else GameDsPalette.ControlFill)
            .border(width = 2.dp, color = borderColor, shape = pillShape)
            .semantics { contentDescription = accessibilityLabel }
            .pointerInput(controlId) {
                awaitEachGesture {
                    var active = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.any { it.pressed }
                        event.changes.forEach { it.consume() }
                        if (down && !active) {
                            active = true
                            isPressed = true
                            currentOnPress(controlId)
                        } else if (!down) {
                            if (active) {
                                isPressed = false
                                currentOnRelease(controlId)
                            }
                            break
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Dynamic rightward-flowing linear RGB strip — rendered EXCLUSIVELY on VirtualControllerScreen.
 */
@Composable
fun RainbowLedBottomStrip(
    modifier: Modifier = Modifier,
    cycleDurationMillis: Int = 2600,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "RgbStripFlow")
    val phaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = cycleDurationMillis,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "RgbStripPhaseRight",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        val cycleWidth = size.width.coerceAtLeast(1f)
        val shiftRightX = phaseState.value * cycleWidth
        val movingRainbowBrush = Brush.linearGradient(
            colors = GameDsPalette.RainbowStripColors,
            start = Offset(x = shiftRightX, y = 0f),
            end = Offset(x = shiftRightX + cycleWidth, y = 0f),
            tileMode = TileMode.Repeated,
        )

        drawRect(
            brush = movingRainbowBrush,
            topLeft = Offset(0f, 0f),
            size = Size(size.width, size.height),
            alpha = 0.24f,
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(GameDsPalette.ChassisGray, Color.Transparent),
                startY = 0f,
                endY = size.height * 0.80f,
            ),
            topLeft = Offset(0f, 0f),
            size = Size(size.width, size.height * 0.80f),
        )
        val barHeight = 3.5.dp.toPx()
        drawRect(
            brush = movingRainbowBrush,
            topLeft = Offset(0f, size.height - barHeight),
            size = Size(size.width, barHeight),
        )
    }
}
