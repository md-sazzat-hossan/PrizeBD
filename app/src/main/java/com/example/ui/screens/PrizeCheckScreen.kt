package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.PrizeDraw
import com.example.data.PrizeMatch
import com.example.data.PrizeMatcher
import com.example.data.PublicAppConfig
import com.example.data.UiState
import com.example.ui.PrizeCheckResult
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.StatusPill
import com.example.ui.components.UpdateBannerCard
import com.example.ui.theme.BondNumberLargeStyle
import com.example.ui.theme.BondNumberStyle
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold200
import com.example.ui.theme.Gold50
import com.example.ui.theme.Gold500
import com.example.ui.theme.Gold600
import com.example.ui.theme.Gold700

@Composable
fun PrizeCheckScreen(
    searchInput: String,
    selectedDrawFilter: Long?,
    drawsState: UiState<List<PrizeDraw>>,
    checkResult: PrizeCheckResult?,
    publicConfig: PublicAppConfig,
    isSignedIn: Boolean,
    userDisplayName: String?,
    onSearchInputChange: (String) -> Unit,
    onSelectDrawFilter: (Long?) -> Unit,
    onCheckClick: () -> Unit,
    onClearResult: () -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onOpenVault: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draws = (drawsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Auto-Update Banner (remote Firestore version check)
        if (
            PrizeMatcher.isNewerAppVersion(
                latestCode = publicConfig.latestVersionCode,
                latestName = publicConfig.latestVersionName,
                currentCode = BuildConfig.VERSION_CODE.toLong(),
                currentName = BuildConfig.VERSION_NAME
            )
        ) {
            item {
                UpdateBannerCard(
                    config = publicConfig,
                    currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
                    onOpenUpdateDialog = onOpenUpdateDialog
                )
            }
        }

        // Sovereign Emerald Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .height(176.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner),
                    contentDescription = "সরকারি প্রাইজবন্ড ব্যানার",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Emerald900.copy(alpha = 0.88f),
                                    Emerald900.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (isSignedIn) "সদস্য: ${userDisplayName?.substringBefore(" ") ?: "স্বাগতম"}" else "অতিথি মোড • ফ্রি চেক",
                            containerColor = Color.White.copy(alpha = 0.2f),
                            contentColor = Gold200
                        )
                        if (draws.isNotEmpty()) {
                            StatusPill(
                                text = "সর্বশেষ ড্র: ${PrizeMatcher.toBengaliDigits(draws.first().drawNumber.toString())}",
                                containerColor = Gold500,
                                contentColor = Color(0xFF3B1A00)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "সরকারি প্রাইজবন্ড চেকার",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "লটারির ফলাফল যাচাই, বন্ড সংরক্ষণ ও স্বয়ংক্রিয় পুরস্কার অ্যালার্ট",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Announcement Banner (admin controlled)
        if (publicConfig.announcement.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Emerald50,
                    border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = "ঘোষণা",
                            tint = Emerald800,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = publicConfig.announcement,
                            style = MaterialTheme.typography.bodySmall,
                            color = Emerald900
                        )
                    }
                }
            }
        }

        // Main Prize Check Search Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Emerald100,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Emerald800,
                                modifier = Modifier.padding(7.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "দ্রুত পুরস্কার যাচাই (Prize Check)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "এক বা একাধিক নাম্বার কমা/স্পেস দিয়ে অথবা রেঞ্জ লিখুন (যেমন: 0123400-0123410)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = searchInput,
                        onValueChange = onSearchInputChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prize_check_input"),
                        placeholder = {
                            Text(
                                "যেমন: 0834125, ০৫১৯২০৪",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        textStyle = BondNumberStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        trailingIcon = {
                            if (searchInput.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        onSearchInputChange("")
                                        onClearResult()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "মুছে ফেলুন"
                                    )
                                }
                            }
                        }
                    )

                    if (draws.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedDrawFilter == null,
                                    onClick = { onSelectDrawFilter(null) },
                                    label = { Text("সকল ড্র (${PrizeMatcher.toBengaliDigits(draws.size.toString())})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Emerald100,
                                        selectedLabelColor = Emerald900
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                            items(draws.take(6)) { draw ->
                                FilterChip(
                                    selected = selectedDrawFilter == draw.drawNumber,
                                    onClick = { onSelectDrawFilter(draw.drawNumber) },
                                    label = { Text("${PrizeMatcher.toBengaliDigits(draw.drawNumber.toString())} তম ড্র") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Emerald100,
                                        selectedLabelColor = Emerald900
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onCheckClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("check_prize_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "পুরস্কার চেক করুন",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (drawsState is UiState.Success && draws.isEmpty()) {
                        Text(
                            text = "এখনো কোনো ড্র ফলাফল প্রকাশ করা হয়নি। এডমিন প্যানেল থেকে ফলাফল যোগ হলেই এখানে যাচাই করতে পারবেন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = Gold700
                        )
                    }
                }
            }
        }

        // Check Result Display
        item {
            AnimatedVisibility(visible = checkResult != null) {
                checkResult?.let { res ->
                    if (res.matches.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "অভিনন্দন! ${PrizeMatcher.toBengaliDigits(res.matches.size.toString())} টি পুরস্কার মিলেছে",
                                style = MaterialTheme.typography.titleLarge,
                                color = Gold700
                            )
                            res.matches.forEach { match ->
                                WinningMatchCard(match = match)
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${PrizeMatcher.toBengaliDigits(res.checkedNumbers.size.toString())} টি নাম্বার যাচাই করা হয়েছে",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (res.drawCountSearched == 0) {
                                            "বর্তমানে কোনো প্রকাশিত ড্র ফলাফল নেই।"
                                        } else {
                                            "দুঃখিত, ${PrizeMatcher.toBengaliDigits(res.drawCountSearched.toString())} টি ড্র-এর মধ্যে কোনো পুরস্কার মেলেনি। ভবিষ্যতের ড্র-এর জন্য বন্ডগুলো ভল্টে সংরক্ষণ করুন!"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Google Sign-In Benefits Card (for Guests) or Vault Shortcut (for Signed-In)
        item {
            if (!isSignedIn) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Emerald50),
                    border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Gold600,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Google সাইন-ইন করলে অতিরিক্ত সুবিধা",
                                style = MaterialTheme.typography.titleMedium,
                                color = Emerald900
                            )
                        }
                        BenefitLine(
                            icon = Icons.Rounded.Shield,
                            text = "এক বা একাধিক প্রাইজবন্ড নিরাপদে ক্লাউডে সংরক্ষণ করুন"
                        )
                        BenefitLine(
                            icon = Icons.Rounded.NotificationsActive,
                            text = "ফ্রি মোড: পুরস্কার জিতলেই ইমেইল ও পুশ নোটিফিকেশনে তথ্য"
                        )
                        BenefitLine(
                            icon = Icons.Rounded.PhoneInTalk,
                            text = "পেইড মোড (৳${PrizeMatcher.toBengaliDigits(publicConfig.paidModeFee.toString())} / ১ বছর): SMS ও ফোন কলের মাধ্যমে সরাসরি জানানো"
                        )
                        GoogleSignInButton(
                            onAuthSuccess = onAuthSuccess,
                            onAuthError = onAuthError,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onOpenVault,
                    shape = RoundedCornerShape(18.dp),
                    color = Emerald100.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_vault_shortcut")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = Emerald800,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "আমার বন্ড ভল্ট ও অ্যালার্ট সেটিংস",
                                style = MaterialTheme.typography.titleSmall,
                                color = Emerald900
                            )
                            Text(
                                text = "নতুন বন্ড সংরক্ষণ করুন বা পেইড SMS/কল মোড চালু করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = Emerald800
                            )
                        }
                    }
                }
            }
        }

        // Prize Tier Reference Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "১০০ টাকা প্রাইজবন্ডের পুরস্কারের কাঠামো",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val tiers = listOf(
                        "১ম পুরস্কার" to 600000L,
                        "২য় পুরস্কার" to 325000L,
                        "৩য় পুরস্কার" to 100000L,
                        "৪র্থ পুরস্কার" to 50000L,
                        "৫ম পুরস্কার" to 10000L
                    )
                    items(tiers) { (label, amount) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    PrizeMatcher.formatBdt(amount),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (amount >= 300000L) Gold700 else Emerald800
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BenefitLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Emerald800,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Emerald900
        )
    }
}

@Composable
fun WinningMatchCard(match: PrizeMatch) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Gold50),
        border = BorderStroke(1.5.dp, Gold500)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Gold600,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = "বিজয়ী",
                    tint = Color.White,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = match.bondNumber,
                    style = BondNumberLargeStyle,
                    color = Color(0xFF451A03)
                )
                Text(
                    text = "${PrizeMatcher.toBengaliDigits(match.drawNumber.toString())} তম ড্র • ${match.rankLabelBn}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Gold700
                )
                Text(
                    text = "পুরস্কার: ${PrizeMatcher.formatBdt(match.prizeAmount)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Emerald900
                )
            }
            StatusPill(
                text = "বিজয়ী",
                containerColor = Gold100,
                contentColor = Gold700
            )
        }
    }
}
