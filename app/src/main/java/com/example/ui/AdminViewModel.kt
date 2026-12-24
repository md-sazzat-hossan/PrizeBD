package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminSyncConfig
import com.example.data.GoogleSheetSync
import com.example.data.MarketplaceListing
import com.example.data.PaidRequest
import com.example.data.PrizeBondRepository
import com.example.data.PrizeDraw
import com.example.data.PrizeMatcher
import com.example.data.PublicAppConfig
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: PrizeBondRepository
) : ViewModel() {

    val allDrawsState: StateFlow<List<PrizeDraw>> = repository.observeAllDrawsForAdmin()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allUsersState: StateFlow<List<UserProfile>> = repository.observeAllUsersForAdmin()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allPaidRequestsState: StateFlow<List<PaidRequest>> = repository.observeAllPaidRequestsForAdmin()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allListingsState: StateFlow<List<MarketplaceListing>> = repository.observeAllListingsForAdmin()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminSyncConfigState: StateFlow<AdminSyncConfig> = repository.observeAdminSyncConfig()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(AdminSyncConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminSyncConfig())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun seedSampleDraws() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedSampleDraws()
                .onSuccess { count ->
                    _message.value = "${PrizeMatcher.toBengaliDigits(count.toString())} টি নমুনা ড্র সফলভাবে যুক্ত হয়েছে!"
                }
                .onFailure { _message.value = it.message ?: "নমুনা ড্র যোগ করা যায়নি" }
            _isBusy.value = false
        }
    }

    fun saveDraw(
        drawNumberRaw: String,
        drawDate: String,
        seriesNote: String,
        firstPrizeRaw: String,
        secondPrizeRaw: String,
        thirdPrizesRaw: String,
        fourthPrizesRaw: String,
        fifthPrizesRaw: String,
        published: Boolean,
        existingDraw: PrizeDraw? = null,
        onDone: () -> Unit
    ) {
        val drawNo = PrizeMatcher.toEnglishDigits(drawNumberRaw).toLongOrNull()
        val p1 = PrizeMatcher.normalizeSingleBond(firstPrizeRaw)
        val p2 = PrizeMatcher.normalizeSingleBond(secondPrizeRaw)
        if (drawNo == null || drawNo < 1L) {
            _message.value = "সঠিক ড্র নাম্বার দিন।"
            return
        }
        if (drawDate.isBlank()) {
            _message.value = "ড্র-এর তারিখ দিন।"
            return
        }
        if (p1 == null || p2 == null) {
            _message.value = "১ম ও ২য় পুরস্কারের সঠিক ৭ ডিজিটের নাম্বার দিন।"
            return
        }
        val draw = PrizeDraw(
            id = existingDraw?.id ?: "",
            drawNumber = drawNo,
            drawDate = drawDate.trim(),
            seriesNote = seriesNote.trim().ifBlank { "সকল প্রচলিত সিরিজ" },
            firstPrize = p1,
            secondPrize = p2,
            thirdPrizes = PrizeMatcher.parseBondInput(thirdPrizesRaw).take(20),
            fourthPrizes = PrizeMatcher.parseBondInput(fourthPrizesRaw).take(20),
            fifthPrizes = PrizeMatcher.parseBondInput(fifthPrizesRaw).take(200),
            firstAmount = existingDraw?.firstAmount ?: 600000L,
            secondAmount = existingDraw?.secondAmount ?: 325000L,
            thirdAmount = existingDraw?.thirdAmount ?: 100000L,
            fourthAmount = existingDraw?.fourthAmount ?: 50000L,
            fifthAmount = existingDraw?.fifthAmount ?: 10000L,
            published = published
        )
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveDraw(draw, existingDrawId = existingDraw?.id)
                .onSuccess {
                    _message.value = if (existingDraw != null) {
                        "ড্র ${PrizeMatcher.toBengaliDigits(drawNo.toString())} সফলভাবে আপডেট করা হয়েছে!"
                    } else {
                        "ড্র ${PrizeMatcher.toBengaliDigits(drawNo.toString())} সংরক্ষণ করা হয়েছে!"
                    }
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "ড্র সংরক্ষণ ব্যর্থ হয়েছে" }
            _isBusy.value = false
        }
    }

    fun deleteDraw(drawId: String) {
        viewModelScope.launch {
            repository.deleteDraw(drawId)
                .onSuccess { _message.value = "ড্র মুছে ফেলা হয়েছে।" }
                .onFailure { _message.value = it.message ?: "ড্র মুছে ফেলা যায়নি" }
        }
    }

    fun reviewPaidRequest(req: PaidRequest, approve: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviewPaidRequest(req, approve)
                .onSuccess {
                    _message.value = if (approve) {
                        "${req.userName}-এর পেইড মোড অনুমোদিত হয়েছে!"
                    } else {
                        "রিকোয়েস্টটি বাতিল করা হয়েছে।"
                    }
                }
                .onFailure { _message.value = it.message ?: "আপডেট ব্যর্থ হয়েছে" }
            _isBusy.value = false
        }
    }

    fun deletePaidRequest(req: PaidRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deletePaidRequest(req.id)
                .onSuccess { _message.value = "${req.userName}-এর বাতিল পেইড হিস্ট্রি মুছে ফেলা হয়েছে।" }
                .onFailure { _message.value = it.message ?: "হিস্ট্রি মুছে ফেলা যায়নি" }
            _isBusy.value = false
        }
    }

    fun deleteAllRejectedPaidRequests(rejectedRequests: List<PaidRequest>) {
        if (rejectedRequests.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteAllRejectedPaidRequests(rejectedRequests.map { it.id })
                .onSuccess { count ->
                    _message.value = "${PrizeMatcher.toBengaliDigits(count.toString())} টি বাতিল পেইড হিস্ট্রি মুছে ফেলা হয়েছে।"
                }
                .onFailure { _message.value = it.message ?: "বাতিল হিস্ট্রি মুছে ফেলা যায়নি" }
            _isBusy.value = false
        }
    }

    fun savePublicConfig(config: PublicAppConfig) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.savePublicConfig(config)
                .onSuccess { _message.value = "অ্যাপ সেটিংস ও অটো-আপডেট তথ্য সংরক্ষিত হয়েছে!" }
                .onFailure { _message.value = it.message ?: "সেটিংস সংরক্ষণ ব্যর্থ" }
            _isBusy.value = false
        }
    }

    fun saveWebhookUrl(url: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveAdminSyncConfig(url)
                .onSuccess { _message.value = "Google Sheet Webhook URL সংরক্ষিত হয়েছে!" }
                .onFailure { _message.value = it.message ?: "URL সংরক্ষণ ব্যর্থ" }
            _isBusy.value = false
        }
    }

    fun syncAllToGoogleSheet(webhookUrl: String) {
        val users = allUsersState.value
        if (users.isEmpty()) {
            _message.value = "সিঙ্ক করার মতো কোনো ব্যবহারকারী নেই।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val rowsResult = repository.buildSheetExportRows(users)
            rowsResult.onSuccess { rows ->
                GoogleSheetSync.pushUsersToSheet(webhookUrl, rows)
                    .onSuccess { count ->
                        _message.value = "${PrizeMatcher.toBengaliDigits(count.toString())} জন ব্যবহারকারীর তথ্য গুগল শিটে আপডেট হয়েছে!"
                    }
                    .onFailure { _message.value = it.message ?: "গুগল শিট সিঙ্ক ব্যর্থ হয়েছে" }
            }.onFailure {
                _message.value = it.message ?: "ডেটা সংগ্রহ করা যায়নি"
            }
            _isBusy.value = false
        }
    }

    fun exportUsersCsv(onReady: (String) -> Unit) {
        val users = allUsersState.value
        viewModelScope.launch {
            _isBusy.value = true
            repository.buildSheetExportRows(users)
                .onSuccess { rows ->
                    onReady(GoogleSheetSync.buildCsv(rows))
                }
                .onFailure { _message.value = it.message ?: "CSV তৈরি করা যায়নি" }
            _isBusy.value = false
        }
    }

    fun deleteListing(listingId: String) {
        viewModelScope.launch {
            repository.deleteListing(listingId)
                .onSuccess { _message.value = "বিজ্ঞাপন মুছে ফেলা হয়েছে।" }
                .onFailure { _message.value = it.message ?: "বিজ্ঞাপন মোছা যায়নি" }
        }
    }
}
