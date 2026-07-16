package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object DotMatrixFont {
    val charMap = mutableMapOf<Char, List<String>>(
        'A' to listOf(
            " . * . ",
            " * . * ",
            " * . * ",
            " * * * ",
            " * . * ",
            " * . * ",
            " * . * "
        ),
        'B' to listOf(
            " * * . ",
            " * . * ",
            " * * . ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * * . "
        ),
        'C' to listOf(
            " . * * ",
            " * . . ",
            " * . . ",
            " * . . ",
            " * . . ",
            " * . . ",
            " . * * "
        ),
        'D' to listOf(
            " * * . ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * * . "
        ),
        'E' to listOf(
            " * * * ",
            " * . . ",
            " * . . ",
            " * * . ",
            " * . . ",
            " * . . ",
            " * * * "
        ),
        'F' to listOf(
            " * * * ",
            " * . . ",
            " * . . ",
            " * * . ",
            " * . . ",
            " * . . ",
            " * . . "
        ),
        'G' to listOf(
            " . * * ",
            " * . . ",
            " * . . ",
            " * . * ",
            " * . * ",
            " * . * ",
            " . * * "
        ),
        'H' to listOf(
            " * . * ",
            " * . * ",
            " * . * ",
            " * * * ",
            " * . * ",
            " * . * ",
            " * . * "
        ),
        'I' to listOf(
            " * * * ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " * * * "
        ),
        'J' to listOf(
            " . * * ",
            " . . * ",
            " . . * ",
            " . . * ",
            " . . * ",
            " * . * ",
            " . * . "
        ),
        'K' to listOf(
            " * . * ",
            " * . * ",
            " * * . ",
            " * . . ",
            " * * . ",
            " * . * ",
            " * . * "
        ),
        'L' to listOf(
            " * . . ",
            " * . . ",
            " * . . ",
            " * . . ",
            " * . . ",
            " * . . ",
            " * * * "
        ),
        'M' to listOf(
            " * . * ",
            " * * * ",
            " * * * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * "
        ),
        'N' to listOf(
            " * . * ",
            " * * * ",
            " * * * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * "
        ),
        'O' to listOf(
            " . * . ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " . * . "
        ),
        'P' to listOf(
            " * * . ",
            " * . * ",
            " * . * ",
            " * * . ",
            " * . . ",
            " * . . ",
            " * . . "
        ),
        'Q' to listOf(
            " . * . ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * * . ",
            " . * * "
        ),
        'R' to listOf(
            " * * . ",
            " * . * ",
            " * . * ",
            " * * . ",
            " * * . ",
            " * . * ",
            " * . * "
        ),
        'S' to listOf(
            " . * * ",
            " * . . ",
            " * . . ",
            " . * . ",
            " . . * ",
            " . . * ",
            " * * . "
        ),
        'T' to listOf(
            " * * * ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . "
        ),
        'U' to listOf(
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " . * . "
        ),
        'V' to listOf(
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " . * . ",
            " . * . "
        ),
        'W' to listOf(
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * * * ",
            " * * * ",
            " * . * "
        ),
        'X' to listOf(
            " * . * ",
            " * . * ",
            " . * . ",
            " . * . ",
            " . * . ",
            " * . * ",
            " * . * "
        ),
        'Y' to listOf(
            " * . * ",
            " * . * ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . "
        ),
        'Z' to listOf(
            " * * * ",
            " . . * ",
            " . . * ",
            " . * . ",
            " * . . ",
            " * . . ",
            " * * * "
        ),
        '0' to listOf(
            " . * . ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " * . * ",
            " . * . "
        ),
        '1' to listOf(
            " . * . ",
            " * * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " * * * "
        ),
        '2' to listOf(
            " * * . ",
            " . . * ",
            " . . * ",
            " . * . ",
            " * . . ",
            " * . . ",
            " * * * "
        ),
        '3' to listOf(
            " * * . ",
            " . . * ",
            " . . * ",
            " * * . ",
            " . . * ",
            " . . * ",
            " * * . "
        ),
        '4' to listOf(
            " * . * ",
            " * . * ",
            " * . * ",
            " * * * ",
            " . . * ",
            " . . * ",
            " . . * "
        ),
        '5' to listOf(
            " * * * ",
            " * . . ",
            " * . . ",
            " * * . ",
            " . . * ",
            " . . * ",
            " * * . "
        ),
        '6' to listOf(
            " . * * ",
            " * . . ",
            " * . . ",
            " * * . ",
            " * . * ",
            " * . * ",
            " . * . "
        ),
        '7' to listOf(
            " * * * ",
            " . . * ",
            " . . * ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . "
        ),
        '8' to listOf(
            " . * . ",
            " * . * ",
            " * . * ",
            " . * . ",
            " * . * ",
            " * . * ",
            " . * . "
        ),
        '9' to listOf(
            " . * . ",
            " * . * ",
            " * . * ",
            " . * * ",
            " . . * ",
            " . . * ",
            " * * . "
        ),
        ':' to listOf(
            " . . . ",
            " . * . ",
            " . . . ",
            " . . . ",
            " . . . ",
            " . * . ",
            " . . . "
        ),
        '-' to listOf(
            " . . . ",
            " . . . ",
            " . . . ",
            " * * * ",
            " . . . ",
            " . . . ",
            " . . . "
        ),
        ' ' to listOf(
            " . . . ",
            " . . . ",
            " . . . ",
            " . . . ",
            " . . . ",
            " . . . ",
            " . . . "
        ),
        '!' to listOf(
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . . . ",
            " . * . ",
            " . . . "
        ),
        '.' to listOf(
            " . . . ",
            " . . . ",
            " . . . ",
            " . . . ",
            " . . . ",
            " . * . ",
            " . . . "
        ),
        '?' to listOf(
            " . * . ",
            " * . * ",
            " . . * ",
            " . * . ",
            " . * . ",
            " . . . ",
            " . * . "
        ),
        '(' to listOf(
            " . . * ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . . * "
        ),
        ')' to listOf(
            " * . . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " . * . ",
            " * . . "
        ),
        '+' to listOf(
            " . . . ",
            " . * . ",
            " . * . ",
            " * * * ",
            " . * . ",
            " . * . ",
            " . . . "
        ),
        '*' to listOf(
            " . . . ",
            " * . * ",
            " . * . ",
            " * * * ",
            " . * . ",
            " * . * ",
            " . . . "
        )
    ).apply {
        putAll(mapOf(
            'a' to listOf(
                " . . . . ",
                " . . . . ",
                " . * * . ",
                " . . . * ",
                " . * * * ",
                " * . . * ",
                " . * * * "
            ),
            'b' to listOf(
                " * . . . ",
                " * . . . ",
                " * * * . ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " * * * . "
            ),
            'c' to listOf(
                " . . . . ",
                " . . . . ",
                " . * * . ",
                " * . . * ",
                " * . . . ",
                " * . . * ",
                " . * * . "
            ),
            'd' to listOf(
                " . . . * ",
                " . . . * ",
                " . * * * ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " . * * * "
            ),
            'e' to listOf(
                " . . . . ",
                " . . . . ",
                " . * * . ",
                " * . . * ",
                " * * * * ",
                " * . . . ",
                " . * * * "
            ),
            'f' to listOf(
                " . . * * ",
                " . * . . ",
                " * * * . ",
                " . * . . ",
                " . * . . ",
                " . * . . ",
                " . * . . "
            ),
            'g' to listOf(
                " . . . . ",
                " . . . . ",
                " . * * * ",
                " * . . * ",
                " . * * * ",
                " . . . * ",
                " . * * . "
            ),
            'h' to listOf(
                " * . . . ",
                " * . . . ",
                " * * * . ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " * . . * "
            ),
            'i' to listOf(
                " . * . . ",
                " . . . . ",
                " . * . . ",
                " . * . . ",
                " . * . . ",
                " . * . . ",
                " . * . . "
            ),
            'j' to listOf(
                " . . * . ",
                " . . . . ",
                " . . * . ",
                " . . * . ",
                " . . * . ",
                " . * * . ",
                " * * . . "
            ),
            'k' to listOf(
                " * . . . ",
                " * . . . ",
                " * . . * ",
                " * . * . ",
                " * * . . ",
                " * . * . ",
                " * . . * "
            ),
            'l' to listOf(
                " . * . . ",
                " . * . . ",
                " . * . . ",
                " . * . . ",
                " . * . . ",
                " . * . . ",
                " . . * . "
            ),
            'm' to listOf(
                " . . . . ",
                " . . . . ",
                " * * * . ",
                " * . * * ",
                " * . * * ",
                " * . * * ",
                " * . * * "
            ),
            'n' to listOf(
                " . . . . ",
                " . . . . ",
                " * * * . ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " * . . * "
            ),
            'o' to listOf(
                " . . . . ",
                " . . . . ",
                " . * * . ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " . * * . "
            ),
            'p' to listOf(
                " . . . . ",
                " . . . . ",
                " * * * . ",
                " * . . * ",
                " * * * . ",
                " * . . . ",
                " * . . . "
            ),
            'q' to listOf(
                " . . . . ",
                " . . . . ",
                " . * * * ",
                " * . . * ",
                " . * * * ",
                " . . . * ",
                " . . . * "
            ),
            'r' to listOf(
                " . . . . ",
                " . . . . ",
                " * . * * ",
                " * * . . ",
                " * . . . ",
                " * . . . ",
                " * . . . "
            ),
            's' to listOf(
                " . . . . ",
                " . . . . ",
                " . * * * ",
                " * . . . ",
                " . * * . ",
                " . . . * ",
                " * * * . "
            ),
            't' to listOf(
                " . . * . ",
                " . * * * ",
                " . . * . ",
                " . . * . ",
                " . . * . ",
                " . . * . ",
                " . . . * "
            ),
            'u' to listOf(
                " . . . . ",
                " . . . . ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " . * * * "
            ),
            'v' to listOf(
                " . . . . ",
                " . . . . ",
                " * . . * ",
                " * . . * ",
                " * . . * ",
                " . * * . ",
                " . . * . "
            ),
            'w' to listOf(
                " . . . . ",
                " . . . . ",
                " * . . * ",
                " * . . * ",
                " * . * * ",
                " * * . * ",
                " * . . * "
            ),
            'x' to listOf(
                " . . . . ",
                " . . . . ",
                " * . . * ",
                " . * * . ",
                " . . * . ",
                " . * * . ",
                " * . . * "
            ),
            'y' to listOf(
                " . . . . ",
                " . . . . ",
                " * . . * ",
                " * . . * ",
                " . * * * ",
                " . . . * ",
                " . * * . "
            ),
            'z' to listOf(
                " . . . . ",
                " . . . . ",
                " * * * * ",
                " . . * . ",
                " . * . . ",
                " * . . . ",
                " * * * * "
            )
        ))
    }
}

