package com.example.anatolii

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this, RecommendationComposition.factory(application))[WardrobeViewModel::class.java]
        setContent { WardrobeScreen(model) }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun WardrobeScreen(model: WardrobeViewModel) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFFE3BDEB), onPrimary = Color(0xFF402346),
            surface = Color(0xFF19151B), surfaceContainer = Color(0xFF2B242E)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF68416F), onPrimary = Color.White, primaryContainer = Color(0xFFF2DEF6),
            onPrimaryContainer = Color(0xFF321635), surface = Color(0xFFFFF9FC), surfaceContainer = Color(0xFFF5EDF4)
        )
    }
    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
            var historyOpen by rememberSaveable { mutableStateOf(false) }
            val pages = rememberPagerState { 2 }
            val pageStates = rememberSaveableStateHolder()
            val scope = rememberCoroutineScope()
            BackHandler(historyOpen) { historyOpen = false }
            Column(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                    if (historyOpen) {
                        HistoryScreen(model, onBack = { historyOpen = false })
                    } else {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "AI Wardrobe Assistant", Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = { historyOpen = true }) { Text("Історія") }
                        }
                        PrimaryTabRow(selectedTabIndex = pages.currentPage) {
                            listOf("Гардероб", "Підбір одягу").forEachIndexed { index, label ->
                                Tab(
                                    selected = pages.currentPage == index,
                                    onClick = { scope.launch { pages.animateScrollToPage(index) } },
                                    text = { Text(label) }
                                )
                            }
                        }
                        HorizontalPager(state = pages, modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.Top) { page ->
                            pageStates.SaveableStateProvider(page) {
                                Column(
                                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (page == 0) WardrobeContent(model) else RecommendationContent(model)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WardrobeContent(model: WardrobeViewModel) {
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WardrobeItem?>(null) }
    var deleting by remember { mutableStateOf<WardrobeItem?>(null) }

    Heading("Мій гардероб")
    when (val items = model.wardrobe) {
        LoadState.Loading -> Loading("Завантажуємо гардероб…")
        LoadState.Idle -> Unit
        is LoadState.Error -> ErrorPanel(items.message, model::refreshWardrobe)
        is LoadState.Success -> {
            Button(onClick = {
                model.clearStorageError()
                editing = null
                editorOpen = true
            }, enabled = !model.saving) { Text("Додати річ") }
            if (items.value.isEmpty()) {
                Panel { Text("Додайте одяг і взуття, з яких можна скласти комплект.") }
            }
            items.value.forEach { item ->
                key(item.id) {
                    Panel {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(item.category.label, item.color, item.warmth.label, item.use).joinToString(" · "))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = {
                                model.clearStorageError()
                                editing = item
                                editorOpen = true
                            }, enabled = !model.saving) { Text("Редагувати") }
                            TextButton(onClick = {
                                model.clearStorageError()
                                deleting = item
                            }, enabled = !model.saving) { Text("Видалити") }
                        }
                    }
                }
            }
        }
    }
    if (editorOpen) {
        ItemEditor(
            item = editing, error = model.storageError, busy = model.saving,
            onDismiss = { editorOpen = false },
            onSave = { draft -> model.saveItem(draft, editing) { editorOpen = false } }
        )
    }
    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!model.saving) deleting = null },
            title = { Text("Видалити річ?") },
            text = { Text(model.storageError ?: item.name) },
            confirmButton = {
                TextButton(enabled = !model.saving, onClick = { model.deleteItem(item) { deleting = null } }) {
                    Text("Видалити")
                }
            },
            dismissButton = { TextButton(enabled = !model.saving, onClick = { deleting = null }) { Text("Скасувати") } }
        )
    }
}

@Composable
private fun ItemEditor(
    item: WardrobeItem?,
    error: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ItemDraft) -> Unit
) {
    var draft by remember(item) {
        mutableStateOf(
            if (item == null) ItemDraft() else ItemDraft(item.name, item.category, item.color, item.warmth, item.use.orEmpty())
        )
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (item == null) "Додати річ" else "Редагувати річ") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Input(draft.name, "Назва", busy) { draft = draft.copy(name = it) }
                OptionMenu("Категорія", draft.category, Category.entries, Category::label, !busy) {
                    draft = draft.copy(category = it)
                }
                Input(draft.color, "Колір", busy) { draft = draft.copy(color = it) }
                OptionMenu("Теплота", draft.warmth, Warmth.entries, Warmth::label, !busy) {
                    draft = draft.copy(warmth = it)
                }
                Input(draft.use, "Призначення (необов’язково)", busy) { draft = draft.copy(use = it) }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = { onSave(draft) }) { Text("Зберегти") } },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Скасувати") } }
    )
}

@Composable
private fun RecommendationContent(model: WardrobeViewModel) {
    Heading("Зібрати комплект")
    Panel {
        Text("Місто", style = MaterialTheme.typography.titleMedium)
        Input(model.cityQuery, "Назва міста", false, model::updateCity)
        OutlinedButton(enabled = model.matches != LoadState.Loading, onClick = model::searchCity) { Text("Знайти місто") }
        when (val matches = model.matches) {
            LoadState.Idle -> Unit
            LoadState.Loading -> Loading("Шукаємо міста…")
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
            LoadState.Loading -> Loading("Отримуємо погоду…")
            is LoadState.Error -> {
                Text(forecast.message, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = model::refreshWeather) { Text("Оновити погоду") }
            }
            is LoadState.Success -> {
                val data = forecast.value
                Text("${data.place} · ${data.temperature} °C · ${data.condition}")
                Text(
                    "Open-Meteo · ${data.localTime.replace('T', ' ')} (місцевий час)",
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
        LoadState.Loading -> Loading("Підбираємо речі під погоду й мету…")
        is LoadState.Error -> ErrorPanel(result.message, model::retryRecommendation)
        is LoadState.Success -> Panel(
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
                        TextButton(
                            modifier = Modifier.semantics { contentDescription = "Підібрати без: ${item.name}" },
                            enabled = !model.saving,
                            onClick = { model.recommendWithout(item.id) }
                        ) { Text("Без цієї речі") }
                    }
                }
                Text(result.value.reasons.joinToString(" · ") { reasonLabel(it) }, style = MaterialTheme.typography.bodyMedium)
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
internal fun Heading(text: String) {
    Text(text, Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Input(value: String, label: String, busy: Boolean, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, singleLine = true,
        enabled = !busy, modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun <T> OptionMenu(
    title: String, selected: T, choices: List<T>, label: (T) -> String, enabled: Boolean, onSelected: (T) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(enabled = enabled, onClick = { open = true }) { Text("$title · ${label(selected)}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(text = { Text(label(choice)) }, onClick = {
                    open = false
                    onSelected(choice)
                })
            }
        }
    }
}

@Composable
internal fun Panel(
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun Loading(message: String) {
    Panel {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
internal fun ErrorPanel(message: String, retry: () -> Unit) {
    Panel {
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error)
        TextButton(onClick = retry) { Text("Спробувати ще раз") }
    }
}
