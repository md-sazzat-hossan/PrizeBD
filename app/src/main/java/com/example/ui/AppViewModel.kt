package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MarketplaceListing
import com.example.data.PrizeBondRepository
import com.example.data.PrizeDraw
import com.example.data.PrizeMatch
import com.example.data.PrizeMatcher
import com.example.data.PublicAppConfig
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PrizeCheckResult(
    val checkedNumbers: List<String>,
    val matches: List<PrizeMatch>,
    val drawCountSearched: Int
)

class AppViewModel(
    val repository: PrizeBondRepository
) : ViewModel() {

    val drawsState: StateFlow<UiState<List<PrizeDraw>>> = repository.observePublishedDraws()
        .map<List<PrizeDraw>, UiState<List<PrizeDraw>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "ড্র ফলাফল লোড করা যায়নি"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _freshPublicConfig = MutableStateFlow<PublicAppConfig?>(null)

    val publicConfigState: StateFlow<PublicAppConfig> = combine(
        repository.observePublicConfig()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(PublicAppConfig())
            },
        _freshPublicConfig
    ) { live, fresh ->
        if (fresh == null) {
            live
        } else {
            val liveTime = live.updatedAt?.toDate()?.time ?: 0L
            val freshTime = fresh.updatedAt?.toDate()?.time ?: 0L
            if (liveTime >= freshTime && liveTime > 0L) live else fresh
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PublicAppConfig()
    )

    private val _signedInUid = MutableStateFlow<String?>(null)

    fun setSignedInUid(uid: String?) {
        _signedInUid.value = uid
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val marketplaceState: StateFlow<UiState<List<MarketplaceListing>>> = _signedInUid
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) {
                flowOf<UiState<List<MarketplaceListing>>>(UiState.Success(emptyList()))
            } else {
                repository.observeActiveListings()
                    .map<List<MarketplaceListing>, UiState<List<MarketplaceListing>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error((firestoreError ?: error).message ?: "বিজ্ঞাপন লোড করা যায়নি"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _searchInput = MutableStateFlow("")
    val searchInput: StateFlow<String> = _searchInput.asStateFlow()

    private val _selectedDrawFilter = MutableStateFlow<Long?>(null)
    val selectedDrawFilter: StateFlow<Long?> = _selectedDrawFilter.asStateFlow()

    private val _checkResult = MutableStateFlow<PrizeCheckResult?>(null)
    val checkResult: StateFlow<PrizeCheckResult?> = _checkResult.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateCheckStatus = MutableStateFlow<String?>(null)
    val updateCheckStatus: StateFlow<String?> = _updateCheckStatus.asStateFlow()

    private val _updateCheckIsError = MutableStateFlow(false)
    val updateCheckIsError: StateFlow<Boolean> = _updateCheckIsError.asStateFlow()

    private val _updateDialogConfig = MutableStateFlow<PublicAppConfig?>(null)
    val updateDialogConfig: StateFlow<PublicAppConfig?> = _updateDialogConfig.asStateFlow()

    fun updateSearchInput(value: String) {
        _searchInput.value = value
    }

    fun selectDrawFilter(drawNumber: Long?) {
        _selectedDrawFilter.value = drawNumber
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(message: String) {
        _statusMessage.value = message
    }

    fun clearCheckResult() {
        _checkResult.value = null
    }

    fun openUpdateDialog(config: PublicAppConfig) {
        _updateDialogConfig.value = config
    }

    fun dismissUpdateDialog() {
        _updateDialogConfig.value = null
    }

    fun checkForAppUpdate(isAdmin: Boolean = false) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            _updateCheckStatus.value = "সার্ভার থেকে লেটেস্ট ভার্সন যাচাই করা হচ্ছে..."
            _updateCheckIsError.value = false
            repository.fetchLatestPublicConfigFromServer()
                .onSuccess { fetched ->
                    val latest = fetched.config
                    if (fetched.existsOnServer) {
                        _freshPublicConfig.value = latest
                    }
                    val currentCode = com.example.BuildConfig.VERSION_CODE.toLong()
                    val currentName = com.example.BuildConfig.VERSION_NAME
                    val hasUpdate = fetched.existsOnServer && PrizeMatcher.isNewerAppVersion(
                        latestCode = latest.latestVersionCode,
                        latestName = latest.latestVersionName,
                        currentCode = currentCode,
                        currentName = currentName
                    )
                    when {
                        !fetched.existsOnServer -> {
                            val msg = if (isAdmin) {
                                "সার্ভারে এখনো কোনো আপডেট তথ্য সেভ করা হয়নি। এডমিন প্যানেল → সেটিংস থেকে Version Code ও APK লিংক সেভ করুন।"
                            } else {
                                "বর্তমানে কোনো নতুন আপডেট প্রকাশ করা হয়নি (v$currentName)।"
                            }
                            _updateCheckStatus.value = msg
                            _updateCheckIsError.value = isAdmin
                            _statusMessage.value = msg
                        }
                        hasUpdate -> {
                            _updateDialogConfig.value = latest
                            val msg = "নতুন ভার্সন v${latest.latestVersionName} (কোড ${PrizeMatcher.toBengaliDigits(latest.latestVersionCode.toString())}) পাওয়া গেছে!"
                            _updateCheckStatus.value = msg
                            _updateCheckIsError.value = false
                            _statusMessage.value = msg
                        }
                        else -> {
                            val msg = "সার্ভার যাচাই সম্পন্ন: আপনি লেটেস্ট ভার্সন v$currentName (সার্ভার: v${latest.latestVersionName}, কোড ${PrizeMatcher.toBengaliDigits(latest.latestVersionCode.toString())}) ব্যবহার করছেন।"
                            _updateCheckStatus.value = msg
                            _updateCheckIsError.value = false
                            _statusMessage.value = msg
                        }
                    }
                }
                .onFailure { err ->
                    val msg = err.message?.takeIf { it.isNotBlank() && it.contains(Regex("[\u0980-\u09FF]")) }
                        ?: "আপডেট যাচাই করা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।"
                    _updateCheckStatus.value = msg
                    _updateCheckIsError.value = true
                    _statusMessage.value = msg
                }
            _isCheckingUpdate.value = false
        }
    }

    fun checkPrizeBonds() {
        val parsed = PrizeMatcher.parseBondInput(_searchInput.value)
        if (parsed.isEmpty()) {
            _statusMessage.value = "সঠিক ৭ ডিজিটের প্রাইজবন্ড নাম্বার লিখুন (বাংলা বা ইংরেজি সংখ্যা)।"
            return
        }
        val currentDraws = (drawsState.value as? UiState.Success)?.data.orEmpty()
        val filter = _selectedDrawFilter.value
        val drawsToCheck = if (filter != null) {
            currentDraws.filter { it.drawNumber == filter }
        } else {
            currentDraws
        }
        val matches = PrizeMatcher.checkNumbers(parsed, drawsToCheck)
        _checkResult.value = PrizeCheckResult(
            checkedNumbers = parsed,
            matches = matches,
            drawCountSearched = drawsToCheck.size
        )
    }

    fun createMarketplaceListing(
        bondNumber: String,
        drawNumber: Long,
        prizeRank: String,
        prizeAmount: Long,
        askingPrice: Long,
        sellerName: String,
        sellerPhone: String,
        note: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createMarketplaceListing(
                bondNumberRaw = bondNumber,
                drawNumber = drawNumber,
                prizeRank = prizeRank,
                prizeAmount = prizeAmount,
                askingPrice = askingPrice,
                sellerName = sellerName,
                sellerPhone = sellerPhone,
                note = note
            )
            result.onSuccess {
                _statusMessage.value = "বিজয়ী বন্ডের বিজ্ঞাপন সফলভাবে প্রকাশ হয়েছে!"
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "বিজ্ঞাপন প্রকাশ করা যায়নি"
            }
        }
    }

    fun markListingSold(listingId: String) {
        viewModelScope.launch {
            repository.markListingSold(listingId)
                .onSuccess { _statusMessage.value = "বিজ্ঞাপনটি 'বিক্রিত' হিসেবে চিহ্নিত করা হয়েছে।" }
                .onFailure { _statusMessage.value = it.message ?: "আপডেট করা যায়নি" }
        }
    }

    fun deleteListing(listingId: String) {
        viewModelScope.launch {
            repository.deleteListing(listingId)
                .onSuccess { _statusMessage.value = "বিজ্ঞাপন মুছে ফেলা হয়েছে।" }
                .onFailure { _statusMessage.value = it.message ?: "মুছে ফেলা যায়নি" }
        }
    }
}
