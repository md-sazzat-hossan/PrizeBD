package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.AlertMode
import com.example.data.GoogleSheetSync
import com.example.data.PrizeDraw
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
import com.example.ui.theme.Gold700
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var editingDraw by remember { mutableStateOf<PrizeDraw?>(null) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var showConfirmDeleteAllRejected by remember { mutableStateOf(false) }
    var pendingCsvToSave by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csvContent = pendingCsvToSave
        pendingCsvToSave = null
        if (uri != null && csvContent != null) {
            coroutineScope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csvContent.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("ফাইলে লেখার অনুমতি পাওয়া যায়নি")
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar("CSV ফাইলটি সফলভাবে সেভ হয়েছে!")
                    }
                }.onFailure { err ->
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar("CSV সেভ করা যায়নি: ${err.message ?: "অজানা ত্রুটি"}")
                    }
                }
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            "${PrizeMatcher.toBengaliDigits(draw.drawNumber.toString())} তম ড্র • ${draw.drawDate}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        if (!draw.published) {
                                            StatusPill(
                                                text = "খসড়া",
                                                containerColor = Gold100,
                                                contentColor = Gold700
                                            )
                                        }
                                    }
                                    Text(
                                        "১ম: ${draw.firstPrize} | ২য়: ${draw.secondPrize}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                                IconButton(
                                    onClick = { editingDraw = draw },
                                    modifier = Modifier.testTag("admin_edit_draw_${draw.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "ড্র এডিট করুন",
                                        tint = Emerald800
                                    )
                                }
                                IconButton(
                                    onClick = { adminViewModel.deleteDraw(draw.id) },
                                    modifier = Modifier.testTag("admin_delete_draw_${draw.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "ড্র মুছুন",
                                        tint = Crimson600
                                    )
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
                    isBusy = isBusy,
                    onSaveWebhook = { adminViewModel.saveWebhookUrl(it) },
                    onSyncNow = { adminViewModel.syncAllToGoogleSheet(it) },
                    onShowScript = { showScriptDialog = true },
                    onSaveCsv = {
                        adminViewModel.exportUsersCsv { csv ->
                            pendingCsvToSave = csv
                            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            saveCsvLauncher.launch("PrizeBond_Users_$dateStamp.csv")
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

    if (showAddDrawDialog || editingDraw != null) {
        val targetDraw = editingDraw
        AdminDrawDialog(
            initialDraw = targetDraw,
            isBusy = isBusy,
            onDismiss = {
                showAddDrawDialog = false
                editingDraw = null
            },
            onSave = { drawNo, date, note, p1, p2, p3, p4, p5, pub ->
                adminViewModel.saveDraw(
                    drawNumberRaw = drawNo,
                    drawDate = date,
                    seriesNote = note,
                    firstPrizeRaw = p1,
                    secondPrizeRaw = p2,
                    thirdPrizesRaw = p3,
                    fourthPrizesRaw = p4,
                    fifthPrizesRaw = p5,
                    published = pub,
                    existingDraw = targetDraw
                ) {
                    showAddDrawDialog = false
                    editingDraw = null
                }
            }
        )
    }

    if (showScriptDialog) {
        AlertDialog(
            onDismissRequest = { showScriptDialog = false },
            title = { Text("Google Apps Script কোড") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "১. আপনার গুগল শিট খুলুন → Extensions → Apps Script\n২. নিচের কোডটি পেস্ট করে Deploy → Web App (Anyone) হিসেবে পাবলিশ করুন\n৩. পাওয়া https:// URL টি এখানে সেভ করুন।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = GoogleSheetSync.APPS_SCRIPT_TEMPLATE.take(320) + "...",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        copyToClipboard(context, "Apps Script কোড", GoogleSheetSync.APPS_SCRIPT_TEMPLATE)
                        showScriptDialog = false
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সম্পূর্ণ কোড কপি")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScriptDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("বন্ধ করুন")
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
    isBusy: Boolean,
    onSaveWebhook: (String) -> Unit,
    onSyncNow: (String) -> Unit,
    onShowScript: () -> Unit,
    onSaveCsv: () -> Unit
) {
    var urlInput by remember(webhookUrl) { mutableStateOf(webhookUrl) }
    var isSheetSectionExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "নিবন্ধিত ব্যবহারকারী (${PrizeMatcher.toBengaliDigits(users.size.toString())})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "সম্পূর্ণ তালিকা .csv ফাইল হিসেবে সেভ করুন",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onSaveCsv,
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_save_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CSV সেভ")
                    }
                }
            }
        }
        if (users.isEmpty()) {
            item {
                Text(
                    "এখনো কোনো নিবন্ধিত ব্যবহারকারী নেই।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(users, key = { it.userId }) { user ->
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
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { isSheetSectionExpanded = !isSheetSectionExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("admin_toggle_sheets_sync"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Google Sheets অটো-সিঙ্ক", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (isSheetSectionExpanded) "লুকিয়ে রাখতে ট্যাপ করুন" else "সেটিংস দেখতে ট্যাপ করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (isSheetSectionExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isSheetSectionExpanded) "Google Sheets সেটিংস লুকান" else "Google Sheets সেটিংস খুলুন",
                            tint = Emerald800
                        )
                    }
                    AnimatedVisibility(visible = isSheetSectionExpanded) {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = { Text("Apps Script Web App URL (https://)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onSaveWebhook(urlInput) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("URL সেভ")
                                }
                                Button(
                                    onClick = { onSyncNow(urlInput) },
                                    enabled = !isBusy && urlInput.startsWith("https://"),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("সিঙ্ক করুন")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onShowScript,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("স্ক্রিপ্ট কোড")
                                }
                                OutlinedButton(
                                    onClick = onSaveCsv,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("CSV সেভ")
                                }
                            }
                        }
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
                        text = "বর্তমান ইনস্টলড ভার্সন: v${BuildConfig.VERSION_NAME} (কোড ${PrizeMatcher.toBengaliDigits(BuildConfig.DISPLAY_VERSION_CODE.toString())} • Android বিল্ড ${PrizeMatcher.toBengaliDigits(BuildConfig.VERSION_CODE.toString())})। ভিজিটরকে নতুন আপডেট দিতে এর চেয়ে বড় Android Version Code ও ডাউনলোড লিংক দিন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = Emerald900
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(verCode, { verCode = it }, label = { Text("Version Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(verName, { verName = it }, label = { Text("Version Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    val parsedCode = PrizeMatcher.toEnglishDigits(verCode).toLongOrNull() ?: 1L
                    val willTriggerUpdate = PrizeMatcher.isNewerAppVersion(
                        latestCode = parsedCode,
                        latestName = verName,
                        currentCode = BuildConfig.VERSION_CODE.toLong(),
                        currentName = BuildConfig.VERSION_NAME
                    )
                    Text(
                        text = if (willTriggerUpdate) {
                            "ভিজিটররা এটি নতুন আপডেট (v$verName, কোড ${PrizeMatcher.toBengaliDigits(parsedCode.toString())}) হিসেবে দেখবেন।"
                        } else {
                            "নোট: নতুন আপডেট দেখাতে Version Code ${PrizeMatcher.toBengaliDigits((BuildConfig.VERSION_CODE + 1).toString())} বা তার বেশি (অথবা নতুন Version Name) দিন।"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (willTriggerUpdate) Emerald800 else Gold700
                    )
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
private fun AdminDrawDialog(
    initialDraw: PrizeDraw?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Boolean) -> Unit
) {
    val isEditing = initialDraw != null
    var drawNo by remember(initialDraw?.id) { mutableStateOf(initialDraw?.drawNumber?.toString() ?: "") }
    var drawDate by remember(initialDraw?.id) { mutableStateOf(initialDraw?.drawDate ?: "") }
    var seriesNote by remember(initialDraw?.id) { mutableStateOf(initialDraw?.seriesNote ?: "সকল প্রচলিত সিরিজ") }
    var p1 by remember(initialDraw?.id) { mutableStateOf(initialDraw?.firstPrize ?: "") }
    var p2 by remember(initialDraw?.id) { mutableStateOf(initialDraw?.secondPrize ?: "") }
    var p3 by remember(initialDraw?.id) { mutableStateOf(initialDraw?.thirdPrizes?.joinToString(", ") ?: "") }
    var p4 by remember(initialDraw?.id) { mutableStateOf(initialDraw?.fourthPrizes?.joinToString(", ") ?: "") }
    var p5 by remember(initialDraw?.id) { mutableStateOf(initialDraw?.fifthPrizes?.joinToString(", ") ?: "") }
    var published by remember(initialDraw?.id) { mutableStateOf(initialDraw?.published ?: true) }
    var validationError by remember(initialDraw?.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "ড্র ফলাফল এডিট করুন" else "নতুন লটারি ড্র যোগ করুন") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { OutlinedTextField(drawNo, { drawNo = it; validationError = null }, label = { Text("ড্র নাম্বার *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(drawDate, { drawDate = it; validationError = null }, label = { Text("তারিখ (যেমন: ৩১ জুলাই ২০২৫) *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(seriesNote, { seriesNote = it }, label = { Text("সিরিজ নোট") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(p1, { p1 = it; validationError = null }, label = { Text("১ম পুরস্কার (৭ ডিজিট) *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(p2, { p2 = it; validationError = null }, label = { Text("২য় পুরস্কার (৭ ডিজিট) *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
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
                if (validationError != null) {
                    item {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Crimson600
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedDrawNo = PrizeMatcher.toEnglishDigits(drawNo).toLongOrNull()
                    val norm1 = PrizeMatcher.normalizeSingleBond(p1)
                    val norm2 = PrizeMatcher.normalizeSingleBond(p2)
                    when {
                        parsedDrawNo == null || parsedDrawNo < 1L -> validationError = "সঠিক ড্র নাম্বার দিন।"
                        drawDate.isBlank() -> validationError = "ড্র-এর তারিখ দিন।"
                        norm1 == null || norm2 == null -> validationError = "১ম ও ২য় পুরস্কারের সঠিক ৭ ডিজিটের নাম্বার দিন।"
                        else -> onSave(drawNo, drawDate, seriesNote, p1, p2, p3, p4, p5, published)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("admin_save_draw_button")
            ) {
                Text(if (isEditing) "আপডেট করুন" else "সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("বাতিল")
            }
        }
    )
}
