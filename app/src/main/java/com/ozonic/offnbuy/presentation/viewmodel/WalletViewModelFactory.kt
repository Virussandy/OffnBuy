package com.ozonic.offnbuy.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ozonic.offnbuy.domain.repository.AuthRepository
import com.ozonic.offnbuy.domain.repository.SupportedStoreRepository
import com.ozonic.offnbuy.domain.repository.UserDataRepository

@Suppress("UNCHECKED_CAST")
class WalletViewModelFactory(
    private val userDataRepository: UserDataRepository,
    private val supportedStoreRepository: SupportedStoreRepository,
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WalletViewModel::class.java)) {
            return WalletViewModel(userDataRepository, supportedStoreRepository, authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}