package com.ozonic.offnbuy.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ozonic.offnbuy.domain.repository.AuthRepository
import com.ozonic.offnbuy.domain.repository.LinkRepository
import com.ozonic.offnbuy.domain.repository.SupportedStoreRepository
import com.ozonic.offnbuy.domain.repository.UserDataRepository

@Suppress("UNCHECKED_CAST")
class LinkViewModelFactory(
    private val linkRepository: LinkRepository,
    private val userDataRepository: UserDataRepository,
    private val supportedStoreRepository: SupportedStoreRepository,
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LinkViewModel::class.java)) {
            return LinkViewModel(
                linkRepository = linkRepository,
                userDataRepository = userDataRepository,
                supportedStoreRepository = supportedStoreRepository,
                authRepository = authRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}