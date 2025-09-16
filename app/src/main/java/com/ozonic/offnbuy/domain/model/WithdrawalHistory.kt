package com.ozonic.offnbuy.domain.model

import java.util.Date

data class WithdrawalHistory(
    val amount: Double = 0.0,
    val completedAt: Date? = null,
    val requestedAt: Date? = null,
    val status: String = "", // Or "Pending" if you need it
    val transactionId: String? = null,
    val upiId: String? = null,
    val userId: String? = null,
    val userName: String? = null,
    val withdrawalId: String? = null,
)