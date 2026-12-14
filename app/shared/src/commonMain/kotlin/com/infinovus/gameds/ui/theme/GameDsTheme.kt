package com.infinovus.gameds.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.infinovus.gameds.core.tetris.TetrominoType

data class EmojiBlockPalette(
    val fill: Color,
    val topHighlight: Color,
    val bottomShadow: Color,
)

object GameDsPalette {
    // Dedicated Virtual Controller chassis & button colors (preserved from previous design)
    val ChassisGray = Color(0xFF242424)
    val ChassisElevated = Color(0xFF2E2E2E)
    val CardSurface = Color(0xFF1D1D1D)
    val CardBorder = Color(0xFF3A3A3A)

    val ControlFill = Color(0xFF1D1D1D)
    val ControlFillPressed = Color(0xFF323232)
    val ControlStrokeDark = Color(0xFF070707)
    val ControlSubtleIcon = Color(0xFF080808)

    val DpadBody = Color(0xFF1D1D1D)
    val DpadBodyHighlight = Color(0xFF323232)
    val DpadOutline = Color(0xFF0D0D0D)
    val DpadArrowWhite = Color(0xFFF5F5F5)

    val StatusPillFill = Color(0xFF000000)
    val StatusPillBorder = Color(0xFFFFFFFF)
    val IpBlue = Color(0xFF2E74FF)
    val BatteryGreen = Color(0xFF32E64B)
    val BatteryTrack = Color(0xFF555555)

    val StickWellBlack = Color(0xFF000000)
    val StickRingWhite = Color(0xFFFFFFFF)
    val StickKnobFill = Color(0xFF1A1A1A)
    val StickKnobActive = Color(0xFF2D2D2D)

    val FaceButtonY = Color(0xFFFFEA47)
    val FaceButtonX = Color(0xFF38B6FF)
    val FaceButtonB = Color(0xFFFF4B4B)
    val FaceButtonA = Color(0xFF39FF5A)

    val TextPrimary = Color(0xFFF4F4F4)
    val TextSecondary = Color(0xFFB5B5B5)
    val AccentCyan = Color(0xFF38B6FF)
    val AccentGreen = Color(0xFF32E64B)
    val WarningRed = Color(0xFFFF5252)

    // Handheld outer background Light / Dark mode tokens
    val DarkOuterBackground = Color(0xFF151515)
    val LightOuterBackground = Color(0xFFD2D2D5)

    val DarkLcdBezelBorder = Color(0xFF3A3A3A)
    val LightLcdBezelBorder = Color(0xFF8C8B96)

    val DarkToolbarPillFill = Color(0xFF292929)
    val DarkToolbarPillBorder = Color(0xFF141414)
    val LightToolbarPillFill = Color(0xFF8C8B96)
    val LightToolbarPillBorder = Color(0xFF72717C)

    // Overlay modal pill buttons (Pause & Setting screens)
    val OverlayScrim = Color(0xCC0D0D0D)
    val ModalPillFill = Color(0xFF323438)
    val ModalPillBorder = Color(0xFF202225)
    val ModalPillText = Color(0xFFA8ADB5)
    val ModalQuitFill = Color(0xFF420D0D)
    val ModalQuitBorder = Color(0xFFD64C4C)
    val ModalQuitText = Color(0xFFD64C4C)

    // Retro Olive Game Screen LCD colors
    val LcdOliveStart = Color(0xFF667328)
    val LcdOliveEnd = Color(0xFF758330)
    val LcdInkDark = Color(0xFF1E220D)
    val LcdPanelWell = Color(0x33000000)
    val LcdGridBlack = Color(0xFF050505)
    val LcdGridLine = Color(0xFF1E1E1E)
    val TitleLogoBorderBlue = Color(0xFF094CFF)

    // Seamless 360-degree cyclic rainbow palette (exclusively for VirtualControllerScreen)
    val RainbowStripColors = listOf(
        Color(0xFFFF2424),
        Color(0xFFFF8811),
        Color(0xFFFFEA00),
        Color(0xFF2BFF4A),
        Color(0xFF00E5FF),
        Color(0xFF2962FF),
        Color(0xFF9D2BFF),
        Color(0xFFFF2499),
        Color(0xFFFF2424),
    )

    // Colored Square Emoji palette: ⬜ I, 🟨 O, 🟪 T, 🟩 S, 🟥 Z, 🟦 J, 🟧 L
    fun emojiBlockPalette(type: TetrominoType): EmojiBlockPalette = when (type) {
        TetrominoType.I -> EmojiBlockPalette(
            fill = Color(0xFFE9EDF2),
            topHighlight = Color(0xFFFFFFFF),
            bottomShadow = Color(0xFFB7C0CA),
        )
        TetrominoType.O -> EmojiBlockPalette(
            fill = Color(0xFFFCCB2E),
            topHighlight = Color(0xFFFFE67A),
            bottomShadow = Color(0xFFCF9A08),
        )
        TetrominoType.T -> EmojiBlockPalette(
            fill = Color(0xFFA855CF),
            topHighlight = Color(0xFFCC85EE),
            bottomShadow = Color(0xFF7A329D),
        )
        TetrominoType.S -> EmojiBlockPalette(
            fill = Color(0xFF7BC043),
            topHighlight = Color(0xFFA7E175),
            bottomShadow = Color(0xFF528C23),
        )
        TetrominoType.Z -> EmojiBlockPalette(
            fill = Color(0xFFEA4C3B),
            topHighlight = Color(0xFFFF8477),
            bottomShadow = Color(0xFFB62A1C),
        )
        TetrominoType.J -> EmojiBlockPalette(
            fill = Color(0xFF287CD8),
            topHighlight = Color(0xFF68B1FC),
            bottomShadow = Color(0xFF15549E),
        )
        TetrominoType.L -> EmojiBlockPalette(
            fill = Color(0xFFF5931E),
            topHighlight = Color(0xFFFFBA63),
            bottomShadow = Color(0xFFC06906),
        )
    }
}

private val GameDsColorScheme = darkColorScheme(
    primary = GameDsPalette.AccentCyan,
    onPrimary = Color.Black,
    secondary = GameDsPalette.AccentGreen,
    onSecondary = Color.Black,
    background = GameDsPalette.DarkOuterBackground,
    onBackground = GameDsPalette.TextPrimary,
    surface = GameDsPalette.CardSurface,
    onSurface = GameDsPalette.TextPrimary,
    surfaceVariant = GameDsPalette.ChassisElevated,
    onSurfaceVariant = GameDsPalette.TextSecondary,
    error = GameDsPalette.WarningRed,
)

private val GameDsShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(50),
)

@Composable
fun GameDsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GameDsColorScheme,
        shapes = GameDsShapes,
        content = content,
    )
}
