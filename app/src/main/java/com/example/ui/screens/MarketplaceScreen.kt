package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ListingStatus
import com.example.data.MarketplaceListing
import com.example.data.PrizeMatcher
import com.example.data.UiState
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.SellerContactDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.BondNumberStyle
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold50
import com.example.ui.theme.Gold600
import com.example.ui.theme.Gold700

@Composable
fun MarketplaceAuthGateScreen(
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
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Gold100,
            modifier = Modifier.size(96.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = "বিজয়ী প্রাইজবন্ড কেনাবেচা",
                    tint = Gold700,
                    modifier = Modifier.size(50.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "বিজয়ী প্রাইজবন্ড কেনাবেচা",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "বিজয়ী প্রাইজবন্ডের বিজ্ঞাপন দেখতে, বিক্রি করতে অথবা স্বত্বাধিকারীর সাথে যোগাযোগ করতে Google সাইন-ইন করুন।",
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
                .testTag("marketplace_google_sign_in_button")
        )
    }
}

@Composable
fun MarketplaceScreen(
    listingsState: UiState<List<MarketplaceListing>>,
    myListings: List<MarketplaceListing>,
    currentUserId: String?,
    defaultSellerName: String,
    defaultSellerPhone: String,
    onCreateListing: (String, Long, String, Long, Long, String, String, String, () -> Unit) -> Unit,
    onMarkSold: (String) -> Unit,
    onDeleteListing: (String) -> Unit,
    onRequireSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMineOnly by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedListingForContact by remember { mutableStateOf<MarketplaceListing?>(null) }

    val activeListings = (listingsState as? UiState.Success)?.data.orEmpty()
    val shownListings = if (showMineOnly && currentUserId != null) myListings else activeListings

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Gold100,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = Gold700,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "বিজয়ী প্রাইজবন্ড কেনাবেচা",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = "সরাসরি বিজয়ী স্বত্বাধিকারীর সাথে যোগাযোগ করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showMineOnly,
                            onClick = { showMineOnly = false },
                            label = { Text("সকল বিজ্ঞাপন (${PrizeMatcher.toBengaliDigits(activeListings.size.toString())})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald100,
                                selectedLabelColor = Emerald900
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                        if (currentUserId != null) {
                            FilterChip(
                                selected = showMineOnly,
                                onClick = { showMineOnly = true },
                                label = { Text("আমার বিজ্ঞাপন (${PrizeMatcher.toBengaliDigits(myListings.size.toString())})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Gold100,
                                    selectedLabelColor = Gold700
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            }

            if (shownListings.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (showMineOnly) "আপনার কোনো বিজ্ঞাপন নেই" else "বর্তমানে কোনো বিক্রয় বিজ্ঞাপন নেই",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "আপনার কাছে বিজয়ী প্রাইজবন্ড থাকলে নিচের বাটনে ক্লিক করে বিক্রির তথ্য শেয়ার করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(shownListings, key = { it.id }) { listing ->
                    MarketplaceBondCard(
                        listing = listing,
                        isOwner = currentUserId != null && listing.sellerUid == currentUserId,
                        onContactClick = { selectedListingForContact = listing },
                        onMarkSold = { onMarkSold(listing.id) },
                        onDelete = { onDeleteListing(listing.id) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                if (currentUserId == null) {
                    onRequireSignIn()
                } else {
                    showCreateDialog = true
                }
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("বন্ড বিক্রি করুন") },
            containerColor = Emerald800,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_sell_bond")
        )
    }

    selectedListingForContact?.let { listing ->
        SellerContactDialog(
            listing = listing,
            onDismiss = { selectedListingForContact = null }
        )
    }

    if (showCreateDialog) {
        CreateListingDialog(
            defaultName = defaultSellerName,
            defaultPhone = defaultSellerPhone,
            onDismiss = { showCreateDialog = false },
            onSubmit = { bondNo, drawNo, rank, prizeAmt, asking, name, phone, note ->
                onCreateListing(bondNo, drawNo, rank, prizeAmt, asking, name, phone, note) {
                    showCreateDialog = false
                }
            }
        )
    }
}

@Composable
private fun MarketplaceBondCard(
    listing: MarketplaceListing,
    isOwner: Boolean,
    onContactClick: () -> Unit,
    onMarkSold: () -> Unit,
    onDelete: () -> Unit
) {
    val isSold = listing.status == ListingStatus.SOLD.name
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("marketplace_card_${listing.bondNumber}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSold) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            if (isSold) MaterialTheme.colorScheme.outlineVariant else Gold600.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Gold50,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = Gold600,
                            modifier = Modifier.padding(7.dp)
                        )
                    }
                    Column {
                        Text(
                            text = listing.bondNumber,
                            style = BondNumberStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${PrizeMatcher.toBengaliDigits(listing.drawNumber.toString())} তম ড্র • ${listing.prizeRank}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold700
                        )
                    }
                }
                StatusPill(
                    text = if (isSold) "বিক্রিত" else "বিক্রয়ের জন্য",
                    containerColor = if (isSold) MaterialTheme.colorScheme.outlineVariant else Emerald100,
                    contentColor = if (isSold) MaterialTheme.colorScheme.onSurfaceVariant else Emerald900
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "পুরস্কারের মান",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PrizeMatcher.formatBdt(listing.prizeAmount),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "বিক্রয়মূল্য",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PrizeMatcher.formatBdt(listing.askingPrice),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Emerald800
                    )
                }
            }

            if (listing.note.isNotBlank()) {
                Text(
                    text = listing.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onContactClick,
                    enabled = !isSold,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("contact_owner_button_${listing.bondNumber}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Emerald800,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.ContactPhone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("যোগাযোগ করুন")
                }

                if (isOwner) {
                    if (!isSold) {
                        OutlinedButton(
                            onClick = onMarkSold,
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "বিক্রিত", modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "বিজ্ঞাপন মুছুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateListingDialog(
    defaultName: String,
    defaultPhone: String,
    onDismiss: () -> Unit,
    onSubmit: (String, Long, String, Long, Long, String, String, String) -> Unit
) {
    var bondNo by remember { mutableStateOf("") }
    var drawNo by remember { mutableStateOf("118") }
    var rank by remember { mutableStateOf("৫ম পুরস্কার") }
    var prizeAmt by remember { mutableStateOf("10000") }
    var askingPrice by remember { mutableStateOf("") }
    var sellerName by remember { mutableStateOf(defaultName) }
    var sellerPhone by remember { mutableStateOf(defaultPhone) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("বিজয়ী বন্ড বিক্রির তথ্য") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = bondNo,
                        onValueChange = { bondNo = it },
                        label = { Text("বিজয়ী বন্ড নাম্বার (৭ ডিজিট) *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("listing_bond_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = drawNo,
                            onValueChange = { drawNo = it },
                            label = { Text("ড্র নাম্বার") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rank,
                            onValueChange = { rank = it },
                            label = { Text("পুরস্কারের ধাপ") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = prizeAmt,
                            onValueChange = { prizeAmt = it },
                            label = { Text("পুরস্কারের টাকা") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = askingPrice,
                            onValueChange = { askingPrice = it },
                            label = { Text("বিক্রয়মূল্য (৳) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("listing_price_input")
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = sellerName,
                        onValueChange = { sellerName = it },
                        label = { Text("বিক্রেতার নাম *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("listing_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = sellerPhone,
                        onValueChange = { sellerPhone = it },
                        label = { Text("মোবাইল নাম্বার *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("listing_phone_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("হ্যান্ডওভার স্থান / নোট (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val d = PrizeMatcher.toEnglishDigits(drawNo).toLongOrNull() ?: 1L
                    val p = PrizeMatcher.toEnglishDigits(prizeAmt).toLongOrNull() ?: 0L
                    val a = PrizeMatcher.toEnglishDigits(askingPrice).toLongOrNull() ?: 0L
                    onSubmit(bondNo, d, rank, p, a, sellerName, sellerPhone, note)
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("submit_listing_button")
            ) {
                Text("প্রকাশ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("বাতিল")
            }
        }
    )
}
