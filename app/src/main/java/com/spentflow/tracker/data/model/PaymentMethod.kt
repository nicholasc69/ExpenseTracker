package com.spentflow.tracker.data.model

enum class PaymentMethod(val label: String) {
    CORPORATE_CARD("Corporate Card"),
    PERSONAL_CASH("Personal Cash"),
    PERSONAL_CARD("Personal Card"),
    BANK_TRANSFER("Bank Transfer");

    companion object {
        private val lookup: Map<String, PaymentMethod> = buildMap {
            for (item in PaymentMethod.entries) {
                put(item.name.uppercase(), item)
                put(item.label.uppercase(), item)
            }
        }

        fun fromString(value: String?): PaymentMethod {
            if (value.isNullOrBlank()) return PERSONAL_CASH
            return lookup[value.trim().uppercase()] ?: PERSONAL_CASH
        }
    }
}
