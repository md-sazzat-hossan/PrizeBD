package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.PrizeDraw
import com.example.data.PrizeMatcher
import com.example.data.PublicAppConfig
import com.example.data.UiState
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.StatusPill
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
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun DrawsAndPortalScreen(
    drawsState: UiState<List<PrizeDraw>>,
    publicConfig: PublicAppConfig,
    isCheckingUpdate: Boolean,
    updateCheckStatus: String?,
    updateCheckIsError: Boolean,
    userEmail: String?,
    userName: String?,
    isAdmin: Boolean,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onSignOut: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draws = (drawsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Account & Admin Panel Gateway
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (userEmail != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Emerald100,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = Emerald900,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userName?.ifBlank { "সদস্য" } ?: "সদস্য",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("sign_out_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("লগআউট")
                            }
                        }

                        if (isAdmin) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Gold50,
                                border = BorderStroke(1.dp, Gold600.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = Gold700,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "এডমিন প্যানেল",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Gold700
                                        )
                                        Text(
                                            text = "ড্র, পেইড রিকোয়েস্ট, গুগল শিট ও অটো-আপডেট নিয়ন্ত্রণ",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF78350F)
                                        )
                                    }
                                    Button(
                                        onClick = onOpenAdminPanel,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("open_admin_panel_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Gold600,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("খুলুন")
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "অ্যাকাউন্ট",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "আপনার বন্ড সংরক্ষণ করতে বা এডমিন প্যানেল খুলতে Google দিয়ে সাইন-ইন করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GoogleSignInButton(
                            onAuthSuccess = onAuthSuccess,
                            onAuthError = onAuthError,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Visitor-accessible Latest Version App Update & Installation Card
        item {
            val currentCode = BuildConfig.VERSION_CODE.toLong()
            val hasUpdate = PrizeMatcher.isNewerAppVersion(
                latestCode = publicConfig.latestVersionCode,
                latestName = publicConfig.latestVersionName,
                currentCode = currentCode,
                currentName = BuildConfig.VERSION_NAME
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_update_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (hasUpdate) Gold50 else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    width = if (hasUpdate) 1.5.dp else 1.dp,
                    color = if (hasUpdate) Gold600.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (hasUpdate) Gold600 else Emerald100,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = "অ্যাপ আপডেট",
                                    tint = if (hasUpdate) Color.White else Emerald900,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "অ্যাপ আপডেট (Latest Version)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "বর্তমান ভার্সন: v${BuildConfig.VERSION_NAME} (কোড ${PrizeMatcher.toBengaliDigits(BuildConfig.DISPLAY_VERSION_CODE.toString())})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            text = when {
                                hasUpdate && publicConfig.forceUpdate -> "জরুরি আপডেট"
                                hasUpdate -> "নতুন আপডেট"
                                else -> "আপ-টু-ডেট"
                            },
                            containerColor = when {
                                hasUpdate && publicConfig.forceUpdate -> Crimson100
                                hasUpdate -> Gold100
                                else -> Emerald100
                            },
                            contentColor = when {
                                hasUpdate && publicConfig.forceUpdate -> Crimson600
                                hasUpdate -> Gold700
                                else -> Emerald900
                            }
                        )
                    }

                    if (hasUpdate) {
                        Text(
                            text = "নতুন ভার্সন v${publicConfig.latestVersionName} (কোড ${PrizeMatcher.toBengaliDigits(publicConfig.latestVersionCode.toString())}) পাওয়া গেছে। ${publicConfig.updateNotes}".trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF451A03)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenUpdateDialog,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("portal_install_update_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (publicConfig.forceUpdate) Crimson600 else Gold600,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ডাউনলোড ও ইনস্টল")
                            }
                            OutlinedButton(
                                onClick = onCheckForUpdate,
                                enabled = !isCheckingUpdate,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("check_app_update_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (isCheckingUpdate) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "পুনরায় চেক করুন", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "আপনি এখন অ্যাপের লেটেস্ট ভার্সন ব্যবহার করছেন। নতুন রিলিজ এসেছে কিনা সরাসরি সার্ভার থেকে চেক করতে নিচের বাটনে ট্যাপ করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onCheckForUpdate,
                            enabled = !isCheckingUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("check_app_update_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("আপডেট চেক করা হচ্ছে...")
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("লেটেস্ট ভার্সন চেক করুন")
                            }
                        }
                    }

                    if (!updateCheckStatus.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (updateCheckIsError) Crimson100 else Emerald50,
                            border = BorderStroke(
                                1.dp,
                                (if (updateCheckIsError) Crimson600 else Emerald800).copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_check_status_banner")
                        ) {
                            Text(
                                text = updateCheckStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (updateCheckIsError) Crimson600 else Emerald900,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Draw Results Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = Emerald800)
                Text(
                    text = "প্রকাশিত ড্র ফলাফল (${PrizeMatcher.toBengaliDigits(draws.size.toString())})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        if (draws.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "এখনো কোনো ড্র ফলাফল প্রকাশিত হয়নি।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(draws, key = { it.id }) { draw ->
                ExpandableDrawCard(draw = draw, initiallyExpanded = draw == draws.first())
            }
        }

        // Official Claim Info & Disclaimer
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Emerald50,
                border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = Emerald800, modifier = Modifier.size(20.dp))
                        Text("পুরস্কার দাবির নিয়ম ও তথ্য", style = MaterialTheme.typography.titleSmall, color = Emerald900)
                    }
                    Text(
                        text = "• ড্র-এর তারিখ থেকে ২ বছরের মধ্যে বাংলাদেশ ব্যাংক বা তফসিলি ব্যাংকে মূল বন্ড জমা দিয়ে পুরস্কার দাবি করতে হয়।\n• সরকারি নিয়ম অনুযায়ী পুরস্কারের টাকার উপর প্রযোজ্য আয়কর কর্তন করা হয়।\n• অ্যাপ ভার্সন: v${BuildConfig.VERSION_NAME} (কোড ${PrizeMatcher.toBengaliDigits(BuildConfig.DISPLAY_VERSION_CODE.toString())})",
                        style = MaterialTheme.typography.bodySmall,
                        color = Emerald900
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandableDrawCard(draw: PrizeDraw, initiallyExpanded: Boolean) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Card(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${PrizeMatcher.toBengaliDigits(draw.drawNumber.toString())} তম প্রাইজবন্ড ড্র",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = draw.drawDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = "১ম: ${draw.firstPrize}",
                        containerColor = Gold100,
                        contentColor = Gold700
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "সংকুচিত করুন" else "বিস্তারিত দেখুন"
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (draw.seriesNote.isNotBlank()) {
                        Text(draw.seriesNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PrizeTierBlock("১ম পুরস্কার (${PrizeMatcher.formatBdt(draw.firstAmount)})", listOf(draw.firstPrize), Gold100, Gold700)
                    PrizeTierBlock("২য় পুরস্কার (${PrizeMatcher.formatBdt(draw.secondAmount)})", listOf(draw.secondPrize), Emerald100, Emerald900)
                    if (draw.thirdPrizes.isNotEmpty()) {
                        PrizeTierBlock("৩য় পুরস্কার (${PrizeMatcher.formatBdt(draw.thirdAmount)})", draw.thirdPrizes, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)
                    }
                    if (draw.fourthPrizes.isNotEmpty()) {
                        PrizeTierBlock("৪র্থ পুরস্কার (${PrizeMatcher.formatBdt(draw.fourthAmount)})", draw.fourthPrizes, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)
                    }
                    if (draw.fifthPrizes.isNotEmpty()) {
                        PrizeTierBlock(
                            "৫ম পুরস্কার (${PrizeMatcher.formatBdt(draw.fifthAmount)}) • ${PrizeMatcher.toBengaliDigits(draw.fifthPrizes.size.toString())} টি",
                            draw.fifthPrizes,
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrizeTierBlock(
    title: String,
    numbers: List<String>,
    chipColor: Color,
    textColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = textColor)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            numbers.forEach { num ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = chipColor
                ) {
                    Text(
                        text = num,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
