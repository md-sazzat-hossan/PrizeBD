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

    const val APPS_SCRIPT_TEMPLATE = """/*************************************************
 * PRIZE BOND MANAGEMENT SYSTEM (PrizeBD)
 * Google Apps Script Backend API
 * Version 2.0 (Updated for PrizeBD App)
 *************************************************/

const CONFIG = {
  USERS: "Users",
  PAYMENTS: "Payments",
  RESULTS: "DrawResults",
  WINNERS: "Winners",
  LOGS: "Logs",
  TIMEZONE: "Asia/Dhaka",
  PAID_DAYS: 365 // 1 year Paid Mode validity (matches PrizeBD app)
};

const HEADERS = {
  Users: [
    "Updated", "User ID", "Name", "Email", "Mobile",
    "Alert Mode", "Paid Expires", "Payment",
    "TrxID", "Bond Numbers", "Bond Count", "Status"
  ],
  Payments: [
    "Date", "User ID", "TrxID", "Method",
    "Amount", "Status", "Verified At"
  ],
  DrawResults: [
    "Draw ID", "Draw Date", "Number", "Prize", "Series"
  ],
  Winners: [
    "Date", "Draw ID", "User ID", "Name",
    "Bond Number", "Prize", "Series"
  ],
  Logs: [
    "Date", "Action", "User ID", "Details"
  ]
};

/*************************************************
 * DATABASE & SETUP
 *************************************************/

function getDB() {
  const id = PropertiesService.getScriptProperties()
    .getProperty("SPREADSHEET_ID");
  if (!id) {
    throw new Error("Run setupSystem first");
  }
  return SpreadsheetApp.openById(id);
}

function getSheet(name) {
  const ss = getDB();
  let sh = ss.getSheetByName(name);
  if (!sh) {
    sh = ss.insertSheet(name);
    if (HEADERS[name]) sh.appendRow(HEADERS[name]);
  }
  return sh;
}

function initializeSheets() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  Object.keys(HEADERS).forEach(function(name) {
    let sh = ss.getSheetByName(name);
    if (!sh) sh = ss.insertSheet(name);
    if (sh.getLastRow() === 0) {
      sh.appendRow(HEADERS[name]);
    }
  });
  formatTextColumns(ss.getSheetByName(CONFIG.USERS), [2, 5, 7, 9, 10]);
  formatTextColumns(ss.getSheetByName(CONFIG.PAYMENTS), [2, 3]);
  formatTextColumns(ss.getSheetByName(CONFIG.RESULTS), [3]);
  formatTextColumns(ss.getSheetByName(CONFIG.WINNERS), [3, 5]);

  PropertiesService.getScriptProperties()
    .setProperty("SPREADSHEET_ID", ss.getId());
}

function formatTextColumns(sheet, colIndices) {
  if (!sheet) return;
  const maxRows = Math.max(sheet.getMaxRows(), 2);
  colIndices.forEach(function(col) {
    sheet.getRange(1, col, maxRows, 1).setNumberFormat("@");
  });
}

function setupSystem() {
  initializeSheets();
  const triggers = ScriptApp.getProjectTriggers().map(function(t) {
    return t.getHandlerFunction();
  });
  if (triggers.indexOf("dailyMaintenance") === -1) {
    ScriptApp.newTrigger("dailyMaintenance")
      .timeBased().everyDays(1).atHour(3).create();
  }
  if (triggers.indexOf("dailyBackup") === -1) {
    ScriptApp.newTrigger("dailyBackup")
      .timeBased().everyDays(1).atHour(4).create();
  }
  logAction("setupSystem", "SYSTEM", "Sheets & triggers initialized");
}

/*************************************************
 * API SECURITY
 *************************************************/

function authorized(key) {
  const saved = PropertiesService.getScriptProperties()
    .getProperty("API_KEY");
  return !!saved && !!key && String(key).trim() === String(saved).trim();
}

function isAdmin(key) {
  const saved = PropertiesService.getScriptProperties()
    .getProperty("ADMIN_KEY");
  return !!saved && !!key && String(key).trim() === String(saved).trim();
}

/*************************************************
 * API MAIN
 *************************************************/

function doGet() {
  return output({
    ok: true,
    service: "PrizeBD Apps Script API v2.0",
    paidDays: CONFIG.PAID_DAYS
  });
}

function doPost(e) {
  const lock = LockService.getScriptLock();
  let locked = false;

  try {
    if (!e || !e.postData || !e.postData.contents) {
      throw new Error("Request body missing");
    }

    const data = JSON.parse(e.postData.contents);

    if (!authorized(data.apiKey)) {
      return output({
        ok: false,
        error: "Unauthorized API Key"
      });
    }

    lock.waitLock(20000);
    locked = true;

    expireSubscriptions();

    let result;

    switch (data.action) {
      case "syncUsers":
        result = syncUsers(data.users);
        break;

      case "register":
        result = saveUser(data.user, false);
        break;

      case "update":
        result = saveUser(data.user, true);
        break;

      case "search":
      case "searchUsers":
        result = searchUsers(data.query, data.field);
        break;

      case "delete":
        result = isAdmin(data.adminKey)
          ? deleteUser(data.userId)
          : { ok: false, error: "Admin authorization required" };
        break;

      case "getUsers":
        result = getUsers(data.status);
        break;

      case "getBondCount":
        result = getBondCount(data.userId);
        break;

      case "paymentSubmit":
        result = submitPayment(data);
        break;

      case "verifyPayment":
        result = isAdmin(data.adminKey)
          ? verifyPayment(data)
          : { ok: false, error: "Admin authorization required" };
        break;

      case "addDrawResult":
        result = isAdmin(data.adminKey)
          ? addDrawResult(data)
          : { ok: false, error: "Admin authorization required" };
        break;

      case "checkWinners":
        result = isAdmin(data.adminKey)
          ? checkWinners(data.drawId)
          : { ok: false, error: "Admin authorization required" };
        break;

      default:
        result = {
          ok: false,
          error: "Invalid action"
        };
    }

    logAction(
      data.action || "UNKNOWN",
      data.userId || (data.user && data.user.userId) || "",
      result.ok ? "Success" : ("Failed: " + (result.error || ""))
    );

    return output(result);
  } catch (err) {
    try { logAction("ERROR", "", err.message); } catch (_) {}
    return output({
      ok: false,
      error: err.message
    });
  } finally {
    if (locked) lock.releaseLock();
  }
}

function output(data) {
  return ContentService
    .createTextOutput(JSON.stringify(data))
    .setMimeType(ContentService.MimeType.JSON);
}

/*************************************************
 * BATCH SYNC FROM PRIZEBD APP
 *************************************************/

function syncUsers(rows) {
  if (!Array.isArray(rows)) {
    return { ok: false, error: "users array required" };
  }

  const sh = getSheet(CONFIG.USERS);
  if (sh.getLastRow() === 0) {
    sh.appendRow(HEADERS.Users);
  }
  formatTextColumns(sh, [2, 5, 7, 9, 10]);

  const data = sh.getDataRange().getValues();
  const rowMap = {};
  for (let i = 1; i < data.length; i++) {
    const existingId = String(data[i][1] || "").trim();
    if (existingId) rowMap[existingId] = i + 1;
  }

  const nowStr = Utilities.formatDate(new Date(), CONFIG.TIMEZONE, "yyyy-MM-dd HH:mm:ss");
  let count = 0;

  rows.forEach(function(u) {
    if (!u || !u.userId) return;
    const id = String(u.userId).trim();
    const bonds = validateBonds(u.bondNumbers || "");
    const bondList = bonds.ok ? bonds.numbers : [];
    const bondText = bondList.join(", ");
    const bondCount = (u.bondCount !== undefined && u.bondCount !== null && u.bondCount !== "")
      ? Number(u.bondCount)
      : bondList.length;

    const alertMode = String(u.alertMode || "FREE").trim();
    const expiry = String(u.paidExpiresAt || "").trim();
    const payment = String(u.paymentMethod || "").trim();
    const trxId = String(u.trxId || "").trim();
    const status = normalizeAppStatus(alertMode, expiry, payment);

    const values = [
      nowStr,
      id,
      String(u.name || ""),
      String(u.email || ""),
      String(u.phone || ""),
      alertMode,
      expiry,
      payment,
      trxId,
      bondText,
      bondCount,
      status
    ];

    const targetRow = rowMap[id];
    if (targetRow) {
      sh.getRange(targetRow, 1, 1, values.length).setValues([values]);
    } else {
      const nextRow = sh.getLastRow() + 1;
      sh.getRange(nextRow, 1, 1, values.length).setValues([values]);
      rowMap[id] = nextRow;
    }
    count++;
  });

  return { ok: true, count: count, message: "Synced " + count + " users" };
}

/*************************************************
 * USER REGISTRATION AND UPDATE
 *************************************************/

function saveUser(u, updateOnly) {
  if (!u || !u.userId) {
    return { ok: false, error: "User ID required" };
  }

  const sh = getSheet(CONFIG.USERS);
  formatTextColumns(sh, [2, 5, 7, 9, 10]);
  const data = sh.getDataRange().getValues();
  const id = String(u.userId).trim();
  let row = -1;

  for (let i = 1; i < data.length; i++) {
    if (String(data[i][1]).trim() === id) {
      row = i + 1;
      break;
    }
  }

  if (updateOnly && row === -1) {
    return { ok: false, error: "User not found" };
  }
  if (!updateOnly && row !== -1) {
    return { ok: false, error: "User ID already exists" };
  }

  const old = row > 0 ? data[row - 1] : [];
  const bondInput = u.bondNumbers !== undefined ? u.bondNumbers : (old[9] || "");
  const bonds = validateBonds(bondInput);
  if (!bonds.ok) return bonds;

  const alertMode = u.alertMode !== undefined ? String(u.alertMode) : String(old[5] || "FREE");
  const expiry = u.paidExpiresAt !== undefined ? u.paidExpiresAt : (old[6] || "");
  const payment = u.paymentMethod !== undefined ? String(u.paymentMethod) : String(old[7] || "Free");
  const trxId = u.trxId !== undefined ? String(u.trxId) : String(old[8] || "");
  const status = normalizeAppStatus(alertMode, expiry, payment);

  const values = [
    Utilities.formatDate(new Date(), CONFIG.TIMEZONE, "yyyy-MM-dd HH:mm:ss"),
    id,
    u.name !== undefined ? String(u.name) : String(old[2] || ""),
    u.email !== undefined ? String(u.email) : String(old[3] || ""),
    u.phone !== undefined ? String(u.phone) : String(old[4] || ""),
    alertMode,
    String(expiry || ""),
    payment,
    trxId,
    bonds.numbers.join(", "),
    bonds.numbers.length,
    status
  ];

  if (row > 0) {
    sh.getRange(row, 1, 1, values.length).setValues([values]);
  } else {
    sh.getRange(sh.getLastRow() + 1, 1, 1, values.length).setValues([values]);
  }

  return {
    ok: true,
    message: updateOnly ? "User updated" : "User registered",
    userId: id,
    bondCount: bonds.numbers.length,
    status: status
  };
}

/*************************************************
 * BOND VALIDATION & STATUS HELPERS
 *************************************************/

function validateBonds(input) {
  if (!input) {
    return { ok: true, numbers: [] };
  }
  const list = Array.isArray(input)
    ? input
    : String(input).split(/[,\s]+/);
  const numbers = [];

  for (let i = 0; i < list.length; i++) {
    const n = String(list[i]).trim();
    if (!n) continue;
    if (!/^\d{1,7}$/.test(n)) {
      return { ok: false, error: "Invalid Bond Number: " + n };
    }
    if (numbers.indexOf(n) === -1) {
      numbers.push(n);
    }
  }
  return { ok: true, numbers: numbers };
}

function getStatus(expiry, payment) {
  const p = String(payment || "").trim().toUpperCase();
  if (p !== "PAID" && p !== "PAID_ACTIVE") return "Free";
  if (expiry) {
    const expDate = expiry instanceof Date ? expiry : new Date(expiry);
    if (!isNaN(expDate.getTime()) && expDate.getTime() < Date.now()) {
      return "Expired";
    }
  }
  return "Paid";
}

function normalizeAppStatus(alertMode, expiry, payment) {
  const mode = String(alertMode || "").trim().toUpperCase();
  if (mode === "PAID_ACTIVE") return "Paid";
  if (mode === "PAID_EXPIRED") return "Expired";
  if (mode === "PAID_PENDING") return "Pending";
  if (mode === "FREE") return "Free";
  return getStatus(expiry, payment);
}

/*************************************************
 * SEARCH, READ & DELETE USERS
 *************************************************/

function searchUsers(query, field) {
  if (query === undefined || query === null || String(query).trim() === "") {
    return { ok: false, error: "Search keyword required" };
  }
  const q = String(query).trim().toLowerCase();
  const fieldMap = {
    userId: 1,
    name: 2,
    email: 3,
    phone: 4,
    alertMode: 5,
    trxId: 8,
    bondNumber: 9,
    status: 11
  };
  const sh = getSheet(CONFIG.USERS);
  const data = sh.getDataRange().getValues();
  const results = [];

  for (let i = 1; i < data.length; i++) {
    const r = data[i];
    let matched = false;
    if (field && fieldMap[field] !== undefined) {
      matched = String(r[fieldMap[field]] || "").toLowerCase().indexOf(q) !== -1;
    } else {
      matched = r.some(function(cell) {
        return String(cell || "").toLowerCase().indexOf(q) !== -1;
      });
    }
    if (matched) results.push(rowToUser(r));
  }
  return { ok: true, count: results.length, users: results };
}

function getUsers(statusFilter) {
  const sh = getSheet(CONFIG.USERS);
  const data = sh.getDataRange().getValues();
  const filter = statusFilter ? String(statusFilter).trim().toLowerCase() : "";
  const users = [];

  for (let i = 1; i < data.length; i++) {
    const r = data[i];
    if (!filter || String(r[11] || "").trim().toLowerCase() === filter) {
      users.push(rowToUser(r));
    }
  }
  return { ok: true, count: users.length, users: users };
}

function getBondCount(userId) {
  const id = String(userId || "").trim();
  if (!id) return { ok: false, error: "User ID required" };
  const sh = getSheet(CONFIG.USERS);
  const data = sh.getDataRange().getValues();
  for (let i = 1; i < data.length; i++) {
    if (String(data[i][1]).trim() === id) {
      return { ok: true, userId: id, bondCount: Number(data[i][10] || 0) };
    }
  }
  return { ok: false, error: "User not found" };
}

function deleteUser(userId) {
  const id = String(userId || "").trim();
  if (!id) return { ok: false, error: "User ID required" };
  const sh = getSheet(CONFIG.USERS);
  const data = sh.getDataRange().getValues();
  for (let i = 1; i < data.length; i++) {
    if (String(data[i][1]).trim() === id) {
      sh.deleteRow(i + 1);
      return { ok: true, message: "User deleted", userId: id };
    }
  }
  return { ok: false, error: "User not found" };
}

function rowToUser(r) {
  return {
    updated: r[0],
    userId: String(r[1] || ""),
    name: String(r[2] || ""),
    email: String(r[3] || ""),
    phone: String(r[4] || ""),
    alertMode: String(r[5] || ""),
    paidExpiresAt: String(r[6] || ""),
    paymentMethod: String(r[7] || ""),
    trxId: String(r[8] || ""),
    bondNumbers: String(r[9] || ""),
    bondCount: Number(r[10] || 0),
    status: String(r[11] || "")
  };
}

/*************************************************
 * PAYMENTS, DRAWS & WINNERS
 *************************************************/

function submitPayment(data) {
  if (!data.userId || !data.trxId) {
    return { ok: false, error: "userId and trxId required" };
  }
  const sh = getSheet(CONFIG.PAYMENTS);
  const nowStr = Utilities.formatDate(new Date(), CONFIG.TIMEZONE, "yyyy-MM-dd HH:mm:ss");
  sh.appendRow([
    nowStr,
    String(data.userId).trim(),
    String(data.trxId).trim(),
    String(data.method || "bKash"),
    Number(data.amount || 20),
    "PENDING",
    ""
  ]);
  return { ok: true, message: "Payment submitted for verification" };
}

function verifyPayment(data) {
  if (!data.trxId) return { ok: false, error: "trxId required" };
  const approve = data.approve !== false;
  const pSheet = getSheet(CONFIG.PAYMENTS);
  const pData = pSheet.getDataRange().getValues();
  const targetTrx = String(data.trxId).trim();
  let userId = String(data.userId || "").trim();
  let foundRow = -1;

  for (let i = 1; i < pData.length; i++) {
    if (String(pData[i][2]).trim() === targetTrx) {
      foundRow = i + 1;
      if (!userId) userId = String(pData[i][1]).trim();
      break;
    }
  }
  if (foundRow === -1) return { ok: false, error: "Payment not found" };

  const now = new Date();
  const nowStr = Utilities.formatDate(now, CONFIG.TIMEZONE, "yyyy-MM-dd HH:mm:ss");
  pSheet.getRange(foundRow, 6, 1, 2).setValues([[approve ? "APPROVED" : "REJECTED", nowStr]]);

  if (approve && userId) {
    const exp = new Date(now.getTime() + CONFIG.PAID_DAYS * 24 * 60 * 60 * 1000);
    const expStr = Utilities.formatDate(exp, CONFIG.TIMEZONE, "yyyy-MM-dd");
    const uSheet = getSheet(CONFIG.USERS);
    const uData = uSheet.getDataRange().getValues();
    for (let i = 1; i < uData.length; i++) {
      if (String(uData[i][1]).trim() === userId) {
        uSheet.getRange(i + 1, 6, 1, 4).setValues([["PAID_ACTIVE", expStr, "Paid", targetTrx]]);
        uSheet.getRange(i + 1, 12).setValue("Paid");
        break;
      }
    }
  }
  return { ok: true, status: approve ? "APPROVED" : "REJECTED", userId: userId };
}

function addDrawResult(data) {
  if (!data.drawId || !data.number) {
    return { ok: false, error: "drawId and number required" };
  }
  const sh = getSheet(CONFIG.RESULTS);
  sh.appendRow([
    String(data.drawId).trim(),
    String(data.drawDate || ""),
    String(data.number).trim(),
    String(data.prize || ""),
    String(data.series || "")
  ]);
  return { ok: true, message: "Draw result added" };
}

function checkWinners(drawId) {
  const id = String(drawId || "").trim();
  if (!id) return { ok: false, error: "drawId required" };

  const rData = getSheet(CONFIG.RESULTS).getDataRange().getValues();
  const drawMap = {};
  for (let i = 1; i < rData.length; i++) {
    if (String(rData[i][0]).trim() === id) {
      drawMap[String(rData[i][2]).trim()] = {
        prize: String(rData[i][3] || ""),
        series: String(rData[i][4] || "")
      };
    }
  }

  const uData = getSheet(CONFIG.USERS).getDataRange().getValues();
  const wSheet = getSheet(CONFIG.WINNERS);
  const wData = wSheet.getDataRange().getValues();
  const seen = {};
  for (let i = 1; i < wData.length; i++) {
    seen[wData[i][1] + "|" + wData[i][2] + "|" + wData[i][4]] = true;
  }

  const nowStr = Utilities.formatDate(new Date(), CONFIG.TIMEZONE, "yyyy-MM-dd HH:mm:ss");
  const winners = [];

  for (let i = 1; i < uData.length; i++) {
    const uid = String(uData[i][1]).trim();
    const name = String(uData[i][2] || "");
    const bonds = String(uData[i][9] || "").split(/[,\s]+/);
    bonds.forEach(function(b) {
      const clean = b.trim();
      if (!clean || !drawMap[clean]) return;
      const key = id + "|" + uid + "|" + clean;
      if (seen[key]) return;
      seen[key] = true;
      const info = drawMap[clean];
      wSheet.appendRow([nowStr, id, uid, name, clean, info.prize, info.series]);
      winners.push({ userId: uid, name: name, bondNumber: clean, prize: info.prize });
    });
  }
  return { ok: true, drawId: id, winnersCount: winners.length, winners: winners };
}

/*************************************************
 * MAINTENANCE, BACKUP & LOGS
 *************************************************/

function expireSubscriptions() {
  const sh = getSheet(CONFIG.USERS);
  const data = sh.getDataRange().getValues();
  const now = Date.now();

  for (let i = 1; i < data.length; i++) {
    const expiry = data[i][6];
    const status = String(data[i][11] || "").trim();
    if (status === "Paid" && expiry) {
      const d = expiry instanceof Date ? expiry : new Date(expiry);
      if (!isNaN(d.getTime()) && d.getTime() < now) {
        sh.getRange(i + 1, 12).setValue("Expired");
      }
    }
  }
}

function dailyMaintenance() {
  expireSubscriptions();
  logAction("dailyMaintenance", "SYSTEM", "Subscriptions checked");
}

function dailyBackup() {
  const ss = getDB();
  const dateTag = Utilities.formatDate(new Date(), CONFIG.TIMEZONE, "yyyy-MM-dd");
  const file = DriveApp.getFileById(ss.getId());
  file.makeCopy("PrizeBD_Backup_" + dateTag);
  logAction("dailyBackup", "SYSTEM", "Backup created: " + dateTag);
}

function logAction(action, userId, details) {
  const sh = getSheet(CONFIG.LOGS);
  const nowStr = Utilities.formatDate(new Date(), CONFIG.TIMEZONE, "yyyy-MM-dd HH:mm:ss");
  sh.appendRow([nowStr, String(action), String(userId || ""), String(details || "")]);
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
