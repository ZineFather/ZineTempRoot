package com.zinefather.temproot.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class PillTone {
    POSITIVE,
    WARNING,
    DANGER,
    INFO,
    NEUTRAL,
}

@Composable
fun Pill(
    text: String,
    tone: PillTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val color = when (tone) {
        PillTone.POSITIVE -> ZineColors.Primary
        PillTone.WARNING -> ZineColors.Warning
        PillTone.DANGER -> ZineColors.Danger
        PillTone.INFO -> ZineColors.Info
        PillTone.NEUTRAL -> ZineColors.TextMuted
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.32f)),
        contentColor = color,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = color,
                )
            }
            Text(
                text = text,
                style = ZineMono.Label.copy(letterSpacing = 0.7.sp),
                color = color,
            )
        }
    }
}

@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = ZineColors.Primary,
) {
    Text(
        text = text,
        modifier = modifier,
        style = ZineMono.Label.copy(letterSpacing = 1.3.sp),
        color = color,
    )
}

@Composable
fun ZineCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ZineColors.Surface,
    borderColor: Color = ZineColors.Outline,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        contentColor = ZineColors.Text,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Subtle grid and radial glow used behind summary cards. The grid path and the
 * gradient shader are built once per size and color, not on every scroll frame.
 */
@Composable
fun GridGlowBackdrop(
    modifier: Modifier = Modifier,
    glowColor: Color = ZineColors.Primary,
) {
    val lineColor = glowColor.copy(alpha = 0.045f)
    val glow = glowColor.copy(alpha = 0.20f)
    Spacer(
        modifier = modifier.drawWithCache {
            val step = 22.dp.toPx()
            val stroke = 1.dp.toPx()
            val grid = Path()
            var x = 0f
            while (x <= size.width) {
                grid.moveTo(x, 0f)
                grid.lineTo(x, size.height)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                grid.moveTo(0f, y)
                grid.lineTo(size.width, y)
                y += step
            }
            val center = Offset(size.width * 0.92f, 0f)
            val radius = size.width * 0.85f
            val brush = Brush.radialGradient(
                colors = listOf(glow, Color.Transparent),
                center = center,
                radius = radius,
            )
            onDrawBehind {
                drawPath(grid, lineColor, style = Stroke(width = stroke))
                drawCircle(brush = brush, radius = radius, center = center)
            }
        },
    )
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    mono: Boolean = true,
    valueColor: Color = ZineColors.Text,
    labelWidth: Dp = 108.dp,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            modifier = Modifier.width(labelWidth),
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = if (mono) ZineMono.Value else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = valueColor,
        )
    }
}

@Composable
fun ZineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(vertical = 6.dp),
        thickness = 1.dp,
        color = ZineColors.Outline.copy(alpha = 0.7f),
    )
}

@Composable
fun ZinePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = ZineColors.Primary,
    contentColor: Color = ZineColors.OnPrimary,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = ZineColors.Outline.copy(alpha = 0.55f),
            disabledContentColor = ZineColors.TextFaint,
        ),
    ) {
        ButtonContent(text = text, icon = icon)
    }
}

@Composable
fun ZineSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = ZineColors.Text,
            disabledContentColor = ZineColors.TextFaint,
        ),
        border = BorderStroke(1.dp, if (enabled) ZineColors.OutlineStrong else ZineColors.Outline.copy(alpha = 0.5f)),
    ) {
        ButtonContent(text = text, icon = icon)
    }
}

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}

@Composable
fun VSpace(height: Dp) {
    Spacer(Modifier.height(height))
}

@Composable
fun HSpace(width: Dp) {
    Spacer(Modifier.width(width))
}
