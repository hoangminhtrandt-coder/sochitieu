package com.example.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp

@Composable
fun AutoScaleText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    minFontSize: TextUnit = 10.sp,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val baseFontSize = if (style.fontSize.isUnspecified) 14.sp else style.fontSize
    val effectiveStyle = style.copy(
        fontWeight = fontWeight ?: style.fontWeight
    )

    val alignment = when (textAlign) {
        TextAlign.Center -> Alignment.Center
        TextAlign.End, TextAlign.Right -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = alignment
    ) {
        val maxWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE

        val fittedFontSize = remember(
            text,
            maxWidthPx,
            effectiveStyle,
            minFontSize,
            maxLines,
            density.density,
            density.fontScale
        ) {
            if (maxWidthPx == Int.MAX_VALUE || maxWidthPx <= 0) {
                baseFontSize
            } else {
                var currentSp = baseFontSize.value
                val minSp = minFontSize.value.coerceAtMost(currentSp)
                val step = 0.5f

                while (currentSp > minSp) {
                    val candidateStyle = effectiveStyle.copy(
                        fontSize = currentSp.sp,
                        lineHeight = (currentSp * 1.25f).sp
                    )
                    val result = textMeasurer.measure(
                        text = text,
                        style = candidateStyle,
                        maxLines = maxLines,
                        softWrap = maxLines > 1
                    )
                    if (result.size.width <= maxWidthPx && !result.didOverflowWidth) {
                        break
                    }
                    currentSp = (currentSp - step).coerceAtLeast(minSp)
                }
                currentSp.sp
            }
        }

        val finalLineHeight = if (style.lineHeight.isUnspecified) {
            (fittedFontSize.value * 1.25f).sp
        } else {
            val ratio = (style.lineHeight.value / baseFontSize.value).coerceIn(1.15f, 1.45f)
            (fittedFontSize.value * ratio).sp
        }

        Text(
            text = text,
            style = effectiveStyle.copy(
                fontSize = fittedFontSize,
                lineHeight = finalLineHeight
            ),
            color = color,
            textAlign = textAlign,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = overflow
        )
    }
}
