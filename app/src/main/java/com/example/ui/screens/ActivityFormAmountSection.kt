package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Currency
import com.example.domain.rules.CurrencyConverter
import com.example.domain.rules.DominicanFormatter
import com.example.ui.theme.ApptividadesThemeDefaults
import com.example.ui.theme.SpaceGroteskFontFamily
import java.math.BigDecimal

@Composable
internal fun ActivityFormAmountSection(
    selectedSupplierName: String,
    currency: Currency,
    amountText: String,
    exchangeRateText: String,
    defaultUsdToDopRate: BigDecimal,
    usualRateProvider: (String, Currency) -> BigDecimal?,
    onSelectCurrency: (Currency) -> Unit,
    onAmountChange: (String) -> Unit,
    onExchangeRateChange: (String) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val usualRate = remember(selectedSupplierName, currency) {
        if (selectedSupplierName.isNotBlank()) {
            usualRateProvider(selectedSupplierName, currency)
        } else null
    }

    // Monto + RD$/US$ segmented control
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.form_amount_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.muted,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Segmented currency switch
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.neutralChipBg,
                modifier = Modifier.height(54.dp),
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Currency.entries.forEach { curr ->
                        val active = currency == curr
                        Surface(
                            onClick = { onSelectCurrency(curr) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) colors.surface else colors.neutralChipBg,
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("currency_${curr.code.lowercase()}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            ) {
                                Text(
                                    text = curr.symbol,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (active) colors.ink else colors.muted,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { next ->
                    if (next.isEmpty() || next.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        onAmountChange(next)
                    }
                },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = SpaceGroteskFontFamily,
                ),
                shape = RoundedCornerShape(14.dp),
                colors = formFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("form_amount_input"),
            )
        }

        if (usualRate != null && selectedSupplierName.isNotBlank()) {
            Text(
                text = stringResource(
                    R.string.form_usual_rate_hint,
                    selectedSupplierName,
                    DominicanFormatter.formatMoney(usualRate, currency),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.testTag("form_usual_rate_hint"),
            )
        }

        // Historical exchange rate lock when billing in USD (RD$ per 1 US$)
        if (currency == Currency.USD) {
            ActivityFormExchangeRateCard(amountText, exchangeRateText, defaultUsdToDopRate, onExchangeRateChange)
        }
    }
}

@Composable
internal fun ActivityFormExchangeRateCard(
    amountText: String,
    exchangeRateText: String,
    defaultUsdToDopRate: BigDecimal,
    onExchangeRateChange: (String) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val effectiveRate = exchangeRateText.replace(",", ".").trim().toBigDecimalOrNull()
        ?.takeIf { it > BigDecimal.ZERO }
        ?: defaultUsdToDopRate
    val parsedUsdAmount = amountText.replace(",", "").trim().toBigDecimalOrNull()
        ?.takeIf { it > BigDecimal.ZERO }
    val dopEquivalent = parsedUsdAmount?.let {
        CurrencyConverter.convert(
            amount = it,
            from = Currency.USD,
            to = Currency.DOP,
            historicalUsdToDopRate = effectiveRate,
            fallbackUsdToDopRate = defaultUsdToDopRate,
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.accentSoft,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("form_exchange_rate_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = colors.accentHover,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.form_exchange_rate_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(
                        R.string.form_exchange_rate_default_hint,
                        defaultUsdToDopRate.stripTrailingZeros().toPlainString(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
            }

            OutlinedTextField(
                value = exchangeRateText,
                onValueChange = { next ->
                    if (next.isEmpty() || next.matches(Regex("^\\d{0,3}\\.?\\d{0,2}$"))) {
                        onExchangeRateChange(next)
                    }
                },
                placeholder = { Text(stringResource(R.string.form_exchange_rate_hint)) },
                prefix = {
                    Text(
                        text = "RD$ ",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.muted,
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                shape = RoundedCornerShape(12.dp),
                colors = formFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_exchange_rate_input"),
            )

            if (dopEquivalent != null) {
                Text(
                    text = stringResource(
                        R.string.form_exchange_rate_equiv,
                        DominicanFormatter.formatMoney(dopEquivalent, Currency.DOP),
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.accentHover,
                    modifier = Modifier.testTag("form_exchange_rate_equiv"),
                )
            }
        }
    }
}
