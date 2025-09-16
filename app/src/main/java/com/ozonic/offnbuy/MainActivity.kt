package com.ozonic.offnbuy

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.ozonic.offnbuy.di.AppModule
import com.ozonic.offnbuy.di.DataModule
import com.ozonic.offnbuy.domain.model.NavigationItem
import com.ozonic.offnbuy.domain.repository.NotificationRepository
import com.ozonic.offnbuy.presentation.viewmodel.AuthViewModel
import com.ozonic.offnbuy.presentation.viewmodel.AuthViewModelFactory
import com.ozonic.offnbuy.presentation.viewmodel.SettingsViewModel
import com.ozonic.offnbuy.presentation.viewmodel.SettingsViewModelFactory
import com.ozonic.offnbuy.ui.LocalSnackbarHostState
import com.ozonic.offnbuy.ui.screens.MainScreen
import com.ozonic.offnbuy.util.InAppUpdateManager
import com.ozonic.offnbuy.util.NotificationSyncManager
import com.ozonic.offnbuy.util.ShareHandler
import com.ozonic.offnbuy.util.UpdateState
import com.ozonic.offnbuy.util.UserDataManager
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var inAppUpdateManager: InAppUpdateManager
    private var initialRoute by mutableStateOf<String?>(null)
    private lateinit var notificationRepository: NotificationRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        inAppUpdateManager = InAppUpdateManager(this)
        lifecycle.addObserver(inAppUpdateManager)

        // --- Manager Initializations ---
        val authRepository = DataModule.provideAuthRepository()
        val userDataRepository = DataModule.provideUserDataRepository(applicationContext)
        notificationRepository = DataModule.provideNotificationRepository(applicationContext)

        val userDataManager = UserDataManager(
            scope = lifecycleScope,
            authRepository = authRepository,
            userDataRepository = userDataRepository
        )
        userDataManager.start()

        val notificationSyncManager = NotificationSyncManager(
            notificationRepository = notificationRepository
        )
        notificationSyncManager.start()
        // --- End Manager Initializations ---

        val sharedPrefManager = AppModule.provideSharedPrefManager(this)

        handleIntent(intent)
        checkForInstallReferrer()

        setContent {
            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }

            val updateState by inAppUpdateManager.updateState.collectAsState()
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModelFactory(
                    authRepository = authRepository,
                    userDataRepository = userDataRepository,
                    sharedPrefManager = sharedPrefManager
                )
            )
            val authStatus by authViewModel.authStatus.collectAsState()

            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModelFactory(
                    application = applicationContext as Application,
                    sharedPrefManager = sharedPrefManager
                )
            )

            DisposableEffect(lifecycle) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        settingsViewModel.checkNotificationStatus()
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { isGranted: Boolean ->
                    sharedPrefManager.setHasAskedForNotifications(true)
                }
            )

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !sharedPrefManager.hasAskedForNotifications()) {
                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            LaunchedEffect(updateState) {
                if (updateState is UpdateState.UpdateReadyToInstall) {
                    val result = snackbarHostState.showSnackbar(
                        message = "A new update is ready to install.",
                        actionLabel = "Restart",
                        duration = SnackbarDuration.Indefinite
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        (updateState as UpdateState.UpdateReadyToInstall).manager.completeUpdate()
                    }
                }
            }

            CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
                MainScreen(
                    navController = navController,
                    authViewModel = authViewModel,
                    settingsViewModel = settingsViewModel,
                    initialRoute = initialRoute,
                    onInitialRouteHandled = { initialRoute = null },
                    authStatus = authStatus
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppState.isInForeground = true
    }

    override fun onStop() {
        super.onStop()
        AppState.isInForeground = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val extras = intent?.extras

        if (intent?.action == Intent.ACTION_SEND && "text/plain" == intent.type || "image/*" == intent?.type) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)

            if (!sharedText.isNullOrBlank()) {
                // Pass the URL to our handler
                ShareHandler.handleShare(sharedText)
                // Set the route to the standard Links screen
                initialRoute = NavigationItem.Links.route
                return
            }
        }

        val dealId = extras?.getString("deal_id")
        val destinationType = extras?.getString("type")

        if (!dealId.isNullOrBlank()) {
            lifecycleScope.launch {
                notificationRepository.markAsSeen(dealId)
            }
        }

        val route = when {
            !dealId.isNullOrBlank() -> NavigationItem.DealDetailScreen.withArgs(dealId)
            destinationType == "wallet" -> NavigationItem.Wallet.route
            else -> null
        }

        if (route != null) {
            initialRoute = route
        }
    }

    private fun checkForInstallReferrer() {
        val sharedPrefManager = AppModule.provideSharedPrefManager(this)
        // Only check if we haven't already saved a referrer
        if (sharedPrefManager.getInstallReferrer().isNotBlank()) {
            return
        }

        val referrerClient = InstallReferrerClient.newBuilder(this).build()
        referrerClient.startConnection(object : InstallReferrerStateListener {
            override fun onInstallReferrerSetupFinished(responseCode: Int) {
                if (responseCode == InstallReferrerClient.InstallReferrerResponse.OK) {
                    val response = referrerClient.installReferrer
                    val referrerId = response.installReferrer
                    if (referrerId.isNotBlank()) {
                        sharedPrefManager.saveInstallReferrer(referrerId)
                    }
                }
                referrerClient.endConnection()
            }
            override fun onInstallReferrerServiceDisconnected() {
                // Try to reconnect or handle the disconnection
            }
        })
    }
}

object AppState {
    var isInForeground = false
}