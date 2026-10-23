package com.spentflow.tracker.utils

import android.content.Context
import android.net.Uri
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.local.entity.ExpenseEntity
import com.spentflow.tracker.data.local.entity.ReportEntity
import com.spentflow.tracker.data.local.entity.TripEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

class BackupManager(
    private val database: AppDatabase
) {
    suspend fun createBackupJson(): String = withContext(Dispatchers.IO) {
        val trips = database.tripDao().getAllTripsSync()
        val reports = database.reportDao().getAllReportsSync()
        val expenses = database.expenseDao().getAllExpensesSync()

        val root = JSONObject()
        root.put("version", 1)
        root.put("exportTimestamp", System.currentTimeMillis())

        val tripsArray = JSONArray()
        trips.forEach { trip ->
            val obj = JSONObject()
            obj.put("id", trip.id)
            obj.put("destination", trip.destination)
            obj.put("purpose", trip.purpose)
            obj.put("startDate", trip.startDate)
            obj.put("endDate", trip.endDate)
            obj.put("currency", trip.currency)
            obj.put("status", trip.status)
            trip.customExchangeRate?.let { obj.put("customExchangeRate", it) }
            obj.put("createdAt", trip.createdAt)
            tripsArray.put(obj)
        }
        root.put("trips", tripsArray)

        val reportsArray = JSONArray()
        reports.forEach { report ->
            val obj = JSONObject()
            obj.put("id", report.id)
            obj.put("title", report.title)
            obj.put("description", report.description)
            obj.put("status", report.status)
            obj.put("createdAt", report.createdAt)
            report.submittedAt?.let { obj.put("submittedAt", it) }
            report.approvedAt?.let { obj.put("approvedAt", it) }
            obj.put("currency", report.currency)
            obj.put("submitterName", report.submitterName)
            obj.put("approverComment", report.approverComment)
            report.tripId?.let { obj.put("tripId", it) }
            reportsArray.put(obj)
        }
        root.put("reports", reportsArray)

        val expensesArray = JSONArray()
        expenses.forEach { exp ->
            val obj = JSONObject()
            obj.put("id", exp.id)
            obj.put("merchant", exp.merchant)
            obj.put("amount", exp.amount)
            obj.put("currency", exp.currency)
            obj.put("category", exp.category)
            obj.put("date", exp.date)
            obj.put("notes", exp.notes)
            exp.reportId?.let { obj.put("reportId", it) }
            exp.tripId?.let { obj.put("tripId", it) }
            obj.put("isReimbursable", exp.isReimbursable)
            obj.put("isBusiness", exp.isBusiness)
            obj.put("paymentMethod", exp.paymentMethod)
            exp.receiptUri?.let { raw ->
                obj.put("receiptUri", raw)
                val uris = com.spentflow.tracker.data.model.Expense.deserializeReceiptUris(raw)
                if (uris.isNotEmpty()) {
                    val urisArray = JSONArray()
                    uris.forEach { urisArray.put(it) }
                    obj.put("receiptUris", urisArray)
                }
            }
            exp.receiptOcrConfidence?.let { obj.put("receiptOcrConfidence", it) }
            obj.put("isFlagged", exp.isFlagged)
            obj.put("flagReason", exp.flagReason)
            expensesArray.put(obj)
        }
        root.put("expenses", expensesArray)

        return@withContext root.toString(2)
    }

    suspend fun restoreBackupJson(jsonContent: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonContent)
            val tripsArray = root.optJSONArray("trips") ?: JSONArray()
            val reportsArray = root.optJSONArray("reports") ?: JSONArray()
            val expensesArray = root.optJSONArray("expenses") ?: JSONArray()

            val tripsList = mutableListOf<TripEntity>()
            for (i in 0 until tripsArray.length()) {
                val obj = tripsArray.getJSONObject(i)
                tripsList.add(
                    TripEntity(
                        id = obj.optLong("id", 0L),
                        destination = obj.optString("destination", ""),
                        purpose = obj.optString("purpose", ""),
                        startDate = obj.optLong("startDate", System.currentTimeMillis()),
                        endDate = obj.optLong("endDate", System.currentTimeMillis()),
                        currency = obj.optString("currency", "USD"),
                        status = obj.optString("status", "ACTIVE"),
                        customExchangeRate = if (obj.has("customExchangeRate")) obj.optDouble("customExchangeRate") else null,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val reportsList = mutableListOf<ReportEntity>()
            for (i in 0 until reportsArray.length()) {
                val obj = reportsArray.getJSONObject(i)
                reportsList.add(
                    ReportEntity(
                        id = obj.optLong("id", 0L),
                        title = obj.optString("title", ""),
                        description = obj.optString("description", ""),
                        status = obj.optString("status", "DRAFT"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        submittedAt = if (obj.has("submittedAt")) obj.optLong("submittedAt") else null,
                        approvedAt = if (obj.has("approvedAt")) obj.optLong("approvedAt") else null,
                        currency = obj.optString("currency", "USD"),
                        submitterName = obj.optString("submitterName", "User"),
                        approverComment = obj.optString("approverComment", ""),
                        tripId = if (obj.has("tripId")) obj.optLong("tripId") else null
                    )
                )
            }

            val expensesList = mutableListOf<ExpenseEntity>()
            for (i in 0 until expensesArray.length()) {
                val obj = expensesArray.getJSONObject(i)
                val restoredReceiptUri = if (obj.has("receiptUris")) {
                    val arr = obj.optJSONArray("receiptUris")
                    val list = mutableListOf<String>()
                    if (arr != null) {
                        for (j in 0 until arr.length()) {
                            val item = arr.optString(j)
                            if (item.isNotBlank()) list.add(item)
                        }
                    }
                    com.spentflow.tracker.data.model.Expense.serializeReceiptUris(list)
                } else if (obj.has("receiptUri")) {
                    obj.optString("receiptUri")
                } else {
                    null
                }
                expensesList.add(
                    ExpenseEntity(
                        id = obj.optLong("id", 0L),
                        merchant = obj.optString("merchant", ""),
                        amount = obj.optDouble("amount", 0.0),
                        currency = obj.optString("currency", "USD"),
                        category = obj.optString("category", "OTHER"),
                        date = obj.optLong("date", System.currentTimeMillis()),
                        notes = obj.optString("notes", ""),
                        reportId = if (obj.has("reportId")) obj.optLong("reportId") else null,
                        tripId = if (obj.has("tripId")) obj.optLong("tripId") else null,
                        isReimbursable = obj.optBoolean("isReimbursable", true),
                        isBusiness = obj.optBoolean("isBusiness", true),
                        paymentMethod = obj.optString("paymentMethod", "PERSONAL_CASH"),
                        receiptUri = restoredReceiptUri,
                        receiptOcrConfidence = if (obj.has("receiptOcrConfidence")) obj.optDouble("receiptOcrConfidence").toFloat() else null,
                        isFlagged = obj.optBoolean("isFlagged", false),
                        flagReason = obj.optString("flagReason", "")
                    )
                )
            }

            // Perform restoration in database
            database.expenseDao().deleteAll()
            database.reportDao().deleteAll()
            database.tripDao().deleteAll()

            database.tripDao().insertTrips(tripsList)
            database.reportDao().insertReports(reportsList)
            database.expenseDao().insertExpenses(expensesList)

            return@withContext true
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }

    suspend fun exportBackupToUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val json = createBackupJson()
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                OutputStreamWriter(outputStream).use { writer ->
                    writer.write(json)
                }
            }
            return@withContext true
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }

    suspend fun restoreBackupFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val jsonBuilder = StringBuilder()
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        jsonBuilder.append(line)
                        line = reader.readLine()
                    }
                }
            }
            return@withContext restoreBackupJson(jsonBuilder.toString())
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }
}
