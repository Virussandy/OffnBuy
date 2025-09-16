package com.ozonic.offnbuy.data.repository

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import com.google.firebase.storage.FirebaseStorage
import com.ozonic.offnbuy.data.local.dao.UserProfileDao
import com.ozonic.offnbuy.data.local.model.GeneratedLinkEntity
import com.ozonic.offnbuy.data.local.model.UserProfileEntity
import com.ozonic.offnbuy.domain.model.User
import com.ozonic.offnbuy.domain.model.UserProfile
import com.ozonic.offnbuy.domain.model.WalletSummary
import com.ozonic.offnbuy.domain.model.WalletTransaction
import com.ozonic.offnbuy.domain.model.WithdrawalHistory
import com.ozonic.offnbuy.domain.repository.UserDataRepository
import com.ozonic.offnbuy.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date

class UserDataRepositoryImpl(
    private val userProfileDao: UserProfileDao
) : UserDataRepository {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }

    override fun getUserProfile(userId: String): Flow<UserProfile?> {
        return userProfileDao.getProfile(userId).map { it?.toDomainModel() }
    }

    override fun listenForUserProfileChanges(userId: String): ListenerRegistration {
        val docRef = db.collection(Constants.USERS).document(userId)
        return docRef.addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener
            if (snapshot != null && snapshot.exists()) {
                val profile = snapshot.toObject<UserProfileEntity>()
                if (profile != null) {
                    scope.launch {
                        userProfileDao.upsert(profile.copy(uid = snapshot.id))
                    }
                }
            }
        }
    }

    override suspend fun createUserProfile(user: User, referrerId: String?) {
        val userDocRef = db.collection(Constants.USERS).document(user.uid)
        // Check if the document already exists to prevent overwriting
        if (userDocRef.get().await().exists()) {
            return
        }

        val profileData = mutableMapOf<String, Any?>(
            "uid" to user.uid,
            "name" to (user.displayName ?: "User"),
            "profilePic" to user.photoUrl?.toString(),
            "email" to user.email,
            "phone" to user.phoneNumber,
            "createdAt" to FieldValue.serverTimestamp()
        )

        if (!referrerId.isNullOrBlank()) {
            profileData["referredBy"] = referrerId
        }

        userDocRef.set(profileData).await()
    }


    override suspend fun syncAllUserData(userId: String) {
        fetchAndCacheUserProfile(userId)
    }

    override suspend fun fetchAndCacheUserProfile(userId: String) {
        try {
            val snapshot = db.collection(Constants.USERS).document(userId).get().await()
            if (snapshot.exists()) {
                val profile = snapshot.toObject<UserProfileEntity>()
                if (profile != null) {
                    userProfileDao.upsert(profile.copy(uid = snapshot.id))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun addGeneratedLink(userId: String, url: String) {
        val link = GeneratedLinkEntity(userId = userId, url = url, createdAt = Date())
        db.collection(Constants.USERS).document(userId).collection(Constants.GENERATED_LINKS)
            .add(link).await()
    }

    override fun getWalletSummary(userId: String): Flow<WalletSummary?> {
        val docRef = db.collection("users").document(userId).collection("wallet").document("summary")
        return docRef.snapshots().map { snapshot ->
            snapshot.toObject<WalletSummary>()
        }
    }

    override fun getWalletTransactions(userId: String): Flow<List<WalletTransaction>> {
        val query = db.collection("users").document(userId).collection("wallet_transactions").orderBy("submittedAt", Query.Direction.DESCENDING)
        return query.snapshots().map { snapshot ->
            snapshot.toObjects<WalletTransaction>()
        }
    }

    override suspend fun submitOrderId(userId: String, transaction: WalletTransaction) {
        val transactionRef = db.collection("users").document(userId).collection("wallet_transactions").document(transaction.orderId)
        val snapshot = transactionRef.get().await()
        if (snapshot.exists()) {
            throw Exception("This order ID has already been submitted.")
        }
        transactionRef.set(transaction).await()
    }

    override fun hasPendingWithdrawal(userId: String): Flow<Boolean> {
        val docRef = db.collection("users").document(userId)
        return docRef.snapshots().map { snapshot ->
            snapshot.getBoolean("hasPendingWithdrawal") ?: false
        }
    }

    override suspend fun requestWithdrawal(userId: String, userName: String, upiId: String, amount: Double) {
        val userDocRef = db.collection("users").document(userId)
        val withdrawalRef = db.collection("withdrawal_requests").document()

        val withdrawalData = hashMapOf(
            "amount" to amount,
            "completedAt" to null,
            "requestedAt" to FieldValue.serverTimestamp(),
            "status" to "Pending",
            "transactionId" to null,
            "upiId" to upiId,
            "userId" to userId,
            "userName" to userName,
            "withdrawalId" to withdrawalRef.id
        )
        db.runBatch { batch ->
            batch.set(withdrawalRef, withdrawalData)
            batch.update(userDocRef, "hasPendingWithdrawal", true)
        }.await()
    }

    override fun getWithdrawalHistory(userId: String): Flow<List<WithdrawalHistory>> {
        val query = db.collection("withdrawal_requests")
            .whereEqualTo("userId", userId)
            .orderBy("requestedAt", Query.Direction.DESCENDING)
        return query.snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                doc.toObject<WithdrawalHistory>()?.copy(withdrawalId = doc.id)
            }
        }
    }

    override suspend fun uploadOrderScreenshot(userId: String, orderId: String, imageUri: Uri): String {
        val storageRef = storage.reference.child("users/$userId/screenshots/$orderId.jpg")
        val uploadTask = storageRef.putFile(imageUri).await()
        return uploadTask.storage.downloadUrl.await().toString()
    }

    override suspend fun submitMissingOrderDetails(
        userId: String,
        orderId: String,
        productName: String,
        price: Double,
        screenshotUrl: String?
    ) {
        val transactionRef = db.collection("users").document(userId)
            .collection("wallet_transactions").document(orderId)

        val updates = mutableMapOf<String, Any?>(
            "productName" to productName,
            "price" to price,
            "status" to "Under Review",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        screenshotUrl?.let {
            updates["orderScreenshotUrl"] = it
        }

        transactionRef.update(updates).await()
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        return try {
            db.collection("users").document(userId)
                .collection("wallet_transactions").document(transactionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun clearAllLocalUserData() {
        userProfileDao.clearAll()
    }
}