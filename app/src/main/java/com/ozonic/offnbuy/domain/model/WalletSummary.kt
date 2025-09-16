package com.ozonic.offnbuy.domain.model

data class WalletSummary(
    val availableBalance: Double = 0.0,
    val pendingBalance: Double = 0.0,
    val totalLifetimeEarnings: Double = 0.0
)