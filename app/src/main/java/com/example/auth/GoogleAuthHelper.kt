package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun isPlaceholderClientId(clientId: String): Boolean =
    clientId.isBlank() ||
        clientId.contains("ciplaceholder", ignoreCase = true) ||
        clientId.startsWith("000000000000")

@Suppress("DEPRECATION")
fun getAppSigningSha1(context: Context): String {
    return try {
        val pm = context.packageManager
        val pkg = context.packageName
        val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val certs = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo?.signingCertificateHistory
            }
            certs?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return "unknown"
        val digest = MessageDigest.getInstance("SHA-1").digest(sigBytes)
        digest.joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
        "unknown"
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    if (isPlaceholderClientId(clientId)) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("গুগল সাইন-ইন চালু করা যায়নি (Activity context পাওয়া যায়নি)")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("গুগল সাইন-ইন কনফিগারেশন পাওয়া যায়নি (default_web_client_id)")
        return
    }
    if (isPlaceholderClientId(clientId)) {
        onAuthError("APK-তে আসল google-services.json নেই। GitHub Secret-এ GOOGLE_SERVICES_JSON যোগ করে পুনরায় বিল্ড করুন।")
        return
    }

    val sha1 = getAppSigningSha1(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val result = try {
                credentialManager.getCredential(activity, primaryRequest)
            } catch (primaryErr: GetCredentialException) {
                if (primaryErr is NoCredentialException || primaryErr is GetCredentialUnsupportedException) {
                    Log.w("Auth", "Primary GetSignInWithGoogleOption failed (${primaryErr.type}), trying GetGoogleIdOption", primaryErr)
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest)
                } else {
                    throw primaryErr
                }
            }

            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("অপ্রত্যাশিত ক্রেডেনশিয়াল পাওয়া গেছে। আবার চেষ্টা করুন।")
            }
        } catch (e: GetCredentialCancellationException) {
            val detail = e.errorMessage?.toString().orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: $detail | ${e.message} | SHA1=$sha1", e)
            onAuthCancelled()
            onAuthError(
                if (detail.isNotBlank()) {
                    "Google Sign-In বাতিল হয়েছে ($detail)। APK SHA-1: $sha1"
                } else {
                    "Google Sign-In সম্পন্ন হয়নি (বাতিল/Play Services ত্রুটি)। APK SHA-1: $sha1"
                }
            )
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google account/credential available: ${e.message} | SHA1=$sha1", e)
            onAuthError("ডিভাইসে কোনো Google অ্যাকাউন্ট পাওয়া যায়নি। ফোনের Settings থেকে Google অ্যাকাউন্ট লগইন করে আবার চেষ্টা করুন। (SHA-1: $sha1)")
        } catch (e: GetCredentialUnsupportedException) {
            Log.e("Auth", "Credential Manager unsupported", e)
            onAuthError("এই ডিভাইসে Google Play Services / Credential Manager সাপোর্ট নেই বা আপডেট প্রয়োজন।")
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e("Auth", "Credential provider config error", e)
            onAuthError("Google Play Services সঠিকভাবে কনফিগার করা নেই। Play Services আপডেট করে চেষ্টা করুন।")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Credential error: ${e.type} - ${e.errorMessage} | SHA1=$sha1", e)
            val msg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.localizedMessage
            onAuthError("Google সাইন-ইন ব্যর্থ হয়েছে: ${msg ?: e.type} (SHA-1: $sha1)")
        } catch (e: FirebaseAuthException) {
            Log.e("Auth", "FirebaseAuth failed: ${e.errorCode} - ${e.message}", e)
            onAuthError("Firebase সাইন-ইন ব্যর্থ (${e.errorCode}): ${e.localizedMessage ?: "পুনরায় চেষ্টা করুন"}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError("সাইন-ইন ব্যর্থ হয়েছে: ${e.localizedMessage ?: "অজানা ত্রুটি"}")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
