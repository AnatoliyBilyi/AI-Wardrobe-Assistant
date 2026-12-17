package com.example.anatolii

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

internal enum class WardrobeTheme(val label: String) {
    SYSTEM("Як у системі"), LIGHT("Світла"), DARK("Темна")
}

internal enum class WardrobeScreenRoute(val title: String) {
    MAIN(""), SETTINGS("Налаштування"), HISTORY("Історія підборів"),
    ABOUT("Про застосунок"), DIAGNOSTICS("Діагностика")
}

@Composable
internal fun SettingsScreen(
    screen: WardrobeScreenRoute,
    model: WardrobeViewModel,
    theme: WardrobeTheme,
    onThemeChanged: (WardrobeTheme) -> Unit,
    onNavigate: (WardrobeScreenRoute) -> Unit,
    onBack: () -> Unit
) {
    var choosingTheme by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Heading(screen.title) }
            TextButton(onClick = onBack) { Text(if (screen == WardrobeScreenRoute.SETTINGS) "Готово" else "Назад") }
        }

        when (screen) {
            WardrobeScreenRoute.SETTINGS -> {
                SettingRow("Тема застосунку", theme.label) { choosingTheme = true }
                HorizontalDivider()
                SettingRow("Історія підборів", "Збережені комплекти") { onNavigate(WardrobeScreenRoute.HISTORY) }
                HorizontalDivider()
                SettingRow("Про застосунок", "Версія та GitHub") { onNavigate(WardrobeScreenRoute.ABOUT) }
                SettingRow("Діагностика", "Підключення до FastAPI") { onNavigate(WardrobeScreenRoute.DIAGNOSTICS) }
            }
            WardrobeScreenRoute.ABOUT -> {
                val uriHandler = LocalUriHandler.current
                Text("AI Wardrobe Assistant", style = MaterialTheme.typography.headlineSmall)
                Text(appVersion)
                Text("Підбір комплектів із вашого гардероба за погодою та метою виходу.")
                TextButton(onClick = {
                    uriHandler.openUri("https://github.com/AnatoliyBilyi/AI-Wardrobe-Assistant")
                }) { Text("Проєкт на GitHub") }
            }
            WardrobeScreenRoute.DIAGNOSTICS -> {
                Text(appVersion)
                Text("Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}")
                Text(if (model.usesBackend) "FastAPI · ${BuildConfig.BACKEND_URL.ifBlank { "Адресу не задано" }}"
                    else "Debug Fake · офлайн-режим")
                HorizontalDivider()
                if (model.usesBackend) {
                    when (val state = model.backendCheck) {
                        LoadState.Idle -> Text("Сервер ще не перевірено.")
                        LoadState.Loading -> Loading("Підключення до сервера…")
                        is LoadState.Success -> Text("FastAPI відповідає.")
                        is LoadState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = model::checkBackend, enabled = model.backendCheck != LoadState.Loading
                    ) { Text("Перевірити сервер") }
                }
            }
            else -> Unit
        }
    }
    if (choosingTheme) {
        AlertDialog(
            onDismissRequest = { choosingTheme = false },
            title = { Text("Тема застосунку") },
            text = {
                Column(Modifier.selectableGroup()) {
                    WardrobeTheme.entries.forEach { option ->
                        Row(
                            Modifier.fillMaxWidth().selectable(theme == option, role = Role.RadioButton) {
                                onThemeChanged(option)
                                choosingTheme = false
                            }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(selected = theme == option, onClick = null)
                            Text(option.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingTheme = false }) { Text("Скасувати") } }
        )
    }
}

private val appVersion = "Версія ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.BUILD_TYPE}"

@Composable
private fun SettingRow(title: String, summary: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
    )
}
