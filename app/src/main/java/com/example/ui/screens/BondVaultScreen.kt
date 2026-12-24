package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlertMode
import com.example.data.PaidRequest
import com.example.data.PaymentMethod
import com.example.data.PrizeMatch
import com.example.data.PrizeMatcher
import com.example.data.PublicAppConfig
import com.example.data.RequestStatus
import com.example.data.SavedBond
import com.example.data.UiState
import com.example.data.UserNotification
import com.example.data.UserProfile
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.BondNumberStyle
import com.example.ui.theme.Crimson100
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold50
import com.example.ui.theme.Gold600
import com.example.ui.theme.Gold700

@Composable
fun VaultAuthGateScreen(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_vault),
            contentDescription = "প্রাইজবন্ড ভল্ট",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .height(190.dp)
                .clip(RoundedCornerShape(22.dp))
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "আপনার প্রাইজবন্ড ভল্ট",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Google সাইন-ইন করে আপনার ক্রয় করা বন্ড নাম্বার সংরক্ষণ করুন। লটারি মিলে গেলে ফ্রী ইমেইল/পুশ অথবা পেইড SMS ও ফোন কলের মাধ্যমে জানিয়ে দেওয়া হবে।",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 380.dp)
        )
        Spacer(modifier = Modifier.height(22.dp))
        GoogleSignInButton(
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp)
        )
    }
}

