package com.ozonic.offnbuy.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.ozonic.offnbuy.domain.model.Deal
import com.ozonic.offnbuy.domain.usecase.GetDealsUseCase
import com.ozonic.offnbuy.util.SharedPrefManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * ViewModel for the deals screen.
 * This ViewModel handles fetching, displaying, and refreshing the list of deals.
 * It also listens for new deals in real-time to notify the user.
 */
class DealsViewModel(
    private val getDealsUseCase: GetDealsUseCase,
    private val sharedPrefManager: SharedPrefManager
) : ViewModel() {

    // Main state flows for the UI
    private val _deals = MutableStateFlow<List<Deal>>(emptyList())
    val deals: StateFlow<List<Deal>> = _deals

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _isInitialLoad = MutableStateFlow(true)
    val isInitialLoad: StateFlow<Boolean> = _isInitialLoad

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    private val _hasMoreItems = MutableStateFlow(true)
    val hasMoreItems: StateFlow<Boolean> = _hasMoreItems

    // State flows for real-time updates and refresh logic
    private val _newDealAvailable = MutableStateFlow(false)
    val newDealAvailable: StateFlow<Boolean> = _newDealAvailable

    private val _refreshAvailable = MutableStateFlow(false)
    val refreshAvailable: StateFlow<Boolean> = _refreshAvailable

    // Internal state for pagination and listeners
    private var lastVisible: DocumentSnapshot? = null
    private var newDealsListener: ListenerRegistration? = null

    init {
        viewModelScope.launch {
            _isInitialLoad.value = true
            // Check the initial state of the local database
            val initialDeals = getDealsUseCase.execute().first()
            if (initialDeals.isEmpty()) {
                // If the database is empty (e.g., first launch), fetch the first page of deals.
                try {
                    val next = getDealsUseCase.sync(null)
                    lastVisible = next
                    _hasMoreItems.value = next != null
                } catch (e: Exception) {
                    // Handle potential network errors
                }
            }
            _isInitialLoad.value = false
        }

        // Observe the database for UI updates
        viewModelScope.launch {
            getDealsUseCase.execute()
                .catch { /* Handle errors */ }
                .collect { dealList ->
                    _deals.value = dealList
                    if (dealList.isNotEmpty()) {
                        listenForNewDeals(dealList)
                    }
                }
        }
    }

    fun resetRefreshAvailable(){
        _refreshAvailable.value = false
    }

    /**
     * Listens for new deals in real-time that are newer than the latest one displayed.
     */
    private fun listenForNewDeals(currentDeals: List<Deal>) {
        val latestTimeStamp = currentDeals.firstOrNull()?.posted_on
        if (latestTimeStamp != null) {
            newDealsListener?.remove() // Remove previous listener
            newDealsListener = getDealsUseCase.listenForNewDeals(latestTimeStamp) { newDeal ->
                // Check if the new deal is not already in the list
                if (currentDeals.none { it.deal_id == newDeal.deal_id }) {
                    _newDealAvailable.value = true
                }
            }
        }
    }

    /**
     * Loads the next page of deals from the remote data source.
     */
    fun loadMoreDeals() {
        if (_isLoading.value || !_hasMoreItems.value) return
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val next = getDealsUseCase.sync(lastVisible)
                lastVisible = next
                _hasMoreItems.value = next != null
            } catch (e: Exception) {
                // Handle error
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Refreshes the deals from the remote data source, fetching the newest items.
     */
    fun refreshDeals() {
        if (_isRefreshing.value) return

        _isRefreshing.value = true
        _newDealAvailable.value = false

        viewModelScope.launch {
            try {
                val latestLocalDeal = getDealsUseCase.getLatestDeal()
                val timestampToCheck = latestLocalDeal?.posted_on ?: "0"
                val newDealsCount = getDealsUseCase.getNewDealsCount(timestampToCheck)

                if (newDealsCount > 100) {
                    getDealsUseCase.clearAllDeals()
                    lastVisible = null
                    val next = getDealsUseCase.sync(null)
                    lastVisible = next
                    _hasMoreItems.value = next != null
                } else {
                    getDealsUseCase.refresh()
                }
                _refreshAvailable.value = true
            } catch (e: Exception) {
                // Handle error
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    override fun onCleared() {
        newDealsListener?.remove()
        super.onCleared()
    }
}