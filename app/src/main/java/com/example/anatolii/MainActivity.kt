package com.example.anatolii

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this, RecommendationComposition.factory(application))[WardrobeViewModel::class.java]
        val preferences = getPreferences(MODE_PRIVATE)
        val savedTheme = WardrobeTheme.entries.firstOrNull { it.name == preferences.getString("theme", null) }
            ?: WardrobeTheme.SYSTEM
        setContent {
            var theme by remember { mutableStateOf(savedTheme) }
            WardrobeScreen(model, theme) {
                theme = it
                preferences.edit().putString("theme", it.name).apply()
            }
        }
    }
}

private val darkColors = darkColorScheme(
    primary = Color(0xFFE3BDEB), onPrimary = Color(0xFF402346),
    surface = Color(0xFF19151B), surfaceContainer = Color(0xFF2B242E)
)
private val lightColors = lightColorScheme(
    primary = Color(0xFF68416F), onPrimary = Color.White, primaryContainer = Color(0xFFF2DEF6),
    onPrimaryContainer = Color(0xFF321635), surface = Color(0xFFFFF9FC), surfaceContainer = Color(0xFFF5EDF4)
)
private val mainTabs = listOf("Гардероб", "Підбір одягу")

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun WardrobeScreen(
    model: WardrobeViewModel, theme: WardrobeTheme, onThemeChanged: (WardrobeTheme) -> Unit
) {
    val dark = when (theme) {
        WardrobeTheme.SYSTEM -> isSystemInDarkTheme()
        WardrobeTheme.LIGHT -> false
        WardrobeTheme.DARK -> true
    }
    val colors = if (dark) darkColors else lightColors
    var screen by rememberSaveable { mutableStateOf(WardrobeScreenRoute.MAIN) }
    val pages = rememberPagerState { mainTabs.size }
    val pageStates = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    fun navigateBack() {
        screen = when (screen) {
            WardrobeScreenRoute.ABOUT, WardrobeScreenRoute.DIAGNOSTICS -> WardrobeScreenRoute.SETTINGS
            else -> WardrobeScreenRoute.MAIN
        }
    }
    BackHandler(screen != WardrobeScreenRoute.MAIN) { navigateBack() }

    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
            Column(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                    when (screen) {
                        WardrobeScreenRoute.HISTORY -> HistoryScreen(model, onBack = ::navigateBack)
                        WardrobeScreenRoute.SETTINGS, WardrobeScreenRoute.ABOUT, WardrobeScreenRoute.DIAGNOSTICS ->
                            SettingsScreen(screen, model, theme, onThemeChanged, { screen = it }, ::navigateBack)
                        WardrobeScreenRoute.MAIN -> {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "AI Wardrobe Assistant", Modifier.weight(1f).semantics { heading() },
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold
                                )
                                TextButton(onClick = { screen = WardrobeScreenRoute.HISTORY }) { Text("Історія") }
                                IconButton(onClick = { screen = WardrobeScreenRoute.SETTINGS }) {
                                    Icon(painterResource(R.drawable.ic_settings), contentDescription = "Налаштування")
                                }
                            }
                            PrimaryTabRow(selectedTabIndex = pages.currentPage) {
                                mainTabs.forEachIndexed { index, label ->
                                    Tab(
                                        selected = pages.currentPage == index,
                                        onClick = {
                                            if (pages.currentPage != index || pages.isScrollInProgress) {
                                                scope.launch { pages.animateScrollToPage(index) }
                                            }
                                        },
                                        text = { Text(label) }
                                    )
                                }
                            }
                            HorizontalPager(
                                state = pages, modifier = Modifier.weight(1f), beyondViewportPageCount = 1,
                                verticalAlignment = Alignment.Top
                            ) { page ->
                                pageStates.SaveableStateProvider(page) {
                                    if (page == 0) {
                                        WardrobeContent(model)
                                    } else {
                                        Column(
                                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) { RecommendationContent(model) }
                                    }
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
    var catalogOpen by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf<ItemDraft?>(null) }
    var editing by remember { mutableStateOf<WardrobeItem?>(null) }
    var deleting by remember { mutableStateOf<WardrobeItem?>(null) }
    val state = model.wardrobe
    val saving = model.saving
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "wardrobe_heading") { Heading("Мій гардероб") }
        when (state) {
            LoadState.Loading -> item { Loading("Завантажуємо гардероб…") }
            LoadState.Idle -> Unit
            is LoadState.Error -> item { ErrorPanel(state.message, model::refreshWardrobe) }
            is LoadState.Success -> {
                item(key = "wardrobe_add") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(onClick = {
                            model.clearStorageError()
                            editing = null
                            template = null
                            editorOpen = true
                        }, enabled = !saving) { Text("Додати річ") }
                        OutlinedButton(onClick = { catalogOpen = true }, enabled = !saving) { Text("З каталогу") }
                    }
                }
                if (state.value.isEmpty()) {
                    item { Panel { Text("Додайте одяг і взуття, з яких можна скласти комплект.") } }
                }
                items(state.value, key = { "wardrobe_item_" + it.id }, contentType = { "garment" }) { item ->
                    WardrobeItemCard(
                        item, saving,
                        onEdit = {
                            model.clearStorageError()
                            editing = item
                            template = null
                            editorOpen = true
                        },
                        onDelete = {
                            model.clearStorageError()
                            deleting = item
                        }
                    )
                }
            }
        }
    }
    if (catalogOpen && state is LoadState.Success) {
        WardrobeCatalogDialog(state.value, onDismiss = { catalogOpen = false }) {
            model.clearStorageError()
            template = it
            editing = null
            catalogOpen = false
            editorOpen = true
        }
    }
    if (editorOpen) {
        ItemEditor(
            item = editing, template = template, error = model.storageError, busy = model.saving,
            onDismiss = { editorOpen = false },
            onSave = { draft -> model.saveItem(draft, editing, fromCatalog = template != null) { editorOpen = false } }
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
private fun WardrobeItemCard(item: WardrobeItem, saving: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    Panel {
        Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (item.isExample) {
            Text("Приклад", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
        }
        val details = remember(item) { item.cardDetails() }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WardrobeCharacteristic("Категорія", details.category)
            WardrobeCharacteristic("Колір", item.color)
            WardrobeCharacteristic("Теплота", item.warmth.label)
            WardrobeCharacteristic("Сезон", details.season)
            WardrobeCharacteristic("Призначення", details.purpose)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEdit, enabled = !saving) { Text("Редагувати") }
            TextButton(onClick = onDelete, enabled = !saving) { Text("Видалити") }
        }
    }
}

@Composable
private fun WardrobeCharacteristic(label: String, value: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label:", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value ?: "Не вказано", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ItemEditor(
    item: WardrobeItem?,
    template: ItemDraft?,
    error: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ItemDraft) -> Unit
) {
    var draft by remember(item, template) {
        mutableStateOf(
            if (item == null) template ?: ItemDraft()
            else ItemDraft(item.name, item.category, item.color, item.warmth, item.use.orEmpty())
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
                val details = listOfNotNull(
                    data.feelsLike?.let { "Відчувається як $it °C" },
                    data.windKph?.let { "Вітер $it км/год" },
                    data.precipitationMm?.let { "Опади $it мм" }
                )
                if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                Text(
                    "${data.sourceLabel} · ${data.localTime.replace('T', ' ')} (місцевий час)",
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
            if (model.connecting) "Підключення до сервера…" else "Підбираємо речі під погоду й мету…"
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
                            TextButton(
                                modifier = Modifier.semantics { contentDescription = "Підібрати без: ${item.name}" },
                                enabled = !model.saving,
                                onClick = { model.recommendWithout(item.id) }
                            ) { Text("Без цієї речі") }
                        }
                    }
                    val hasWarning = result.value.comfort?.issues.orEmpty().isNotEmpty()
                    val reasons = result.value.reasons.filterNot { hasWarning && it == "weather" }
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
    if (comfort.issues.isEmpty() && !comfort.adjusted) return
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
        if (comfort.adjusted) Text("Показано найдоречніший доступний варіант за погодою.")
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
