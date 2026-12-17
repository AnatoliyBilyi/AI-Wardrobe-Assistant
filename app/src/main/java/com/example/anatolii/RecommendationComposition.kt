package com.example.anatolii

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

internal data class RecommendationBinding(
    val repository: RecommendationRepository,
    val saveHistory: Boolean = true,
    val usesBackend: Boolean = true
)

internal object RecommendationComposition {
    fun factory(application: Application) = viewModelFactory {
        initializer {
            val binding = bindRecommendationRepository { createRepository(application, BuildConfig.BACKEND_URL) }
            WardrobeViewModel(application, binding, GetRecommendationUseCase(binding.repository))
        }
    }

    private fun createRepository(application: Application, baseUrl: String): RecommendationRepository {
        val url = baseUrl.takeIf(String::isNotBlank)?.toHttpUrl()
        val routes = url?.let {
            val client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(33, TimeUnit.SECONDS)
                .callTimeout(34, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .followRedirects(false)
                .build()
            Retrofit.Builder().baseUrl(it).client(client).build().create(WardrobeRoutes::class.java)
        }
        val connectivity = application.getSystemService(ConnectivityManager::class.java)
        val usesInternet = url?.isHttps == true && url.host !in setOf("localhost", "127.0.0.1", "::1")
        return RemoteRecommendationRepository(WardrobeApi(routes) {
            // Debug over USB or a local HTTP network can reach FastAPI without mobile internet.
            if (!usesInternet || connectivity == null) false
            else connectivity.activeNetwork
                ?.let(connectivity::getNetworkCapabilities)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true
        })
    }
}
