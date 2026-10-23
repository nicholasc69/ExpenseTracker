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
    val receiptUris: List<String> = emptyList(),
    val receiptOcrConfidence: Float? = null,
    val isFlagged: Boolean = false,
    val flagReason: String = ""
) {
    val receiptUri: String?
        get() = receiptUris.firstOrNull()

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
            receiptUri = serializeReceiptUris(receiptUris),
            receiptOcrConfidence = receiptOcrConfidence,
            isFlagged = isFlagged,
            flagReason = flagReason
        )
    }

    companion object {
        fun serializeReceiptUris(uris: List<String>): String? {
            val cleaned = uris.map { it.trim() }.filter { it.isNotEmpty() }
            return when {
                cleaned.isEmpty() -> null
                cleaned.size == 1 -> cleaned.first()
                else -> {
                    cleaned.joinToString(prefix = "[", postfix = "]", separator = ",") { uri ->
                        val escaped = uri.replace("\\", "\\\\").replace("\"", "\\\"")
                        "\"$escaped\""
                    }
                }
            }
        }

        fun deserializeReceiptUris(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            val trimmed = raw.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                val inner = trimmed.substring(1, trimmed.length - 1).trim()
                if (inner.isEmpty()) return emptyList()
                val result = mutableListOf<String>()
                val current = StringBuilder()
                var inQuotes = false
                var isEscaped = false
                for (ch in inner) {
                    if (isEscaped) {
                        current.append(ch)
                        isEscaped = false
                    } else if (ch == '\\') {
                        isEscaped = true
                    } else if (ch == '"') {
                        inQuotes = !inQuotes
                    } else if (ch == ',' && !inQuotes) {
                        val item = current.toString().trim()
                        if (item.isNotEmpty()) result.add(item)
                        current.setLength(0)
                    } else {
                        current.append(ch)
                    }
                }
                val last = current.toString().trim()
                if (last.isNotEmpty()) result.add(last)
                return result
            }
            return trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }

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
                receiptUris = deserializeReceiptUris(entity.receiptUri),
                receiptOcrConfidence = entity.receiptOcrConfidence,
                isFlagged = entity.isFlagged,
                flagReason = entity.flagReason
            )
        }
    }
}
