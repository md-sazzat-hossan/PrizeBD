package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.BuildConfig
import com.example.data.AlertMode
import com.example.data.GoogleSheetSync
import com.example.data.PrizeMatcher
import com.example.data.PublicAppConfig
import com.example.data.RequestStatus
import com.example.ui.AdminViewModel
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.components.isLikelyNonApkArchiveUrl
import com.example.ui.theme.BondNumberStyle
import com.example.ui.theme.Crimson100
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold600
import com.example.ui.theme.Gold700
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    adminViewModel: AdminViewModel,
    publicConfig: PublicAppConfig,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val allDraws by adminViewModel.allDrawsState.collectAsStateWithLifecycle()
    val allUsers by adminViewModel.allUsersState.collectAsStateWithLifecycle()
    val allRequests by adminViewModel.allPaidRequestsState.collectAsStateWithLifecycle()
    val allListings by adminViewModel.allListingsState.collectAsStateWithLifecycle()
    val syncConfig by adminViewModel.adminSyncConfigState.collectAsStateWithLifecycle()
    val message by adminViewModel.message.collectAsStateWithLifecycle()
    val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            adminViewModel.clearMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDrawDialog by remember { mutableStateOf(false) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var showConfirmDeleteAllRejected by remember { mutableStateOf(false) }
    var pendingCsvToSave by remember { mutableStateOf<String?>(null) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCsvToSave
        pendingCsvToSave = null
        if (uri != null && csv != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("ফাইল খোলা যায়নি")
            }.onSuccess {
                adminViewModel.showMessage("CSV ফাইল সেভ হয়েছে! Google Sheets বা Excel-এ খুলুন।")
            }.onFailure { err ->
                adminViewModel.showMessage(err.message ?: "ফাইল সেভ করা যায়নি")
            }
        }
    }

    val tabs = listOf("ওভারভিউ", "ড্র", "পেইড (${allRequests.count { it.status == RequestStatus.PENDING.name }})", "ইউজার ও শিট", "সেটিংস")

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("এডমিন প্যানেল", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Emerald900,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            when (selectedTab) {
                0 -> AdminOverviewTab(
                    userCount = allUsers.size,
                    totalBonds = allUsers.sumOf { it.bondCount },
                    pendingRequests = allRequests.count { it.status == RequestStatus.PENDING.name },
                    activeListings = allListings.size,
                    drawCount = allDraws.size,
                    isBusy = isBusy,
                    onSeedDraws = { adminViewModel.seedSampleDraws() },
                    onOpenAddDraw = { showAddDrawDialog = true }
                )

                1 -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showAddDrawDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_add_draw_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("নতুন ড্র যোগ")
                            }
                            OutlinedButton(
                                onClick = { adminViewModel.seedSampleDraws() },
                                enabled = !isBusy,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("নমুনা ড্র")
                            }
                        }
                    }
                    items(allDraws, key = { it.id }) { draw ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${PrizeMatcher.toBengaliDigits(draw.drawNumber.toString())} তম ড্র • ${draw.drawDate}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        "১ম: ${draw.firstPrize} | ২য়: ${draw.secondPrize}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                                IconButton(onClick = { adminViewModel.deleteDraw(draw.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "ড্র মুছুন")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val rejectedRequests = remember(allRequests) {
                        allRequests.filter { RequestStatus.fromRaw(it.status) == RequestStatus.REJECTED }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (rejectedRequests.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Crimson100.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, Crimson600.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "বাতিল পেইড হিস্ট্রি (${PrizeMatcher.toBengaliDigits(rejectedRequests.size.toString())} টি)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Crimson600
                                        )
                                        OutlinedButton(
                                            onClick = { showConfirmDeleteAllRejected = true },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("delete_all_rejected_paid_button"),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Crimson600),
                                            border = BorderStroke(1.dp, Crimson600.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("সব বাতিল মুছুন")
                                        }
                                    }
                                }
                            }
                        }
                        if (allRequests.isEmpty()) {
                            item {
                                Text(
                                    "কোনো পেইড মোড অনুরোধ নেই।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(allRequests, key = { it.id }) { req ->
                            val status = RequestStatus.fromRaw(req.status)
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(req.userName, style = MaterialTheme.typography.titleSmall)
                                        StatusPill(
                                            text = status.labelBn,
                                            containerColor = when (status) {
                                                RequestStatus.APPROVED -> Emerald100
                                                RequestStatus.PENDING -> Gold100
                                                RequestStatus.REJECTED -> Crimson100
                                            },
                                            contentColor = when (status) {
                                                RequestStatus.APPROVED -> Emerald900
                                                RequestStatus.PENDING -> Gold700
                                                RequestStatus.REJECTED -> Crimson600
                                            }
                                        )
                                    }
                                    Text(req.userEmail, style = MaterialTheme.typography.bodySmall)
                                    Text("মোবাইল: ${req.phone} • ${req.paymentMethod} • ৳${req.amount}", style = MaterialTheme.typography.bodySmall)
                                    Text("TrxID: ${req.trxId}", style = BondNumberStyle, color = Emerald900)
                                    if (status == RequestStatus.PENDING) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { adminViewModel.reviewPaidRequest(req, true) },
                                                enabled = !isBusy,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Emerald800)
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("অনুমোদন (১ বছর)")
                                            }
                                            OutlinedButton(
                                                onClick = { adminViewModel.reviewPaidRequest(req, false) },
                                                enabled = !isBusy,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("বাতিল")
                                            }
                                        }
                                    } else if (status == RequestStatus.REJECTED) {
                                        OutlinedButton(
                                            onClick = { adminViewModel.deletePaidRequest(req) },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("delete_rejected_paid_${req.id}"),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Crimson600),
                                            border = BorderStroke(1.dp, Crimson600.copy(alpha = 0.5f))
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("বাতিল হিস্ট্রি ডিলিট করুন")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> AdminUsersAndSheetTab(
                    users = allUsers,
                    webhookUrl = syncConfig.sheetWebhookUrl,
                    apiKey = syncConfig.sheetApiKey,
                    hasCustomScript = syncConfig.customAppsScript.isNotBlank(),
                    isBusy = isBusy,
                    onSaveWebhook = { url, key -> adminViewModel.saveWebhookUrl(url, key) },
                    onSyncNow = { url, key -> adminViewModel.syncAllToGoogleSheet(url, key) },
                    onShowScript = { showScriptDialog = true },
                    onSaveCsv = {
                        adminViewModel.exportUsersCsv { csv ->
                            val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            pendingCsvToSave = csv
                            saveCsvLauncher.launch("PrizeBD_Users_$dateTag.csv")
                        }
                    },
                    onCopyForSheets = {
                        adminViewModel.exportUsersTsv { tsv ->
                            copyToClipboard(context, "PrizeBD Users (Sheets)", tsv)
                            adminViewModel.showMessage("কপি হয়েছে! Google Sheets অ্যাপে A1 ঘরে Paste করুন।")
                        }
                    },
                    onShareCsvFile = {
                        adminViewModel.exportUsersCsv { csv ->
                            runCatching {
                                val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                val file = File(exportDir, "PrizeBD_Users_$dateTag.csv")
                                file.writeText(csv, Charsets.UTF_8)
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_SUBJECT, file.name)
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(share, "Google Sheets / Drive-এ শেয়ার করুন")
                                )
                            }.onFailure { err ->
                                adminViewModel.showMessage(err.message ?: "ফাইল শেয়ার করা যায়নি")
                            }
                        }
                    }
                )

                4 -> AdminSettingsTab(
                    config = publicConfig,
                    listings = allListings,
                    isBusy = isBusy,
                    onSaveConfig = { adminViewModel.savePublicConfig(it) },
                    onDeleteListing = { adminViewModel.deleteListing(it) }
                )
            }
        }
    }

    if (showAddDrawDialog) {
        AdminAddDrawDialog(
            isBusy = isBusy,
            onDismiss = { showAddDrawDialog = false },
            onSave = { drawNo, date, note, p1, p2, p3, p4, p5, pub ->
                adminViewModel.saveDraw(drawNo, date, note, p1, p2, p3, p4, p5, pub) {
                    showAddDrawDialog = false
                }
            }
        )
    }

    if (showScriptDialog) {
        val activeScript = syncConfig.customAppsScript.ifBlank { GoogleSheetSync.APPS_SCRIPT_TEMPLATE }
        var scriptInput by remember(showScriptDialog, syncConfig.customAppsScript) {
            mutableStateOf(activeScript)
        }
        val isCustom = scriptInput.trim() != GoogleSheetSync.APPS_SCRIPT_TEMPLATE.trim() && scriptInput.isNotBlank()
        AlertDialog(
            onDismissRequest = { if (!isBusy) showScriptDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Apps Script কোড এডিটর", style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        text = if (isCustom) "কাস্টম" else "ডিফল্ট v1",
                        containerColor = if (isCustom) Gold100 else Emerald100,
                        contentColor = if (isCustom) Gold700 else Emerald900
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "এখানে নিজের স্ক্রিপ্ট কোড পেস্ট বা এডিট করে ‘আপডেট করুন’ চাপুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (pasted.isNotBlank()) {
                                    scriptInput = pasted
                                } else {
                                    adminViewModel.showMessage("ক্লিপবোর্ডে কোনো কোড পাওয়া যায়নি।")
                                }
                            },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("paste_script_button")
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("পেস্ট", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Apps Script কোড", scriptInput)
                                adminViewModel.showMessage("স্ক্রিপ্ট কোড কপি হয়েছে!")
                            },
                            enabled = scriptInput.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_script_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("কপি", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { scriptInput = GoogleSheetSync.APPS_SCRIPT_TEMPLATE },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reset_script_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ডিফল্ট", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedTextField(
                        value = scriptInput,
                        onValueChange = { if (it.length <= 60_000) scriptInput = it },
                        label = { Text("Apps Script কোড") },
                        textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .testTag("custom_apps_script_input")
                    )
                    Text(
                        "${PrizeMatcher.toBengaliDigits(scriptInput.length.toString())} / ৬০,০০০ অক্ষর",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (scriptInput.length >= 58_000) Crimson600 else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        adminViewModel.saveCustomAppsScript(scriptInput) {
                            showScriptDialog = false
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("update_script_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("আপডেট করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showScriptDialog = false },
                    enabled = !isBusy,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("বাতিল")
                }
            }
        )
    }

    if (showConfirmDeleteAllRejected) {
        val rejectedRequests = remember(allRequests) {
            allRequests.filter { RequestStatus.fromRaw(it.status) == RequestStatus.REJECTED }
        }
        AlertDialog(
            onDismissRequest = { showConfirmDeleteAllRejected = false },
            title = { Text("বাতিল হিস্ট্রি মুছে ফেলবেন?") },
            text = {
                Text(
                    "মোট ${PrizeMatcher.toBengaliDigits(rejectedRequests.size.toString())} টি বাতিল হওয়া পেইড রিকোয়েস্ট স্থায়ীভাবে ডিলিট হয়ে যাবে।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDeleteAllRejected = false
                        adminViewModel.deleteAllRejectedPaidRequests(rejectedRequests)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson600, contentColor = Color.White),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("সব ডিলিট করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDeleteAllRejected = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    userCount: Int,
    totalBonds: Long,
    pendingRequests: Int,
    activeListings: Int,
    drawCount: Int,
    isBusy: Boolean,
    onSeedDraws: () -> Unit,
    onOpenAddDraw: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("মোট ইউজার", PrizeMatcher.toBengaliDigits(userCount.toString()), Modifier.weight(1f))
                StatCard("সংরক্ষিত বন্ড", PrizeMatcher.toBengaliDigits(totalBonds.toString()), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("পেইড যাচাইধীন", PrizeMatcher.toBengaliDigits(pendingRequests.toString()), Modifier.weight(1f), Gold700)
                StatCard("মোট ড্র", PrizeMatcher.toBengaliDigits(drawCount.toString()), Modifier.weight(1f))
            }
        }
        item {
            StatCard("মার্কেটপ্লেস বিজ্ঞাপন", PrizeMatcher.toBengaliDigits(activeListings.toString()), Modifier.fillMaxWidth())
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenAddDraw,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("নতুন লটারি ড্র প্রকাশ করুন")
                }
                if (drawCount == 0) {
                    OutlinedButton(
                        onClick = onSeedDraws,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("শুরুর জন্য নমুনা ড্র (১১৭ ও ১১৮) যোগ করুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Emerald900
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = valueColor)
        }
    }
}

@Composable
private fun AdminUsersAndSheetTab(
    users: List<com.example.data.UserProfile>,
    webhookUrl: String,
    apiKey: String,
    hasCustomScript: Boolean,
    isBusy: Boolean,
    onSaveWebhook: (String, String) -> Unit,
    onSyncNow: (String, String) -> Unit,
    onShowScript: () -> Unit,
    onSaveCsv: () -> Unit,
    onCopyForSheets: () -> Unit,
    onShareCsvFile: () -> Unit
) {
    var urlInput by remember(webhookUrl) { mutableStateOf(webhookUrl) }
    var apiKeyInput by remember(apiKey) { mutableStateOf(apiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var showAdvancedScript by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }

    val filteredUsers = remember(users, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        users.filter { user ->
            val mode = AlertMode.fromRaw(user.alertMode)
            val isExpired = user.isPaidExpired()
            val matchesFilter = when (selectedFilter) {
                "PAID" -> mode == AlertMode.PAID_ACTIVE && !isExpired
                "FREE" -> mode == AlertMode.FREE
                "EXPIRED" -> isExpired
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                user.displayName.lowercase().contains(q) ||
                user.email.lowercase().contains(q) ||
                user.phone.lowercase().contains(q) ||
                user.paymentTrxId.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TableChart,
                            contentDescription = null,
                            tint = Emerald800,
                            modifier = Modifier.size(22.dp)
                        )
                        Text("সহজ Google Sheets এক্সপোর্ট", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Apps Script ছাড়াই ফোন থেকে সরাসরি Google Sheets বা Drive-এ সব ইউজার ও বন্ডের তথ্য নিন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSaveCsv,
                            enabled = !isBusy && users.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_csv_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV সেভ")
                        }
                        OutlinedButton(
                            onClick = onShareCsvFile,
                            enabled = !isBusy && users.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_csv_file_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ফাইল শেয়ার")
                        }
                    }
                    OutlinedButton(
                        onClick = onCopyForSheets,
                        enabled = !isBusy && users.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("copy_tsv_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("শিটে পেস্টের জন্য কপি করুন")
                    }
                    Text(
                        "টিপস: Google Sheets অ্যাপে নতুন শিট খুলে A1 ঘরে Paste করলেই সব কলাম ঠিকমতো বসে যাবে।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { showAdvancedScript = !showAdvancedScript }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("toggle_advanced_script_section"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "উন্নত: Apps Script অটো-সিঙ্ক (ঐচ্ছিক)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                if (webhookUrl.isNotBlank()) "Webhook কনফিগার করা আছে" else "ফোনে দরকার নেই — চাইলে পরে কম্পিউটার থেকে সেট করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (showAdvancedScript) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showAdvancedScript) "বন্ধ করুন" else "খুলুন"
                        )
                    }
                    AnimatedVisibility(visible = showAdvancedScript) {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = { Text("Apps Script Web App URL (https://)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_webhook_url_input")
                            )
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                label = { Text("Apps Script API_KEY (ঐচ্ছিক)") },
                                placeholder = { Text("v1-এ খালি রাখুন; কাস্টম স্ক্রিপ্টে লাগলে দিন") },
                                singleLine = true,
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showApiKey = !showApiKey },
                                        modifier = Modifier.testTag("toggle_api_key_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showApiKey) "API Key লুকান" else "API Key দেখুন"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_api_key_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onSaveWebhook(urlInput, apiKeyInput) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_sheet_config_button")
                                ) {
                                    Text("সেভ করুন")
                                }
                                Button(
                                    onClick = { onSyncNow(urlInput, apiKeyInput) },
                                    enabled = !isBusy && urlInput.startsWith("https://"),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sync_sheet_now_button")
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("সিঙ্ক করুন")
                                }
                            }
                            OutlinedButton(
                                onClick = onShowScript,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_script_editor_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (hasCustomScript) {
                                        "কাস্টম স্ক্রিপ্ট এডিট ও আপডেট"
                                    } else {
                                        "স্ক্রিপ্ট কোড এডিট ও আপডেট"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "নিবন্ধিত ব্যবহারকারী (${PrizeMatcher.toBengaliDigits(filteredUsers.size.toString())}/${PrizeMatcher.toBengaliDigits(users.size.toString())})",
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("নাম, ইমেইল, মোবাইল বা TrxID খুঁজুন") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "মুছে ফেলুন")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_user_search_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "সব",
                        "PAID" to "পেইড",
                        "FREE" to "ফ্রি",
                        "EXPIRED" to "মেয়াদ শেষ"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
        if (filteredUsers.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (users.isEmpty()) "এখনো কোনো নিবন্ধিত ব্যবহারকারী নেই।" else "খোঁজার সাথে কোনো ব্যবহারকারী মেলেনি।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        }
        items(filteredUsers, key = { it.userId }) { user ->
            val mode = AlertMode.fromRaw(user.alertMode)
            val isExpired = user.isPaidExpired()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                        StatusPill(
                            text = when {
                                mode == AlertMode.FREE -> "ফ্রি"
                                mode == AlertMode.PAID_PENDING -> "পেইড পেন্ডিং"
                                isExpired -> "মেয়াদ শেষ"
                                else -> "পেইড সক্রিয়"
                            },
                            containerColor = when {
                                isExpired -> Crimson100
                                mode == AlertMode.PAID_ACTIVE -> Gold100
                                else -> Emerald100
                            },
                            contentColor = when {
                                isExpired -> Crimson600
                                mode == AlertMode.PAID_ACTIVE -> Gold700
                                else -> Emerald900
                            }
                        )
                    }
                    Text(user.email, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "মোবাইল: ${user.phone.ifBlank { "দেওয়া হয়নি" }} • বন্ড: ${PrizeMatcher.toBengaliDigits(user.bondCount.toString())} টি",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (user.paymentTrxId.isNotBlank()) {
                        Text(
                            "TrxID: ${user.paymentTrxId} (${user.paymentMethod})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (user.paidExpiresAt != null) {
                        val expiryText = PrizeMatcher.formatExpiryDateBn(user.paidExpiresAt)
                        Text(
                            text = if (isExpired) {
                                "পেইড মেয়াদ শেষ: $expiryText (রিনিউ প্রয়োজন)"
                            } else {
                                "পেইড মেয়াদ: $expiryText (${PrizeMatcher.toBengaliDigits(user.remainingPaidDays().toString())} দিন বাকি)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isExpired) Crimson600 else Gold700
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsTab(
    config: PublicAppConfig,
    listings: List<com.example.data.MarketplaceListing>,
    isBusy: Boolean,
    onSaveConfig: (PublicAppConfig) -> Unit,
    onDeleteListing: (String) -> Unit
) {
    var bkash by remember(config.bkashNumber) { mutableStateOf(config.bkashNumber) }
    var rocket by remember(config.rocketNumber) { mutableStateOf(config.rocketNumber) }
    var fee by remember(config.paidModeFee) { mutableStateOf(config.paidModeFee.toString()) }
    var announcement by remember(config.announcement) { mutableStateOf(config.announcement) }
    var verCode by remember(config.latestVersionCode) { mutableStateOf(config.latestVersionCode.toString()) }
    var verName by remember(config.latestVersionName) { mutableStateOf(config.latestVersionName) }
    var updateNotes by remember(config.updateNotes) { mutableStateOf(config.updateNotes) }
    var updateUrl by remember(config.updateUrl) { mutableStateOf(config.updateUrl) }
    var forceUpdate by remember(config.forceUpdate) { mutableStateOf(config.forceUpdate) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("পেমেন্ট ও ঘোষণা", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(bkash, { bkash = it }, label = { Text("পার্সোনাল বিকাশ নাম্বার") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(rocket, { rocket = it }, label = { Text("পার্সোনাল রকেট নাম্বার") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fee, { fee = it }, label = { Text("পেইড মোড ফি (১ বছরের জন্য টাকা)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(announcement, { announcement = it }, label = { Text("হোম স্ক্রিন ঘোষণা") }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("অ্যাপ লেটেস্ট ভার্সন ও ইনস্টল সেটিংস", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "বর্তমান ইনস্টলড ভার্সন: v${BuildConfig.VERSION_NAME} (কোড ${PrizeMatcher.toBengaliDigits(BuildConfig.VERSION_CODE.toString())})। ভিজিটরকে নতুন আপডেট দিতে এর চেয়ে বড় Version Code ও ডাউনলোড লিংক দিন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = Emerald900
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(verCode, { verCode = it }, label = { Text("Version Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(verName, { verName = it }, label = { Text("Version Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(updateNotes, { updateNotes = it }, label = { Text("নতুন আপডেটের বিবরণ") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = updateUrl,
                        onValueChange = { updateUrl = it },
                        label = { Text("সরাসরি APK ডাউনলোড লিংক (https://...)") },
                        placeholder = { Text("https://github.com/.../releases/latest/download/PrizeBD-latest.apk") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isLikelyNonApkArchiveUrl(updateUrl)) {
                        Text(
                            text = "সতর্কতা: .zip বা GitHub Actions Artifact লিংক সরাসরি ফোনে ইনস্টল করলে 'There was a problem parsing the package' দেখায়! GitHub Releases-এর সরাসরি .apk লিংক ব্যবহার করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = Crimson600
                        )
                    } else {
                        Text(
                            text = "টিপস: GitHub Release-এর সরাসরি .apk লিংক (.../releases/latest/download/PrizeBD-latest.apk) দিলে ভিজিটর সরাসরি ইনস্টল করতে পারবেন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("জরুরি আপডেট হিসেবে দেখাও")
                        Switch(checked = forceUpdate, onCheckedChange = { forceUpdate = it })
                    }
                    Button(
                        onClick = {
                            onSaveConfig(
                                PublicAppConfig(
                                    bkashNumber = bkash,
                                    rocketNumber = rocket,
                                    paidModeFee = PrizeMatcher.toEnglishDigits(fee).toLongOrNull() ?: 20L,
                                    announcement = announcement,
                                    latestVersionCode = PrizeMatcher.toEnglishDigits(verCode).toLongOrNull() ?: 1L,
                                    latestVersionName = verName,
                                    updateNotes = updateNotes,
                                    updateUrl = updateUrl,
                                    forceUpdate = forceUpdate
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("সেটিংস সংরক্ষণ করুন")
                    }
                }
            }
        }
        item {
            Text(
                "মার্কেটপ্লেস মডারেশন (${PrizeMatcher.toBengaliDigits(listings.size.toString())})",
                style = MaterialTheme.typography.titleMedium
            )
        }
        items(listings, key = { it.id }) { listing ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${listing.bondNumber} • ${PrizeMatcher.formatBdt(listing.askingPrice)}", style = MaterialTheme.typography.titleSmall)
                        Text("${listing.sellerName} (${listing.sellerPhone})", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDeleteListing(listing.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছে ফেলুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAddDrawDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Boolean) -> Unit
) {
    var drawNo by remember { mutableStateOf("") }
    var drawDate by remember { mutableStateOf("") }
    var seriesNote by remember { mutableStateOf("সকল প্রচলিত সিরিজ") }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var p3 by remember { mutableStateOf("") }
    var p4 by remember { mutableStateOf("") }
    var p5 by remember { mutableStateOf("") }
    var published by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন লটারি ড্র যোগ করুন") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { OutlinedTextField(drawNo, { drawNo = it }, label = { Text("ড্র নাম্বার *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(drawDate, { drawDate = it }, label = { Text("তারিখ (যেমন: ৩১ জুলাই ২০২৫) *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(seriesNote, { seriesNote = it }, label = { Text("সিরিজ নোট") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(p1, { p1 = it }, label = { Text("১ম পুরস্কার (৭ ডিজিট) *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(p2, { p2 = it }, label = { Text("২য় পুরস্কার (৭ ডিজিট) *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(p3, { p3 = it }, label = { Text("৩য় পুরস্কার (কমা/স্পেস)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(p4, { p4 = it }, label = { Text("৪র্থ পুরস্কার (কমা/স্পেস)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(p5, { p5 = it }, label = { Text("৫ম পুরস্কার (কমা/স্পেস)") }, minLines = 2, modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("সাথে সাথে প্রকাশ করুন")
                        Switch(checked = published, onCheckedChange = { published = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(drawNo, drawDate, seriesNote, p1, p2, p3, p4, p5, published) },
                enabled = !isBusy,
                modifier = Modifier.height(48.dp)
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("বাতিল")
            }
        }
    )
}
