package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.auth.onGoogleSignInClicked
import com.example.data.MarketplaceListing
import com.example.data.PrizeMatcher
import com.example.data.PublicAppConfig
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

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label কপি করা হয়েছে", Toast.LENGTH_SHORT).show()
}

fun openDialer(context: Context, phone: String) {
    val clean = phone.filter { it.isDigit() || it == '+' }
    if (clean.isNotBlank()) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
        context.startActivity(intent)
    }
}

fun normalizeUpdateDownloadUrl(rawUrl: String): String {
    val clean = rawUrl.trim()
    if (!clean.startsWith("https://")) return clean

    // Convert Google Drive share links (.../file/d/<ID>/view or ?id=<ID>) to direct download URL
    val driveFileMatch = Regex("""https://drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""").find(clean)
    if (driveFileMatch != null) {
        val fileId = driveFileMatch.groupValues[1]
        return "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
    }
    if (clean.startsWith("https://drive.google.com/open?")) {
        val idParam = Uri.parse(clean).getQueryParameter("id")
        if (!idParam.isNullOrBlank()) {
            return "https://drive.usercontent.google.com/download?id=$idParam&export=download&confirm=t"
        }
    }

    // Convert GitHub blob links to raw direct links
    if (clean.startsWith("https://github.com/") && clean.contains("/blob/")) {
        return clean.replace("/blob/", "/raw/")
    }

    // Convert Dropbox ?dl=0 to ?dl=1
    if (clean.contains("dropbox.com") && clean.contains("dl=0")) {
        return clean.replace("dl=0", "dl=1")
    }

    return clean
}

fun isLikelyNonApkArchiveUrl(url: String): Boolean {
    val lower = url.trim().lowercase()
    return lower.endsWith(".zip") ||
        lower.contains(".zip?") ||
        (lower.contains("github.com") && lower.contains("/actions/runs/") && lower.contains("/artifacts/"))
}

