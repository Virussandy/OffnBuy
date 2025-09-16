package com.ozonic.offnbuy.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozonic.offnbuy.data.local.dao.NotifiedDealDao
import com.ozonic.offnbuy.domain.model.NotifiedDeal
import com.ozonic.offnbuy.domain.usecase.GetNotificationsUseCase
import com.ozonic.offnbuy.util.SharedPrefManager
import com.ozonic.offnbuy.util.getRelativeDateHeader
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
sealed class NotificationListItem {
    data class Header(val date: String) : NotificationListItem()
    data class DealItem(val deal: NotifiedDeal) : NotificationListItem()
}

class NotificationViewModel(
    private val getNotificationsUseCase: GetNotificationsUseCase,
    private val notifiedDealDao: NotifiedDealDao,
    private val sharedPrefManager: SharedPrefManager
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _hasMoreItems = MutableStateFlow(true)
    val hasMoreItems: StateFlow<Boolean> = _hasMoreItems.asStateFlow()

    private val _notifiedDeals = MutableStateFlow<List<NotifiedDeal>>(emptyList())

    // This combines the raw list with seen status and groups it by date
    val groupedNotifications: StateFlow<List<NotificationListItem>> =
        combine(_notifiedDeals, sharedPrefManager.seenDealIdsFlow) { deals, seenIds ->
            val dealsWithSeenStatus = deals.map { it.copy(isSeen = seenIds.contains(it.deal_id)) }
            groupDealsByDate(dealsWithSeenStatus)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unseenCount: StateFlow<Int> = combine(
        getNotificationsUseCase.execute(), // Observe all deals for the count
        sharedPrefManager.seenDealIdsFlow
    ) { allDeals, seenIds ->
        allDeals.count { !seenIds.contains(it.deal_id) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        loadMoreNotifications() // Load the first page
    }

    fun loadMoreNotifications() {
        if (_isLoading.value || !_hasMoreItems.value) return

        viewModelScope.launch {
            _isLoading.value = true
            val currentPage = _notifiedDeals.value.size
            val newDeals = notifiedDealDao.getNotificationsPaginated(limit = 10, offset = currentPage)
                .map { it.toDomainModel() }

            if (newDeals.isNotEmpty()) {
                _notifiedDeals.value += newDeals
            } else {
                _hasMoreItems.value = false
            }
            _isLoading.value = false
        }
    }

    private fun groupDealsByDate(deals: List<NotifiedDeal>): List<NotificationListItem> {
        if (deals.isEmpty()) return emptyList()

        val groupedList = mutableListOf<NotificationListItem>()
        var lastHeader = ""

        deals.forEach { deal ->
            val currentHeader = getRelativeDateHeader(deal.timestamp)
            if (currentHeader != lastHeader) {
                groupedList.add(NotificationListItem.Header(currentHeader))
                lastHeader = currentHeader
            }
            groupedList.add(NotificationListItem.DealItem(deal))
        }
        return groupedList
    }

    fun markAsSeen(dealId: String) {
        viewModelScope.launch {
            getNotificationsUseCase.markAsSeen(dealId)
        }
    }

    fun markAllAsSeen() {
        viewModelScope.launch {
            val allDealIds = getNotificationsUseCase.execute().first().map { it.deal_id }
            getNotificationsUseCase.markAllAsSeen(allDealIds)
        }
    }
}