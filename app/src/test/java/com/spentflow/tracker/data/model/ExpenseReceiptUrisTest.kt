package com.spentflow.tracker.data.model

import com.spentflow.tracker.data.local.entity.ExpenseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseReceiptUrisTest {

    @Test
    fun testMultipleReceiptUrisRoundTripThroughEntity() {
        val frontAndBack = listOf(
            "file:///data/user/0/com.spentflow.tracker/files/receipts/receipt_front.jpg",
            "file:///data/user/0/com.spentflow.tracker/files/receipts/receipt_back.jpg"
        )

        val expense = Expense(
            id = 42L,
            merchant = "Marriott Hotel",
            amount = 240.50,
            currency = "USD",
            category = ExpenseCategory.LODGING,
            paymentMethod = PaymentMethod.CORPORATE_CARD,
            receiptUris = frontAndBack
        )

        val entity = expense.toEntity()
        val restored = Expense.fromEntity(entity)

        assertEquals(frontAndBack, restored.receiptUris)
        assertEquals(frontAndBack.first(), restored.receiptUri)
    }

    @Test
    fun testSpecialCharactersInReceiptUrisRoundTrip() {
        val trickyUris = listOf(
            "file:///receipts/[quoted]_\"front\"\\1.jpg",
            "file:///receipts/back,2.jpg"
        )
        val serialized = Expense.serializeReceiptUris(trickyUris)
        val deserialized = Expense.deserializeReceiptUris(serialized)
        assertEquals(trickyUris, deserialized)

        val singleBracketed = listOf("[weird]/receipt.jpg")
        assertEquals(singleBracketed, Expense.deserializeReceiptUris(Expense.serializeReceiptUris(singleBracketed)))
    }

    @Test
    fun testLegacySingleReceiptUriDeserialization() {
        val legacyUri = "file:///data/user/0/com.spentflow.tracker/files/receipts/receipt_12345.jpg"
        val entity = ExpenseEntity(
            id = 7L,
            merchant = "Starbucks",
            amount = 8.75,
            receiptUri = legacyUri
        )

        val expense = Expense.fromEntity(entity)
        assertEquals(listOf(legacyUri), expense.receiptUris)
        assertEquals(legacyUri, expense.receiptUri)
        assertEquals(legacyUri, expense.toEntity().receiptUri)
    }

    @Test
    fun testEmptyAndNullReceiptUris() {
        assertNull(Expense.serializeReceiptUris(emptyList()))
        assertNull(Expense.serializeReceiptUris(listOf("", "   ")))
        assertTrue(Expense.deserializeReceiptUris(null).isEmpty())
        assertTrue(Expense.deserializeReceiptUris("").isEmpty())
        assertTrue(Expense.deserializeReceiptUris("[]").isEmpty())
    }
}
