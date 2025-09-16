package com.ozonic.offnbuy.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import com.ozonic.offnbuy.presentation.navigation.AppNavigation
import com.ozonic.offnbuy.presentation.theme.OffnBuyTheme
import com.ozonic.offnbuy.presentation.viewmodel.AuthState
import com.ozonic.offnbuy.presentation.viewmodel.AuthViewModel
import com.ozonic.offnbuy.presentation.viewmodel.SettingsViewModel

@Composable
fun MainScreen(
    navController: NavHostController,
    authViewModel: AuthViewModel,
    settingsViewModel: SettingsViewModel,
    initialRoute: String?,
    onInitialRouteHandled: () -> Unit,
    authStatus: AuthState
) {
    val settingsState by settingsViewModel.settingsState.collectAsState()

    OffnBuyTheme(darkTheme = settingsState.isDarkMode, dynamicColor = settingsState.isDynamicColor) {
        AppNavigation(navHostController = navController, authViewModel = authViewModel, settingsViewModel = settingsViewModel,startRoute = initialRoute,
            onStartRouteHandled = onInitialRouteHandled, authStatus = authStatus)
    }
}