@Composable
fun BondVaultScreen(
    profile: UserProfile?,
    bondsState: UiState<List<SavedBond>>,
    matches: List<PrizeMatch>,
    notifications: List<UserNotification>,
    myPaidRequests: List<PaidRequest>,
    publicConfig: PublicAppConfig,
    isBusy: Boolean,
    onAddBonds: (String, String, String, () -> Unit) -> Unit,
    onDeleteBond: (String) -> Unit,
    onSavePhone: (String) -> Unit,
    onSubmitPaidMode: (String, PaymentMethod, String, Long, () -> Unit) -> Unit,
    onApplyReferralCode: (String, () -> Unit) -> Unit,
    onClaimReferralReward: (() -> Unit) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showPaidForm by remember { mutableStateOf(false) }
    var showReferralPanel by remember { mutableStateOf(false) }
    var phoneInput by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.BKASH) }
    var trxInput by remember { mutableStateOf("") }
    var friendCodeInput by remember { mutableStateOf("") }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val currentMode = AlertMode.fromRaw(profile?.alertMode ?: AlertMode.FREE.name)
    val isPaidActive = profile?.isPaidCurrentlyActive() == true
    val isPaidExpired = profile?.isPaidExpired() == true
    val remainingDays = profile?.remainingPaidDays() ?: 0L
    val referralCount = profile?.referralCount ?: 0L
    val referralProgress = profile?.referralProgressTowardNextReward() ?: 0L
    val canClaimReferral = profile?.canClaimReferralReward() == true
    val myReferralCode = profile?.referralCode.orEmpty()
    val referredByCode = profile?.referredByCode.orEmpty()
    val bonds = (bondsState as? UiState.Success)?.data.orEmpty()
    val winningSet = matches.map { it.bondNumber }.toSet()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Winning Matches Alert Card
            if (matches.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "অভিনন্দন! আপনার সংরক্ষিত বন্ডে পুরস্কার উঠেছে",
                            style = MaterialTheme.typography.titleMedium,
                            color = Gold700
                        )
                        matches.forEach { match ->
                            WinningMatchCard(match = match)
                        }
                    }
                }
            }

            // Alert Mode Card (FREE vs PAID 20 BDT)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (currentMode == AlertMode.PAID_ACTIVE) Gold600 else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "অ্যালার্ট মোড",
                                style = MaterialTheme.typography.titleLarge
                            )
                            StatusPill(
                                text = when {
                                    currentMode == AlertMode.FREE -> "ফ্রি মোড"
                                    currentMode == AlertMode.PAID_PENDING -> "যাচাইধীন"
                                    isPaidExpired -> "মেয়াদ শেষ"
                                    else -> "পেইড সক্রিয়"
                                },
                                containerColor = when {
                                    currentMode == AlertMode.FREE -> Emerald100
                                    currentMode == AlertMode.PAID_PENDING -> Gold100
                                    isPaidExpired -> Crimson100
                                    else -> Gold600
                                },
                                contentColor = when {
                                    currentMode == AlertMode.FREE -> Emerald900
                                    currentMode == AlertMode.PAID_PENDING -> Gold700
                                    isPaidExpired -> Crimson600
                                    else -> Color.White
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    showPaidForm = false
                                    showReferralPanel = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (!showPaidForm && !showReferralPanel && !isPaidActive) Emerald50 else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (!showPaidForm && !showReferralPanel) Emerald800 else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("free_mode_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Email, contentDescription = null, tint = Emerald800, modifier = Modifier.size(20.dp))
                                    Text("ফ্রি মোড", style = MaterialTheme.typography.titleSmall, color = Emerald900, maxLines = 1)
                                    Text("ইমেইল ও পুশ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                            }

                            Surface(
                                onClick = {
                                    showPaidForm = !showPaidForm
                                    if (showPaidForm) showReferralPanel = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isPaidExpired -> Crimson100.copy(alpha = 0.45f)
                                    showPaidForm || isPaidActive -> Gold50
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isPaidExpired -> Crimson600
                                        showPaidForm || isPaidActive -> Gold600
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paid_mode_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PhoneInTalk,
                                        contentDescription = null,
                                        tint = if (isPaidExpired) Crimson600 else Gold700,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        "পেইড মোড",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isPaidExpired) Crimson600 else Gold700,
                                        maxLines = 1
                                    )
                                    Text(
                                        "৳${PrizeMatcher.toBengaliDigits(publicConfig.paidModeFee.toString())} / ১ বছর",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    showReferralPanel = !showReferralPanel
                                    if (showReferralPanel) showPaidForm = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (showReferralPanel || canClaimReferral) Emerald100.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (showReferralPanel || canClaimReferral) Emerald800 else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("referral_mode_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CardGiftcard,
                                        contentDescription = null,
                                        tint = Emerald800,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        "রেফারেল",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Emerald900,
                                        maxLines = 1
                                    )
                                    Text(
                                        "${PrizeMatcher.toBengaliDigits(referralProgress.toString())}/১০ = ফ্রি",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showReferralPanel) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Emerald50,
                                border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "রেফারেল মোড (ফ্রি পেইড সুবিধা)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Emerald900
                                        )
                                        StatusPill(
                                            text = "${PrizeMatcher.toBengaliDigits(referralProgress.toString())} / ১০ জন",
                                            containerColor = if (canClaimReferral) Gold600 else Emerald100,
                                            contentColor = if (canClaimReferral) Color.White else Emerald900
                                        )
                                    }

                                    Text(
                                        text = "১০ জন বন্ধুকে Google সাইন-ইনসহ এই অ্যাপটি রেফারেল করলে আপনি ১ বছরের পেইড মোডের সুবিধা (SMS ও ফোন কল অ্যালার্ট) বিনামূল্যে পাবেন। মোট সফল রেফারেল: ${PrizeMatcher.toBengaliDigits(referralCount.toString())} জন।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    LinearProgressIndicator(
                                        progress = { (referralProgress.toFloat() / UserProfile.REFERRAL_TARGET_COUNT.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        color = if (canClaimReferral) Gold600 else Emerald800,
                                        trackColor = Emerald100
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.3f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "আপনার রেফারেল কোড",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = myReferralCode.ifBlank { "তৈরি হচ্ছে..." },
                                                    style = BondNumberStyle,
                                                    color = Emerald900
                                                )
                                            }
                                            Row {
                                                IconButton(
                                                    onClick = {
                                                        if (myReferralCode.isNotBlank()) {
                                                            copyToClipboard(context, "রেফারেল কোড", myReferralCode)
                                                        }
                                                    },
                                                    enabled = myReferralCode.isNotBlank(),
                                                    modifier = Modifier.testTag("copy_referral_code_button")
                                                ) {
                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "রেফারেল কোড কপি করুন", tint = Emerald800)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (myReferralCode.isNotBlank()) {
                                                            val shareText = "PrizeBD অ্যাপে প্রাইজবন্ড চেক ও অটো-অ্যালার্ট পেতে Google সাইন-ইন করে আমার রেফারেল কোড ব্যবহার করুন: $myReferralCode"
                                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "text/plain"
                                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                                            }
                                                            context.startActivity(Intent.createChooser(shareIntent, "রেফারেল কোড শেয়ার করুন"))
                                                        }
                                                    },
                                                    enabled = myReferralCode.isNotBlank(),
                                                    modifier = Modifier.testTag("share_referral_code_button")
                                                ) {
                                                    Icon(Icons.Rounded.Share, contentDescription = "রেফারেল কোড শেয়ার করুন", tint = Emerald800)
                                                }
                                            }
                                        }
                                    }

                                    if (canClaimReferral) {
                                        Button(
                                            onClick = {
                                                onClaimReferralReward {
                                                    showReferralPanel = false
                                                }
                                            },
                                            enabled = !isBusy && !isPaidActive,
                                            colors = ButtonDefaults.buttonColors(containerColor = Gold600, contentColor = Color.White),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("claim_referral_reward_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                if (isPaidActive) {
                                                    "বর্তমান মেয়াদ শেষে চালু করতে পারবেন"
                                                } else {
                                                    "পেইড মোড (১ বছর) সক্রিয় করুন"
                                                }
                                            )
                                        }
                                    }

                                    if (referredByCode.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Emerald100,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Emerald800, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "রেফারেল কোড যুক্ত হয়েছে: $referredByCode",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Emerald900
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = friendCodeInput,
                                                onValueChange = { friendCodeInput = it.uppercase() },
                                                label = { Text("বন্ধুর রেফারেল কোড") },
                                                placeholder = { Text("যেমন: PB8K3M2Q") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("friend_referral_input"),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            Button(
                                                onClick = {
                                                    onApplyReferralCode(friendCodeInput) {
                                                        friendCodeInput = ""
                                                    }
                                                },
                                                enabled = !isBusy && friendCodeInput.trim().length >= 4,
                                                modifier = Modifier
                                                    .height(52.dp)
                                                    .testTag("apply_referral_code_button"),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("প্রয়োগ")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (currentMode == AlertMode.PAID_ACTIVE) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isPaidExpired) Crimson100.copy(alpha = 0.5f) else Gold50,
                                border = BorderStroke(
                                    1.dp,
                                    if (isPaidExpired) Crimson600.copy(alpha = 0.6f) else Gold600.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isPaidExpired) {
                                            "১ বছরের পেইড মোড মেয়াদ শেষ হয়েছে"
                                        } else {
                                            "পেইড মোড সক্রিয় রয়েছে (১ বছর মেয়াদ)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isPaidExpired) Crimson600 else Gold700
                                    )
                                    Text(
                                        text = if (isPaidExpired) {
                                            "মেয়াদ শেষের তারিখ: ${PrizeMatcher.formatExpiryDateBn(profile?.paidExpiresAt)}। SMS ও ফোন কল অ্যালার্ট পুনরায় চালু করতে ৳${PrizeMatcher.toBengaliDigits(publicConfig.paidModeFee.toString())} পেমেন্ট করে রিনিউ করুন।"
                                        } else if (profile?.paidExpiresAt != null) {
                                            "মেয়াদ শেষ: ${PrizeMatcher.formatExpiryDateBn(profile.paidExpiresAt)} (${PrizeMatcher.toBengaliDigits(remainingDays.toString())} দিন বাকি)"
                                        } else {
                                            "SMS ও ফোন কল অ্যালার্ট ১ বছরের জন্য সক্রিয় রয়েছে।"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isPaidExpired) {
                                        Button(
                                            onClick = { showPaidForm = !showPaidForm },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("renew_paid_mode_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                if (showPaidForm) {
                                                    "ফর্ম লুকান"
                                                } else {
                                                    "৳${PrizeMatcher.toBengaliDigits(publicConfig.paidModeFee.toString())} দিয়ে ১ বছর রিনিউ করুন"
                                                }
                                            )
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { showPaidForm = !showPaidForm },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("extend_paid_mode_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                if (showPaidForm) {
                                                    "ফর্ম লুকান"
                                                } else {
                                                    "মেয়াদ আরও ১ বছর বাড়ান (৳${PrizeMatcher.toBengaliDigits(publicConfig.paidModeFee.toString())})"
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Mobile phone save row (even in free mode for sheet sync / convenience)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("মোবাইল নাম্বার (SMS/কল)") },
                                placeholder = { Text("01XXXXXXXXX") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vault_phone_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedButton(
                                onClick = { onSavePhone(phoneInput) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("save_phone_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("সেভ")
                            }
                        }

                        // Paid Mode Form (bKash / Rocket 20 BDT advance for 1 year or renewal)
                        AnimatedVisibility(visible = showPaidForm) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Gold50,
                                border = BorderStroke(1.dp, Gold600.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (currentMode == AlertMode.PAID_ACTIVE) {
                                            "পেইড মোড আরও ১ বছর রিনিউ করতে ৳${PrizeMatcher.toBengaliDigits(publicConfig.paidModeFee.toString())} অগ্রিম পাঠান:"
                                        } else {
                                            "১ বছরের জন্য SMS ও ফোন কল অ্যালার্ট চালু করতে ৳${PrizeMatcher.toBengaliDigits(publicConfig.paidModeFee.toString())} অগ্রিম পাঠান:"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFF451A03)
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = selectedMethod == PaymentMethod.BKASH,
                                            onClick = { selectedMethod = PaymentMethod.BKASH },
                                            label = { Text("বিকাশ (Personal)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Crimson100,
                                                selectedLabelColor = Crimson600
                                            ),
                                            modifier = Modifier.height(48.dp)
                                        )
                                        FilterChip(
                                            selected = selectedMethod == PaymentMethod.ROCKET,
                                            onClick = { selectedMethod = PaymentMethod.ROCKET },
                                            label = { Text("রকেট (Personal)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Gold100,
                                                selectedLabelColor = Gold700
                                            ),
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }

                                    val targetNumber = if (selectedMethod == PaymentMethod.BKASH) {
                                        publicConfig.bkashNumber
                                    } else {
                                        publicConfig.rocketNumber
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Gold600.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = if (selectedMethod == PaymentMethod.BKASH) "বিকাশ পার্সোনাল নাম্বার" else "রকেট পার্সোনাল নাম্বার",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(targetNumber, style = BondNumberStyle, color = Emerald900)
                                            }
                                            IconButton(
                                                onClick = { copyToClipboard(context, selectedMethod.labelBn, targetNumber) }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "নাম্বার কপি করুন")
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = trxInput,
                                        onValueChange = { trxInput = it },
                                        label = { Text("ট্রানজেকশন আইডি (TrxID)") },
                                        placeholder = { Text("যেমন: BGH8K2L901") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("paid_trx_input"),
                                        shape = RoundedCornerShape(12.dp)
                                    )

                                    Button(
                                        onClick = {
                                            onSubmitPaidMode(
                                                phoneInput,
                                                selectedMethod,
                                                trxInput,
                                                publicConfig.paidModeFee
                                            ) {
                                                trxInput = ""
                                                showPaidForm = false
                                            }
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("submit_paid_mode_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            if (currentMode == AlertMode.PAID_ACTIVE) {
                                                "১ বছর রিনিউ অনুরোধ জমা দিন"
                                            } else {
                                                "পেইড মোড অনুরোধ জমা দিন"
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (myPaidRequests.isNotEmpty()) {
                            val latest = myPaidRequests.first()
                            val status = RequestStatus.fromRaw(latest.status)
                            Text(
                                text = "সর্বশেষ পেমেন্ট অনুরোধ (${latest.trxId}): ${status.labelBn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = when (status) {
                                    RequestStatus.APPROVED -> Emerald800
                                    RequestStatus.PENDING -> Gold700
                                    RequestStatus.REJECTED -> Crimson600
                                }
                            )
                        }
                    }
                }
            }

            // Saved Bonds Section Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Savings, contentDescription = null, tint = Emerald800)
                        Text(
                            text = "সংরক্ষিত প্রাইজবন্ড (${PrizeMatcher.toBengaliDigits(bonds.size.toString())})",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    TextButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_bond_text_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("যুক্ত করুন")
                    }
                }
            }

            if (bonds.isEmpty() && bondsState is UiState.Success) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "এখনো কোনো বন্ড সংরক্ষণ করা হয়নি",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "নিচের + বাটনে ট্যাপ করে এক বা একাধিক প্রাইজবন্ড নাম্বার যোগ করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(bonds, key = { it.id }) { bond ->
                    val isWinner = bond.bondNumber in winningSet
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isWinner) Gold50 else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isWinner) Gold600 else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = bond.bondNumber,
                                        style = BondNumberStyle,
                                        color = if (isWinner) Gold700 else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (bond.series.isNotBlank()) {
                                        StatusPill(
                                            text = bond.series,
                                            containerColor = Emerald100,
                                            contentColor = Emerald900
                                        )
                                    }
                                    if (isWinner) {
                                        StatusPill(
                                            text = "বিজয়ী!",
                                            containerColor = Gold600,
                                            contentColor = Color.White
                                        )
                                    }
                                }
                                if (bond.note.isNotBlank()) {
                                    Text(
                                        text = bond.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteBond(bond.id) },
                                modifier = Modifier.testTag("delete_bond_${bond.bondNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "বন্ড মুছুন",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Alert Notification History
            if (notifications.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Gold700)
                        Text(
                            text = "নোটিফিকেশন ইতিহাস",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                items(notifications.take(10), key = { it.id }) { notif ->
                    Surface(
                        onClick = { if (!notif.readFlag) onMarkNotificationRead(notif.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (!notif.readFlag) Emerald50 else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (notif.category == "WIN") Icons.Rounded.Verified else Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = if (notif.category == "WIN") Gold600 else Emerald800,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (!notif.readFlag) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_bond")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "প্রাইজবন্ড যোগ করুন")
        }
    }

    if (showAddDialog) {
        AddBondDialog(
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { raw, series, note ->
                onAddBonds(raw, series, note) {
                    showAddDialog = false
                }
            }
        )
    }
}

@Composable
private fun AddBondDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var numbersInput by remember { mutableStateOf("") }
    var seriesInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন প্রাইজবন্ড সংরক্ষণ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "এক বা একাধিক ৭ ডিজিটের নাম্বার কমা/স্পেস দিয়ে অথবা রেঞ্জ (0123400-0123405) আকারে লিখুন:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = numbersInput,
                    onValueChange = { numbersInput = it },
                    label = { Text("বন্ড নাম্বার *") },
                    placeholder = { Text("0834125, 0519204") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_bond_numbers_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = seriesInput,
                    onValueChange = { seriesInput = it },
                    label = { Text("সিরিজ (ঐচ্ছিক)") },
                    placeholder = { Text("যেমন: কখ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("নোট (ঐচ্ছিক)") },
                    placeholder = { Text("যেমন: ২০২৫ সালে কেনা") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(numbersInput, seriesInput, noteInput) },
                enabled = !isBusy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("dialog_save_bond_button")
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
