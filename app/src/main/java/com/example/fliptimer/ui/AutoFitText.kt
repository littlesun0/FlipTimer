package com.example.fliptimer.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.sp

/**
 * 自适应字号单行文本。
 *
 * 在可用宽度内尽可能以 [maxFontSize] 显示；放不下时自动缩小字号
 * （二分查找，最小到 [minFontSize]），保证文本完整显示、不被截断。
 * 用于统计页"累计时长"等大数字场景。
 */
@Composable
fun AutoFitText(
    text: String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 56.sp,
    minFontSize: TextUnit = 22.sp,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily = FontFamily.Monospace
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val maxWidthPx = constraints.maxWidth
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val baseStyle = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            color = color
        )

        val fontSize = if (maxWidthPx == Constraints.Infinity) {
            // 无宽度约束（理论上不会出现），直接用最大字号
            maxFontSize
        } else {
            remember(text, maxWidthPx, maxFontSize, minFontSize, density) {
                fun fits(size: TextUnit): Boolean {
                    val layout = measurer.measure(
                        text = text,
                        style = baseStyle.copy(fontSize = size),
                        overflow = TextOverflow.Clip,
                        softWrap = false,
                        maxLines = 1,
                        density = density
                    )
                    return layout.size.width <= maxWidthPx
                }
                if (fits(maxFontSize)) {
                    maxFontSize
                } else {
                    // 二分查找能放下的最大字号（9 次迭代，精度约 0.07sp）
                    var low = minFontSize.value
                    var high = maxFontSize.value
                    var best = minFontSize
                    repeat(9) {
                        val mid = TextUnit((low + high) / 2f, TextUnitType.Sp)
                        if (fits(mid)) {
                            best = mid
                            low = mid.value
                        } else {
                            high = mid.value
                        }
                    }
                    best
                }
            }
        }

        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            fontFamily = fontFamily,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}
