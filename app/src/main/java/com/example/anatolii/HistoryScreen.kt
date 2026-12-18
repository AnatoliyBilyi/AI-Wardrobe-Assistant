package com.example.anatolii

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import java.util.Date

private enum class HistoryAction { DELETE, CLEAR }

@Composable
internal fun HistoryScreen(model: WardrobeViewModel, onBack: () -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var action by rememberSaveable { mutableStateOf<HistoryAction?>(null) }
    val state = model.history
    val selected = (state as? LoadState.Success)?.value?.find { it.requestId == selectedId }
    LaunchedEffect(model) { model.loadHistoryIfNeeded() }
    BackHandler(selectedId != null) { selectedId = null }

    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = { if (selectedId == null) onBack() else selectedId = null }) { Text("Назад") }
            Heading(if (selectedId == null) "Історія підборів" else "Деталі підбору")
        }
        when (state) {
            LoadState.Idle, LoadState.Loading -> Column(Modifier.padding(20.dp)) { Loading("Завантажуємо історію…") }
            is LoadState.Error -> Column(Modifier.padding(20.dp)) { ErrorPanel(state.message, model::refreshHistory) }
            is LoadState.Success -> when {
                selected != null -> HistoryDetails(selected, !model.historyChanging) {
                    model.clearHistoryChangeError()
                    action = HistoryAction.DELETE
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.value.isEmpty()) {
                        item {
                            Panel {
                                Text("Історія порожня", style = MaterialTheme.typography.titleMedium)
                                Text("Тут з’являться успішно підібрані комплекти.")
                            }
                        }
                    } else {
                        item {
                            TextButton(enabled = !model.historyChanging, onClick = {
                                model.clearHistoryChangeError()
                                action = HistoryAction.CLEAR
                            }) { Text("Очистити історію") }
                        }
                        items(state.value, key = { it.requestId }) { record ->
                            Panel {
                                Text(record.city, style = MaterialTheme.typography.titleMedium)
                                Text(record.purpose)
                                Text(historyDate(record.createdAt), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { selectedId = record.requestId }) { Text("Переглянути комплект") }
                            }
                        }
                    }
                }
            }
        }
    }
    action?.let { pending ->
        val clear = pending == HistoryAction.CLEAR
        val dismiss = { if (!model.historyChanging) action = null }
        val done = {
            selectedId = null
            action = null
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(if (clear) "Очистити історію?" else "Видалити рекомендацію?") },
            text = {
                val error = model.historyChangeError
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                else Text(if (clear) "Буде видалено всі збережені комплекти."
                    else "Комплект буде видалено з історії.")
            },
            confirmButton = {
                TextButton(enabled = !model.historyChanging && (clear || selected != null), onClick = {
                    if (clear) model.clearHistory(done)
                    else selected?.let { model.deleteHistoryRecord(it.requestId, done) }
                }) { Text(if (clear) "Очистити" else "Видалити") }
            },
            dismissButton = { TextButton(enabled = !model.historyChanging, onClick = dismiss) { Text("Скасувати") } }
        )
    }
}

@Composable
private fun HistoryDetails(record: RecommendationHistory, canDelete: Boolean, delete: () -> Unit) {
    val snapshot = record.snapshot
    val weather = snapshot.weather
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Panel {
            Text(record.city, style = MaterialTheme.typography.titleMedium)
            Text(historyDate(record.createdAt), style = MaterialTheme.typography.bodySmall)
            Text("Мета · ${record.purpose}")
            Text("${weather.place} · ${weather.temperature} °C · ${snapshot.weatherCondition}")
            Text("${weather.sourceLabel} · ${weather.localTime.replace('T', ' ')} (місцевий час)",
                style = MaterialTheme.typography.bodySmall)
        }
        Panel {
            Heading("Речі в комплекті")
            snapshot.items.forEach { item ->
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(listOfNotNull(item.category.label, item.color, item.warmth.label, item.use).joinToString(" · "))
            }
        }
        snapshot.forecast?.let { ForecastNotice(it) }
        snapshot.comfort?.let { ComfortNotice(it) }
        Panel {
            Heading("Пояснення")
            Text(snapshot.explanations.joinToString(" · "))
        }
        TextButton(enabled = canDelete, onClick = delete) {
            Text("Видалити з історії", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun historyDate(timestamp: Long): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(timestamp, context, configuration) {
        val date = Date(timestamp)
        android.text.format.DateFormat.getMediumDateFormat(context).format(date) +
            " · " + android.text.format.DateFormat.getTimeFormat(context).format(date)
    }
}
