package com.example.anatolii

import android.app.Application
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

internal data class RecommendationBinding(
    val repository: RecommendationRepository,
    val saveHistory: Boolean = true
)

internal object RecommendationComposition {
    fun factory(application: Application) = viewModelFactory {
        initializer {
            val binding = bindRecommendationRepository { createRepository(BuildConfig.BACKEND_URL) }
            WardrobeViewModel(application, binding, GetRecommendationUseCase(binding.repository))
        }
    }

    private fun createRepository(baseUrl: String): RecommendationRepository {
        val routes = baseUrl.takeIf(String::isNotBlank)?.let {
            val client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .callTimeout(34, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
            Retrofit.Builder().baseUrl(it).client(client).build().create(WardrobeRoutes::class.java)
        }
        return RemoteRecommendationRepository(WardrobeApi(routes))
    }
}
