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
            merchant = merchant.trim(),
            amount = amount,
            currency = currency.trim().uppercase(),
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
                cleaned.size == 1 &&
                    !cleaned.first().startsWith("[") &&
                    !cleaned.first().contains('\n') &&
                    !cleaned.first().contains('\r') -> cleaned.first()
                else -> {
                    cleaned.joinToString(prefix = "[", postfix = "]", separator = ",") { uri ->
                        encodeJsonString(uri)
                    }
                }
            }
        }

        fun deserializeReceiptUris(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            val trimmed = raw.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                return parseJsonStringArray(trimmed)
            }
            return trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }

        private fun encodeJsonString(value: String): String {
            val sb = StringBuilder(value.length + 2)
            sb.append('"')
            for (ch in value) {
                when (ch) {
                    '\\' -> sb.append("\\\\")
                    '"' -> sb.append("\\\"")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    else -> {
                        if (ch.code < 0x20) {
                            sb.append(String.format(java.util.Locale.US, "\\u%04x", ch.code))
                        } else {
                            sb.append(ch)
                        }
                    }
                }
            }
            sb.append('"')
            return sb.toString()
        }

        private fun parseJsonStringArray(json: String): List<String> {
            val inner = json.substring(1, json.length - 1).trim()
            if (inner.isEmpty()) return emptyList()

            val result = mutableListOf<String>()
            var i = 0
            val len = inner.length
            while (i < len) {
                while (i < len && (inner[i].isWhitespace() || inner[i] == ',')) i++
                if (i >= len) break
                if (inner[i] == '"') {
                    i++ // skip opening quote
                    val sb = StringBuilder()
                    while (i < len) {
                        val ch = inner[i]
                        if (ch == '\\' && i + 1 < len) {
                            val next = inner[i + 1]
                            when (next) {
                                '\\' -> { sb.append('\\'); i += 2 }
                                '"' -> { sb.append('"'); i += 2 }
                                '/' -> { sb.append('/'); i += 2 }
                                'n' -> { sb.append('\n'); i += 2 }
                                'r' -> { sb.append('\r'); i += 2 }
                                't' -> { sb.append('\t'); i += 2 }
                                'b' -> { sb.append('\b'); i += 2 }
                                'f' -> { sb.append('\u000C'); i += 2 }
                                'u' -> {
                                    if (i + 5 < len) {
                                        val hex = inner.substring(i + 2, i + 6)
                                        val code = hex.toIntOrNull(16)
                                        if (code != null) {
                                            sb.append(code.toChar())
                                            i += 6
                                        } else {
                                            sb.append(next)
                                            i += 2
                                        }
                                    } else {
                                        sb.append(next)
                                        i += 2
                                    }
                                }
                                else -> { sb.append(next); i += 2 }
                            }
                        } else if (ch == '"') {
                            i++ // skip closing quote
                            break
                        } else {
                            sb.append(ch)
                            i++
                        }
                    }
                    val item = sb.toString().trim()
                    if (item.isNotEmpty()) result.add(item)
                } else {
                    val start = i
                    while (i < len && inner[i] != ',') i++
                    val item = inner.substring(start, i).trim()
                    if (item.isNotEmpty()) result.add(item)
                }
            }
            return result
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
