package com.spentflow.tracker.data.model

enum class PaymentMethod(val label: String) {
    CORPORATE_CARD("Corporate Card"),
    PERSONAL_CASH("Personal Cash"),
    PERSONAL_CARD("Personal Card"),
    BANK_TRANSFER("Bank Transfer");

    companion object {
        fun fromString(value: String?): PaymentMethod {
            return entries.find { it.name.equals(value, ignoreCase = true) || it.label.equals(value, ignoreCase = true) } ?: PERSONAL_CASH
        }
    }
}
