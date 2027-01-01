package com.spentflow.tracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.DateUtils

/**
 * Summary card representing a single [Expense] in lists and dashboards.
 *
 * Displays a leading receipt/initial avatar, merchant name (with optional policy warning icon),
 * [CategoryChip], short date, formatted original amount, optional approximate conversion into
 * [homeCurrency], and reimbursable label. Highlights with a primary border and tonal tint when
 * [isSelected] is `true` (e.g. in two-pane master-detail views).
 *
 * @param expense The [Expense] data to display.
 * @param onClick Callback invoked when the card is tapped.
 * @param modifier [Modifier] applied to the root [Card].
 * @param homeCurrency Optional ISO 4217 home currency code; when non-null and different from
 *   `expense.currency`, an approximate converted amount is rendered beneath the primary amount.
 * @param trip Optional linked [Trip] whose custom exchange rate is applied when converting to [homeCurrency].
 * @param isSelected Whether this expense is currently selected in a two-pane list-detail layout.
 */
@Composable
fun ExpenseCard(
    expense: Expense,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    homeCurrency: String? = null,
    trip: Trip? = null,
    isSelected: Boolean = false
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Reimbursable / Receipt indicator icon avatar
            Column(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (expense.isReimbursable) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (expense.receiptUris.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Receipt Attached",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(if (expense.receiptUris.size > 1) 16.dp else 22.dp)
                    )
                    if (expense.receiptUris.size > 1) {
                        Text(
                            text = "${expense.receiptUris.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Text(
                        text = expense.merchant.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Main Info (Merchant, Date, Category, Flag)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = expense.merchant,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (expense.isFlagged) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Policy Warning",
                            tint = CoralWarning,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryChip(category = expense.category)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = DateUtils.formatDateShort(expense.date),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Amount & Currency
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyUtils.formatAmount(expense.amount, expense.currency),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (homeCurrency != null && !expense.currency.equals(homeCurrency, ignoreCase = true)) {
                    val convertedAmount = CurrencyUtils.convertExpenseToHomeCurrency(expense, trip, homeCurrency)
                    Text(
                        text = "≈ ${CurrencyUtils.formatAmount(convertedAmount, homeCurrency)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (expense.isReimbursable) "Reimbursable" else "Non-reimbursable",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = if (expense.isReimbursable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
