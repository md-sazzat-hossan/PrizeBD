package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GoogleSheetSync {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    const val APPS_SCRIPT_TEMPLATE = """function doPost(e) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getActiveSheet();
  if (sheet.getLastRow() === 0) {
    sheet.appendRow(["Updated", "User ID", "Name", "Email", "Mobile", "Alert Mode", "Paid Expires", "Payment", "TrxID", "Bond Numbers"]);
  }
  var payload = JSON.parse(e.postData.contents);
  var rows = payload.users || [];
  rows.forEach(function(u) {
    var existingRow = -1;
    var data = sheet.getDataRange().getValues();
    for (var i = 1; i < data.length; i++) {
      if (data[i][1] === u.userId) { existingRow = i + 1; break; }
    }
    var values = [new Date().toISOString(), u.userId, u.name, u.email, u.phone, u.alertMode, u.paidExpiresAt || "", u.paymentMethod, u.trxId, u.bondNumbers];
    if (existingRow > 0) {
      sheet.getRange(existingRow, 1, 1, values.length).setValues([values]);
    } else {
      sheet.appendRow(values);
    }
  });
  return ContentService.createTextOutput(JSON.stringify({ ok: true, count: rows.length }))
    .setMimeType(ContentService.MimeType.JSON);
}"""

    suspend fun pushUsersToSheet(
        webhookUrl: String,
        rows: List<SheetExportRow>,
        apiKey: String = ""
    ): Result<Int> = withContext(Dispatchers.IO) {
        val trimmed = webhookUrl.trim()
        if (!trimmed.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("শুধুমাত্র নিরাপদ https:// Apps Script URL ব্যবহার করুন।"))
        }
        val cleanKey = apiKey.trim()
        try {
            val usersJson = JSONArray()
            rows.forEach { row ->
                usersJson.put(
                    JSONObject().apply {
                        put("userId", row.userId)
                        put("name", row.name)
                        put("email", row.email)
                        put("phone", row.phone)
                        put("alertMode", row.alertMode)
                        put("paidExpiresAt", row.paidExpiresAt)
                        put("paymentMethod", row.paymentMethod)
                        put("trxId", row.trxId)
                        put("bondCount", row.bondCount)
                        put("bondNumbers", row.bondNumbers)
                    }
                )
            }
            val payload = JSONObject().apply {
                put("action", "syncUsers")
                if (cleanKey.isNotEmpty()) {
                    put("apiKey", cleanKey)
                }
                put("users", usersJson)
            }
            val body = payload.toString().toRequestBody(jsonMediaType)
            val request = Request.Builder()
                .url(trimmed)
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        RuntimeException("সিঙ্ক ব্যর্থ (HTTP ${response.code})")
                    )
                }
                if (rawBody.startsWith("<")) {
                    return@withContext Result.failure(
                        RuntimeException("Apps Script সঠিক JSON উত্তর দেয়নি। Deploy → Web App → Who has access: Anyone নিশ্চিত করুন।")
                    )
                }
                if (rawBody.isNotEmpty()) {
                    try {
                        val json = JSONObject(rawBody)
                        if (json.has("ok") && !json.optBoolean("ok", true)) {
                            val err = json.optString("error").ifBlank { "অজানা Apps Script ত্রুটি" }
                            val hint = if (err.contains("Unauthorized", ignoreCase = true)) {
                                " (Script Properties-এর API_KEY মিলিয়ে দেখুন)"
                            } else {
                                ""
                            }
                            return@withContext Result.failure(RuntimeException("সিঙ্ক ব্যর্থ: $err$hint"))
                        }
                        val count = if (json.has("count")) json.optInt("count", rows.size) else rows.size
                        return@withContext Result.success(count)
                    } catch (_: Exception) {
                        // Fall through to HTTP success when a legacy endpoint returns plain text.
                    }
                }
                Result.success(rows.size)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildCsv(rows: List<SheetExportRow>): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("User ID,Name,Email,Mobile,Alert Mode,Paid Expires,Payment,TrxID,Bond Count,Bond Numbers")
        rows.forEach { row ->
            sb.appendLine(
                listOf(
                    row.userId,
                    row.name,
                    row.email,
                    row.phone,
                    row.alertMode,
                    row.paidExpiresAt,
                    row.paymentMethod,
                    row.trxId,
                    row.bondCount.toString(),
                    row.bondNumbers
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    fun buildTsv(rows: List<SheetExportRow>): String {
        val sb = StringBuilder()
        sb.appendLine("User ID\tName\tEmail\tMobile\tAlert Mode\tPaid Expires\tPayment\tTrxID\tBond Count\tBond Numbers")
        rows.forEach { row ->
            sb.appendLine(
                listOf(
                    row.userId,
                    row.name,
                    row.email,
                    row.phone,
                    row.alertMode,
                    row.paidExpiresAt,
                    row.paymentMethod,
                    row.trxId,
                    row.bondCount.toString(),
                    row.bondNumbers
                ).joinToString("\t") { sanitizeTsv(it) }
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun sanitizeTsv(value: String): String =
        value.replace("\t", " ").replace("\r", " ").replace("\n", " ").trim()
}

data class SheetExportRow(
    val userId: String,
    val name: String,
    val email: String,
    val phone: String,
    val alertMode: String,
    val paidExpiresAt: String,
    val paymentMethod: String,
    val trxId: String,
    val bondCount: Long,
    val bondNumbers: String
)
