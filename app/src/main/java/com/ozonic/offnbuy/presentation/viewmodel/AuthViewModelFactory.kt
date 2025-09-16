package com.ozonic.offnbuy.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ozonic.offnbuy.domain.repository.AuthRepository
import com.ozonic.offnbuy.domain.repository.UserDataRepository
import com.ozonic.offnbuy.util.SharedPrefManager

@Suppress("UNCHECKED_CAST")
class AuthViewModelFactory(
    private val authRepository: AuthRepository,
    private val userDataRepository: UserDataRepository,
    private val sharedPrefManager: SharedPrefManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            return AuthViewModel(
                authRepository = authRepository,
                userDataRepository = userDataRepository,
                sharedPrefManager = sharedPrefManager
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}