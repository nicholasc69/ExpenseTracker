package com.spentflow.tracker.data.model

import com.spentflow.tracker.data.local.entity.ExpenseEntity

data class Expense(
    val id: Long = 0,
    val merchant: String,
    val amount: Double,
    val currency: String = "USD",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    val reportId: Long? = null,
    val tripId: Long? = null,
    val isReimbursable: Boolean = true,
    val isBusiness: Boolean = true,
    val paymentMethod: PaymentMethod = PaymentMethod.PERSONAL_CASH,
    val receiptUri: String? = null,
    val receiptOcrConfidence: Float? = null,
    val isFlagged: Boolean = false,
    val flagReason: String = ""
) {
    fun toEntity(): ExpenseEntity {
        return ExpenseEntity(
            id = id,
            merchant = merchant,
            amount = amount,
            currency = currency,
            category = category.name,
            date = date,
            notes = notes,
            reportId = reportId,
            tripId = tripId,
            isReimbursable = isReimbursable,
            isBusiness = isBusiness,
            paymentMethod = paymentMethod.name,
            receiptUri = receiptUri,
            receiptOcrConfidence = receiptOcrConfidence,
            isFlagged = isFlagged,
            flagReason = flagReason
        )
    }

    companion object {
        fun fromEntity(entity: ExpenseEntity): Expense {
            return Expense(
                id = entity.id,
                merchant = entity.merchant,
                amount = entity.amount,
                currency = entity.currency,
                category = ExpenseCategory.fromString(entity.category),
                date = entity.date,
                notes = entity.notes,
                reportId = entity.reportId,
                tripId = entity.tripId,
                isReimbursable = entity.isReimbursable,
                isBusiness = entity.isBusiness,
                paymentMethod = PaymentMethod.fromString(entity.paymentMethod),
                receiptUri = entity.receiptUri,
                receiptOcrConfidence = entity.receiptOcrConfidence,
                isFlagged = entity.isFlagged,
                flagReason = entity.flagReason
            )
        }
    }
}
