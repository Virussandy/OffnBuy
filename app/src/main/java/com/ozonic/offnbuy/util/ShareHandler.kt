package com.ozonic.offnbuy.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A simple singleton object to hold a shared URL from an external app
 * until the GenerateLinkScreen is ready to process it.
 */
object ShareHandler {
    private val _sharedUrl = MutableStateFlow<String?>(null)
    val sharedUrl = _sharedUrl.asStateFlow()

    fun handleShare(url: String?) {
        _sharedUrl.value = url
    }

    fun consumeShare() {
        _sharedUrl.value = null
    }
}