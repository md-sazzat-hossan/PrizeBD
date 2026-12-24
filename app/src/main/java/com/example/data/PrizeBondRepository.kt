package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.Date

data class ServerConfigFetch(
    val config: PublicAppConfig,
    val existsOnServer: Boolean
)

class PrizeBondRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("অনুগ্রহ করে প্রথমে Google Sign-In করুন।")

    private fun unwrapFirestoreError(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        handleFirestoreError(firestoreError ?: error, op, path)
    }

    // --- Public Draws (guest & signed-in) ---
    fun observePublishedDraws(): Flow<List<PrizeDraw>> =
        db.collection("draws")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(PrizeDraw::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.drawNumber }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "draws")
                throw error
            }
            .flowOn(Dispatchers.IO)

    fun observeAllDrawsForAdmin(): Flow<List<PrizeDraw>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("draws")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PrizeDraw::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.drawNumber }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, "draws")
                    }
                    throw error
                }
        )
    }

    // --- Public App Config (payment numbers, announcement, auto-update info) ---
    fun observePublicConfig(): Flow<PublicAppConfig> =
        db.collection("app_config").document("public")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(PublicAppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PublicAppConfig()
                } else {
                    PublicAppConfig()
                }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.GET, "app_config/public")
                throw error
            }
            .flowOn(Dispatchers.IO)

    suspend fun fetchLatestPublicConfigFromServer(): Result<ServerConfigFetch> {
        val path = "app_config/public"
        return try {
            val snap = withTimeout(10_000L) {
                db.collection("app_config").document("public")
                    .get(Source.SERVER)
                    .await()
            }
            val exists = snap.exists()
            val config = if (exists) {
                snap.toObject(PublicAppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: PublicAppConfig()
            } else {
                PublicAppConfig()
            }
            Result.success(ServerConfigFetch(config = config, existsOnServer = exists))
        } catch (e: CancellationException) {
            throw e
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Result.failure(IllegalStateException("সার্ভার থেকে উত্তর আসতে দেরি হচ্ছে। ইন্টারনেট সংযোগ পরীক্ষা করুন।", e))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- User Profile ---
    suspend fun ensureUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "বন্ড গ্রাহক").take(100)
                val email = (user.email ?: "unknown@example.com").take(200)
                docRef.set(
                    mapOf(
                        "userId" to user.uid,
                        "displayName" to displayName,
                        "email" to email,
                        "phone" to "",
                        "alertMode" to AlertMode.FREE.name,
                        "paymentMethod" to PaymentMethod.NONE.name,
                        "paymentTrxId" to "",
                        "paymentAmount" to 0L,
                        "bondCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserPhone(phone: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("সাইন-ইন করুন"))
        val cleanPhone = PrizeMatcher.toEnglishDigits(phone).trim().take(25)
        val path = "users/$uid"
        return try {
            ensureUserProfile()
            db.collection("users").document(uid).update(
                mapOf(
                    "phone" to cleanPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun generateDeterministicReferralCode(uid: String, salt: String = ""): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("$uid:$salt".toByteArray(Charsets.UTF_8))
        val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val chars = CharArray(6) { idx ->
            val unsigned = digest[idx].toInt() and 0xFF
            alphabet[unsigned % alphabet.length]
        }
        return "PB${String(chars)}"
    }

    suspend fun ensureReferralCode(): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            ensureUserProfile()
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val existing = snap.getString("referralCode")?.trim().orEmpty()
            if (existing.matches(Regex("^[A-Z0-9]{4,20}$"))) {
                return Result.success(existing)
            }
            var chosenCode = generateDeterministicReferralCode(uid)
            for (attempt in 0..3) {
                val candidate = if (attempt == 0) chosenCode else generateDeterministicReferralCode(uid, "r$attempt")
                val codeRef = db.collection("referral_codes").document(candidate)
                val codeSnap = codeRef.get().await()
                if (!codeSnap.exists()) {
                    chosenCode = candidate
                    val batch = db.batch()
                    batch.set(
                        codeRef,
                        mapOf(
                            "code" to candidate,
                            "ownerUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        userRef,
                        mapOf(
                            "referralCode" to candidate,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                    return Result.success(candidate)
                } else if (codeSnap.getString("ownerUid") == uid) {
                    userRef.update(
                        mapOf(
                            "referralCode" to candidate,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(candidate)
                }
            }
            Result.failure(IllegalStateException("রেফারেল কোড তৈরি করা যায়নি, আবার চেষ্টা করুন।"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "referral_codes")
            Result.failure(e)
        }
    }

    suspend fun applyReferralCode(rawCode: String): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanCode = PrizeMatcher.toEnglishDigits(rawCode).trim().uppercase()
        if (!cleanCode.matches(Regex("^[A-Z0-9]{4,20}$"))) {
            return Result.failure(IllegalArgumentException("সঠিক রেফারেল কোড লিখুন (যেমন: PB8K3M2Q)।"))
        }
        return try {
            ensureUserProfile()
            val myReferralRef = db.collection("referrals").document(uid)
            if (myReferralRef.get().await().exists()) {
                return Result.failure(IllegalStateException("আপনি ইতিমধ্যে একটি রেফারেল কোড ব্যবহার করেছেন।"))
            }
            val codeSnap = db.collection("referral_codes").document(cleanCode).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("এই রেফারেল কোডটি পাওয়া যায়নি।"))
            }
            val ownerUid = codeSnap.getString("ownerUid").orEmpty()
            if (ownerUid.isBlank() || ownerUid == uid) {
                return Result.failure(IllegalArgumentException("নিজের রেফারেল কোড নিজে ব্যবহার করা যাবে না।"))
            }
            val batch = db.batch()
            batch.set(
                myReferralRef,
                mapOf(
                    "referredUid" to uid,
                    "referrerUid" to ownerUid,
                    "referralCode" to cleanCode,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "referredByCode" to cleanCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(ownerUid),
                mapOf(
                    "referralCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(cleanCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "referrals/$uid")
            Result.failure(IllegalStateException("রেফারেল কোড প্রয়োগ করা যায়নি। কোডটি সঠিক কিনা যাচাই করুন।", e))
        }
    }

    suspend fun claimReferralReward(): Result<Timestamp> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val profile = snap.toObject(UserProfile::class.java)
                ?: return Result.failure(IllegalStateException("প্রোফাইল পাওয়া যায়নি।"))
            if (!profile.canClaimReferralReward()) {
                val needed = (profile.nextReferralTarget() - profile.referralCount).coerceAtLeast(1L)
                return Result.failure(
                    IllegalStateException("আরও ${PrizeMatcher.toBengaliDigits(needed.toString())} জনকে রেফারেল করলে পেইড মোড চালু করতে পারবেন।")
                )
            }
            if (profile.isPaidCurrentlyActive()) {
                return Result.failure(IllegalStateException("আপনার পেইড মোড এখন সক্রিয় আছে। বর্তমান মেয়াদ শেষ হলে ফ্রি ১ বছর সক্রিয় করতে পারবেন।"))
            }
            val newExpiry = Timestamp(Date(System.currentTimeMillis() + PrizeMatcher.PAID_VALIDITY_MILLIS))
            userRef.update(
                mapOf(
                    "alertMode" to AlertMode.PAID_ACTIVE.name,
                    "paidExpiresAt" to newExpiry,
                    "referralRewardsClaimed" to (profile.referralRewardsClaimed + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            addNotification(
                targetUid = uid,
                title = "অভিনন্দন! রেফারেল পুরস্কার সক্রিয় হয়েছে",
                message = "১০ জন রেফারেল সম্পন্ন হওয়ায় ১ বছরের জন্য (মেয়াদ: ${PrizeMatcher.formatExpiryDateBn(newExpiry)}) পেইড মোডের SMS ও ফোন কল অ্যালার্ট সুবিধা বিনামূল্যে চালু হয়েছে।",
                category = "PAYMENT"
            )
            Result.success(newExpiry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Saved Bonds ---
    fun observeUserBonds(uid: String): Flow<List<SavedBond>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/bonds"
        emitAll(
            db.collection("users").document(uid).collection("bonds")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedBond::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.bondNumber }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addBonds(
        numbers: List<String>,
        series: String = "",
        note: String = ""
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (numbers.isEmpty()) return Result.failure(IllegalArgumentException("সঠিক প্রাইজবন্ড নাম্বার দিন"))
        val path = "users/$uid/bonds"
        return try {
            ensureUserProfile()
            val batch = db.batch()
            val cleanSeries = series.trim().take(20)
            val cleanNote = note.trim().take(160)
            val col = db.collection("users").document(uid).collection("bonds")
            val limited = numbers.distinct().take(100)
            val existingIds = col.get().await().documents.map { it.id }.toSet()
            var addedCount = 0
            limited.forEach { num ->
                val docId = "bond_$num"
                if (docId !in existingIds) {
                    batch.set(
                        col.document(docId),
                        mapOf(
                            "userId" to uid,
                            "bondNumber" to num,
                            "series" to cleanSeries,
                            "note" to cleanNote,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    addedCount++
                }
            }
            if (addedCount > 0) {
                batch.commit().await()
            }
            val newTotal = existingIds.size + addedCount
            db.collection("users").document(uid).update(
                mapOf(
                    "bondCount" to newTotal.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(addedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBond(bondId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/bonds/$bondId"
        return try {
            val col = db.collection("users").document(uid).collection("bonds")
            col.document(bondId).delete().await()
            val countSnap = col.get().await()
            db.collection("users").document(uid).update(
                mapOf(
                    "bondCount" to countSnap.size().toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    fun observeNotifications(uid: String): Flow<List<UserNotification>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addNotification(
        targetUid: String,
        title: String,
        message: String,
        category: String = "WIN",
        docId: String? = null
    ): Result<Unit> {
        val path = "users/$targetUid/notifications"
        return try {
            val col = db.collection("users").document(targetUid).collection("notifications")
            val docRef = if (docId != null) col.document(docId) else col.document()
            docRef.set(
                mapOf(
                    "userId" to targetUid,
                    "title" to title.take(160),
                    "message" to message.take(600),
                    "category" to if (category in listOf("WIN", "PAYMENT", "SYSTEM")) category else "SYSTEM",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/notifications/$notifId"
        return try {
            db.collection("users").document(uid).collection("notifications")
                .document(notifId)
                .update(mapOf("readFlag" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Paid Mode Request ---
    suspend fun submitPaidModeRequest(
        phone: String,
        method: PaymentMethod,
        trxId: String,
        amount: Long
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("অনুগ্রহ করে প্রথমে Google Sign-In করুন"))
        val cleanPhone = PrizeMatcher.toEnglishDigits(phone).trim()
        val cleanTrx = trxId.trim().uppercase()
        if (cleanPhone.length < 6) return Result.failure(IllegalArgumentException("সঠিক মোবাইল নাম্বার দিন"))
        if (cleanTrx.length < 3) return Result.failure(IllegalArgumentException("সঠিক ট্রানজেকশন আইডি (TrxID) দিন"))
        if (method == PaymentMethod.NONE) return Result.failure(IllegalArgumentException("বিকাশ বা রকেট নির্বাচন করুন"))

        return try {
            ensureUserProfile()
            val reqRef = db.collection("paid_requests").document()
            val name = (user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore("@") ?: "গ্রাহক").take(100)
            val email = (user.email ?: "unknown@example.com").take(200)
            reqRef.set(
                mapOf(
                    "userId" to user.uid,
                    "userName" to name,
                    "userEmail" to email,
                    "phone" to cleanPhone.take(25),
                    "paymentMethod" to method.name,
                    "trxId" to cleanTrx.take(50),
                    "amount" to amount.coerceIn(1L, 100000L),
                    "status" to RequestStatus.PENDING.name,
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("users").document(user.uid).update(
                mapOf(
                    "phone" to cleanPhone.take(25),
                    "alertMode" to AlertMode.PAID_PENDING.name,
                    "paymentMethod" to method.name,
                    "paymentTrxId" to cleanTrx.take(50),
                    "paymentAmount" to amount.coerceIn(1L, 100000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "paid_requests")
            Result.failure(e)
        }
    }

    fun observeMyPaidRequests(uid: String): Flow<List<PaidRequest>> = flow {
        require(uid.isNotBlank())
        emitAll(
            db.collection("paid_requests")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaidRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, "paid_requests")
                    }
                    throw error
                }
        )
    }

    // --- Marketplace (Winning Bond Buy/Sell) ---
    fun observeActiveListings(): Flow<List<MarketplaceListing>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("marketplace")
                .whereEqualTo("status", ListingStatus.ACTIVE.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketplaceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser != null) {
                        unwrapFirestoreError(error, OperationType.LIST, "marketplace")
                    }
                    throw error
                }
        )
    }

    fun observeMyListings(uid: String): Flow<List<MarketplaceListing>> = flow {
        require(uid.isNotBlank())
        emitAll(
            db.collection("marketplace")
                .whereEqualTo("sellerUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketplaceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, "marketplace")
                    }
                    throw error
                }
        )
    }

    fun observeAllListingsForAdmin(): Flow<List<MarketplaceListing>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("marketplace")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketplaceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, "marketplace")
                    }
                    throw error
                }
        )
    }

    suspend fun createMarketplaceListing(
        bondNumberRaw: String,
        drawNumber: Long,
        prizeRank: String,
        prizeAmount: Long,
        askingPrice: Long,
        sellerName: String,
        sellerPhone: String,
        note: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val normalized = PrizeMatcher.normalizeSingleBond(bondNumberRaw)
            ?: return Result.failure(IllegalArgumentException("সঠিক ৭ ডিজিটের বন্ড নাম্বার দিন"))
        val cleanPhone = PrizeMatcher.toEnglishDigits(sellerPhone).trim()
        if (sellerName.isBlank()) return Result.failure(IllegalArgumentException("বিক্রেতার নাম দিন"))
        if (cleanPhone.length < 6) return Result.failure(IllegalArgumentException("সঠিক মোবাইল নাম্বার দিন"))
        if (prizeAmount < 100 || askingPrice < 100) return Result.failure(IllegalArgumentException("সঠিক টাকার পরিমাণ দিন"))

        return try {
            db.collection("marketplace").document().set(
                mapOf(
                    "sellerUid" to uid,
                    "bondNumber" to normalized,
                    "drawNumber" to drawNumber.coerceIn(1L, 10000L),
                    "prizeRank" to prizeRank.trim().ifBlank { "বিজয়ী পুরস্কার" }.take(80),
                    "prizeAmount" to prizeAmount.coerceIn(100L, 10000000L),
                    "askingPrice" to askingPrice.coerceIn(100L, 10000000L),
                    "sellerName" to sellerName.trim().take(80),
                    "sellerPhone" to cleanPhone.take(25),
                    "note" to note.trim().take(240),
                    "status" to ListingStatus.ACTIVE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "marketplace")
            Result.failure(e)
        }
    }

    suspend fun markListingSold(listingId: String): Result<Unit> {
        val path = "marketplace/$listingId"
        return try {
            requireUserId()
            db.collection("marketplace").document(listingId).update(
                mapOf(
                    "status" to ListingStatus.SOLD.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteListing(listingId: String): Result<Unit> {
        val path = "marketplace/$listingId"
        return try {
            requireUserId()
            db.collection("marketplace").document(listingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Admin Operations ---
    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    fun observeAllPaidRequestsForAdmin(): Flow<List<PaidRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("paid_requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaidRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.LIST, "paid_requests")
                    }
                    throw error
                }
        )
    }

    fun observeAdminSyncConfig(): Flow<AdminSyncConfig> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("admin_config").document("sync")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AdminSyncConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: AdminSyncConfig()
                    } else AdminSyncConfig()
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        unwrapFirestoreError(error, OperationType.GET, "admin_config/sync")
                    }
                    throw error
                }
        )
    }

    suspend fun saveDraw(draw: PrizeDraw, existingDrawId: String? = null): Result<Unit> {
        val docId = existingDrawId?.takeIf { it.isNotBlank() } ?: "draw_${draw.drawNumber}"
        val path = "draws/$docId"
        return try {
            requireUserId()
            val ref = db.collection("draws").document(docId)
            val snap = ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "drawNumber" to draw.drawNumber,
                "drawDate" to draw.drawDate.trim().take(80),
                "seriesNote" to draw.seriesNote.trim().take(200),
                "firstPrize" to draw.firstPrize,
                "secondPrize" to draw.secondPrize,
                "thirdPrizes" to draw.thirdPrizes.take(20),
                "fourthPrizes" to draw.fourthPrizes.take(20),
                "fifthPrizes" to draw.fifthPrizes.take(200),
                "firstAmount" to draw.firstAmount,
                "secondAmount" to draw.secondAmount,
                "thirdAmount" to draw.thirdAmount,
                "fourthAmount" to draw.fourthAmount,
                "fifthAmount" to draw.fifthAmount,
                "published" to draw.published,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                ref.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDraw(drawId: String): Result<Unit> {
        val path = "draws/$drawId"
        return try {
            requireUserId()
            db.collection("draws").document(drawId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedSampleDraws(): Result<Int> {
        return try {
            requireUserId()
            val templates = PrizeMatcher.sampleDrawTemplates()
            templates.forEach { draw ->
                saveDraw(draw).getOrThrow()
            }
            Result.success(templates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "draws")
            Result.failure(e)
        }
    }

    suspend fun reviewPaidRequest(
        request: PaidRequest,
        approve: Boolean,
        adminNote: String = ""
    ): Result<Unit> {
        val path = "paid_requests/${request.id}"
        return try {
            requireUserId()
            val newStatus = if (approve) RequestStatus.APPROVED.name else RequestStatus.REJECTED.name
            val newMode = if (approve) AlertMode.PAID_ACTIVE.name else AlertMode.FREE.name
            val userRef = db.collection("users").document(request.userId)
            val newExpiry = if (approve) {
                val existingUser = userRef.get().await().toObject(UserProfile::class.java)
                val nowMillis = System.currentTimeMillis()
                val existingExpiryMillis = existingUser?.paidExpiresAt?.toDate()?.time ?: 0L
                val baseMillis = maxOf(nowMillis, existingExpiryMillis)
                Timestamp(Date(baseMillis + PrizeMatcher.PAID_VALIDITY_MILLIS))
            } else {
                null
            }
            db.collection("paid_requests").document(request.id).update(
                mapOf(
                    "status" to newStatus,
                    "adminNote" to adminNote.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val userUpdates = mutableMapOf<String, Any>(
                "alertMode" to newMode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newExpiry != null) {
                userUpdates["paidExpiresAt"] = newExpiry
            } else {
                userUpdates["paymentMethod"] = PaymentMethod.NONE.name
                userUpdates["paymentTrxId"] = ""
                userUpdates["paymentAmount"] = 0L
            }
            userRef.update(userUpdates).await()
            addNotification(
                targetUid = request.userId,
                title = if (approve) "পেইড অ্যালার্ট ১ বছরের জন্য সক্রিয় হয়েছে!" else "পেইড রিকোয়েস্ট বাতিল হয়েছে",
                message = if (approve && newExpiry != null) {
                    "আপনার ${request.phone} নাম্বারে ১ বছরের জন্য (মেয়াদ: ${PrizeMatcher.formatExpiryDateBn(newExpiry)}) ইমেইল ও পুশের পাশাপাশি SMS ও ফোন কলের মাধ্যমে পুরস্কার জানানো হবে। মেয়াদ শেষে পুনরায় ৳২০ দিয়ে রিনিউ করা যাবে।"
                } else {
                    "আপনার ${request.trxId} ট্রানজেকশনটি যাচাই করা যায়নি। ${adminNote.ifBlank { "অনুগ্রহ করে পুনরায় সঠিক তথ্য দিন।" }}"
                },
                category = "PAYMENT"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePaidRequest(requestId: String): Result<Unit> {
        val path = "paid_requests/$requestId"
        return try {
            requireUserId()
            db.collection("paid_requests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllRejectedPaidRequests(rejectedIds: List<String>): Result<Int> {
        if (rejectedIds.isEmpty()) return Result.success(0)
        return try {
            requireUserId()
            var deleted = 0
            rejectedIds.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(db.collection("paid_requests").document(id))
                }
                batch.commit().await()
                deleted += chunk.size
            }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "paid_requests")
            Result.failure(e)
        }
    }

    suspend fun savePublicConfig(config: PublicAppConfig): Result<Unit> {
        val cleanUpdateUrl = config.updateUrl.trim().take(500)
        if (cleanUpdateUrl.isNotEmpty() && !cleanUpdateUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("আপডেট লিংক অবশ্যই https:// দিয়ে শুরু হতে হবে।"))
        }
        val path = "app_config/public"
        return try {
            requireUserId()
            db.collection("app_config").document("public").set(
                mapOf(
                    "bkashNumber" to config.bkashNumber.trim().take(25),
                    "rocketNumber" to config.rocketNumber.trim().take(25),
                    "paidModeFee" to config.paidModeFee.coerceIn(0L, 10000L),
                    "announcement" to config.announcement.trim().take(500),
                    "latestVersionCode" to config.latestVersionCode.coerceIn(1L, 10000L),
                    "latestVersionName" to config.latestVersionName.trim().ifBlank { "1.0" }.take(30),
                    "updateNotes" to config.updateNotes.trim().take(600),
                    "updateUrl" to cleanUpdateUrl,
                    "forceUpdate" to config.forceUpdate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAdminSyncConfig(webhookUrl: String): Result<Unit> {
        val clean = webhookUrl.trim().take(500)
        if (clean.isNotEmpty() && !clean.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("শুধুমাত্র নিরাপদ https:// URL ব্যবহার করুন।"))
        }
        val path = "admin_config/sync"
        return try {
            requireUserId()
            db.collection("admin_config").document("sync").set(
                mapOf(
                    "sheetWebhookUrl" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun formatSheetAlertMode(profile: UserProfile): String =
        if (profile.isPaidExpired()) "PAID_EXPIRED" else profile.alertMode

    private fun formatSheetExpiry(profile: UserProfile): String =
        PrizeMatcher.formatExpiryDateBn(profile.paidExpiresAt)

    suspend fun buildSheetExportRows(users: List<UserProfile>): Result<List<SheetExportRow>> {
        return try {
            requireUserId()
            val rows = users.map { profile ->
                val bondsSnap = db.collection("users").document(profile.userId)
                    .collection("bonds").get().await()
                val bondNums = bondsSnap.toObjects(SavedBond::class.java)
                    .map { it.bondNumber }
                    .sorted()
                    .joinToString(" ")
                val isApprovedPaid = profile.alertMode == AlertMode.PAID_ACTIVE.name
                SheetExportRow(
                    userId = profile.userId,
                    name = profile.displayName,
                    email = profile.email,
                    phone = profile.phone,
                    alertMode = formatSheetAlertMode(profile),
                    paidExpiresAt = if (isApprovedPaid) formatSheetExpiry(profile) else "",
                    paymentMethod = if (isApprovedPaid) profile.paymentMethod else "",
                    trxId = if (isApprovedPaid) profile.paymentTrxId else "",
                    bondCount = bondsSnap.size().toLong(),
                    bondNumbers = bondNums
                )
            }
            Result.success(rows)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/*/bonds")
            Result.failure(e)
        }
    }

    suspend fun syncSingleUserToWebhook(webhookUrl: String, uid: String): Result<Int> {
        if (webhookUrl.isBlank() || !webhookUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Webhook URL কনফিগার করা নেই"))
        }
        return try {
            val profileSnap = db.collection("users").document(uid).get().await()
            val profile = profileSnap.toObject(UserProfile::class.java)
                ?: return Result.failure(IllegalStateException("User not found"))
            val bondsSnap = db.collection("users").document(uid).collection("bonds").get().await()
            val bondNums = bondsSnap.toObjects(SavedBond::class.java).map { it.bondNumber }.sorted().joinToString(" ")
            GoogleSheetSync.pushUsersToSheet(
                webhookUrl,
                listOf(
                    run {
                        val isApprovedPaid = profile.alertMode == AlertMode.PAID_ACTIVE.name
                        SheetExportRow(
                            userId = profile.userId,
                            name = profile.displayName,
                            email = profile.email,
                            phone = profile.phone,
                            alertMode = formatSheetAlertMode(profile),
                            paidExpiresAt = if (isApprovedPaid) formatSheetExpiry(profile) else "",
                            paymentMethod = if (isApprovedPaid) profile.paymentMethod else "",
                            trxId = if (isApprovedPaid) profile.paymentTrxId else "",
                            bondCount = bondsSnap.size().toLong(),
                            bondNumbers = bondNums
                        )
                    }
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
