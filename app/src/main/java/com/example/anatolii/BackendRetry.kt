package com.example.anatolii

import kotlinx.coroutines.delay

internal suspend fun <T> retryBackendRead(attempts: Int, action: suspend () -> T): T {
    repeat(attempts - 1) { attempt ->
        try {
            return action()
        } catch (failure: RecommendationFailure) {
            if (failure.error != RecommendationError.NETWORK_UNAVAILABLE &&
                failure.error != RecommendationError.BACKEND_UNAVAILABLE
            ) throw failure
            delay(650L * (attempt + 1))
        }
    }
    return action()
}
