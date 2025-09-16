package com.ozonic.offnbuy.presentation.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.ozonic.offnbuy.domain.model.SupportedStore
import com.ozonic.offnbuy.domain.model.WalletSummary
import com.ozonic.offnbuy.domain.model.WalletTransaction
import com.ozonic.offnbuy.domain.model.WithdrawalHistory
import com.ozonic.offnbuy.domain.repository.AuthRepository
import com.ozonic.offnbuy.domain.repository.SupportedStoreRepository
import com.ozonic.offnbuy.domain.repository.UserDataRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date

sealed interface WalletUiState {
    object Idle : WalletUiState
    object Loading : WalletUiState
    data class Error(val message: String) : WalletUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class WalletViewModel(
    private val userDataRepository: UserDataRepository,
    private val supportedStoreRepository: SupportedStoreRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<WalletUiState>(WalletUiState.Idle)
    val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()
    private val _selectedFilter = MutableStateFlow("All")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _minWithdrawalAmount = MutableStateFlow(100.0)
    val minWithdrawalAmount: StateFlow<Double> = _minWithdrawalAmount.asStateFlow()

    val walletSummary: StateFlow<WalletSummary?> = authRepository.getAuthStateStream()
        .flatMapLatest { user ->
            user?.uid?.let { userDataRepository.getWalletSummary(it) } ?: flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _orderTransactions: StateFlow<List<WalletTransaction>> = authRepository.getAuthStateStream()
        .flatMapLatest { user ->
            user?.uid?.let { userDataRepository.getWalletTransactions(it) } ?: flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredOrderTransactions: StateFlow<List<WalletTransaction>> =
        combine(_orderTransactions, _selectedFilter) { transactions, filter ->
            when (filter) {
                "Pending" -> transactions.filter { it.status == "Pending" }
                "Completed" -> transactions.filter { it.status == "Completed" }
                "Cancelled" -> transactions.filter { it.status == "Cancelled" }
                "Submitted" -> transactions.filter { it.status == "Submitted" }
                "Action Required" -> transactions.filter { it.status == "Action Required" }
                "Under Review" -> transactions.filter { it.status == "Under Review" }
                else -> transactions
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val withdrawalHistory: StateFlow<List<WithdrawalHistory>> = authRepository.getAuthStateStream()
        .flatMapLatest { user ->
            user?.uid?.let { userDataRepository.getWithdrawalHistory(it) } ?: flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val supportedStores: StateFlow<List<SupportedStore>> = supportedStoreRepository.getStores()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasPendingWithdrawal: StateFlow<Boolean> = authRepository.getAuthStateStream()
        .flatMapLatest { user ->
            user?.uid?.let { userDataRepository.hasPendingWithdrawal(it) } ?: flowOf(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        viewModelScope.launch {
            supportedStoreRepository.syncStores()
            try {
                val settingsDoc = FirebaseFirestore.getInstance()
                    .collection("app_settings").document("wallet").get().await()
                if (settingsDoc.exists()) {
                    _minWithdrawalAmount.value = settingsDoc.getDouble("minWithdrawal") ?: 100.0
                }
            } catch (e: Exception) {
                println("Could not fetch wallet settings: ${e.message}")
            }
        }
    }


    fun submitActionRequiredDetails(
        orderId: String,
        productName: String,
        price: Double,
        screenshotUri: Uri?
    ) {
        viewModelScope.launch {
            _uiState.value = WalletUiState.Loading
            val userId = authRepository.getAuthStateStream().first()?.uid
            if (userId == null) {
                _uiState.value = WalletUiState.Error("User not found.")
                return@launch
            }

            try {
                if (productName.isBlank() || price <= 0) {
                    throw IllegalArgumentException("A valid Product Name and Price are required.")
                }
                val screenshotUrl = screenshotUri?.let {
                    userDataRepository.uploadOrderScreenshot(userId, orderId, it)
                }
                userDataRepository.submitMissingOrderDetails(userId, orderId, productName, price, screenshotUrl)
                _uiState.value = WalletUiState.Idle
            } catch (e: Exception) {
                _uiState.value = WalletUiState.Error(e.message ?: "Failed to update details.")
            }
        }
    }

    fun setFilter(status: String) {
        _selectedFilter.value = status
    }

    fun submitInitialOrder(
        orderId: String,
        storeName: String,
        purchaseDate: Date,
        screenshotUri: Uri? // Add screenshot URI parameter
    ) {
        viewModelScope.launch {
            _uiState.value = WalletUiState.Loading
            val userId = authRepository.getAuthStateStream().first()?.uid ?: return@launch
            try {
                if ((orderId.isBlank() && screenshotUri == null) || storeName.isBlank()) {
                    throw IllegalArgumentException("Order ID or Screenshot, and Store are required.")
                }

                // Upload screenshot if it exists and get the URL
                val screenshotUrl = screenshotUri?.let {
                    userDataRepository.uploadOrderScreenshot(userId, orderId, it)
                }

                val transaction = WalletTransaction(
                    userId = userId,
                    orderId = orderId.trim(),
                    storeName = storeName,
                    purchaseDate = purchaseDate,
                    submittedAt = Date(),
                    updatedAt = Date(),
                    status = "Submitted",
                    orderScreenshotUrl = screenshotUrl // Save the URL
                )
                userDataRepository.submitOrderId(userId, transaction)
                _uiState.value = WalletUiState.Idle
            } catch (e: Exception) {
                _uiState.value = WalletUiState.Error(e.message ?: "Submission failed.")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val userId = authRepository.getAuthStateStream().first()?.uid ?: return@launch
            userDataRepository.deleteTransaction(userId, transactionId).onSuccess {
            }.onFailure {
                // Optionally handle the error, e.g., show a toast
            }
        }
    }

    fun requestWithdrawal(upiId: String, amount: Double) {
        viewModelScope.launch {
            _uiState.value = WalletUiState.Loading
            val user = authRepository.getAuthStateStream().first()
            if (user == null || user.isAnonymous) {
                _uiState.value = WalletUiState.Error("You must be logged in.")
                return@launch
            }

            try {
                if (!upiId.matches(Regex("[a-zA-Z0-9.\\-_]{2,256}@[a-zA-Z]{2,64}"))) {
                    throw IllegalArgumentException("Invalid UPI ID format.")
                }
                if (amount < _minWithdrawalAmount.value) {
                    throw IllegalArgumentException("Minimum withdrawal amount is ₹${_minWithdrawalAmount.value}.")
                }

                userDataRepository.requestWithdrawal(user.uid, user.displayName ?: "N/A", upiId, amount)
                _uiState.value = WalletUiState.Idle
            } catch (e: Exception) {
                _uiState.value = WalletUiState.Error(e.message ?: "Failed to request withdrawal.")
            }
        }
    }

    fun dismissError() {
        _uiState.value = WalletUiState.Idle
    }
}