@Composable
fun NothingDotMatrixText(
    text: String,
    modifier: Modifier = Modifier,
    dotSize: Dp = 2.dp,
    dotSpacing: Dp = 1.dp,
    charSpacing: Dp = 4.dp,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.08f),
    showGrid: Boolean = true
) {
    val density = LocalDensity.current

    val dotSizePx = with(density) { dotSize.toPx() }
    val dotSpacingPx = with(density) { dotSpacing.toPx() }
    val charSpacingPx = with(density) { charSpacing.toPx() }

    val charWidthPx = (dotSizePx * 5) + (dotSpacingPx * 4)
    val charHeightPx = (dotSizePx * 7) + (dotSpacingPx * 6)

    val totalWidthPx = if (text.isEmpty()) 0f else {
        (charWidthPx * text.length) + (charSpacingPx * (text.length - 1))
    }

    val canvasWidthDp = with(density) { totalWidthPx.toDp() }
    val canvasHeightDp = with(density) { charHeightPx.toDp() }

    Canvas(
        modifier = modifier
            .width(canvasWidthDp)
            .height(canvasHeightDp)
    ) {
        var startX = 0f

        for (char in text) {
            val grid = DotMatrixFont.charMap[char] ?: DotMatrixFont.charMap['?']!!

            // Draw character
            for (row in 0 until 7) {
                val rowString = grid[row].replace(" ", "") // strip display space
                for (col in 0 until 5) {
                    val isActive = if (col < rowString.length) rowString[col] == '*' else false

                    val cx = startX + col * (dotSizePx + dotSpacingPx) + dotSizePx / 2
                    val cy = row * (dotSizePx + dotSpacingPx) + dotSizePx / 2

                    if (isActive) {
                        drawCircle(
                            color = activeColor,
                            radius = dotSizePx / 2,
                            center = Offset(cx, cy)
                        )
                    } else if (showGrid) {
                        drawCircle(
                            color = inactiveColor,
                            radius = dotSizePx / 2.5f, // slightly smaller for inactive dots
                            center = Offset(cx, cy)
                        )
                    }
                }
            }

            startX += charWidthPx + charSpacingPx
        }
    }
}
