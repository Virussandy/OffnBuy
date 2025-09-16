package com.ozonic.offnbuy.domain.model

import java.util.Date

/**
 * Represents a user profile in the domain layer.
 *
 * @property uid The unique identifier for the user.
 * @property name The name of the user.
 * @property email The email address of the user.
 * @property phone The phone number of the user.
 * @property profilePic The URL of the user's profile picture.
 */
data class UserProfile(
    val uid: String? = null,
    val name: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val profilePic: String? = null,
    val createdAt: Date? = null,
    val fcmToken: String? = null,
    val hasPendingWithdrawal: Boolean? = null,
    val referralCount: Int? = null
)