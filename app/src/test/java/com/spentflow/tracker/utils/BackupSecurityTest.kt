package com.spentflow.tracker.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupSecurityTest {

    @Test
    fun testEncryptedBackupRoundTripAndWrongPassphraseRejection() {
        val sampleJson = """{"version":2,"trips":[],"reports":[],"expenses":[]}"""
        val encrypted = BackupCrypto.encrypt(sampleJson, "correct-horse-battery-staple")

        assertTrue(BackupCrypto.isEncryptedBackup(encrypted))
        assertFalse(BackupCrypto.isEncryptedBackup(sampleJson))

        val decrypted = BackupCrypto.decrypt(encrypted, "correct-horse-battery-staple")
        assertEquals(sampleJson, decrypted)

        var failed = false
        try {
            BackupCrypto.decrypt(encrypted, "wrong-passphrase")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Decryption with wrong passphrase must fail", failed)
    }

    @Test
    fun testEmptyOrUnrelatedJsonIsRejectedWithoutWipingDatabase() {
        assertNull(BackupManager.parseAndValidateBackup("{}", null))
        assertNull(BackupManager.parseAndValidateBackup("""{"hello":"world"}""", null))
        assertNull(BackupManager.parseAndValidateBackup("""{"version":99,"trips":[],"reports":[],"expenses":[]}""", null))
    }

    @Test
    fun testExplicitNullForeignKeysAndCustomRatesDoNotBecomeZeroOrNaN() {
        val json = """
            {
              "version": 2,
              "trips": [
                {
                  "id": 10,
                  "destination": "Paris, France",
                  "purpose": "Summit",
                  "startDate": 1700000000000,
                  "endDate": 1700200000000,
                  "currency": "EUR",
                  "status": "ACTIVE",
                  "customExchangeRate": null,
                  "customExchangeRateHomeCurrency": null,
                  "createdAt": 1700000000000
                }
              ],
              "reports": [
                {
                  "id": 20,
                  "title": "Q4 Travel",
                  "description": "",
                  "status": "DRAFT",
                  "createdAt": 1700000000000,
                  "submittedAt": null,
                  "approvedAt": null,
                  "currency": "USD",
                  "submitterName": "John Doe",
                  "approverComment": "",
                  "tripId": null
                }
              ],
              "expenses": [
                {
                  "id": 30,
                  "merchant": "Cafe Flore",
                  "amount": 18.50,
                  "currency": "EUR",
                  "category": "FOOD_DINING",
                  "date": 1700000000000,
                  "notes": "",
                  "reportId": null,
                  "tripId": 9999,
                  "isReimbursable": true,
                  "isBusiness": true,
                  "paymentMethod": "PERSONAL_CARD",
                  "receiptUri": null,
                  "receiptOcrConfidence": null,
                  "isFlagged": false,
                  "flagReason": ""
                }
              ]
            }
        """.trimIndent()

        val parsed = BackupManager.parseAndValidateBackup(json, null)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.trips.size)
        assertNull("Null customExchangeRate must stay null", parsed.trips.first().customExchangeRate)
        assertEquals("SAVED", parsed.reports.first().status)
        assertEquals("", parsed.reports.first().submitterName)
        assertNull(parsed.reports.first().tripId)
        assertNull("Null reportId must not become 0L", parsed.expenses.first().reportId)
        assertNull("Dangling tripId not in trips list must be nulled", parsed.expenses.first().tripId)
        assertNull(parsed.expenses.first().receiptOcrConfidence)
    }

    @Test
    fun testUntrustedReceiptUrisAreRejected() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "spentflow_test_receipts").apply { mkdirs() }
        val allowedFile = File(tempDir, "receipt_123.jpg")

        assertTrue(BackupManager.isSafeReceiptUri("file://${allowedFile.absolutePath}", tempDir))
        assertFalse(BackupManager.isSafeReceiptUri("https://attacker.example/pixel.png", tempDir))
        assertFalse(BackupManager.isSafeReceiptUri("http://127.0.0.1/secret", tempDir))
        assertFalse(BackupManager.isSafeReceiptUri("content://com.other.app/private", tempDir))
        assertFalse(BackupManager.isSafeReceiptUri("file://${tempDir.absolutePath}/../databases/spentflow_tracker.db", tempDir))
    }

    @Test
    fun testNegativeOrInvalidAmountIsRejected() {
        val badJson = """
            {
              "version": 2,
              "trips": [],
              "reports": [],
              "expenses": [
                {
                  "id": 1,
                  "merchant": "Bad",
                  "amount": -50.0,
                  "currency": "USD"
                }
              ]
            }
        """.trimIndent()
        assertNull(BackupManager.parseAndValidateBackup(badJson, null))
    }
}
