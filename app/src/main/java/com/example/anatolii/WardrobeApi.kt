package com.example.anatolii

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONException
import org.json.JSONObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlin.coroutines.coroutineContext

internal interface WardrobeRoutes {
    @GET("health")
    suspend fun health(): Response<ResponseBody>

    @GET("locations")
    suspend fun locations(@Query("query") query: String): Response<ResponseBody>

    @GET("weather")
    suspend fun weather(
        @Query("name") name: String,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double
    ): Response<ResponseBody>

    @POST("recommendations")
    suspend fun recommend(@Body body: RequestBody): Response<ResponseBody>
}

internal class WardrobeApi(
    private val routes: WardrobeRoutes?,
    private val isDeviceOffline: () -> Boolean = { false }
) {
    suspend fun checkBackend() {
        val body = withTimeoutOrNull(15_000) { execute { requireRoutes().health() } }
            ?: throw RecommendationFailure(
                if (isDeviceOffline()) RecommendationError.DEVICE_OFFLINE else RecommendationError.BACKEND_UNAVAILABLE
            )
        val status = try {
            JSONObject(body).optString("status")
        } catch (_: JSONException) {
            ""
        }
        if (status != "ok") throw RecommendationFailure(RecommendationError.BACKEND_UNAVAILABLE)
    }

    suspend fun search(query: String): String = execute { requireRoutes().locations(query) }

    suspend fun weather(location: Location): String =
        execute { requireRoutes().weather(location.name, location.latitude, location.longitude) }

    suspend fun recommend(body: JSONObject): String =
        execute { requireRoutes().recommend(body.toString().toRequestBody(JSON)) }

    private fun requireRoutes() =
        routes ?: throw RecommendationFailure(RecommendationError.BACKEND_NOT_CONFIGURED)

    private suspend fun execute(call: suspend () -> Response<ResponseBody>): String {
        if (isDeviceOffline()) throw RecommendationFailure(RecommendationError.DEVICE_OFFLINE)
        try {
            val response = call()
            if (!response.isSuccessful) {
                val error = response.errorBody()?.use { it.string() }.orEmpty()
                throw RecommendationFailure(serverError(RecommendationMapper.errorCode(error), response.code()))
            }
            return response.body()?.use { it.string() } ?: throw RecommendationFailure(RecommendationError.INVALID_RESPONSE)
        } catch (error: IOException) {
            coroutineContext.ensureActive()
            if (isDeviceOffline()) throw RecommendationFailure(RecommendationError.DEVICE_OFFLINE)
            throw RecommendationFailure(
                RecommendationError.NETWORK_UNAVAILABLE,
                connectionFailedBeforeSend = error is ConnectException ||
                    error is NoRouteToHostException || error is UnknownHostException
            )
        }
    }

    private fun serverError(code: String?, status: Int): RecommendationError = when (code) {
        "invalid_input" -> RecommendationError.INVALID_INPUT
        "invalid_purpose" -> RecommendationError.INVALID_PURPOSE
        "weather_unavailable" -> RecommendationError.WEATHER_UNAVAILABLE
        "weather_invalid_response" -> RecommendationError.WEATHER_INVALID_RESPONSE
        "ai_unavailable" -> RecommendationError.AI_UNAVAILABLE
        "ai_invalid_response" -> RecommendationError.AI_INVALID_RESPONSE
        "network_unavailable" -> RecommendationError.NETWORK_UNAVAILABLE
        "backend_not_configured" -> RecommendationError.BACKEND_NOT_CONFIGURED
        else -> if (status in 500..504) RecommendationError.BACKEND_UNAVAILABLE
            else RecommendationError.BACKEND_ERROR
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
