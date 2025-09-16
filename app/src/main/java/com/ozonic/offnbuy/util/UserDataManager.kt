package com.ozonic.offnbuy.util

import com.google.firebase.firestore.ListenerRegistration
import com.ozonic.offnbuy.domain.repository.AuthRepository
import com.ozonic.offnbuy.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class UserDataManager(
    private val scope: CoroutineScope,
    private val authRepository: AuthRepository,
    private val userDataRepository: UserDataRepository
) {
    private val activeListeners = mutableListOf<ListenerRegistration>()

    fun start() {
        scope.launch {
            authRepository.getAuthStateStream()
                .map { user -> user?.uid } // Observe the user ID
                .distinctUntilChanged() // Only act when the user session changes
                .collect { userId ->
                    handleUserSessionChange(userId)
                }
        }
    }

    private suspend fun handleUserSessionChange(userId: String?) {
        stopAllListeners()

        if (userId == null) {
            userDataRepository.clearAllLocalUserData()
        } else {
            userDataRepository.fetchAndCacheUserProfile(userId)
            try {
                val profileListener = userDataRepository.listenForUserProfileChanges(userId)
                activeListeners.add(profileListener)
            } catch (e: Exception) {
                // Handle exceptions
            }
        }
    }

    private fun stopAllListeners() {
        activeListeners.forEach { it.remove() }
        activeListeners.clear()
    }
}