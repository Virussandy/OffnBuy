package com.ozonic.offnbuy.domain.repository

import android.net.Uri
import com.google.firebase.firestore.ListenerRegistration
import com.ozonic.offnbuy.domain.model.User
import com.ozonic.offnbuy.domain.model.UserProfile
import com.ozonic.offnbuy.domain.model.WalletSummary
import com.ozonic.offnbuy.domain.model.WalletTransaction
import com.ozonic.offnbuy.domain.model.WithdrawalHistory
import kotlinx.coroutines.flow.Flow

/**
 * Interface for the user data repository.
 * This repository is responsible for managing all data related to a specific user,
 * such as their profile, favorite deals, and generated links.
 */
interface UserDataRepository {

    /**
     * Gets the currently authenticated user's ID.
     *
     * @return The user ID, or null if no user is signed in.
     */
    fun getCurrentUserId(): String?

    /**
     * Retrieves a user's profile as a Flow, which will automatically update on changes.
     *
     * @param userId The ID of the user whose profile is to be fetched.
     * @return A Flow emitting the [UserProfile], or null if not found.
     */
    fun getUserProfile(userId: String): Flow<UserProfile?>

    /**
     * Sets up a real-time listener for changes to a user's profile in Firestore.
     *
     * @param userId The ID of the user to listen to.
     * @return A [ListenerRegistration] that can be used to cancel the listener.
     */
    fun listenForUserProfileChanges(userId: String): ListenerRegistration

    /**
     * Fetches a user's profile from Firestore and caches it in the local database.
     * @param userId The ID of the user whose data needs to be synced.
     */
    suspend fun fetchAndCacheUserProfile(userId: String)

    /**
     * Adds a new generated link to both the local and remote databases.
     *
     * @param userId The ID of the user.
     * @param url The URL of the generated link.
     */
    suspend fun addGeneratedLink(userId: String, url: String)

    /**
     * Fetches all of a user's data (profile, links, favorites) from Firestore
     * and caches it in the local database.
     * @param userId The ID of the user whose data needs to be synced.
     */
    suspend fun syncAllUserData(userId: String)

    /**
     * Creates a user profile document in Firestore if it doesn't already exist.
     * @param user The authenticated user object from Firebase Auth.
     * @param referrerId The optional ID of the user who referred this new user.
     */
    suspend fun createUserProfile(user: User, referrerId: String?)


    /**
     * Clears all local user data from the database.
     */
    suspend fun clearAllLocalUserData()

    /**
     * Uploads an order screenshot to Firebase Storage.
     * @param userId The ID of the user.
     * @param orderId The ID of the order.
     * @param imageUri The URI of the image to upload.
     * @return The download URL of the uploaded image.
     */
    suspend fun uploadOrderScreenshot(userId: String, orderId: String, imageUri: Uri): String

    /**
     * Retrieves a user's wallet summary as a Flow.
     * @param userId The ID of the user.
     * @return A Flow emitting the [WalletSummary], or null if not found.
     */
    fun getWalletSummary(userId: String): Flow<WalletSummary?>

    /**
     * Retrieves a user's wallet transactions as a Flow.
     * @param userId The ID of the user.
     * @return A Flow emitting a list of [WalletTransaction].
     */
    fun getWalletTransactions(userId: String): Flow<List<WalletTransaction>>

    /**
     * Retrieves a user's withdrawal history as a Flow.
     * @param userId The ID of the user.
     * @return A Flow emitting a list of [WithdrawalHistory].
     */
    fun getWithdrawalHistory(userId: String): Flow<List<WithdrawalHistory>>

    /**
     * Submits a new order transaction for a user.
     * @param userId The ID of the user.
     * @param transaction The transaction to submit.
     */
    suspend fun submitOrderId(userId: String, transaction: WalletTransaction)

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit>

    /**
     * Submits additional details for an order that requires action.
     * @param userId The ID of the user.
     * @param orderId The ID of the order.
     * @param productName The name of the product.
     * @param price The price of the product.
     * @param screenshotUrl The URL of the order screenshot.
     */
    suspend fun submitMissingOrderDetails(
        userId: String,
        orderId: String,
        productName: String,
        price: Double,
        screenshotUrl: String?
    )

    /**
     * Checks if a user has a pending withdrawal request.
     * @param userId The ID of the user.
     * @return A Flow emitting true if a pending request exists, false otherwise.
     */
    fun hasPendingWithdrawal(userId: String): Flow<Boolean>

    /**
     * Requests a withdrawal for a user.
     * @param userId The ID of the user.
     * @param userName The name of the user.
     * @param upiId The UPI ID to withdraw to.
     * @param amount The amount to withdraw.
     */
    suspend fun requestWithdrawal(
        userId: String,
        userName: String,
        upiId: String,
        amount: Double
    )
}