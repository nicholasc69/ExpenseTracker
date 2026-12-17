package com.spentflow.tracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.CurrencyInfo

/**
 * Interactive currency picker displaying the currently selected currency symbol and ISO code,
 * expanding into a [DropdownMenu] listing all [CurrencyData.SUPPORTED_CURRENCIES].
 *
 * @param selectedCurrencyCode ISO 4217 currency code (e.g. `"USD"`) currently selected.
 * @param onCurrencySelected Callback invoked with the chosen [CurrencyInfo] when a menu item is tapped.
 * @param modifier [Modifier] applied to the outer anchor [Box].
 */
@Composable
fun CurrencyDropdown(
    selectedCurrencyCode: String,
    onCurrencySelected: (CurrencyInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val currentCurrency = CurrencyData.getCurrency(selectedCurrencyCode)

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clickable { expanded = true }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${currentCurrency.symbol} (${currentCurrency.code})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select Currency",
                tint = MaterialTheme.colorScheme.primary
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            CurrencyData.SUPPORTED_CURRENCIES.forEach { currency ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${currency.symbol} ${currency.code} - ${currency.name}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    onClick = {
                        onCurrencySelected(currency)
                        expanded = false
                    }
                )
            }
        }
    }
}
