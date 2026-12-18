package com.example.anatolii

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.util.UUID

sealed interface LoadState<out T> {
    data object Idle : LoadState<Nothing>
    data object Loading : LoadState<Nothing>
    data class Success<T>(val value: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

class WardrobeViewModel internal constructor(
    application: Application,
    private val binding: RecommendationBinding,
    private val getRecommendation: GetRecommendationUseCase
) : AndroidViewModel(application) {
    private val store = WardrobeStore(application)
    private val cityHistory = RecentCities(application.getSharedPreferences(
        if (binding.usesBackend) "recent_cities" else "recent_cities_fake", Context.MODE_PRIVATE
    ))
    private var lookupJob: Job? = null
    private var weatherJob: Job? = null
    private var recommendationJob: Job? = null
    private var historyReadJob: Job? = null
    private var retryExcludedItemId: String? = null
    private var backendReadyForLookup = false

    var wardrobe by mutableStateOf<LoadState<List<WardrobeItem>>>(LoadState.Loading)
        private set
    var storageError by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var cityQuery by mutableStateOf("")
        private set
    var matches by mutableStateOf<LoadState<List<Location>>>(LoadState.Idle)
        private set
    var recentCities by mutableStateOf(cityHistory.read())
        private set
    var location by mutableStateOf<Location?>(null)
        private set
    var weather by mutableStateOf<LoadState<Weather>>(LoadState.Idle)
        private set
    var purpose by mutableStateOf(Purpose.WORK)
        private set
    var customPurpose by mutableStateOf("")
        private set
    var recommendation by mutableStateOf<LoadState<Recommendation>>(LoadState.Idle)
        private set
    var connecting by mutableStateOf(false)
        private set
    var lookupConnecting by mutableStateOf(false)
        private set
    var backendCheck by mutableStateOf<LoadState<Unit>>(LoadState.Idle)
        private set
    internal val usesBackend: Boolean get() = binding.usesBackend
    var recommendationStorageError by mutableStateOf<String?>(null)
        private set
    var history by mutableStateOf<LoadState<List<RecommendationHistory>>>(LoadState.Idle)
        private set
    var historyChanging by mutableStateOf(false)
        private set
    var historyChangeError by mutableStateOf<String?>(null)
        private set

    init {
        refreshWardrobe()
    }

    fun refreshWardrobe() {
        wardrobe = LoadState.Loading
        viewModelScope.launch {
            wardrobe = try {
                LoadState.Success(withContext(Dispatchers.IO) { store.list() })
            } catch (_: SQLiteException) {
                LoadState.Error("Не вдалося відкрити гардероб. Спробуйте ще раз.")
            }
        }
    }

    fun saveItem(draft: ItemDraft, existing: WardrobeItem?, fromCatalog: Boolean = false, onSaved: () -> Unit) {
        val item = if (existing == null) draft.toItem() else draft.toItem(existing.id)
        if (item == null) {
            storageError = "Вкажіть назву та колір. Максимум — 80 символів у полі."
            return
        }
        val items = (wardrobe as? LoadState.Success)?.value.orEmpty()
        if (fromCatalog && existing == null && items.any(draft::matchesCatalogItem)) {
            storageError = "Така річ уже є в гардеробі."
            return
        }
        if (existing == null && items.size >= 100) {
            storageError = "У гардеробі може бути до 100 речей."
            return
        }
        changeWardrobe(onSaved) { store.save(item, isNew = existing == null) }
    }

    fun deleteItem(item: WardrobeItem, onDeleted: () -> Unit) {
        changeWardrobe(onDeleted) { store.delete(item.id) }
    }

    fun clearStorageError() {
        storageError = null
    }

    private fun changeWardrobe(onChanged: () -> Unit, change: () -> Unit) {
        if (saving) return
        saving = true
        storageError = null
        viewModelScope.launch {
            try {
                wardrobe = LoadState.Success(withContext(Dispatchers.IO) { store.changeAndList(change) })
                clearRecommendation()
                onChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                storageError = "Не вдалося змінити гардероб. Спробуйте ще раз."
            } finally {
                saving = false
            }
        }
    }

    fun updateCity(text: String) {
        if (text == cityQuery) return
        cityQuery = text
        lookupJob?.cancel()
        weatherJob?.cancel()
        matches = LoadState.Idle
        weather = LoadState.Idle
        location = null
        clearRecommendation()
    }

    fun searchCity() {
        if (matches == LoadState.Loading) return
        val input = cityQuery.trim()
        if (input.length !in 2..80) {
            matches = LoadState.Error("Введіть назву міста від 2 до 80 символів.")
            return
        }
        matches = LoadState.Loading
        lookupJob = viewModelScope.launch {
            matches = fetch(weatherProvider = WeatherSource.OPEN_METEO.label) {
                ensureBackendForLookup()
                binding.repository.search(input)
            }
        }
    }

    fun selectCity(selected: Location) {
        lookupJob?.cancel()
        if (selected != location) {
            clearRecommendation()
            weather = LoadState.Idle
        }
        recentCities = cityHistory.remember(selected)
        cityQuery = selected.name
        location = selected
        matches = LoadState.Idle
        refreshWeather()
    }

    fun clearRecentCities() {
        cityHistory.clear()
        recentCities = emptyList()
    }

    fun refreshWeather() {
        val selected = location ?: return
        if (weather == LoadState.Loading) return
        weather = LoadState.Loading
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            weather = fetch {
                ensureBackendForLookup()
                binding.repository.weather(selected)
            }
        }
    }

    private suspend fun ensureBackendForLookup() {
        if (!usesBackend || backendReadyForLookup) return
        getRecommendation.checkBackend { lookupConnecting = it }
        backendReadyForLookup = true
    }

    fun selectPurpose(selected: Purpose) {
        if (selected == purpose) return
        purpose = selected
        clearRecommendation()
    }

    fun updateCustomPurpose(value: String) {
        customPurpose = value
        clearRecommendation()
    }

    fun recommend() = requestRecommendation(null)

    fun recommendWithout(itemId: String) {
        val current = (recommendation as? LoadState.Success)?.value ?: return
        if (current.items.any { it.id == itemId }) requestRecommendation(itemId)
    }

    fun retryRecommendation() = requestRecommendation(retryExcludedItemId)

    fun checkBackend() {
        if (!usesBackend || backendCheck == LoadState.Loading) return
        backendCheck = LoadState.Loading
        viewModelScope.launch { backendCheck = fetch { getRecommendation.checkBackend() } }
    }

    fun loadHistoryIfNeeded() {
        if (history == LoadState.Idle) refreshHistory()
    }

    fun refreshHistory() {
        if (historyChanging) return
        historyReadJob?.cancel()
        if (history !is LoadState.Success) history = LoadState.Loading
        historyReadJob = viewModelScope.launch {
            history = try {
                LoadState.Success(withContext(Dispatchers.IO) { store.history() })
            } catch (_: SQLiteException) {
                LoadState.Error("Не вдалося відкрити історію.")
            } catch (_: JSONException) {
                LoadState.Error("Не вдалося прочитати збережену рекомендацію.")
            } catch (_: IllegalArgumentException) {
                LoadState.Error("Не вдалося прочитати збережену рекомендацію.")
            }
        }
    }

    fun deleteHistoryRecord(requestId: String, onChanged: () -> Unit) =
        changeHistory(onChanged) { store.deleteRecommendation(requestId) }

    fun clearHistory(onChanged: () -> Unit) = changeHistory(onChanged, store::clearHistory)

    fun clearHistoryChangeError() {
        historyChangeError = null
    }

    private fun changeHistory(onChanged: () -> Unit, change: () -> Unit) {
        if (historyChanging) return
        historyChanging = true
        historyChangeError = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { change() }
                onChanged()
            } catch (_: SQLiteException) {
                historyChangeError = "Не вдалося змінити історію. Спробуйте ще раз."
            } finally {
                historyChanging = false
                refreshHistory()
            }
        }
    }

    private fun requestRecommendation(excludedItemId: String?) {
        if (recommendation == LoadState.Loading || saving) return
        retryExcludedItemId = excludedItemId
        recommendationStorageError = null
        val request = try {
            getRecommendation.prepare(
                location, purpose, customPurpose, (wardrobe as? LoadState.Success)?.value.orEmpty(), excludedItemId
            )
        } catch (failure: RecommendationFailure) {
            recommendation = failure.toUiError()
            return
        }
        val requestId = UUID.randomUUID().toString()
        recommendation = LoadState.Loading
        recommendationJob = viewModelScope.launch {
            val result = fetch { getRecommendation(request) { connecting = usesBackend && it } }
            ensureActive()
            connecting = false
            if (result is LoadState.Success) {
                retryExcludedItemId = null
                weatherJob?.cancel()
                weather = LoadState.Success(result.value.weather)
                val snapshot = if (binding.saveHistory) RecommendationSnapshot.fromResult(result.value) else null
                if (snapshot != null) {
                    val record = RecommendationHistory(
                        requestId, System.currentTimeMillis(), request.location.label, request.purpose,
                        request.excludedItemId, snapshot
                    )
                    try {
                        withContext(Dispatchers.IO) { store.recordRecommendation(record) }
                        if (history != LoadState.Idle) refreshHistory()
                    } catch (_: SQLiteException) {
                        recommendationStorageError = "Комплект отримано, але не вдалося зберегти його в історії."
                    }
                }
            }
            recommendation = result
        }
    }

    private fun clearRecommendation() {
        recommendationJob?.cancel()
        connecting = false
        retryExcludedItemId = null
        recommendationStorageError = null
        recommendation = LoadState.Idle
    }

    private suspend fun <T> fetch(
        weatherProvider: String = "погодного сервісу", action: suspend () -> T
    ): LoadState<T> = try {
        LoadState.Success(action())
    } catch (failure: RecommendationFailure) {
        failure.toUiError(weatherProvider)
    }

    private fun RecommendationFailure.toUiError(weatherProvider: String = "погодного сервісу"): LoadState.Error =
        LoadState.Error(when (error) {
            RecommendationError.MISSING_LOCATION -> "Спочатку знайдіть і оберіть місто."
            RecommendationError.INVALID_PURPOSE -> "Уточніть мету виходу. Наприклад, «зустріч у кафе» (до 80 символів)."
            RecommendationError.EMPTY_WARDROBE -> "Додайте хоча б одну річ у гардероб."
            RecommendationError.DEVICE_OFFLINE -> "На телефоні немає підключення до інтернету."
            RecommendationError.NETWORK_UNAVAILABLE -> "Не вдалося з’єднатися із сервером FastAPI. Спробуйте ще раз."
            RecommendationError.BACKEND_NOT_CONFIGURED -> "Адресу сервера не задано для цієї збірки."
            RecommendationError.INVALID_INPUT -> "Сервер відхилив дані. Перевірте гардероб, місто й мету."
            RecommendationError.WEATHER_UNAVAILABLE -> "Сервер FastAPI не зміг отримати дані від $weatherProvider. Спробуйте ще раз."
            RecommendationError.WEATHER_INVALID_RESPONSE -> "Сервер FastAPI отримав некоректні дані від $weatherProvider."
            RecommendationError.AI_UNAVAILABLE -> "Сервер FastAPI не зміг отримати рекомендацію від Groq."
            RecommendationError.AI_INVALID_RESPONSE -> "Сервер FastAPI отримав некоректну рекомендацію від Groq."
            RecommendationError.INVALID_RESPONSE -> "Сервер повернув некоректні дані. Спробуйте ще раз."
            RecommendationError.BACKEND_UNAVAILABLE -> "Сервер FastAPI тимчасово недоступний. Спробуйте ще раз."
            RecommendationError.BACKEND_ERROR -> "FastAPI не зміг виконати запит. Спробуйте ще раз."
        })
}
