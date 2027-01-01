package com.spentflow.tracker.data.model

import com.spentflow.tracker.data.local.entity.ReportEntity
import com.spentflow.tracker.utils.CurrencyUtils

/**
 * Domain model representing an expense report along with its attached [expenses].
 *
 * @property id Unique database identifier (`0` for an unsaved report).
 * @property title Display title of the report.
 * @property description Optional notes or summary describing the report.
 * @property status Current workflow status of the report.
 * @property createdAt Report creation timestamp as epoch milliseconds.
 * @property submittedAt Submission timestamp as epoch milliseconds, or `null` if not submitted.
 * @property approvedAt Approval timestamp as epoch milliseconds, or `null` if not approved.
 * @property currency ISO 4217 3-letter reporting currency code used for rolled-up totals.
 * @property submitterName Name of the employee or user submitting the report.
 * @property approverComment Optional comment left by an approver or reviewer.
 * @property tripId Identifier of the linked [Trip], or `null` if standalone.
 * @property expenses Expenses currently grouped under this report.
 */
data class Report(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val status: ReportStatus = ReportStatus.SAVED,
    val createdAt: Long = System.currentTimeMillis(),
    val submittedAt: Long? = null,
    val approvedAt: Long? = null,
    val currency: String = "USD",
    val submitterName: String = "",
    val approverComment: String = "",
    val tripId: Long? = null,
    val expenses: List<Expense> = emptyList()
) {
    /**
     * Sum of all [expenses] converted into this report's [currency] (honoring any custom exchange
     * rate on linked trips in [tripsById]) and rounded via [CurrencyUtils.roundMoney].
     *
     * @param tripsById Optional map of trip IDs to [Trip] instances for custom FX rate lookup.
     * @return Rounded total report spend in [currency].
     */
    fun totalAmount(tripsById: Map<Long, Trip> = emptyMap()): Double = CurrencyUtils.roundMoney(
        expenses.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, tripsById, currency) }
    )

    /**
     * Sum of reimbursable [expenses] converted into this report's [currency] (honoring any custom
     * exchange rate on linked trips in [tripsById]) and rounded via [CurrencyUtils.roundMoney].
     *
     * @param tripsById Optional map of trip IDs to [Trip] instances for custom FX rate lookup.
     * @return Rounded reimbursable total in [currency].
     */
    fun reimbursableAmount(tripsById: Map<Long, Trip> = emptyMap()): Double = CurrencyUtils.roundMoney(
        expenses.filter { it.isReimbursable }
            .sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, tripsById, currency) }
    )

    /**
     * Sum of all [expenses] converted into this report's [currency] and rounded via [CurrencyUtils.roundMoney].
     */
    val totalAmount: Double
        get() = totalAmount()

    /**
     * Sum of reimbursable [expenses] converted into this report's [currency] and rounded via [CurrencyUtils.roundMoney].
     */
    val reimbursableAmount: Double
        get() = reimbursableAmount()

    /** Total number of expenses attached to this report. */
    val expenseCount: Int
        get() = expenses.size

    /** Number of attached expenses that have at least one receipt image URI. */
    val receiptCount: Int
        get() = expenses.count { it.receiptUris.isNotEmpty() }

    /**
     * Converts this domain model into a Room [ReportEntity] ready for persistence.
     *
     * Trims [title] and [submitterName], normalizes [currency] to uppercase, and serializes [status] by name.
     * Attached [expenses] are persisted separately via [Expense.reportId].
     *
     * @return The corresponding [ReportEntity].
     */
    fun toEntity(): ReportEntity {
        return ReportEntity(
            id = id,
            title = title.trim(),
            description = description,
            status = status.name,
            createdAt = createdAt,
            submittedAt = submittedAt,
            approvedAt = approvedAt,
            currency = currency.trim().uppercase(),
            submitterName = submitterName.trim(),
            approverComment = approverComment,
            tripId = tripId
        )
    }

    companion object {
        /**
         * Maps a persisted Room [ReportEntity] and its associated [expenses] into a [Report] domain model.
         *
         * @param entity Persisted database entity.
         * @param expenses Expenses linked to this report (defaults to empty).
         * @return Hydrated [Report] domain instance.
         */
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
