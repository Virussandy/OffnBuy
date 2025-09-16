package com.ozonic.offnbuy.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.analytics.analytics
import com.google.firebase.analytics.logEvent
import com.ozonic.offnbuy.data.remote.dto.ApiResponse
import com.ozonic.offnbuy.domain.model.SupportedStore
import com.ozonic.offnbuy.domain.repository.AuthRepository
import com.ozonic.offnbuy.domain.repository.LinkRepository
import com.ozonic.offnbuy.domain.repository.SupportedStoreRepository
import com.ozonic.offnbuy.domain.repository.UserDataRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.net.URI

class LinkViewModel(
    private val linkRepository: LinkRepository,
    private val userDataRepository: UserDataRepository,
    private val supportedStoreRepository: SupportedStoreRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _dialogState = MutableStateFlow<ApiResponse?>(null)
    val dialogState: StateFlow<ApiResponse?> = _dialogState.asStateFlow()

    val supportedStores: StateFlow<List<SupportedStore>> =
        supportedStoreRepository.getStores()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            supportedStoreRepository.syncStores()
        }
    }

    fun generateLink(productLink: String) {
        viewModelScope.launch {
            val userId = authRepository.getAuthStateStream().first()?.uid ?: return@launch
            _isLoading.value = true
            try {
                val response = linkRepository.generateLink(productLink)
                if (response.success == 1 && response.data != null && !response.data.startsWith("We could not locate")) {
                    logLinkGenerationEvent("success", productLink)
                    userDataRepository.addGeneratedLink(userId, response.data)
                } else {
                    logLinkGenerationEvent("failure", productLink)
                }
                _dialogState.value = response
            } catch (e: Exception) {
                _dialogState.value = ApiResponse(success = 0, message = "An unexpected error occurred.")
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun logLinkGenerationEvent(status: String, productLink: String) {
        Firebase.analytics.logEvent("generate_link") {
            param("link_status", status)
            try {
                val domain = URI(productLink).host ?: "unknown"
                param("original_domain", domain)
            } catch (e: Exception) {
                param("original_domain", "invalid")
            }
        }
    }

    fun onDialogDismiss() {
        _dialogState.value = null
    }
}