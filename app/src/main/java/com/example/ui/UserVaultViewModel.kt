package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MarketplaceListing
import com.example.data.NotificationHelper
import com.example.data.PaidRequest
import com.example.data.PaymentMethod
import com.example.data.PrizeBondRepository
import com.example.data.PrizeDraw
import com.example.data.PrizeMatch
import com.example.data.PrizeMatcher
import com.example.data.SavedBond
import com.example.data.UiState
import com.example.data.UserNotification
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UserVaultViewModel(
    private val uid: String,
    private val repository: PrizeBondRepository,
    private val appContext: Context
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
            repository.ensureReferralCode()
        }
    }

    val profileState: StateFlow<UserProfile?> = repository.observeUserProfile(uid)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val bondsState: StateFlow<UiState<List<SavedBond>>> = repository.observeUserBonds(uid)
        .map<List<SavedBond>, UiState<List<SavedBond>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "বন্ড তালিকা লোড করা যায়নি"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val notificationsState: StateFlow<List<UserNotification>> = repository.observeNotifications(uid)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val myPaidRequestsState: StateFlow<List<PaidRequest>> = repository.observeMyPaidRequests(uid)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val myListingsState: StateFlow<List<MarketplaceListing>> = repository.observeMyListings(uid)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _matches = MutableStateFlow<List<PrizeMatch>>(emptyList())
    val matches: StateFlow<List<PrizeMatch>> = _matches.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var lastAlertSignature = ""

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun recomputeMatches(draws: List<PrizeDraw>) {
        val bonds = (bondsState.value as? UiState.Success)?.data.orEmpty()
        val found = PrizeMatcher.checkNumbers(bonds.map { it.bondNumber }, draws)
        _matches.value = found
        if (found.isNotEmpty()) {
            val sig = found.joinToString("|") { "${it.drawNumber}_${it.bondNumber}_${it.tier}" }
            if (sig != lastAlertSignature) {
                lastAlertSignature = sig
                val top = found.first()
                val title = "অভিনন্দন! পুরস্কার বিজয়ী বন্ড পাওয়া গেছে"
                val message = "${PrizeMatcher.toBengaliDigits(top.drawNumber.toString())} তম ড্র-তে আপনার ${top.bondNumber} নাম্বারটি ${top.rankLabelBn} (${PrizeMatcher.formatBdt(top.prizeAmount)}) জিতেছে!"
                NotificationHelper.showWinNotification(appContext, title, message)
                viewModelScope.launch {
                    val docId = "win_${top.drawNumber}_${top.bondNumber}"
                    repository.addNotification(
                        targetUid = uid,
                        title = title,
                        message = message,
                        category = "WIN",
                        docId = docId
                    )
                }
            }
        }
    }

    fun observeMatchesWith(drawsFlow: StateFlow<UiState<List<PrizeDraw>>>) {
        viewModelScope.launch {
            combine(bondsState, drawsFlow) { bondsUi, drawsUi ->
                val bonds = (bondsUi as? UiState.Success)?.data.orEmpty()
                val draws = (drawsUi as? UiState.Success)?.data.orEmpty()
                bonds to draws
            }.collect { (_, draws) ->
                if (draws.isNotEmpty()) recomputeMatches(draws)
            }
        }
    }

    fun observeMarketplaceAlerts(marketplaceFlow: StateFlow<UiState<List<MarketplaceListing>>>) {
        viewModelScope.launch {
            val prefs = appContext.getSharedPreferences("prizebd_market_alerts", Context.MODE_PRIVATE)
            val seededKey = "seeded_$uid"
            val seenKey = "seen_ids_$uid"
            marketplaceFlow.collect { state ->
                if (state !is UiState.Success) return@collect
                val listings = state.data
                val seenIds = prefs.getStringSet(seenKey, emptySet())?.toMutableSet() ?: mutableSetOf()
                if (!prefs.getBoolean(seededKey, false)) {
                    seenIds.addAll(listings.map { it.id })
                    prefs.edit()
                        .putBoolean(seededKey, true)
                        .putStringSet(seenKey, seenIds)
                        .apply()
                    return@collect
                }
                val newListings = listings.filter { it.id.isNotBlank() && it.id !in seenIds && it.sellerUid != uid }
                val ownNewIds = listings.filter { it.id.isNotBlank() && it.id !in seenIds && it.sellerUid == uid }.map { it.id }
                if (ownNewIds.isNotEmpty()) {
                    seenIds.addAll(ownNewIds)
                }
                if (newListings.isNotEmpty()) {
                    newListings.forEach { listing ->
                        seenIds.add(listing.id)
                        val title = "কেনাবেচায় নতুন বিজয়ী বন্ড বিজ্ঞাপন!"
                        val message = "${PrizeMatcher.toBengaliDigits(listing.drawNumber.toString())} তম ড্র-এর ${listing.prizeRank} বিজয়ী বন্ড (${listing.bondNumber}) বিক্রয়ের জন্য পোস্ট হয়েছে। বিক্রয়মূল্য: ${PrizeMatcher.formatBdt(listing.askingPrice)}।"
                        val safeId = "market_${listing.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
                        NotificationHelper.showMarketplaceNotification(
                            context = appContext,
                            title = title,
                            message = message,
                            notifId = 2000 + (safeId.hashCode() and 0x7FFFFFFF) % 10000
                        )
                        launch {
                            repository.addNotification(
                                targetUid = uid,
                                title = title,
                                message = message,
                                category = "SYSTEM",
                                docId = safeId
                            )
                        }
                    }
                    // Keep the persisted set compact
                    val capped = seenIds.toList().takeLast(200).toSet()
                    prefs.edit().putStringSet(seenKey, capped).apply()
                } else if (ownNewIds.isNotEmpty()) {
                    val capped = seenIds.toList().takeLast(200).toSet()
                    prefs.edit().putStringSet(seenKey, capped).apply()
                }
            }
        }
    }

    fun addBonds(rawInput: String, series: String, note: String, onDone: () -> Unit = {}) {
        val parsed = PrizeMatcher.parseBondInput(rawInput)
        if (parsed.isEmpty()) {
            _feedbackMessage.value = "সঠিক ৭ ডিজিটের প্রাইজবন্ড নাম্বার লিখুন।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addBonds(parsed, series, note)
                .onSuccess { added ->
                    _feedbackMessage.value = if (added > 0) {
                        "${PrizeMatcher.toBengaliDigits(added.toString())} টি প্রাইজবন্ড সফলভাবে সংরক্ষণ করা হয়েছে!"
                    } else {
                        "এই নাম্বারগুলো আগেই আপনার ভল্টে সংরক্ষিত আছে।"
                    }
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.message ?: "বন্ড সংরক্ষণ ব্যর্থ হয়েছে" }
            _isBusy.value = false
        }
    }

    fun deleteBond(bondId: String) {
        viewModelScope.launch {
            repository.deleteBond(bondId)
                .onSuccess { _feedbackMessage.value = "বন্ড নাম্বার মুছে ফেলা হয়েছে।" }
                .onFailure { _feedbackMessage.value = it.message ?: "মুছে ফেলা যায়নি" }
        }
    }

    fun savePhone(phone: String) {
        val clean = PrizeMatcher.toEnglishDigits(phone).trim()
        if (clean.length < 6) {
            _feedbackMessage.value = "সঠিক মোবাইল নাম্বার দিন।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateUserPhone(clean)
                .onSuccess { _feedbackMessage.value = "মোবাইল নাম্বার সংরক্ষিত হয়েছে।" }
                .onFailure { _feedbackMessage.value = it.message ?: "সংরক্ষণ ব্যর্থ" }
            _isBusy.value = false
        }
    }

    fun submitPaidMode(
        phone: String,
        method: PaymentMethod,
        trxId: String,
        feeAmount: Long,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitPaidModeRequest(phone, method, trxId, feeAmount)
                .onSuccess {
                    _feedbackMessage.value = "পেইড মোড অনুরোধ জমা হয়েছে! এডমিন যাচাই করে SMS ও কল সেবা চালু করবেন।"
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.message ?: "অনুরোধ পাঠানো যায়নি" }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    fun applyReferralCode(rawCode: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.applyReferralCode(rawCode)
                .onSuccess { code ->
                    _feedbackMessage.value = "রেফারেল কোড ($code) সফলভাবে যুক্ত হয়েছে!"
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.message ?: "রেফারেল কোড প্রয়োগ করা যায়নি" }
            _isBusy.value = false
        }
    }

    fun claimReferralReward(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimReferralReward()
                .onSuccess { expiry ->
                    _feedbackMessage.value = "অভিনন্দন! ১ বছরের পেইড মোড সক্রিয় হয়েছে (মেয়াদ: ${PrizeMatcher.formatExpiryDateBn(expiry)})।"
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.message ?: "পুরস্কার সক্রিয় করা যায়নি" }
            _isBusy.value = false
        }
    }
}
