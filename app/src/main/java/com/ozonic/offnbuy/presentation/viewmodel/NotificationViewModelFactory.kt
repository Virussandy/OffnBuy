package com.ozonic.offnbuy.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ozonic.offnbuy.data.local.AppDatabase
import com.ozonic.offnbuy.domain.usecase.GetNotificationsUseCase
import com.ozonic.offnbuy.util.SharedPrefManager

@Suppress("UNCHECKED_CAST")
class NotificationViewModelFactory(
    private val getNotificationsUseCase: GetNotificationsUseCase,
    private val context: Context // Pass context to create dependencies
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NotificationViewModel::class.java)) {
            val db = AppDatabase.getDatabase(context)
            return NotificationViewModel(
                getNotificationsUseCase = getNotificationsUseCase,
                notifiedDealDao = db.notifiedDealDao(), // Provide the DAO
                sharedPrefManager = SharedPrefManager(context) // Provide the manager
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}