package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ADMIN_EMAIL = "sazzzzzzzat@gmail.com"

enum class AlertMode(val labelBn: String) {
    FREE("ফ্রি মোড (ইমেইল ও পুশ)"),
    PAID_PENDING("পেইড যাচাইধীন (৳২০ / ১ বছর)"),
    PAID_ACTIVE("পেইড সক্রিয় (১ বছর • SMS ও কল)");

    companion object {
        fun fromRaw(raw: String): AlertMode =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class PaymentMethod(val labelBn: String) {
    NONE("নির্বাচিত নয়"),
    BKASH("বিকাশ"),
    ROCKET("রকেট");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class RequestStatus(val labelBn: String) {
    PENDING("যাচাইধীন"),
    APPROVED("অনুমোদিত"),
    REJECTED("বাতিল");

    companion object {
        fun fromRaw(raw: String): RequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ListingStatus(val labelBn: String) {
    ACTIVE("বিক্রয়ের জন্য"),
    SOLD("বিক্রিত");

    companion object {
        fun fromRaw(raw: String): ListingStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val alertMode: String = AlertMode.FREE.name,
    val paymentMethod: String = PaymentMethod.NONE.name,
    val paymentTrxId: String = "",
    val paymentAmount: Long = 0L,
    val bondCount: Long = 0L,
    val paidExpiresAt: Timestamp? = null,
    val referralCode: String = "",
    val referredByCode: String = "",
    val referralCount: Long = 0L,
    val referralRewardsClaimed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isPaidCurrentlyActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (alertMode != AlertMode.PAID_ACTIVE.name) return false
        val expiryMillis = paidExpiresAt?.toDate()?.time ?: return true
        return expiryMillis > nowMillis
    }

    fun isPaidExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (alertMode != AlertMode.PAID_ACTIVE.name) return false
        val expiryMillis = paidExpiresAt?.toDate()?.time ?: return false
        return expiryMillis <= nowMillis
    }

    fun remainingPaidDays(nowMillis: Long = System.currentTimeMillis()): Long {
        val expiryMillis = paidExpiresAt?.toDate()?.time ?: return 0L
        val diff = expiryMillis - nowMillis
        if (diff <= 0L) return 0L
        return (diff + 86_399_999L) / 86_400_000L
    }

    fun nextReferralTarget(): Long = (referralRewardsClaimed + 1L) * REFERRAL_TARGET_COUNT

    fun referralProgressTowardNextReward(): Long {
        val target = nextReferralTarget()
        val base = referralRewardsClaimed * REFERRAL_TARGET_COUNT
        return (referralCount - base).coerceIn(0L, REFERRAL_TARGET_COUNT)
            .let { if (referralCount >= target) REFERRAL_TARGET_COUNT else it }
    }

    fun canClaimReferralReward(): Boolean = referralCount >= nextReferralTarget()

    companion object {
        const val REFERRAL_TARGET_COUNT = 10L
    }
}

@Keep
@IgnoreExtraProperties
data class SavedBond(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bondNumber: String = "",
    val series: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "SYSTEM",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrizeDraw(
    @DocumentId val id: String = "",
    val drawNumber: Long = 0L,
    val drawDate: String = "",
    val seriesNote: String = "সকল প্রচলিত সিরিজের জন্য প্রযোজ্য",
    val firstPrize: String = "",
    val secondPrize: String = "",
    val thirdPrizes: List<String> = emptyList(),
    val fourthPrizes: List<String> = emptyList(),
    val fifthPrizes: List<String> = emptyList(),
    val firstAmount: Long = 600000L,
    val secondAmount: Long = 325000L,
    val thirdAmount: Long = 100000L,
    val fourthAmount: Long = 50000L,
    val fifthAmount: Long = 10000L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketplaceListing(
    @DocumentId val id: String = "",
    val sellerUid: String = "",
    val bondNumber: String = "",
    val drawNumber: Long = 0L,
    val prizeRank: String = "",
    val prizeAmount: Long = 0L,
    val askingPrice: Long = 0L,
    val sellerName: String = "",
    val sellerPhone: String = "",
    val note: String = "",
    val status: String = ListingStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaidRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val phone: String = "",
    val paymentMethod: String = PaymentMethod.BKASH.name,
    val trxId: String = "",
    val amount: Long = 20L,
    val status: String = RequestStatus.PENDING.name,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicAppConfig(
    @DocumentId val id: String = "",
    val bkashNumber: String = "01700000000",
    val rocketNumber: String = "01800000000",
    val paidModeFee: Long = 20L,
    val announcement: String = "",
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val updateNotes: String = "",
    val updateUrl: String = "",
    val forceUpdate: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminSyncConfig(
    @DocumentId val id: String = "",
    val sheetWebhookUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PrizeMatch(
    val bondNumber: String,
    val drawNumber: Long,
    val drawDate: String,
    val rankLabelBn: String,
    val tier: Int,
    val prizeAmount: Long
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
