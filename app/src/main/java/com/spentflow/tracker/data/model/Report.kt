package com.spentflow.tracker.data.model

import com.spentflow.tracker.data.local.entity.ReportEntity
import com.spentflow.tracker.utils.CurrencyUtils

data class Report(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val status: ReportStatus = ReportStatus.SAVED,
    val createdAt: Long = System.currentTimeMillis(),
    val submittedAt: Long? = null,
    val approvedAt: Long? = null,
    val currency: String = "USD",
    val submitterName: String = "John Doe",
    val approverComment: String = "",
    val tripId: Long? = null,
    val expenses: List<Expense> = emptyList()
) {
    val totalAmount: Double
        get() = expenses.sumOf { CurrencyUtils.convertCurrency(it.amount, it.currency, currency) }

    val reimbursableAmount: Double
        get() = expenses.filter { it.isReimbursable }
            .sumOf { CurrencyUtils.convertCurrency(it.amount, it.currency, currency) }

    val expenseCount: Int
        get() = expenses.size

    val receiptCount: Int
        get() = expenses.count { !it.receiptUri.isNullOrBlank() }

    fun toEntity(): ReportEntity {
        return ReportEntity(
            id = id,
            title = title,
            description = description,
            status = status.name,
            createdAt = createdAt,
            submittedAt = submittedAt,
            approvedAt = approvedAt,
            currency = currency,
            submitterName = submitterName,
            approverComment = approverComment,
            tripId = tripId
        )
    }

    companion object {
        fun fromEntity(entity: ReportEntity, expenses: List<Expense> = emptyList()): Report {
            return Report(
                id = entity.id,
                title = entity.title,
                description = entity.description,
                status = ReportStatus.fromString(entity.status),
                createdAt = entity.createdAt,
                submittedAt = entity.submittedAt,
                approvedAt = entity.approvedAt,
                currency = entity.currency,
                submitterName = entity.submitterName,
                approverComment = entity.approverComment,
                tripId = entity.tripId,
                expenses = expenses
            )
        }
    }
}
