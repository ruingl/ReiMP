package com.reimp.music.data.download

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Coordinates a visible in-app WebView dialog when Mornye's api.zarz.moe/v2 gateway
 * asks the user to complete a human verification check before issuing a signed session.
 */
object ZarzVerifier {
    private val _pendingChallengeUrl = MutableStateFlow<String?>(null)
    val pendingChallengeUrl: StateFlow<String?> = _pendingChallengeUrl.asStateFlow()

    @Volatile
    private var answer: CompletableDeferred<String?>? = null

    private const val WAIT_TIMEOUT_MS = 120_000L

    @Synchronized
    fun requestGrant(challengeUrl: String): String? {
        val deferred = CompletableDeferred<String?>()
        answer = deferred
        _pendingChallengeUrl.value = challengeUrl
        val grant = runBlocking { withTimeoutOrNull(WAIT_TIMEOUT_MS) { deferred.await() } }
        _pendingChallengeUrl.value = null
        answer = null
        return grant?.takeIf { it.isNotBlank() }
    }

    fun deliver(grant: String?) {
        answer?.complete(grant)
    }
}
