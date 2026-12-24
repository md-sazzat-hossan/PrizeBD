package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.ADMIN_EMAIL
import com.example.data.NotificationHelper
import com.example.data.PrizeBondRepository
import com.example.data.PrizeMatcher
import com.example.ui.AdminViewModel
import com.example.ui.AppViewModel
import com.example.ui.UserVaultViewModel
import com.example.ui.components.AppUpdateDialog
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.BondVaultScreen
import com.example.ui.screens.DrawsAndPortalScreen
import com.example.ui.screens.MarketplaceAuthGateScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.PrizeCheckScreen
import com.example.ui.screens.VaultAuthGateScreen
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald900
import com.example.ui.theme.PrizeBondTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    NavTab("চেক", Icons.Rounded.Search, Icons.Outlined.Search, "nav_check"),
    NavTab("আমার বন্ড", Icons.Rounded.Savings, Icons.Outlined.Savings, "nav_vault"),
    NavTab("কেনাবেচা", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_market"),
    NavTab("ফলাফল", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_draws")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = PrizeBondRepository(applicationContext)
        setContent {
            PrizeBondTheme {
                PrizeBondAppRoot(repository = repository)
            }
        }
    }
}

@Composable
private fun PrizeBondAppRoot(repository: PrizeBondRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            NotificationHelper.ensureChannel(context.applicationContext)
        }
    }

    val appViewModel: AppViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AppViewModel(repository) }
        }
    )

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(currentUser?.uid) {
        appViewModel.setSignedInUid(currentUser?.uid)
    }

    val isAdmin = currentUser?.let {
        it.email.equals(ADMIN_EMAIL, ignoreCase = true) && it.isEmailVerified
    } == true

    var selectedTab by remember { mutableIntStateOf(0) }
    var showingAdminPanel by remember { mutableStateOf(false) }

    val drawsState by appViewModel.drawsState.collectAsStateWithLifecycle()
    val publicConfig by appViewModel.publicConfigState.collectAsStateWithLifecycle()
    val marketplaceState by appViewModel.marketplaceState.collectAsStateWithLifecycle()
    val searchInput by appViewModel.searchInput.collectAsStateWithLifecycle()
    val selectedDrawFilter by appViewModel.selectedDrawFilter.collectAsStateWithLifecycle()
    val checkResult by appViewModel.checkResult.collectAsStateWithLifecycle()
    val appMessage by appViewModel.statusMessage.collectAsStateWithLifecycle()
    val isCheckingUpdate by appViewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val updateCheckStatus by appViewModel.updateCheckStatus.collectAsStateWithLifecycle()
    val updateCheckIsError by appViewModel.updateCheckIsError.collectAsStateWithLifecycle()
    val updateDialogConfig by appViewModel.updateDialogConfig.collectAsStateWithLifecycle()
    var hasAutoShownForceUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(publicConfig.latestVersionCode, publicConfig.latestVersionName, publicConfig.forceUpdate) {
        val hasNewer = PrizeMatcher.isNewerAppVersion(
            latestCode = publicConfig.latestVersionCode,
            latestName = publicConfig.latestVersionName,
            currentCode = BuildConfig.VERSION_CODE.toLong(),
            currentName = BuildConfig.VERSION_NAME
        )
        if (!hasAutoShownForceUpdate && publicConfig.forceUpdate && hasNewer) {
            hasAutoShownForceUpdate = true
            appViewModel.openUpdateDialog(publicConfig)
        }
    }

    LaunchedEffect(appMessage) {
        appMessage?.let {
            snackbarHostState.showSnackbar(it)
            appViewModel.clearStatusMessage()
        }
    }

    // If Admin Panel is active (only allowed when verified admin is signed in)
    if (showingAdminPanel && isAdmin && currentUser != null) {
        val adminUid = currentUser!!.uid
        key("admin_$adminUid") {
            val adminViewModel: AdminViewModel = viewModel(
                key = "admin_$adminUid",
                factory = viewModelFactory {
                    initializer { AdminViewModel(repository) }
                }
            )
            AdminPanelScreen(
                adminViewModel = adminViewModel,
                publicConfig = publicConfig,
                onBack = { showingAdminPanel = false }
            )
        }
        return
    }

    // Signed-in UID-scoped ViewModel (null when guest)
    val vaultViewModel: UserVaultViewModel? = currentUser?.uid?.let { uid ->
        key(uid) {
            val vm: UserVaultViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer { UserVaultViewModel(uid, repository, context.applicationContext) }
                }
            )
            LaunchedEffect(uid) {
                vm.observeMatchesWith(appViewModel.drawsState)
                vm.observeMarketplaceAlerts(appViewModel.marketplaceState)
            }
            vm
        }
    }

    val vaultFeedback = vaultViewModel?.feedbackMessage?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(vaultFeedback) {
        vaultFeedback?.let {
            snackbarHostState.showSnackbar(it)
            vaultViewModel.clearFeedback()
        }
    }

    val profile = vaultViewModel?.profileState?.collectAsStateWithLifecycle()?.value
    val bondsState = vaultViewModel?.bondsState?.collectAsStateWithLifecycle()?.value
    val matches = vaultViewModel?.matches?.collectAsStateWithLifecycle()?.value.orEmpty()
    val notifications = vaultViewModel?.notificationsState?.collectAsStateWithLifecycle()?.value.orEmpty()
    val myPaidRequests = vaultViewModel?.myPaidRequestsState?.collectAsStateWithLifecycle()?.value.orEmpty()
    val myListings = vaultViewModel?.myListingsState?.collectAsStateWithLifecycle()?.value.orEmpty()
    val vaultBusy = vaultViewModel?.isBusy?.collectAsStateWithLifecycle()?.value ?: false

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        mainTabs.forEachIndexed { index, tab ->
                            val selected = selectedTab == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Emerald900,
                                    selectedTextColor = Emerald900,
                                    indicatorColor = Emerald100
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                color = MaterialTheme.colorScheme.background
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            mainTabs.forEachIndexed { index, tab ->
                                val selected = selectedTab == index
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = index },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when (selectedTab) {
                            0 -> PrizeCheckScreen(
                                searchInput = searchInput,
                                selectedDrawFilter = selectedDrawFilter,
                                drawsState = drawsState,
                                checkResult = checkResult,
                                publicConfig = publicConfig,
                                isSignedIn = currentUser != null,
                                userDisplayName = currentUser?.displayName ?: currentUser?.email?.substringBefore("@"),
                                onSearchInputChange = appViewModel::updateSearchInput,
                                onSelectDrawFilter = appViewModel::selectDrawFilter,
                                onCheckClick = appViewModel::checkPrizeBonds,
                                onClearResult = appViewModel::clearCheckResult,
                                onAuthSuccess = {
                                    currentUser = Firebase.auth.currentUser
                                    appViewModel.showMessage("সফলভাবে Google সাইন-ইন হয়েছে!")
                                },
                                onAuthError = { msg -> appViewModel.showMessage(msg) },
                                onOpenVault = { selectedTab = 1 },
                                onOpenUpdateDialog = { appViewModel.openUpdateDialog(publicConfig) }
                            )

                            1 -> if (currentUser == null || vaultViewModel == null || bondsState == null) {
                                VaultAuthGateScreen(
                                    onAuthSuccess = {
                                        currentUser = Firebase.auth.currentUser
                                        appViewModel.showMessage("স্বাগতম! আপনার বন্ড ভল্ট প্রস্তুত।")
                                    },
                                    onAuthError = { msg -> appViewModel.showMessage(msg) }
                                )
                            } else {
                                BondVaultScreen(
                                    profile = profile,
                                    bondsState = bondsState,
                                    matches = matches,
                                    notifications = notifications,
                                    myPaidRequests = myPaidRequests,
                                    publicConfig = publicConfig,
                                    isBusy = vaultBusy,
                                    onAddBonds = vaultViewModel::addBonds,
                                    onDeleteBond = vaultViewModel::deleteBond,
                                    onSavePhone = vaultViewModel::savePhone,
                                    onSubmitPaidMode = vaultViewModel::submitPaidMode,
                                    onApplyReferralCode = vaultViewModel::applyReferralCode,
                                    onClaimReferralReward = vaultViewModel::claimReferralReward,
                                    onMarkNotificationRead = vaultViewModel::markNotificationRead
                                )
                            }

                            2 -> if (currentUser == null) {
                                MarketplaceAuthGateScreen(
                                    onAuthSuccess = {
                                        currentUser = Firebase.auth.currentUser
                                        appViewModel.showMessage("স্বাগতম! এখন আপনি কেনাবেচা ফিচার ব্যবহার করতে পারবেন।")
                                    },
                                    onAuthError = { msg -> appViewModel.showMessage(msg) }
                                )
                            } else {
                                MarketplaceScreen(
                                    listingsState = marketplaceState,
                                    myListings = myListings,
                                    currentUserId = currentUser?.uid,
                                    defaultSellerName = profile?.displayName ?: currentUser?.displayName.orEmpty(),
                                    defaultSellerPhone = profile?.phone.orEmpty(),
                                    onCreateListing = appViewModel::createMarketplaceListing,
                                    onMarkSold = appViewModel::markListingSold,
                                    onDeleteListing = appViewModel::deleteListing,
                                    onRequireSignIn = {
                                        appViewModel.showMessage("বিজ্ঞাপন দিতে অনুগ্রহ করে Google সাইন-ইন করুন।")
                                    }
                                )
                            }

                            3 -> DrawsAndPortalScreen(
                                drawsState = drawsState,
                                publicConfig = publicConfig,
                                isCheckingUpdate = isCheckingUpdate,
                                updateCheckStatus = updateCheckStatus,
                                updateCheckIsError = updateCheckIsError,
                                userEmail = currentUser?.email,
                                userName = profile?.displayName ?: currentUser?.displayName,
                                isAdmin = isAdmin,
                                onAuthSuccess = {
                                    currentUser = Firebase.auth.currentUser
                                    appViewModel.showMessage("সফলভাবে Google সাইন-ইন হয়েছে!")
                                },
                                onAuthError = { msg -> appViewModel.showMessage(msg) },
                                onSignOut = {
                                    signOut(
                                        credentialManager = CredentialManager.create(context),
                                        scope = scope,
                                        onSignOutComplete = {
                                            showingAdminPanel = false
                                            currentUser = null
                                            appViewModel.showMessage("সফলভাবে লগআউট হয়েছে।")
                                        }
                                    )
                                },
                                onOpenAdminPanel = { showingAdminPanel = true },
                                onCheckForUpdate = { appViewModel.checkForAppUpdate(isAdmin = isAdmin) },
                                onOpenUpdateDialog = { appViewModel.openUpdateDialog(publicConfig) }
                            )
                        }
                    }
                }
            }
        }

        updateDialogConfig?.let { configToInstall ->
            AppUpdateDialog(
                config = configToInstall,
                onDismiss = appViewModel::dismissUpdateDialog,
                onLaunchFailed = { msg -> appViewModel.showMessage(msg) }
            )
        }
    }
}
