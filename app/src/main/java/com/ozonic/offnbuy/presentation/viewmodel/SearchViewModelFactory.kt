package com.ozonic.offnbuy.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ozonic.offnbuy.domain.repository.SearchRepository
import com.ozonic.offnbuy.domain.usecase.SearchDealsUseCase

@Suppress("UNCHECKED_CAST")
class SearchViewModelFactory(
    private val searchDealsUseCase: SearchDealsUseCase,
    private val searchRepository: SearchRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SearchViewModel::class.java)) {
            return SearchViewModel(searchDealsUseCase, searchRepository) as T // ✅ Pass it here
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}