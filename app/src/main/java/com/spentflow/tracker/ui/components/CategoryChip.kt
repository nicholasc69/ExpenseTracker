package com.spentflow.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.ui.theme.AppIcons

/**
 * Compact pill-shaped badge displaying the representative Material icon and localized label
 * for an [ExpenseCategory].
 *
 * @param category The [ExpenseCategory] to render.
 * @param modifier [Modifier] applied to the outer chip [Row].
 */
@Composable
fun CategoryChip(
    category: ExpenseCategory,
    modifier: Modifier = Modifier
) {
    val icon = when (category) {
        ExpenseCategory.FOOD_DINING -> AppIcons.Restaurant
        ExpenseCategory.TRAVEL -> AppIcons.Flight
        ExpenseCategory.LODGING -> AppIcons.Hotel
        ExpenseCategory.OFFICE_SUPPLIES -> AppIcons.Work
        ExpenseCategory.UTILITIES -> AppIcons.Receipt
        ExpenseCategory.SOFTWARE_SERVICES -> AppIcons.Computer
        ExpenseCategory.ENTERTAINMENT -> AppIcons.Movie
        ExpenseCategory.MILEAGE -> AppIcons.DirectionsCar
        ExpenseCategory.OTHER -> AppIcons.Category
    }

    val chipBg = MaterialTheme.colorScheme.surfaceVariant
    val chipContent = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .background(chipBg, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category.displayName,
            tint = chipContent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = category.displayName,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = chipContent
        )
    }
}
