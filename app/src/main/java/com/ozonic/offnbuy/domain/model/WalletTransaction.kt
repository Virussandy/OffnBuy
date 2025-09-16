package com.ozonic.offnbuy.domain.model

import java.util.Date

data class WalletTransaction(
    // Core Details (Always present)
    val userId: String = "",
    val orderId: String = "",
    val storeName: String = "",
    val purchaseDate: Date? = null,
    val status: String = "Submitted", // New initial state

    // Details for "Action Required" state
    val productName: String? = null,
    val price: Double? = null,
    val orderScreenshotUrl: String? = null, // Optional

    // Timestamps and Earnings
    val submittedAt: Date? = null,
    val updatedAt: Date? = null,
    val userEarning: Double = 0.0,
    val rejectionReason: String? = null,
    val totalCommission: Double = 0.0,
)