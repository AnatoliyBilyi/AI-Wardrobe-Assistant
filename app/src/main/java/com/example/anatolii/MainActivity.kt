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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val text = remember(label, value, labelColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = labelColor)) { append("$label: ") }
            append(value ?: "Не вказано")
        }
    }
    Text(text, style = MaterialTheme.typography.bodyMedium)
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
internal fun Heading(text: String) {
    Text(text, Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun Input(value: String, label: String, busy: Boolean, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, singleLine = true,
        enabled = !busy, modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun <T> OptionMenu(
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
