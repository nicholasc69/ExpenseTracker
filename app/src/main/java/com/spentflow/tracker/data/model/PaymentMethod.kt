package com.spentflow.tracker.data.model

/**
 * Supported payment instruments used to pay for an expense.
 *
 * @property label Human-readable payment method label shown in the UI and exported reports.
 */
enum class PaymentMethod(val label: String) {
    /** Company-issued corporate credit or debit card. */
    CORPORATE_CARD("Corporate Card"),

    /** Out-of-pocket cash payment. */
    PERSONAL_CASH("Personal Cash"),

    /** Personal credit or debit card. */
    PERSONAL_CARD("Personal Card"),

    /** Direct bank transfer or wire payment. */
    BANK_TRANSFER("Bank Transfer");

    companion object {
        private val lookup: Map<String, PaymentMethod> = buildMap {
            for (item in PaymentMethod.entries) {
                put(item.name.uppercase(), item)
                put(item.label.uppercase(), item)
            }
        }

        /**
         * Resolves a [PaymentMethod] from either its enum constant name or [label],
         * ignoring surrounding whitespace and case.
         *
         * @param value Serialized payment method name or display label, possibly `null` or blank.
         * @return The matching [PaymentMethod], or [PERSONAL_CASH] if blank or unrecognized.
         */
        fun fromString(value: String?): PaymentMethod {
            if (value.isNullOrBlank()) return PERSONAL_CASH
            return lookup[value.trim().uppercase()] ?: PERSONAL_CASH
        }
    }
}
