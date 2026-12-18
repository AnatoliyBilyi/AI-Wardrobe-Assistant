package com.example.anatolii

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val SERVER_STARTING =
    "Сервер запускається. Перше підключення може тривати приблизно 20–30 секунд, іноді довше"

@Composable
internal fun RecommendationContent(model: WardrobeViewModel) {
    Heading("Зібрати комплект")
    Panel {
        Text("Місто", style = MaterialTheme.typography.titleMedium)
        Input(model.cityQuery, "Назва міста", false, model::updateCity)
        if (model.recentCities.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Останні міста", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = model::clearRecentCities) { Text("Очистити") }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                model.recentCities.forEach { city ->
                    AssistChip(
                        onClick = { model.selectCity(city) },
                        modifier = Modifier.widthIn(max = 230.dp),
                        label = { Text(city.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
        OutlinedButton(enabled = model.matches != LoadState.Loading, onClick = model::searchCity) { Text("Знайти місто") }
        when (val matches = model.matches) {
            LoadState.Idle -> Unit
            LoadState.Loading -> Loading(if (model.lookupConnecting) SERVER_STARTING else "Шукаємо міста…")
            is LoadState.Error -> Text(matches.message, color = MaterialTheme.colorScheme.error)
            is LoadState.Success -> {
                if (matches.value.isEmpty()) Text("За цією назвою міст не знайдено.")
                matches.value.forEach { city ->
                    TextButton(onClick = { model.selectCity(city) }) { Text(city.label) }
                }
            }
        }
        model.location?.let { Text("Обрано · " + it.label, fontWeight = FontWeight.Medium) }
        when (val forecast = model.weather) {
            LoadState.Idle -> Unit
            LoadState.Loading -> Loading(if (model.lookupConnecting) SERVER_STARTING else "Отримуємо погоду…")
            is LoadState.Error -> {
                Text(forecast.message, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = model::refreshWeather) { Text("Оновити погоду") }
            }
            is LoadState.Success -> {
                val data = forecast.value
                Text("${data.place} · ${data.temperature} °C · ${data.condition}")
                val details = listOfNotNull(
                    data.feelsLike?.let { "Відчувається як $it °C" },
                    data.windKph?.let { "Вітер $it км/год" },
                    data.precipitationMm?.let { "Опади $it мм" }
                )
                if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                Text(
                    "${data.sourceLabel} · ${data.updatedLabel}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    Panel {
        OptionMenu("Мета виходу", model.purpose, Purpose.entries, Purpose::label, true, model::selectPurpose)
        if (model.purpose == Purpose.OTHER) {
            Input(model.customPurpose, "Для чого потрібен комплект?", false, model::updateCustomPurpose)
        }
        val size = (model.wardrobe as? LoadState.Success)?.value?.size
        if (size != null) Text("Речей у гардеробі · $size", style = MaterialTheme.typography.bodyMedium)
        Button(
            modifier = Modifier.fillMaxWidth(), onClick = model::recommend,
            enabled = model.recommendation != LoadState.Loading && !model.saving
        ) { Text("Підібрати образ") }
    }
    when (val result = model.recommendation) {
        LoadState.Idle -> Unit
        LoadState.Loading -> Loading(
            if (model.connecting) SERVER_STARTING
            else "Підбираємо речі під погоду й мету…"
        )
        is LoadState.Error -> ErrorPanel(result.message, model::retryRecommendation)
        is LoadState.Success -> {
            result.value.forecast?.let { ForecastNotice(it) }
            result.value.comfort?.let { ComfortNotice(it) }
            Panel(
                containerColor = if (result.value.items.isEmpty()) MaterialTheme.colorScheme.surfaceContainer
                    else MaterialTheme.colorScheme.primaryContainer
            ) {
                if (result.value.items.isEmpty()) {
                    Heading("Придатного комплекту немає")
                    Text("Додайте речі для цієї погоди або змініть мету виходу.")
                } else {
                    Heading("Ваш комплект")
                    result.value.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${item.category.label} · ${item.name}", Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    val hasWarning = result.value.comfort?.issues.orEmpty().isNotEmpty()
                    val reasons = result.value.reasons.filterNot {
                        (hasWarning && it == "weather") || (result.value.comfort?.styleTradeoff == true && it == "purpose")
                    }
                    if (reasons.isNotEmpty()) {
                        Text(reasons.joinToString(" · ") { reasonLabel(it) }, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    model.recommendationStorageError?.let { message ->
        Panel {
            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun ForecastNotice(forecast: ForecastInfo) {
    val labels = mapOf(
        "cooling" to "Похолодання", "warming" to "Потепління",
        "rain" to "Ймовірний дощ", "snow" to "Ймовірний сніг",
        "wind" to "Посилений вітер", "removable_layer" to "Легкий верхній шар можна зняти після потепління"
    )
    val outlook = forecast.signals.mapNotNull(labels::get)
    Panel {
        if (forecast.mode == "current_only") {
            Text("Погодинний прогноз недоступний. Підбір за поточною погодою.")
        } else {
            Heading("Погода на найближчі 2 години")
            Text(outlook.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "Без істотних змін за прогнозом")
        }
    }
}

@Composable
internal fun ComfortNotice(comfort: OutfitComfort) {
    if (comfort.issues.isEmpty() && !comfort.adjusted && !comfort.styleTradeoff) return
    val cold = comfort.issues.any { it.startsWith("warm_") || it == "whole_outfit_cold" }
    val hot = comfort.issues.any { it.startsWith("hot_") }
    val labels = mapOf(
        "warm_top" to "Тепліший базовий шар",
        "warm_bottom" to "Тепліший одяг для ніг",
        "warm_shoes" to "Тепліше взуття",
        "warm_outerwear" to "Тепліший верхній одяг",
        "warm_headwear" to "Теплий головний убір",
        "whole_outfit_cold" to "Достатню теплоізоляцію всього комплекту",
        "hot_top" to "Легший верх",
        "hot_bottom" to "Легший одяг для ніг",
        "hot_shoes" to "Легше взуття",
        "hot_outerwear" to "Легший верхній шар або комплект без нього",
        "hot_accessory" to "Легший аксесуар або комплект без нього",
        "rain_outerwear" to "Водостійкий верхній одяг",
        "rain_shoes" to "Водостійке взуття",
        "wind_outerwear" to "Вітрозахисний верхній шар",
        "incomplete_outfit" to "Базові речі для повного комплекту"
    )
    Panel(
        containerColor = if (comfort.issues.isEmpty()) MaterialTheme.colorScheme.surfaceContainer
            else MaterialTheme.colorScheme.errorContainer
    ) {
        if (cold) {
            Text("У вашому гардеробі недостатньо теплого одягу для цієї погоди", fontWeight = FontWeight.SemiBold)
            Text("У такому одязі може бути занадто холодно.")
        }
        if (hot) Text("У цьому комплекті може бути занадто спекотно.", fontWeight = FontWeight.SemiBold)
        if (!cold && !hot && comfort.issues.isNotEmpty()) Text("Комплект має обмеження для цієї погоди.")
        val details = comfort.issues.mapNotNull(labels::get)
        if (details.isNotEmpty()) Text("Варто додати або замінити · ${details.joinToString { it.lowercase() }}")
        if (comfort.adjusted) Text("Комплект скориговано з урахуванням погоди й мети.")
        if (comfort.styleTradeoff) Text("У комплекті є спортивні речі. Для роботи краще підійшла б ділова альтернатива з таким самим захистом від погоди.")
    }
}
