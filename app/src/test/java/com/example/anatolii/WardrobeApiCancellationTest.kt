package com.example.anatolii

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WardrobeApiCancellationTest {
    @Test fun cancellingRequestCancelsUnderlyingHttpCall() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val finish = CountDownLatch(1)
        val client = OkHttpClient.Builder()
            .eventListener(object : EventListener() {
                override fun canceled(call: Call) { cancelled.complete(Unit) }
            })
            .addInterceptor {
                started.complete(Unit)
                finish.await(10, TimeUnit.SECONDS)
                throw IOException("Synthetic transport stop")
            }.build()
        val routes = Retrofit.Builder().baseUrl("https://example.invalid/").client(client).build()
            .create(WardrobeRoutes::class.java)
        val job = launch { WardrobeApi(routes).search("Lviv") }
        try {
            withTimeout(5_000) {
                started.await()
                job.cancelAndJoin()
                cancelled.await()
            }
            assertTrue(job.isCancelled)
        } finally {
            finish.countDown()
        }
    }
}
