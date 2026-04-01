package com.example.balancebuddy.services

import android.content.Context
import com.example.balancebuddy.models.*
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.api.client.extensions.android.http.AndroidHttp
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.sheets.v4.Sheets
import com.google.api.services.sheets.v4.SheetsScopes
import com.google.api.services.sheets.v4.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.*

class GoogleSheetsService(private val context: Context) {

    private var sheetsService: Sheets? = null
    private var spreadsheetId: String? = null

    companion object {
        private const val SHEET_CHILDREN = "Children"
        private const val SHEET_TRANSACTIONS = "Transactions"
        private const val SHEET_CONFIG = "Config"
        private const val PREF_NAME = "BalanceBuddyPrefs"
        private const val KEY_SPREADSHEET_ID = "spreadsheet_id"
    }

    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        try {
            val account = GoogleSignIn.getLastSignedInAccount(context) ?: return@withContext false

            val credential = GoogleAccountCredential.usingOAuth2(
                context,
                listOf(SheetsScopes.SPREADSHEETS)
            )
            credential.selectedAccount = account.account

            sheetsService = Sheets.Builder(
                AndroidHttp.newCompatibleTransport(),
                GsonFactory.getDefaultInstance(),
                credential
            )
                .setApplicationName("Balance Buddy")
                .build()

            // Load or create spreadsheet
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            spreadsheetId = prefs.getString(KEY_SPREADSHEET_ID, null)

            if (spreadsheetId == null) {
                spreadsheetId = createSpreadsheet()
                prefs.edit().putString(KEY_SPREADSHEET_ID, spreadsheetId).apply()
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun createSpreadsheet(): String {
        val spreadsheet = Spreadsheet().apply {
            properties = SpreadsheetProperties().setTitle("Balance Buddy Data")
            sheets = listOf(
                Sheet().setProperties(SheetProperties().setTitle(SHEET_CHILDREN)),
                Sheet().setProperties(SheetProperties().setTitle(SHEET_TRANSACTIONS)),
                Sheet().setProperties(SheetProperties().setTitle(SHEET_CONFIG))
            )
        }

        val result = sheetsService?.spreadsheets()?.create(spreadsheet)?.execute()
            ?: throw Exception("Failed to create spreadsheet")

        // Initialize headers
        initializeHeaders(result.spreadsheetId)

        return result.spreadsheetId
    }

    private fun initializeHeaders(spreadsheetId: String) {
        val updates = mutableListOf<ValueRange>()

        // Children headers
        updates.add(
            ValueRange()
                .setRange("$SHEET_CHILDREN!A1:G1")
                .setValues(
                    listOf(
                        listOf("ID", "Name", "AllowanceAmount", "AllowanceIntervalDays",
                               "LastAllowanceDate", "AllowanceStartDate", "LastProcessedDateMillis")
                    )
                )
        )

        // Transactions headers
        updates.add(
            ValueRange()
                .setRange("$SHEET_TRANSACTIONS!A1:H1")
                .setValues(
                    listOf(
                        listOf("ID", "ChildID", "Type", "Amount", "Description", "Date", "Category", "TithingExempt")
                    )
                )
        )

        // Config headers
        updates.add(
            ValueRange()
                .setRange("$SHEET_CONFIG!A1:B1")
                .setValues(
                    listOf(
                        listOf("Key", "Value")
                    )
                )
        )

        // Set default donation percentage
        updates.add(
            ValueRange()
                .setRange("$SHEET_CONFIG!A2:B2")
                .setValues(
                    listOf(
                        listOf("DonationPercentage", "10.0")
                    )
                )
        )

        val batchUpdate = BatchUpdateValuesRequest()
            .setValueInputOption("RAW")
            .setData(updates)

        sheetsService?.spreadsheets()?.values()?.batchUpdate(spreadsheetId, batchUpdate)?.execute()
    }

    suspend fun getChildren(): List<Child> = withContext(Dispatchers.IO) {
        try {
            val range = "$SHEET_CHILDREN!A2:G"
            val response = sheetsService?.spreadsheets()?.values()?.get(spreadsheetId, range)?.execute()
            val values = response?.getValues() ?: return@withContext emptyList()

            values.mapNotNull { row ->
                try {
                    Child(
                        id = row.getOrNull(0)?.toString() ?: return@mapNotNull null,
                        name = row.getOrNull(1)?.toString() ?: "",
                        allowanceAmount = row.getOrNull(2)?.toString()?.toDoubleOrNull() ?: 0.0,
                        allowanceIntervalDays = row.getOrNull(3)?.toString()?.toIntOrNull() ?: 7,
                        lastAllowanceDate = row.getOrNull(4)?.toString()?.toLongOrNull(),
                        allowanceStartDate = row.getOrNull(5)?.toString()?.toLongOrNull()
                            ?: System.currentTimeMillis(),
                        lastProcessedDate = row.getOrNull(6)?.toString()?.toLongOrNull()
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun addChild(child: Child) = withContext(Dispatchers.IO) {
        try {
            val values = listOf(
                listOf(
                    child.id,
                    child.name,
                    child.allowanceAmount,
                    child.allowanceIntervalDays,
                    child.lastAllowanceDate ?: "",
                    child.allowanceStartDate,
                    child.lastProcessedDate ?: ""
                )
            )

            val body = ValueRange().setValues(values)
            sheetsService?.spreadsheets()?.values()?.append(
                spreadsheetId,
                "$SHEET_CHILDREN!A:G",
                body
            )
                ?.setValueInputOption("RAW")
                ?.execute()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun updateChild(child: Child) = withContext(Dispatchers.IO) {
        try {
            val children = getChildren()
            val index = children.indexOfFirst { it.id == child.id }
            if (index == -1) return@withContext

            val rowNumber = index + 2 // +2 because of header and 0-indexing
            val range = "$SHEET_CHILDREN!A$rowNumber:G$rowNumber"

            val values = listOf(
                listOf(
                    child.id,
                    child.name,
                    child.allowanceAmount,
                    child.allowanceIntervalDays,
                    child.lastAllowanceDate ?: "",
                    child.allowanceStartDate,
                    child.lastProcessedDate ?: ""
                )
            )

            val body = ValueRange().setValues(values)
            sheetsService?.spreadsheets()?.values()?.update(
                spreadsheetId,
                range,
                body
            )
                ?.setValueInputOption("RAW")
                ?.execute()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getTransactions(): List<Transaction> = withContext(Dispatchers.IO) {
        try {
            val range = "$SHEET_TRANSACTIONS!A2:H"
            val response = sheetsService?.spreadsheets()?.values()?.get(spreadsheetId, range)?.execute()
            val values = response?.getValues() ?: return@withContext emptyList()

            values.mapNotNull { row ->
                try {
                    Transaction(
                        id = row.getOrNull(0)?.toString() ?: return@mapNotNull null,
                        childId = row.getOrNull(1)?.toString() ?: return@mapNotNull null,
                        type = TransactionType.valueOf(row.getOrNull(2)?.toString() ?: "INCOME"),
                        amount = row.getOrNull(3)?.toString()?.toDoubleOrNull() ?: 0.0,
                        description = row.getOrNull(4)?.toString() ?: "",
                        date = row.getOrNull(5)?.toString()?.toLongOrNull() ?: System.currentTimeMillis(),
                        category = row.getOrNull(6)?.toString() ?: "",
                        tithingExempt = row.getOrNull(7)?.toString()?.equals("true", ignoreCase = true) ?: false
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun addTransaction(transaction: Transaction) = withContext(Dispatchers.IO) {
        try {
            val values = listOf(
                listOf(
                    transaction.id,
                    transaction.childId,
                    transaction.type.name,
                    transaction.amount,
                    transaction.description,
                    transaction.date,
                    transaction.category,
                    transaction.tithingExempt
                )
            )

            val body = ValueRange().setValues(values)
            sheetsService?.spreadsheets()?.values()?.append(
                spreadsheetId,
                "$SHEET_TRANSACTIONS!A:H",
                body
            )
                ?.setValueInputOption("RAW")
                ?.execute()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun updateTransaction(transaction: Transaction) = withContext(Dispatchers.IO) {
        try {
            val transactions = getTransactions()
            val index = transactions.indexOfFirst { it.id == transaction.id }
            if (index == -1) return@withContext

            val rowNumber = index + 2 // +2 because of header and 0-indexing
            val range = "$SHEET_TRANSACTIONS!A$rowNumber:H$rowNumber"

            val values = listOf(
                listOf(
                    transaction.id,
                    transaction.childId,
                    transaction.type.name,
                    transaction.amount,
                    transaction.description,
                    transaction.date,
                    transaction.category,
                    transaction.tithingExempt
                )
            )

            val body = ValueRange().setValues(values)
            sheetsService?.spreadsheets()?.values()?.update(
                spreadsheetId,
                range,
                body
            )
                ?.setValueInputOption("RAW")
                ?.execute()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun deleteTransaction(transactionId: String) = withContext(Dispatchers.IO) {
        try {
            val transactions = getTransactions()
            val index = transactions.indexOfFirst { it.id == transactionId }
            if (index == -1) return@withContext

            val rowNumber = index + 2 // +2 because of header and 0-indexing

            val request = DeleteDimensionRequest().apply {
                range = DimensionRange().apply {
                    sheetId = getSheetId(SHEET_TRANSACTIONS)
                    dimension = "ROWS"
                    startIndex = rowNumber - 1 // 0-indexed
                    endIndex = rowNumber // exclusive
                }
            }

            val batchUpdateRequest = BatchUpdateSpreadsheetRequest().apply {
                requests = listOf(Request().setDeleteDimension(request))
            }

            sheetsService?.spreadsheets()?.batchUpdate(spreadsheetId, batchUpdateRequest)?.execute()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun getSheetId(sheetName: String): Int {
        return try {
            val spreadsheet = sheetsService?.spreadsheets()?.get(spreadsheetId)?.execute()
            spreadsheet?.sheets?.find { it.properties.title == sheetName }?.properties?.sheetId ?: 0
        } catch (e: Exception) {
            0
        }
    }

    suspend fun getAppConfig(): AppConfig = withContext(Dispatchers.IO) {
        try {
            val range = "$SHEET_CONFIG!A2:C2"
            val response = sheetsService?.spreadsheets()?.values()?.get(spreadsheetId, range)?.execute()
            val values = response?.getValues() ?: return@withContext AppConfig()

            val donationPercentage = values.getOrNull(0)?.getOrNull(1)?.toString()?.toDoubleOrNull() ?: 10.0
            val allowanceDayOfWeek = values.getOrNull(0)?.getOrNull(2)?.toString()?.toIntOrNull()

            AppConfig(donationPercentage, allowanceDayOfWeek)
        } catch (e: Exception) {
            e.printStackTrace()
            AppConfig()
        }
    }

    suspend fun updateAppConfig(config: AppConfig) = withContext(Dispatchers.IO) {
        try {
            val range = "$SHEET_CONFIG!A2:C2"
            val values = listOf(listOf("DonationPercentage", config.donationPercentage, config.allowanceDayOfWeek ?: ""))
            val body = ValueRange().setValues(values)

            sheetsService?.spreadsheets()?.values()?.update(
                spreadsheetId,
                range,
                body
            )
                ?.setValueInputOption("RAW")
                ?.execute()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getSpreadsheetUrl(): String? {
        return spreadsheetId?.let { "https://docs.google.com/spreadsheets/d/$it" }
    }
}