fun openExternalHttpsUrl(context: Context, url: String): Boolean {
    val normalizedUrl = normalizeUpdateDownloadUrl(url)
    if (!normalizedUrl.startsWith("https://")) {
        Toast.makeText(context, "সঠিক আপডেট লিংক কনফিগার করা নেই।", Toast.LENGTH_SHORT).show()
        return false
    }
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalizedUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        copyToClipboard(context, "আপডেট লিংক", normalizedUrl)
        Toast.makeText(
            context,
            "ব্রাউজার পাওয়া যায়নি; আপডেট লিংক কপি করা হয়েছে।",
            Toast.LENGTH_LONG
        ).show()
        false
    } catch (_: Exception) {
        Toast.makeText(context, "আপডেট লিংক খোলা যায়নি।", Toast.LENGTH_SHORT).show()
        false
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Google দিয়ে সাইন-ইন করুন"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = {
                isLoading = true
                inlineError = null
                val credentialManager = CredentialManager.create(context)
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        isLoading = false
                        inlineError = null
                        onAuthSuccess()
                    },
                    onAuthError = { msg ->
                        isLoading = false
                        inlineError = msg
                        onAuthError(msg)
                    },
                    scope = scope,
                    onAuthCancelled = {
                        isLoading = false
                    }
                )
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("google_sign_in_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = label, style = MaterialTheme.typography.labelLarge)
            }
        }

        inlineError?.let { errorText ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun UpdateBannerCard(
    config: PublicAppConfig,
    currentVersionCode: Long,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (
        !PrizeMatcher.isNewerAppVersion(
            latestCode = config.latestVersionCode,
            latestName = config.latestVersionName,
            currentCode = currentVersionCode,
            currentName = BuildConfig.VERSION_NAME
        )
    ) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (config.forceUpdate) Crimson100 else Gold100,
        border = BorderStroke(1.dp, (if (config.forceUpdate) Crimson600 else Gold600).copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (config.forceUpdate) Crimson600 else Gold600,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = "আপডেট পাওয়া গেছে",
                    tint = Color.White,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (config.forceUpdate) {
                        "জরুরি আপডেট: v${config.latestVersionName}"
                    } else {
                        "নতুন ভার্সন v${config.latestVersionName} এসেছে!"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (config.forceUpdate) Crimson600 else Gold700
                )
                Text(
                    text = config.updateNotes.ifBlank {
                        "বর্তমান v${BuildConfig.VERSION_NAME} থেকে নতুন ভার্সনে আপডেট ও ইনস্টল করুন।"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF451A03),
                    maxLines = 2
                )
            }
            FilledTonalButton(
                onClick = onOpenUpdateDialog,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("update_app_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (config.forceUpdate) Crimson600 else Gold600,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("আপডেট")
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    config: PublicAppConfig,
    onDismiss: () -> Unit,
    onLaunchFailed: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val hasValidUrl = config.updateUrl.trim().startsWith("https://")
    val isNewerAvailable = PrizeMatcher.isNewerAppVersion(
        latestCode = config.latestVersionCode,
        latestName = config.latestVersionName,
        currentCode = BuildConfig.VERSION_CODE.toLong(),
        currentName = BuildConfig.VERSION_NAME
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (config.forceUpdate) Crimson100 else Gold100,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = if (config.forceUpdate) Crimson600 else Gold700,
                    modifier = Modifier.padding(12.dp)
                )
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (config.forceUpdate && isNewerAvailable) {
                    StatusPill(
                        text = "জরুরি অ্যাপ আপডেট",
                        containerColor = Crimson100,
                        contentColor = Crimson600
                    )
                }
                Text(
                    text = if (isNewerAvailable) {
                        "নতুন ভার্সন v${config.latestVersionName} প্রস্তুত!"
                    } else {
                        "অ্যাপ আপডেট ও ইনস্টলেশন"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Gold50,
                    border = BorderStroke(1.dp, Gold600.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "বর্তমান ভার্সন",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "v${BuildConfig.VERSION_NAME} (কোড ${PrizeMatcher.toBengaliDigits(BuildConfig.VERSION_CODE.toString())})",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "লেটেস্ট ভার্সন",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold700
                            )
                            Text(
                                "v${config.latestVersionName} (কোড ${PrizeMatcher.toBengaliDigits(config.latestVersionCode.toString())})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Emerald900
                            )
                        }
                    }
                }

                Text(
                    text = config.updateNotes.ifBlank {
                        "উন্নত পারফরম্যান্স, সর্বশেষ ফিচার ও বাগ ফিক্স পেতে নতুন ভার্সনটি ইনস্টল করুন।"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )

                val isZipOrArtifact = isLikelyNonApkArchiveUrl(config.updateUrl)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isZipOrArtifact) Crimson100 else Emerald50,
                    border = BorderStroke(1.dp, (if (isZipOrArtifact) Crimson600 else Emerald800).copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = if (isZipOrArtifact) Crimson600 else Emerald800,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                !hasValidUrl -> "এডমিন এখনো ডাউনলোড লিংক যুক্ত করেননি। কিছুক্ষণ পর আবার চেক করুন।"
                                isZipOrArtifact -> "এই লিংকটি একটি ZIP আর্কাইভ হতে পারে। ডাউনলোডের পর ফাইল ম্যানেজার থেকে .zip ফাইলটি Extract/Unzip করে ভেতরের .apk ফাইলটি ইনস্টল করুন (সরাসরি ZIP ইনস্টল করলে Parsing error দেখায়)।"
                                else -> "নিচের বাটনে ট্যাপ করলে ব্রাউজার থেকে সরাসরি .apk ফাইল ডাউনলোড হবে। ডাউনলোড শেষে ফাইলটিতে ট্যাপ করে Install করুন (প্রয়োজনে ব্রাউজারের Install unknown apps চালু করুন)।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isZipOrArtifact) Crimson600 else Emerald900
                        )
                    }
                }

                if (hasValidUrl) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(
                                context,
                                "আপডেট লিংক",
                                normalizeUpdateDownloadUrl(config.updateUrl)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("copy_update_url_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ডাউনলোড লিংক কপি করুন")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (hasValidUrl) {
                        val launched = openExternalHttpsUrl(context, config.updateUrl)
                        if (!launched) {
                            onLaunchFailed("লিংক খোলা যায়নি, লিংকটি কপি করে ব্রাউজারে পেস্ট করুন।")
                        } else {
                            onDismiss()
                        }
                    } else {
                        onLaunchFailed("আপডেট ডাউনলোড লিংক এখনো সেট করা হয়নি।")
                        onDismiss()
                    }
                },
                enabled = hasValidUrl,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("download_install_update_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ডাউনলোড ও ইনস্টল করুন")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("dismiss_update_dialog_button")
            ) {
                Text(if (config.forceUpdate) "পরে দেখুন" else "বন্ধ করুন")
            }
        }
    )
}

@Composable
fun SellerContactDialog(
    listing: MarketplaceListing,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Emerald100,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = Emerald900,
                    modifier = Modifier.padding(10.dp)
                )
            }
        },
        title = {
            Text(
                text = "স্বত্বাধিকারীর তথ্য",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "বিজয়ী বন্ড নাম্বার",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = listing.bondNumber,
                            style = BondNumberStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "বিক্রয়মূল্য: ${PrizeMatcher.formatBdt(listing.askingPrice)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Gold700
                        )
                    }
                }
                Column {
                    Text(
                        text = "বিক্রেতার নাম",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = listing.sellerName,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Column {
                    Text(
                        text = "মোবাইল নাম্বার",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = listing.sellerPhone,
                        style = BondNumberStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (listing.note.isNotBlank()) {
                    Text(
                        text = "নোট: ${listing.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "মোবাইল নাম্বার", listing.sellerPhone) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_seller_phone_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("কপি")
                    }
                    Button(
                        onClick = { openDialer(context, listing.sellerPhone) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("call_seller_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("কল করুন")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("বন্ধ করুন")
            }
        }
    )
}
