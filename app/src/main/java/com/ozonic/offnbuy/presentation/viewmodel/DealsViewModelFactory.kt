package com.ozonic.offnbuy.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ozonic.offnbuy.domain.usecase.GetDealsUseCase
import com.ozonic.offnbuy.util.SharedPrefManager

/**
 * Factory for creating instances of [DealsViewModel].
 */
@Suppress("UNCHECKED_CAST")
class DealsViewModelFactory(
    private val getDealsUseCase: GetDealsUseCase,
    private val context: Context // Add context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DealsViewModel::class.java)) {
            return DealsViewModel(getDealsUseCase, SharedPrefManager(context)) as T // Pass SharedPrefManager
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}