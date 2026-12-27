package com.nuvi.staylynf.core.designsystem.component

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.nuvi.staylynf.core.common.IndianCurrencyFormatter
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles

/**
 * Renders Indian Rupee amounts with Indian comma grouping (₹1,42,500) and tabular numerals ("tnum").
 */
@Composable
fun MoneyText(
    amount: Double,
    modifier: Modifier = Modifier,
    style: TextStyle = StayLynfNumericTextStyles.NumericMd,
    color: Color = LocalContentColor.current,
    showDecimals: Boolean = false,
    prefix: String = "",
) {
    val formatted = remember(amount, showDecimals, prefix) {
        prefix + IndianCurrencyFormatter.format(amount = amount, showDecimals = showDecimals)
    }

    Text(
        text = formatted,
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
