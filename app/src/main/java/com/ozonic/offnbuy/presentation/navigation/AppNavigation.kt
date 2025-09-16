package com.ozonic.offnbuy.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import com.ozonic.offnbuy.di.AppModule
import com.ozonic.offnbuy.di.ViewModelModule
import com.ozonic.offnbuy.domain.model.ContentType
import com.ozonic.offnbuy.domain.model.NavigationItem
import com.ozonic.offnbuy.domain.model.Routes
import com.ozonic.offnbuy.presentation.viewmodel.*
import com.ozonic.offnbuy.ui.screens.AuthScreen
import com.ozonic.offnbuy.ui.screens.ContentScreen
import com.ozonic.offnbuy.ui.screens.DealDetailScreen
import com.ozonic.offnbuy.ui.screens.DealsScreen
import com.ozonic.offnbuy.ui.screens.EditProfileScreen
import com.ozonic.offnbuy.ui.screens.GenerateLinkScreen
import com.ozonic.offnbuy.ui.screens.NotificationScreen
import com.ozonic.offnbuy.ui.screens.ProfileScreen
import com.ozonic.offnbuy.ui.screens.SearchScreen
import com.ozonic.offnbuy.ui.screens.WalletScreen

@Composable
fun AppNavigation(
    navHostController: NavHostController,
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel,
    settingsViewModel: SettingsViewModel,
    startRoute: String?,
    onStartRouteHandled: () -> Unit,
    authStatus: AuthState
) {
    val context = LocalContext.current

    val dealsViewModel: DealsViewModel = viewModel(factory = DealsViewModelFactory(ViewModelModule.provideGetDealsUseCase(context), context))
    val gridState = rememberLazyGridState()

    LaunchedEffect(startRoute, authStatus) {
        // Only navigate if we have a route AND authentication is complete.
        if (startRoute != null) {

            if (startRoute == "wallet" && authStatus is AuthState.Authenticated) {
                navHostController.navigate(startRoute)
                onStartRouteHandled()
            } else if (startRoute.startsWith("dealDetail")) {
                navHostController.navigate(startRoute)
                onStartRouteHandled()
            } else if(startRoute == Routes.Links.route){
                navHostController.navigate(startRoute)
                onStartRouteHandled()
            }
        }
    }

    DisposableEffect(Unit) {
        val analytics = FirebaseAnalytics.getInstance(context)
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW) {
                param(FirebaseAnalytics.Param.SCREEN_NAME, destination.route ?: "Unknown")
                param(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
            }
        }
        navHostController.addOnDestinationChangedListener(listener)
        onDispose {
            navHostController.removeOnDestinationChangedListener(listener)
        }
    }

    NavHost(
        navController = navHostController,
        startDestination = NavigationItem.Home.route,
        modifier = modifier
    ) {
        composable(NavigationItem.Home.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }) {
            DealsScreen(navController = navHostController, viewModel = dealsViewModel, gridState = gridState)
        }
        composable(NavigationItem.Search.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }
        ) {
            SearchScreen(navController = navHostController)
        }
        composable(NavigationItem.Notifications.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }) {
            NotificationScreen(navController = navHostController)
        }
        composable(NavigationItem.Profile.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }) {
            ProfileScreen(
                navController = navHostController,
                authViewModel = authViewModel,
                settingsViewModel = settingsViewModel,
                authStatus = authStatus
            )
        }
        composable(NavigationItem.Links.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }) {
            GenerateLinkScreen(navController = navHostController, authViewModel = authViewModel)
        }
        composable(
            route = NavigationItem.DealDetailScreen.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            arguments = NavigationItem.DealDetailScreen.arguments
        ) { backStackEntry ->
            val dealIdArg = backStackEntry.arguments?.getString("dealId")
            if (dealIdArg != null) {
                DealDetailScreen(dealId = dealIdArg, navController = navHostController)
            }
        }
        composable(NavigationItem.Wallet.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }) {
            WalletScreen(navController = navHostController)
        }
        composable(
            route = NavigationItem.ContentScreen.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            arguments = NavigationItem.ContentScreen.arguments
        ) { backStackEntry ->
            val contentTypeArg = backStackEntry.arguments?.getString("contentType")
            val contentType = when (contentTypeArg) {
                ContentType.TermsAndConditions.route -> ContentType.TermsAndConditions
                ContentType.PrivacyPolicy.route -> ContentType.PrivacyPolicy
                else -> ContentType.HelpAndSupport
            }
            ContentScreen(contentType = contentType, navController = navHostController)
        }
        composable(NavigationItem.AuthScreen.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }) {
            AuthScreen(
                navController = navHostController,
                authViewModel = authViewModel,
                onAuthComplete = { navHostController.popBackStack() }
            )
        }
        composable(NavigationItem.EditProfileScreen.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }) {
            EditProfileScreen(navController = navHostController, authViewModel = authViewModel)
        }
    }
}